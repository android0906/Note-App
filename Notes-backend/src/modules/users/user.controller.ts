import type { Request, Response } from "express";
import argon2 from "argon2";
import { mongo } from "mongoose";
import { z } from "zod";
import { UserAvatarModel } from "../../models/user-avatar.model";
import { UserModel } from "../../models/user.model";
import { AppError } from "../../utils/app-error";
import { success } from "../../utils/response";
import { asyncHandler } from "../../utils/async-handler";
import { emailSchema, nameSchema } from "../auth/auth.schemas";
import { revokeAllUserSessions } from "../auth/auth.service";
const profileSchema = z.object({ name: nameSchema.optional(), email: emailSchema.optional() })
  .strict()
  .refine(({ name, email }) => name !== undefined || email !== undefined);
const passwordSchema = z.object({ currentPassword: z.string().min(1).max(128), newPassword: z.string().min(8).max(128) });
export async function getMe(req: Request, res: Response): Promise<void> {
  const user = await UserModel.findById(req.auth!.userId);
  if (!user) throw new AppError(404, "USER_NOT_FOUND", "Пользователь не найден");
  const avatar = await UserAvatarModel.findById(user._id).select("version").lean();
  success(res, {
    id: String(user._id),
    name: user.name,
    email: user.email,
    createdAt: user.createdAt,
    updatedAt: user.updatedAt,
    ...(avatar && { avatarVersion: avatar.version })
  });
}
export async function updateMe(req: Request, res: Response): Promise<void> {
  const body = profileSchema.parse(req.body);
  const user = await UserModel.findByIdAndUpdate(
    req.auth!.userId,
    { $set: body },
    { new: true, runValidators: true }
  ).catch((error: unknown) => {
    if (error instanceof mongo.MongoServerError && error.code === 11000 && error.keyPattern?.email) {
      throw new AppError(409, "EMAIL_ALREADY_REGISTERED", "Пользователь с таким Email уже существует");
    }
    throw error;
  });
  if (!user) throw new AppError(404, "USER_NOT_FOUND", "Пользователь не найден");
  success(res, { id: String(user._id), name: user.name, email: user.email, createdAt: user.createdAt, updatedAt: user.updatedAt });
}
export async function changePassword(req: Request, res: Response): Promise<void> {
  const body = passwordSchema.parse(req.body);
  const user = await UserModel.findById(req.auth!.userId).select("+passwordHash");
  if (!user) throw new AppError(404, "USER_NOT_FOUND", "Пользователь не найден");
  if (!(await argon2.verify(user.passwordHash, body.currentPassword))) throw new AppError(400, "CURRENT_PASSWORD_INVALID", "Текущий пароль указан неверно");
  user.passwordHash = await argon2.hash(body.newPassword, { type: argon2.argon2id });
  await user.save();
  await revokeAllUserSessions(String(user._id));
  success(res, { message: "Пароль изменён. Войдите в аккаунт заново." });
}
export const updateMeValidated = asyncHandler(updateMe);
export const changePasswordValidated = asyncHandler(changePassword);
