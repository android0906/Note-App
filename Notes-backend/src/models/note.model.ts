import { Schema, model, Types } from "mongoose";
import type { NoteFormatting } from "../modules/notes/note.schemas";

interface NoteRecord {
  _id: string;
  userId: Types.ObjectId;
  title: string;
  content: string;
  formatting: NoteFormatting | null;
  clientUpdatedAt: number;
  revision: number;
  deletedAt: Date | null;
  createdAt: Date;
  updatedAt: Date;
}

const schema = new Schema<NoteRecord>({
  _id: { type: String, required: true },
  userId: { type: Schema.Types.ObjectId, ref: "User", required: true, index: true },
  title: { type: String, maxlength: 200, default: "" },
  content: { type: String, maxlength: 100000, default: "" },
  formatting: { type: Schema.Types.Mixed, default: null },
  clientUpdatedAt: { type: Number, required: true, default: () => Date.now() },
  revision: { type: Number, required: true, default: 1 },
  deletedAt: { type: Date, default: null }
}, {
  timestamps: true,
  versionKey: false
});

schema.index({ userId: 1, updatedAt: -1, _id: 1 });
schema.index({ userId: 1, deletedAt: 1 });

export const NoteModel = model<NoteRecord>("Note", schema);
