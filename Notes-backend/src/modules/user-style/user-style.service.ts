import { z } from "zod";
import { UserModel } from "../../models/user.model";
import { AppError } from "../../utils/app-error";

export const MAX_STYLE_LENGTH = 8_000;

// The model can select only these observations. No generated prose is persisted as style.
export const styleTraits = {
  language: {
    simple: "Используй простые и понятные слова.",
    technical: "Используй точную профессиональную терминологию."
  },
  tone: {
    neutral: "Придерживайся нейтрального тона.",
    formal: "Придерживайся формального тона.",
    conversational: "Используй разговорный тон."
  },
  sentences: {
    short: "Предпочитай короткие предложения.",
    varied: "Чередуй короткие и развёрнутые предложения."
  },
  paragraphs: {
    short: "Разделяй текст на короткие абзацы.",
    developed: "Раскрывай каждую мысль в отдельном развёрнутом абзаце."
  },
  structure: {
    headings: "Используй заголовки и подзаголовки.",
    bullets: "Группируй перечисления в маркированные списки.",
    numbered: "Оформляй последовательности нумерованными списками."
  },
  detail: {
    concise: "Излагай основные мысли кратко.",
    detailed: "Раскрывай важные детали и поясняй взаимосвязи."
  },
  examples: {
    practical: "Добавляй практические примеры, когда они помогают понять материал.",
    explanatory: "Сопровождай сложные определения пояснениями."
  }
};
export type StyleTraits = Record<string, string>;
const dimensions = Object.entries(styleTraits);

export const manualStyleSchema = z.object({
  text: z.string().max(MAX_STYLE_LENGTH),
  baseRevision: z.number().int().min(0).max(Number.MAX_SAFE_INTEGER),
  editId: z.string().uuid()
}).strict();

export interface UserStyle {
  manualText: string;
  traits: StyleTraits;
  revision: number;
  editId?: string;
}

export function parseTraits(value: unknown): StyleTraits | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const entries = Object.entries(value);
  if (!entries.length || entries.some(([dimension, trait]) => {
    const choices = dimensions.find(([name]) => name === dimension)?.[1];
    return typeof trait !== "string" || !choices || !Object.hasOwn(choices, trait);
  })) return null;
  return Object.fromEntries(entries);
}

function learnedText(traits: StyleTraits): string {
  return dimensions.flatMap(([dimension, variants]) => {
    const text = (variants as Record<string, string>)[traits[dimension]];
    return typeof text === "string" ? [`• ${text}`] : [];
  }).join("\n");
}

export function styleResponse(style: UserStyle) {
  return { manualText: style.manualText, learnedText: learnedText(style.traits), revision: style.revision };
}

export async function getUserStyle(userId: string): Promise<UserStyle> {
  const account = await UserModel.findById(userId).select("+userStyle").lean();
  if (!account) throw new AppError(404, "USER_NOT_FOUND", "Пользователь не найден");
  const stored = account.userStyle;
  return stored
    ? { ...stored, manualText: stored.manualText ?? "", traits: stored.traits ?? {} }
    : { manualText: "", traits: {}, revision: 0 };
}

function revisionFilter(revision: number) {
  return revision === 0
    ? { "userStyle.revision": { $exists: false } }
    : { "userStyle.revision": revision };
}

export async function saveManualStyle(userId: string, edit: z.infer<typeof manualStyleSchema>) {
  const style: UserStyle = {
    manualText: edit.text.trim() ? edit.text : "",
    traits: {},
    revision: edit.baseRevision + 1,
    editId: edit.editId
  };
  const write = await UserModel.updateOne({
    _id: userId,
    ...revisionFilter(edit.baseRevision),
    "userStyle.editId": { $ne: edit.editId }
  }, { $set: { userStyle: style } }, { timestamps: false });
  if (write.modifiedCount) return styleResponse(style);

  const current = await getUserStyle(userId);
  if (current.editId === edit.editId) return styleResponse(current);
  throw new AppError(409, "USER_STYLE_CONFLICT", "Версия стиля пользователя изменилась");
}

export async function saveLearnedStyle(userId: string, current: UserStyle, observations: StyleTraits) {
  const traits = { ...current.traits, ...observations };
  if (Object.entries(observations).every(([key, value]) => current.traits[key] === value)) return null;

  const style = { ...current, traits, revision: current.revision + 1 };
  const response = styleResponse(style);
  const combined = [response.manualText, response.learnedText].filter(Boolean).join("\n\n");
  if (combined.length > MAX_STYLE_LENGTH) return null;
  const write = await UserModel.updateOne({
    _id: userId, ...revisionFilter(current.revision)
  }, { $set: { userStyle: style } }, { timestamps: false });
  return write.modifiedCount ? response : null;
}
