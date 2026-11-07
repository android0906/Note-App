import { randomUUID } from "node:crypto";
import { Types } from "mongoose";
import { NoteModel } from "../../models/note.model";
import { AppError } from "../../utils/app-error";
import type { NoteFormatting } from "./note.schemas";

function serialize(note: {
  _id: string;
  title: string;
  content: string;
  formatting: NoteFormatting | null;
  clientUpdatedAt: number;
  revision: number;
  createdAt: Date;
  updatedAt: Date;
  deletedAt: Date | null;
}) {
  return {
    id: note._id,
    title: note.title,
    content: note.content,
    formatting: note.formatting ?? null,
    createdAt: note.createdAt,
    updatedAt: note.updatedAt,
    clientUpdatedAt: note.clientUpdatedAt,
    revision: note.revision,
    deletedAt: note.deletedAt
  };
}

interface IncomingVersion {
  title?: string;
  content?: string;
  formatting?: NoteFormatting | null;
  clientUpdatedAt?: number;
}

const noteNotFound = () => new AppError(404, "NOTE_NOT_FOUND", "Заметка не найдена");
const noteIdConflict = () => new AppError(409, "NOTE_ID_CONFLICT", "Этот ID заметки уже занят");

function resolveFormatting(input: IncomingVersion, current?: { content: string; formatting: NoteFormatting | null }) {
  if (input.formatting === undefined) {
    // Older clients can rename notes. If they replace the text, its previous offsets are invalid.
    return input.content === undefined || input.content === current?.content ? current?.formatting ?? null : null;
  }
  const formatting = input.formatting;
  if (!formatting) return null;

  const content = input.content ?? current?.content ?? "";
  let paragraphCount = 1;
  for (const character of content) if (character === "\n") paragraphCount++;
  if (formatting.paragraphStyles.length > paragraphCount ||
      (formatting.boldRanges.at(-1) ?? 0) > content.length) {
    throw new AppError(400, "INVALID_NOTE_FORMATTING", "Форматирование выходит за границы текста");
  }
  return formatting;
}

export async function listNotes(userId: string) {
  const docs = await NoteModel.find({ userId, deletedAt: null })
    .sort({ updatedAt: -1, _id: 1 });
  return docs.map(serialize);
}

async function applyIncomingVersion(
  userId: string,
  id: string,
  input: IncomingVersion,
  deleted: boolean,
  insertIfMissing: boolean
) {
  const incomingTimestamp = input.clientUpdatedAt ?? Date.now();
  for (let attempt = 0; attempt < 5; attempt += 1) {
    const current = await NoteModel.findById(id);
    if (!current) {
      if (!insertIfMissing) throw noteNotFound();
      try {
        const inserted = await NoteModel.findOneAndUpdate(
          // An existing ID has revision >= 1. A concurrent insert raises a duplicate key.
          { _id: id, revision: 0 },
          {
            $setOnInsert: {
              userId: new Types.ObjectId(userId),
              title: input.title ?? "",
              content: input.content ?? "",
              formatting: resolveFormatting(input),
              clientUpdatedAt: incomingTimestamp,
              revision: 1,
              createdAt: new Date(),
              deletedAt: deleted ? new Date() : null
            },
            $currentDate: { updatedAt: true }
          },
          { upsert: true, new: true, timestamps: false, runValidators: true }
        );
        return serialize(inserted);
      } catch (error) {
        if (!(error && typeof error === "object" && "code" in error && error.code === 11000)) {
          throw error;
        }
        continue;
      }
    }

    if (String(current.userId) !== userId) {
      throw insertIfMissing && !deleted ? noteIdConflict() : noteNotFound();
    }

    // Equal timestamps keep the first accepted active version. A delete wins a tie.
    if (
      incomingTimestamp < current.clientUpdatedAt ||
      (incomingTimestamp === current.clientUpdatedAt && (!deleted || current.deletedAt !== null))
    ) {
      return serialize(current);
    }

    const updated = await NoteModel.findOneAndUpdate(
      { _id: id, userId, revision: current.revision },
      {
        $set: {
          title: input.title ?? current.title,
          content: input.content ?? current.content,
          formatting: resolveFormatting(input, current),
          clientUpdatedAt: incomingTimestamp,
          deletedAt: deleted ? new Date() : null
        },
        $currentDate: { updatedAt: true },
        $inc: { revision: 1 }
      },
      { new: true, timestamps: false, runValidators: true }
    );
    if (updated) return serialize(updated);
  }

  throw new AppError(409, "NOTE_CONCURRENT_UPDATE", "Заметка часто изменяется. Повторите синхронизацию.");
}

export async function createNote(
  userId: string,
  input: IncomingVersion & { id?: string; title: string; content: string }
) {
  return applyIncomingVersion(userId, input.id ?? randomUUID(), input, false, true);
}

export async function getNote(userId: string, id: string) {
  const doc = await NoteModel.findOne({ _id: id, userId, deletedAt: null });
  if (!doc) throw noteNotFound();
  return serialize(doc);
}

export async function updateNote(userId: string, id: string, input: IncomingVersion) {
  return applyIncomingVersion(userId, id, input, false, false);
}

export async function deleteNote(userId: string, id: string, clientUpdatedAt?: number) {
  // Offline create-then-delete must be representable without uploading active content first.
  return applyIncomingVersion(userId, id, { clientUpdatedAt }, true, clientUpdatedAt !== undefined);
}

export async function getSyncChanges(userId: string, since?: Date) {
  // Use the same clock as $currentDate. Capture the boundary before reading the feed
  // so a write after the read remains eligible for the next inclusive query.
  const db = NoteModel.db.db;
  if (!db) throw new Error("MongoDB is not connected");
  const { localTime: serverTime } = await db.admin().command({ hello: 1 });
  if (!(serverTime instanceof Date)) throw new Error("MongoDB clock is unavailable");
  const filter = { userId, ...(since && { updatedAt: { $gte: since } }) };
  const docs = await NoteModel.find(filter).sort({ updatedAt: 1, _id: 1 });
  return { items: docs.map(serialize), serverTime: serverTime.toISOString() };
}
