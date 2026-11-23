const assert = require("node:assert/strict");
const { createHash, randomBytes, randomUUID } = require("node:crypto");
const { once } = require("node:events");
const { after, before, test } = require("node:test");
const jwt = require("jsonwebtoken");
const sharp = require("sharp");
const mongoose = require("mongoose");

if (!process.env.NOTES_TEST_MONGODB_URI) {
  throw new Error("Set NOTES_TEST_MONGODB_URI to an isolated test MongoDB instance.");
}
const uri = new URL(process.env.NOTES_TEST_MONGODB_URI);
uri.pathname = `/notes_test_${randomUUID().replaceAll("-", "")}`;
process.env.MONGODB_URI = uri.toString();
process.env.NODE_ENV = "test";
process.env.JWT_ACCESS_SECRET = randomBytes(48).toString("base64");
process.env.JWT_ACCESS_TTL = "15m";
const app = require("../dist/app").default;
const { NoteModel } = require("../dist/models/note.model");
const { UserModel } = require("../dist/models/user.model");
const { login, refresh } = require("../dist/modules/auth/auth.service");

let server;
let origin;
let owner;
let secondDevice;
let otherUser;
const password = "Strong-password-123!";

async function request(method, path, body, token) {
  const headers = body === undefined ? {} : { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(`${origin}/api${path}`, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body)
  });
  const payload = await response.json();
  return { status: response.status, ...payload };
}

before(async () => {
  await mongoose.connect(process.env.MONGODB_URI);
  await UserModel.init();
  await NoteModel.init();
  server = app.listen(0, "127.0.0.1");
  await once(server, "listening");
  origin = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  if (server) await new Promise((resolve) => server.close(resolve));
  await mongoose.disconnect();
});

test("health, registration without tokens, duplicate email, login and independent sessions", async () => {
  const health = await request("GET", "/health");
  assert.equal(health.status, 200);
  assert.equal(health.data.database, "connected");

  const email = "owner@example.test";
  const invalid = await request("POST", "/auth/register", { name: "Анна Мария", email, password: "weak" });
  assert.equal(invalid.status, 400);
  const registration = await request("POST", "/auth/register", { name: "  Анна Мария  ", email, password });
  assert.equal(registration.status, 201);
  assert.equal(registration.data.name, "Анна Мария");
  assert.deepEqual(Object.keys(registration.data).sort(), ["createdAt", "email", "id", "name"]);
  assert.ok(Number.isFinite(Date.parse(registration.data.createdAt)));

  const duplicate = await request("POST", "/auth/register", { name: "Анна", email, password });
  assert.equal(duplicate.status, 409);
  assert.equal(duplicate.error.code, "EMAIL_ALREADY_REGISTERED");
  const wrongPassword = await request("POST", "/auth/login", { email, password: "wrong" });
  assert.equal(wrongPassword.status, 401);
  assert.equal(wrongPassword.error.code, "INVALID_CREDENTIALS");

  const first = await request("POST", "/auth/login", { email, password });
  const second = await request("POST", "/auth/login", { email, password });
  assert.equal(first.status, 200);
  assert.equal(second.status, 200);
  owner = first.data;
  secondDevice = second.data;
  assert.equal(owner.user.id, registration.data.id);
  assert.notEqual(owner.refreshToken, secondDevice.refreshToken);

  assert.equal((await request("POST", "/auth/register", {
    name: "Другой пользователь", email: "other@example.test", password
  })).status, 201);
  const other = await request("POST", "/auth/login", { email: "other@example.test", password });
  assert.equal(other.status, 200);
  otherUser = other.data;
});

