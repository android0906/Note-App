import { z } from "zod";

export const MAX_NOTE_TEXT_LENGTH = 100_000;

const clientUpdatedAt = z.number().int().nonnegative().optional();

const noteFormattingSchema = z.object({
  version: z.literal(1).default(1),
  paragraphStyles: z.string().max(100001).regex(/^[.hbn]*$/).default(""),
  boldRanges: z.array(z.number().int().min(0).max(100000)).max(100000).default([])
}).refine(({ boldRanges }) =>
  boldRanges.length % 2 === 0 && boldRanges.every((offset, index) =>
    index === 0 || (index % 2 === 0 ? offset >= boldRanges[index - 1] : offset > boldRanges[index - 1])
  ), { message: "Некорректные границы форматирования" });

export type NoteFormatting = z.infer<typeof noteFormattingSchema>;
const formatting = noteFormattingSchema.nullable().optional();

export const createNoteSchema = z.object({
  id: z.string().trim().min(1).max(120).optional(),
  title: z.string().max(200).default(""),
  content: z.string().max(MAX_NOTE_TEXT_LENGTH).default(""),
  clientUpdatedAt,
  formatting
});

export const updateNoteSchema = z.object({
  title: z.string().max(200).optional(),
  content: z.string().max(MAX_NOTE_TEXT_LENGTH).optional(),
  clientUpdatedAt,
  formatting
}).refine(
  (value) => value.title !== undefined || value.content !== undefined || value.formatting !== undefined,
  { message: "Укажите title, content или formatting" }
);

export const deleteNoteSchema = z.object({
  clientUpdatedAt
});
