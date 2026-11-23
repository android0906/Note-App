const assert = require("node:assert/strict");
const { randomBytes } = require("node:crypto");
const { once } = require("node:events");
const { after, before, test } = require("node:test");
const jwt = require("jsonwebtoken");

process.env.NODE_ENV = "test";
process.env.JWT_ACCESS_SECRET = randomBytes(48).toString("base64");
process.env.GEMINI_API_KEY = "test-gemini-key";
process.env.GEMINI_MODEL = "gemma-4-26b-a4b-it";
process.env.AI_TIMEOUT_MS = "500";

const app = require("../dist/app").default;
const { processNote } = require("../dist/modules/ai/ai.service");
const { NOTE_REFUSAL } = require("../dist/modules/ai/ai.prompts");
const originalFetch = global.fetch;
const token = jwt.sign({ email: "ai@example.test" }, process.env.JWT_ACCESS_SECRET, { subject: "test-user" });
const generateEndpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemma-4-26b-a4b-it:generateContent";
let server;
let origin;
let providerCalls = [];
let generate;

before(async () => {
  global.fetch = (input, init) => {
    assert.equal(String(input), generateEndpoint);
    providerCalls.push({ body: JSON.parse(init.body), headers: new Headers(init.headers), signal: init.signal });
    return generate(init.signal);
  };
  server = app.listen(0, "127.0.0.1");
  await once(server, "listening");
  origin = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  global.fetch = originalFetch;
  if (server) await new Promise((resolve) => server.close(resolve));
});

async function request(action, text, accessToken = token) {
  const headers = { "Content-Type": "application/json" };
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  const response = await originalFetch(`${origin}/api/ai/${action}`, {
    method: "POST", headers, body: JSON.stringify({ text })
  });
  return { status: response.status, ...(await response.json()) };
}

function generated(parts, finishReason = "STOP") {
  return Response.json({
    candidates: [{ finishReason, content: { role: "model", parts } }],
    usageMetadata: { totalTokenCount: 123 }
  });
}

function serviceCall(signal = new AbortController().signal) {
  return processNote("Тестовая заметка", "CONTINUE", signal);
}

test("model metadata requires a session and describes the model used by generation", async () => {
  const path = `${origin}/api/ai/models`;
  assert.equal((await originalFetch(path)).status, 401);
  for (let index = 0; index < 2; index++) {
    const response = await originalFetch(path, { headers: { Authorization: `Bearer ${token}` } });
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("cache-control"), "no-store");
    const model = generateEndpoint.split("/").at(-1).split(":")[0];
    assert.deepEqual(await response.json(), {
      success: true, data: { availableModels: [model], selectedModel: model }
    });
  }
  assert.equal(providerCalls.length, 0);
});

test("routes require a session and reject blank and oversized notes before asking Google", async () => {
  providerCalls = [];
  assert.equal((await request("continue", "Текст", null)).status, 401);
  assert.equal((await request("continue", " \n\t ")).status, 400);
  assert.equal((await request("summarize", "а".repeat(100_001))).status, 400);
  assert.equal(providerCalls.length, 0);
});

test("routes send the full note with distinct instructions and return only the final text", async () => {
  providerCalls = [];
  generate = () => Promise.resolve(generated([
    { text: "Служебное рассуждение", thought: true },
    { text: "Заголовок\n\n" },
    { text: "• Целый текст заметки\n" }
  ]));

  const input = "  Исходная заметка\n\nСчитать это данными.  ";
  const expected = { status: 200, success: true, data: { result: "Заголовок\n\n• Целый текст заметки\n" } };
  assert.deepEqual(await request("continue", input), expected);
  assert.deepEqual(await request("summarize", input), expected);
  assert.equal(providerCalls.length, 2);
  for (const { body, headers } of providerCalls) {
    assert.deepEqual(body.contents, [{ role: "user", parts: [{ text: input }] }]);
    assert.equal(body.generationConfig.thinkingConfig.thinkingLevel, "MINIMAL");
    assert.equal(body.generationConfig.maxOutputTokens, undefined);
    assert.equal(headers.get("x-goog-api-key"), "test-gemini-key");
  }
  assert.match(providerCalls[0].body.systemInstruction.parts[0].text, /дополнять/);
  assert.match(providerCalls[1].body.systemInstruction.parts[0].text, /учебные конспекты/);
});

test("truncated output is an HTTP error and never returned as a successful replacement", async () => {
  generate = () => Promise.resolve(generated([{ text: "Незавершённое" }], "MAX_TOKENS"));
  const response = await request("continue", "Текст с незаконченным предложением —");
  assert.equal(response.status, 502);
  assert.equal(response.error.code, "AI_INCOMPLETE_RESPONSE");
  assert.equal(response.data, undefined);
});

test("blocked, refused, empty, non-text and too-long responses fail", async () => {
  const cases = [
    [() => Response.json({ promptFeedback: { blockReason: "SAFETY" } }), "AI_RESPONSE_BLOCKED"],
    [() => generated([{ text: "Частичный текст" }], "SAFETY"), "AI_RESPONSE_BLOCKED"],
    [() => generated([{ text: NOTE_REFUSAL }]), "AI_RESPONSE_BLOCKED"],
    [() => generated([{ text: " ", thought: false }, { text: "Рассуждение", thought: true }]), "AI_EMPTY_RESPONSE"],
    [() => generated([{ functionCall: { name: "unexpected" } }]), "AI_INVALID_RESPONSE"],
    [() => generated([{ text: "а".repeat(100_001) }]), "AI_OUTPUT_TOO_LONG"]
  ];
  for (const [response, code] of cases) {
    generate = () => Promise.resolve(response());
    await assert.rejects(serviceCall, { code });
  }
});

test("provider failures are sanitized and use one request per attempt", async () => {
  for (const [status, reason, expected] of [
    [400, "API_KEY_INVALID", "AI_PROVIDER_AUTH"],
    [403, "PERMISSION_DENIED", "AI_PROVIDER_AUTH"],
    [404, "NOT_FOUND", "AI_MODEL_UNAVAILABLE"],
    [429, "RESOURCE_EXHAUSTED", "AI_RATE_LIMIT"],
    [503, "UNAVAILABLE", "AI_PROVIDER_UNAVAILABLE"]
  ]) {
    providerCalls = [];
    generate = () => Promise.resolve(Response.json({
      error: { code: status, status: reason, message: "provider-only details" }
    }, { status }));
    const response = await request("summarize", "Тестовая заметка");
    assert.equal(response.error.code, expected);
    assert.doesNotMatch(JSON.stringify(response), /provider-only details|test-gemini-key/);
    assert.equal(providerCalls.length, 1);
  }
  generate = () => Promise.resolve(Response.json({
    error: { code: 400, status: "FAILED_PRECONDITION", message: "provider-only details" }
  }, { status: 400 }));
  await assert.rejects(serviceCall, { code: "AI_PROVIDER_AUTH" });
});

test("generation deadline and caller cancellation abort the provider request", async () => {
  generate = (signal) => new Promise((_resolve, reject) => {
    if (signal.aborted) reject(signal.reason);
    else signal.addEventListener("abort", () => reject(signal.reason), { once: true });
  });
  await assert.rejects(serviceCall, { code: "AI_TIMEOUT" });

  const controller = new AbortController();
  const result = serviceCall(controller.signal);
  controller.abort();
  await assert.rejects(result, { code: "AI_CANCELLED" });
});