test("the account style is revisioned, private, and separate from notes in MongoDB", async () => {
  const path = "/users/me/style";
  const first = owner.accessToken;
  const second = secondDevice.accessToken;
  const empty = { manualText: "", learnedText: "", revision: 0 };
  assert.deepEqual((await request("GET", path, undefined, first)).data, empty);
  const initialProfile = await request("GET", "/users/me", undefined, first);
  const initialNotes = (await request("GET", "/notes", undefined, first)).data;
  const edit = { text: "# Ручной стиль\n\nБез эмодзи", baseRevision: 0, editId: randomUUID() };
  const expected = { ...empty, manualText: edit.text, revision: 1 };

  assert.deepEqual((await request("PUT", path, edit, first)).data, expected);
  assert.deepEqual((await request("GET", path, undefined, second)).data, expected);
  assert.deepEqual((await request("PUT", path, edit, second)).data, expected);
  assert.equal((await request("PUT", path, { ...edit, editId: randomUUID() }, second)).status, 409);
  assert.deepEqual((await request("GET", path, undefined, otherUser.accessToken)).data, empty);
  assert.deepEqual((await request("GET", "/users/me", undefined, first)).data, initialProfile.data);
  assert.deepEqual((await request("GET", "/notes", undefined, first)).data, initialNotes);

  const clear = { text: "", baseRevision: 1, editId: randomUUID() };
  assert.deepEqual((await request("PUT", path, clear, second)).data, { ...empty, revision: 2 });
  assert.deepEqual((await request("GET", path, undefined, first)).data, { ...empty, revision: 2 });
});

test("refresh rotates one token atomically, rejects replay and accepts only the rotated token", async () => {
  const expired = jwt.sign({}, process.env.JWT_ACCESS_SECRET, { subject: owner.user.id, expiresIn: -1 });
  assert.equal((await request("GET", "/notes", undefined, expired)).status, 401);

  const refreshBody = { refreshToken: owner.refreshToken };
  const responses = await Promise.all([
    request("POST", "/auth/refresh", refreshBody),
    request("POST", "/auth/refresh", refreshBody)
  ]);
  const success = responses.find((response) => response.status === 200);
  const rejected = responses.find((response) => response.status === 401);
  assert.ok(success);
  assert.ok(rejected);
  assert.notEqual(success.data.refreshToken, owner.refreshToken);
  assert.notEqual(success.data.accessToken, owner.accessToken);
  owner = { ...owner, ...success.data };

  const profile = await request("GET", "/users/me", undefined, owner.accessToken);
  assert.equal(profile.data.id, owner.user.id);
  assert.equal((await request("GET", "/notes", undefined, secondDevice.accessToken)).status, 200);
});

