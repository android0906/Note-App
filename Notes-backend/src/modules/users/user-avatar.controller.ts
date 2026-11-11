import { createHash } from "node:crypto";
import express, { type Request, type RequestHandler, type Response } from "express";
import sharp from "sharp";
import { UserAvatarModel } from "../../models/user-avatar.model";
import { UserModel } from "../../models/user.model";
import { AppError } from "../../utils/app-error";

const maxBytes = 512 * 1024;
const maxDimension = 512;
const jpegParser = express.raw({ type: "image/jpeg", limit: maxBytes, inflate: false });

export const readAvatarUpload: RequestHandler = (req, res, next) => {
  if (!req.is("image/jpeg")) {
    next(new AppError(415, "AVATAR_MEDIA_TYPE", "Отправьте изображение JPEG"));
    return;
  }
  jpegParser(req, res, (error?: { type?: string }) => {
    if (!error) return next();
    if (error.type === "entity.too.large") {
      return next(new AppError(413, "AVATAR_TOO_LARGE", "Аватар должен занимать не более 512 КиБ"));
    }
    if (error.type === "encoding.unsupported") {
      return next(new AppError(415, "AVATAR_MEDIA_TYPE", "Отправьте изображение JPEG без сжатия HTTP"));
    }
    next(new AppError(400, "INVALID_AVATAR", "Не удалось прочитать изображение"));
  });
};

async function normalizeAvatar(body: unknown): Promise<Buffer> {
  const invalid = new AppError(400, "INVALID_AVATAR", "Требуется корректное изображение JPEG до 512 × 512 пикселей");
  if (!Buffer.isBuffer(body) || body.length < 4 || body[0] !== 0xff ||
      body[1] !== 0xd8 || body[2] !== 0xff) throw invalid;
  let normalized: Buffer;
  try {
    const jpeg = sharp(body, { limitInputPixels: maxDimension ** 2, autoOrient: true });
    const { format, width, height } = await jpeg.metadata();
    if (format !== "jpeg" || !width || !height || width > maxDimension || height > maxDimension) {
      throw invalid;
    }
    // Decode the pixels and write only the canonical image, dropping source metadata.
    normalized = await jpeg.jpeg({ quality: 85 }).toBuffer();
  } catch {
    throw invalid;
  }
  if (normalized.length > maxBytes) {
    throw new AppError(413, "AVATAR_TOO_LARGE", "Аватар должен занимать не более 512 КиБ");
  }
  return normalized;
}

function sendAvatar(res: Response, avatar: { image: Buffer; version: string }): void {
  res.status(200).set({
    "Content-Type": "image/jpeg",
    "Content-Length": String(avatar.image.length),
    "Cache-Control": "private, no-store",
    ETag: `"${avatar.version}"`
  }).end(avatar.image);
}

export async function getAvatar(req: Request, res: Response): Promise<void> {
  const avatar = await UserAvatarModel.findById(req.auth!.userId);
  if (!avatar) throw new AppError(404, "AVATAR_NOT_FOUND", "У аккаунта пока нет аватара");
  sendAvatar(res, avatar);
}

export async function putAvatar(req: Request, res: Response): Promise<void> {
  const userId = req.auth!.userId;
  if (!(await UserModel.exists({ _id: userId }))) {
    throw new AppError(404, "USER_NOT_FOUND", "Пользователь не найден");
  }
  const image = await normalizeAvatar(req.body);
  const version = createHash("sha256").update(image).digest("hex");
  const avatar = await UserAvatarModel.findOneAndUpdate(
    { _id: userId },
    { $set: { image, version } },
    { upsert: true, new: true }
  );
  sendAvatar(res, avatar);
}
