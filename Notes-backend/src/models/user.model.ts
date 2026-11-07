import { Schema, model } from "mongoose";
import type { UserStyle } from "../modules/user-style/user-style.service";

interface UserRecord {
  name: string;
  email: string;
  passwordHash: string;
  createdAt: Date;
  updatedAt: Date;
  userStyle?: UserStyle;
}

const styleSchema = new Schema<UserStyle>({
  manualText: { type: String, default: "" },
  traits: { type: Schema.Types.Mixed, default: {} },
  revision: { type: Number, required: true },
  editId: String
}, { _id: false, minimize: false });
const schema = new Schema<UserRecord>({
  name: { type: String, required: true, trim: true, minlength: 1, maxlength: 80 },
  email: { type: String, required: true, unique: true, lowercase: true, trim: true, index: true },
  passwordHash: { type: String, required: true, select: false },
  userStyle: { type: styleSchema, select: false }
}, { timestamps: true, versionKey: false });
export const UserModel = model<UserRecord>("User", schema);