test("stable IDs, owner isolation, inclusive cursor, and LWW from two devices", async () => {
  const id = randomUUID();
  const content = { id, title: "", content: "Первая версия", clientUpdatedAt: 1000 };
  const initialFeed = await request("GET", "/notes/sync", undefined, secondDevice.accessToken);
  assert.deepEqual(initialFeed.data.items, []);
  const simultaneous = await Promise.all([
    request("POST", "/notes", content, owner.accessToken),
    request("POST", "/notes", content, secondDevice.accessToken)
  ]);
  for (const response of simultaneous) {
    assert.equal(response.status, 201);
    assert.equal(response.data.id, id);
    assert.equal(response.data.revision, 1);
  }
  assert.equal(await NoteModel.countDocuments({ _id: id }), 1);

  const otherToken = otherUser.accessToken;
  assert.deepEqual((await request("GET", "/notes", undefined, otherToken)).data, []);
  assert.deepEqual((await request("GET", "/notes/sync", undefined, otherToken)).data.items, []);
  assert.equal((await request("GET", `/notes/${id}`, undefined, otherToken)).status, 404);
  assert.equal((await request("PATCH", `/notes/${id}`, { title: "other" }, otherToken)).status, 404);
  assert.equal((await request("DELETE", `/notes/${id}`, { clientUpdatedAt: 8000 }, otherToken)).status, 404);
  assert.equal((await request("POST", "/notes", content, otherToken)).status, 409);

  const feedPath = `/notes/sync?since=${encodeURIComponent(initialFeed.data.serverTime)}`;
  const feed = await request("GET", feedPath, undefined, secondDevice.accessToken);
  assert.equal(feed.data.items.find((note) => note.id === id).content, content.content);
  const boundary = encodeURIComponent(feed.data.items.find((note) => note.id === id).updatedAt);
  const inclusive = await request("GET", `/notes/sync?since=${boundary}`, undefined, owner.accessToken);
  assert.ok(inclusive.data.items.some((note) => note.id === id));

  // Concurrent device edits converge by client time even when requests arrive out of order.
  await Promise.all([
    request("PATCH", `/notes/${id}`, { title: "newer", clientUpdatedAt: 5000 }, owner.accessToken),
    request("PATCH", `/notes/${id}`, { title: "older", clientUpdatedAt: 2000 }, secondDevice.accessToken)
  ]);
  const equal = await request("PATCH", `/notes/${id}`, { title: "tied", clientUpdatedAt: 5000 }, secondDevice.accessToken);
  assert.equal(equal.data.title, "newer");
  assert.equal(equal.data.clientUpdatedAt, 5000);

  const deleted = await request("DELETE", `/notes/${id}`, { clientUpdatedAt: 5000 }, secondDevice.accessToken);
  assert.ok(deleted.data.deletedAt);
  const replay = await request("POST", "/notes", { ...content, clientUpdatedAt: 5000 }, owner.accessToken);
  assert.equal(replay.data.deletedAt, deleted.data.deletedAt);
  assert.equal(replay.data.revision, deleted.data.revision);
  const repeatedDelete = await request("DELETE", `/notes/${id}`, { clientUpdatedAt: 5000 }, owner.accessToken);
  assert.equal(repeatedDelete.data.revision, deleted.data.revision);
  assert.equal((await request("GET", `/notes/${id}`, undefined, owner.accessToken)).status, 404);
  const tombstoneFeed = await request("GET", feedPath, undefined, owner.accessToken);
  assert.ok(tombstoneFeed.data.items.find((note) => note.id === id).deletedAt);
});

test("note formatting round-trips with Unicode text through reads, edits and sync", async () => {
  const id = randomUUID();
  const token = owner.accessToken;
  const content = "Ёж и Smart Notes\nПервый\nВторой";
  const created = await request("POST", "/notes", { id, title: "План", content, clientUpdatedAt: 1000 }, token);
  assert.equal(created.status, 201);
  assert.equal(created.data.formatting, null);

  const formatting = { version: 1, paragraphStyles: "hnn", boldRanges: [0, 2, 5, 10] };
  const formatted = await request("PATCH", `/notes/${id}`, { formatting, clientUpdatedAt: 1001 }, token);
  assert.equal(formatted.status, 200);
  assert.equal(formatted.data.content, content);
  assert.deepEqual(formatted.data.formatting, formatting);

  const feed = await request("GET", "/notes/sync", undefined, secondDevice.accessToken);
  assert.deepEqual(feed.data.items.find((note) => note.id === id).formatting, formatting);
  const invalid = await request("PATCH", `/notes/${id}`, {
    formatting: { boldRanges: [0, content.length + 1] }, clientUpdatedAt: 1002
  }, token);
  assert.equal(invalid.status, 400);
  const renamed = await request("PATCH", `/notes/${id}`, { title: "Новый план", clientUpdatedAt: 1002 }, token);
  assert.deepEqual(renamed.data.formatting, formatting);

  const cleared = await request("PATCH", `/notes/${id}`, { formatting: null, clientUpdatedAt: 1003 }, token);
  assert.equal(cleared.data.formatting, null);
  assert.equal(cleared.data.content, content);
  await request("PATCH", `/notes/${id}`, { formatting, clientUpdatedAt: 1004 }, token);
  const legacyEdit = await request("PATCH", `/notes/${id}`, { content: "Новый текст", clientUpdatedAt: 1005 }, token);
  assert.equal(legacyEdit.data.formatting, null);
});

