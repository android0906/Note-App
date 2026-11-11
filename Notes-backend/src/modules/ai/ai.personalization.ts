import { Type } from "@google/genai";
import type { Schema } from "@google/genai";
import { AppError } from "../../utils/app-error";
import { MAX_NOTE_TEXT_LENGTH } from "../notes/note.schemas";
import { parseTraits, styleTraits } from "../user-style/user-style.service";
import { NOTE_REFUSAL } from "./ai.prompts";

export const personalizedResponseSchema: Schema = {
  type: Type.OBJECT,
  required: ["noteResult", "updatedUserStyle"],
  properties: {
    noteResult: { type: Type.STRING, nullable: true },
    updatedUserStyle: {
      type: Type.OBJECT,
      nullable: true,
      properties: Object.fromEntries(Object.entries(styleTraits).map(([name, choices]) => [
        name, { type: Type.STRING, enum: Object.keys(choices) }
      ]))
    }
  }
};

function containsResultEnvelope(text: string): boolean {
  const startsWithJson = /^\s*(?:```[^\n]*\n\s*)?[{\[]/u.test(text);
  return startsWithJson && /"(?:noteResult|updatedUserStyle)"\s*:/u.test(text);
}

export function parsePersonalizedResult(text: string, noteContent: string) {
  const invalid = () => new AppError(502, "AI_INVALID_RESPONSE", "ИИ вернул некорректный ответ");
  let value: unknown;
  try {
    value = JSON.parse(text);
  } catch {
    throw invalid();
  }
  if (!value || typeof value !== "object" || Array.isArray(value)) throw invalid();
  const { noteResult, updatedUserStyle } = value as Record<string, unknown>;
  const result = typeof noteResult === "string" && noteResult.trim() && noteResult.trim() !== NOTE_REFUSAL
    && noteResult.length <= MAX_NOTE_TEXT_LENGTH
    && !containsResultEnvelope(noteResult)
    ? noteResult : null;
  const observations = noteContent.replace(/\s/gu, "").length >= 150
    ? parseTraits(updatedUserStyle) : null;
  if (!result && !observations) throw invalid();
  return { result, observations };
}
