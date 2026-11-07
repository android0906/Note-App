import { Schema, model, Types } from "mongoose";
interface RefreshSessionRecord { _id: string; userId: Types.ObjectId; tokenHash: string; expiresAt: Date; revokedAt: Date | null; createdAt: Date; updatedAt: Date }
const schema = new Schema<RefreshSessionRecord>({
  _id: { type: String, required: true },
  userId: { type: Schema.Types.ObjectId, ref: "User", required: true, index: true },
  tokenHash: { type: String, required: true },
  expiresAt: { type: Date, required: true },
  revokedAt: { type: Date, default: null }
}, { timestamps: true, versionKey: false });
schema.index({ expiresAt: 1 }, { expireAfterSeconds: 0 });
schema.index({ userId: 1, revokedAt: 1 });
export const RefreshSessionModel = model<RefreshSessionRecord>("RefreshSession", schema);