test("create and delete entirely offline uploads a tombstone as the first version", async () => {
  const id = randomUUID();
  const path = `/notes/${id}`;
  const token = owner.accessToken;
  const deleted = await request("DELETE", path, { clientUpdatedAt: 2000 }, token);
  assert.equal(deleted.status, 200);
  assert.ok(deleted.data.deletedAt);
  assert.equal(deleted.data.revision, 1);
  const older = await request("POST", "/notes", { id, title: "offline", clientUpdatedAt: 1000 }, token);
  assert.equal(older.data.deletedAt, deleted.data.deletedAt);
  const restored = await request("PATCH", path, { title: "new version", content: "", clientUpdatedAt: 3000 }, token);
  assert.equal(restored.data.deletedAt, null);
  assert.equal(restored.data.revision, 2);
  assert.equal(restored.data.content, "");
});

async function avatarRequest(method, access, image, contentType = "image/jpeg") {
  const headers = {};
  if (access) headers.Authorization = `Bearer ${access}`;
  if (image !== undefined) headers["Content-Type"] = contentType;
  return fetch(`${origin}/api/users/me/avatar`, { method, headers, body: image });
}

async function fixtureJpeg(background, width = 80, height = 40) {
  return sharp({ create: { width, height, channels: 3, background } })
    .jpeg()
    .withMetadata({ orientation: 6 })
    .toBuffer();
}

test("avatar is optional, private, replaced atomically and shared by the owner's devices", async () => {
  const token = owner.accessToken;
  const before = await request("GET", "/users/me", undefined, token);
  assert.equal(before.data.avatarVersion, undefined);
  assert.equal((await avatarRequest("GET", token)).status, 404);
  assert.equal((await avatarRequest("GET")).status, 401);
  const first = await fixtureJpeg("red");
  assert.equal((await avatarRequest("PUT", undefined, first)).status, 401);

  const uploaded = await avatarRequest("PUT", token, first);
  assert.equal(uploaded.status, 200);
  assert.equal(uploaded.headers.get("content-type"), "image/jpeg");
  assert.equal(uploaded.headers.get("cache-control"), "private, no-store");
  const canonical = Buffer.from(await uploaded.arrayBuffer());
  const version = createHash("sha256").update(canonical).digest("hex");
  assert.equal(uploaded.headers.get("etag"), `"${version}"`);
  const { width, height, exif } = await sharp(canonical).metadata();
  assert.deepEqual([width, height], [40, 80]);
  assert.equal(exif, undefined);

  const second = await avatarRequest("GET", secondDevice.accessToken);
  assert.equal(second.status, 200);
  assert.deepEqual(Buffer.from(await second.arrayBuffer()), canonical);
  const sameProfile = await request("GET", "/users/me", undefined, secondDevice.accessToken);
  assert.equal(sameProfile.data.avatarVersion, version);
  assert.equal((await avatarRequest("GET", otherUser.accessToken)).status, 404);

  const anotherImage = await fixtureJpeg("blue");
  const anotherOwner = await avatarRequest("PUT", otherUser.accessToken, anotherImage);
  assert.equal(anotherOwner.status, 200);
  const replacement = await avatarRequest("PUT", token, anotherImage);
  assert.equal(replacement.status, 200);
  assert.notEqual(replacement.headers.get("etag"), uploaded.headers.get("etag"));
  const current = await avatarRequest("GET", secondDevice.accessToken);
  assert.deepEqual(Buffer.from(await current.arrayBuffer()), Buffer.from(await replacement.arrayBuffer()));
  assert.equal(await mongoose.connection.collection("useravatars").countDocuments(), 2);
});

