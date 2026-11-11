import { ApiError, BlockedReason, FinishReason, GoogleGenAI, ThinkingLevel } from "@google/genai";
import type { GenerateContentConfig, GenerateContentResponse } from "@google/genai";
import { env } from "../../config/env";
import { AppError } from "../../utils/app-error";
import { MAX_NOTE_TEXT_LENGTH } from "../notes/note.schemas";
import { NOTE_REFUSAL, legacyPrompt, notePrompts, personalizationRules } from "./ai.prompts";
import type { NoteAiMode } from "./ai.prompts";

import { parsePersonalizedResult, personalizedResponseSchema } from "./ai.personalization";
import type { UserStyle } from "../user-style/user-style.service";

const gemini = env.GEMINI_API_KEY && env.GEMINI_API_KEY !== "YOUR_GOOGLE_API_KEY"
  ? new GoogleGenAI({
    apiKey: env.GEMINI_API_KEY,
    vertexai: false,
    apiVersion: "v1beta",
    httpOptions: {
      baseUrl: "https://generativelanguage.googleapis.com",
      retryOptions: { attempts: 1 }
    }
  })
  : null;

const blockedReasons = new Set([
  FinishReason.SAFETY, FinishReason.RECITATION, FinishReason.BLOCKLIST,
  FinishReason.PROHIBITED_CONTENT, FinishReason.SPII
]);

function providerError(error: unknown): AppError {
  if (error instanceof ApiError) {
    const { status } = error;
    if (status === 401 || status === 403 || (status === 400 && error.message.includes("API_KEY_INVALID"))) {
      return new AppError(503, "AI_PROVIDER_AUTH", "Google не разрешил доступ к ИИ. Проверьте настройки ключа на сервере");
    }
    if (status === 400 && /"status"\s*:\s*"FAILED_PRECONDITION"/.test(error.message)) {
      return new AppError(503, "AI_PROVIDER_AUTH", "Google ограничил доступ к ИИ для этого проекта или подключения");
    }
    if (status === 404) return new AppError(503, "AI_MODEL_UNAVAILABLE", "Модель Gemma сейчас недоступна");
    if (status === 429) return new AppError(429, "AI_RATE_LIMIT", "Достигнут лимит запросов к ИИ. Попробуйте позже");
    if (status === 408 || status === 504) return timeoutError();
    if (status === 400 || status === 413) {
      return new AppError(422, "AI_PROVIDER_INPUT", "Google отклонил запрос на обработку заметки");
    }
  }
  return new AppError(502, "AI_PROVIDER_UNAVAILABLE", "Сервис ИИ недоступен. Попробуйте позже");
}

function timeoutError(): AppError {
  return new AppError(504, "AI_TIMEOUT", "ИИ не ответил вовремя. Попробуйте ещё раз");
}

function blockedError(): AppError {
  return new AppError(422, "AI_RESPONSE_BLOCKED", "ИИ не смог обработать этот текст");
}

function finalText(response: GenerateContentResponse): string {
  const reason = response.promptFeedback?.blockReason;
  const candidate = response.candidates?.[0];
  if ((reason && reason !== BlockedReason.BLOCKED_REASON_UNSPECIFIED) ||
      candidate?.safetyRatings?.some((rating) => rating.blocked) ||
      (candidate?.finishReason && blockedReasons.has(candidate.finishReason))) {
    throw blockedError();
  }
  if (candidate?.finishReason !== FinishReason.STOP) {
    throw new AppError(502, "AI_INCOMPLETE_RESPONSE", "ИИ не завершил обработку. Попробуйте ещё раз");
  }

  const parts = candidate.content?.parts?.filter((part) => !part.thought) ?? [];
  if (parts.some((part) => typeof part.text !== "string")) {
    throw new AppError(502, "AI_INVALID_RESPONSE", "ИИ вернул некорректный ответ");
  }
  const text = parts.map((part) => part.text).join("");
  if (!text.trim()) throw new AppError(502, "AI_EMPTY_RESPONSE", "ИИ вернул пустой ответ");
  if (text.trim() === NOTE_REFUSAL) throw blockedError();
  return text;
}

export async function processNote(text: string, mode: NoteAiMode, disconnect: AbortSignal): Promise<string> {
  const result = await generateNote(text, { systemInstruction: legacyPrompt(mode) }, disconnect);
  if (result.length > MAX_NOTE_TEXT_LENGTH) {
    throw new AppError(422, "AI_OUTPUT_TOO_LONG", "Результат ИИ превышает допустимую длину заметки");
  }
  return result;
}

export async function processPersonalizedNote(
  noteContent: string, mode: NoteAiMode, style: Pick<UserStyle, "manualText" | "traits">, disconnect: AbortSignal
) {
  const text = JSON.stringify({
    noteContent,
    manualStyle: style.manualText.trim() ? style.manualText : null,
    observedStyle: Object.keys(style.traits).length ? style.traits : null
  });
  const result = await generateNote(text, {
    systemInstruction: [notePrompts[mode], personalizationRules].join("\n"),
    responseMimeType: "application/json",
    responseSchema: personalizedResponseSchema
  }, disconnect);
  return parsePersonalizedResult(result, noteContent);
}

async function generateNote(text: string, config: GenerateContentConfig, disconnect: AbortSignal): Promise<string> {
  if (!gemini) throw new AppError(503, "AI_NOT_CONFIGURED", "ИИ не настроен на сервере");

  const deadline = AbortSignal.timeout(env.AI_TIMEOUT_MS);
  const signal = AbortSignal.any([disconnect, deadline]);
  let response: GenerateContentResponse;
  try {
    response = await gemini.models.generateContent({
      model: env.GEMINI_MODEL,
      contents: [{ role: "user", parts: [{ text }] }],
      config: {
        ...config,
        thinkingConfig: { thinkingLevel: ThinkingLevel.MINIMAL },
        abortSignal: signal
      }
    });
    signal.throwIfAborted();
  } catch (error) {
    // SDK errors can contain provider payloads. Keep them out of HTTP responses and logs.
    if (disconnect.aborted) throw new AppError(499, "AI_CANCELLED", "Обработка заметки отменена");
    if (deadline.aborted) throw timeoutError();
    throw providerError(error);
  }
  return finalText(response);
}
