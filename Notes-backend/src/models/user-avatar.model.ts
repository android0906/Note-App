import { Schema, Types, model } from "mongoose";

interface UserAvatarRecord {
  _id: Types.ObjectId;
  image: Buffer;
  version: string;
}

const schema = new Schema<UserAvatarRecord>({
  _id: { type: Schema.Types.ObjectId, ref: "User", required: true },
  image: { type: Buffer, required: true },
  version: { type: String, required: true }
}, { timestamps: true, versionKey: false });

export const UserAvatarModel = model<UserAvatarRecord>("UserAvatar", schema);