test("invalid MIME, corrupt JPEG, byte and dimension limits retain the confirmed avatar", async () => {
  const token = owner.accessToken;
  const before = await avatarRequest("GET", token);
  const saved = Buffer.from(await before.arrayBuffer());
  const png = await sharp({ create: { width: 10, height: 10, channels: 3, background: "green" } })
    .png().toBuffer();

  assert.equal((await avatarRequest("PUT", token, png, "image/png")).status, 415);
  assert.equal((await avatarRequest("PUT", token, png)).status, 400);
  assert.equal((await avatarRequest("PUT", token, Buffer.from([0xff, 0xd8, 0xff, 0xd9]))).status, 400);
  assert.equal((await avatarRequest("PUT", token, Buffer.alloc(512 * 1024 + 1))).status, 413);
  const wide = await fixtureJpeg("yellow", 513, 10);
  assert.equal((await avatarRequest("PUT", token, wide)).status, 400);

  const after = await avatarRequest("GET", token);
  assert.deepEqual(Buffer.from(await after.arrayBuffer()), saved);
  assert.equal(after.headers.get("etag"), before.headers.get("etag"));
});

test("rate limits return the standard error envelope", async () => {
  const response = await request("POST", "/auth/login", { email: "owner@example.test", password });
  assert.equal(response.status, 429);
  assert.equal(response.success, false);
  assert.equal(response.error.code, "TOO_MANY_REQUESTS");
});

test("logout revokes the selected refresh session without deleting the user's notes", async () => {
  const token = secondDevice.refreshToken;
  const response = await request("POST", "/auth/logout", { refreshToken: token });
  assert.equal(response.status, 200);
  const session = await mongoose.connection.collection("refreshsessions").findOne({
    _id: token.split(".")[0]
  });
  assert.ok(session.revokedAt instanceof Date);
  const ongoing = await mongoose.connection.collection("refreshsessions").findOne({
    _id: owner.refreshToken.split(".")[0]
  });
  assert.equal(ongoing.revokedAt, null);
  assert.ok(await NoteModel.exists({ userId: owner.user.id }));
});

test("profile updates validate input, isolate accounts and preserve the session after an email change", async () => {
  const path = "/users/me";
  const token = owner.accessToken;
  assert.equal((await request("PATCH", path, { name: "Без сессии" })).status, 401);
  const original = (await request("GET", path, undefined, token)).data;
  const other = (await request("GET", path, undefined, otherUser.accessToken)).data;
  for (const body of [
    {}, { name: "  " }, { name: "я".repeat(81) }, { email: "" }, { email: "wrong.example.test" },
    { email: "непочта@example.test" }, { name: "Попытка", password: "changed" },
    { name: "Попытка", id: other.id }
  ]) {
    assert.equal((await request("PATCH", path, body, token)).status, 400);
  }
  const conflict = await request("PATCH", path, { name: "Попытка", email: " OTHER@EXAMPLE.TEST " }, token);
  assert.equal(conflict.status, 409);
  assert.equal(conflict.error.code, "EMAIL_ALREADY_REGISTERED");
  assert.deepEqual((await request("GET", path, undefined, token)).data, original);

  const updatedName = await request("PATCH", path, { name: "  Анна-Мария О’Коннор  " }, token);
  assert.equal(updatedName.status, 200);
  assert.equal(updatedName.data.name, "Анна-Мария О’Коннор");
  assert.equal(updatedName.data.email, original.email);
  const updatedEmail = await request("PATCH", path, { email: " Updated+NOTES@Example.test " }, token);
  assert.equal(updatedEmail.status, 200);
  assert.equal(updatedEmail.data.id, original.id);
  assert.equal(updatedEmail.data.email, "updated+notes@example.test");
  assert.equal(updatedEmail.data.name, updatedName.data.name);

  const saved = await UserModel.findById(original.id);
  assert.equal(saved.name, updatedEmail.data.name);
  assert.equal(saved.email, updatedEmail.data.email);
  assert.equal((await request("GET", path, undefined, token)).data.email, saved.email);
  assert.deepEqual((await request("GET", path, undefined, otherUser.accessToken)).data, other);

  const refreshed = await refresh(owner.refreshToken);
  assert.equal(jwt.decode(refreshed.accessToken).email, saved.email);
  assert.equal((await request("GET", path, undefined, refreshed.accessToken)).status, 200);
  assert.equal((await login({ email: saved.email, password })).user.id, original.id);
  await assert.rejects(login({ email: original.email, password }), { code: "INVALID_CREDENTIALS" });
});
