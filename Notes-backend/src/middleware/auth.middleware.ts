import type { RequestHandler } from "express";
import jwt from "jsonwebtoken";
import { env } from "../config/env";
import { AppError } from "../utils/app-error";
interface AccessPayload extends jwt.JwtPayload { email?: string }
export const authenticate: RequestHandler = (req, _res, next) => {
  const header = req.header("authorization");
  if (!header?.startsWith("Bearer ")) { next(new AppError(401, "UNAUTHORIZED", "Требуется авторизация")); return; }
  try {
    const payload = jwt.verify(header.slice(7).trim(), env.JWT_ACCESS_SECRET) as AccessPayload;
    if (!payload.sub || typeof payload.email !== "string") { next(new AppError(401, "INVALID_TOKEN", "Недействительный токен")); return; }
    req.auth = { userId: payload.sub, email: payload.email };
    next();
  } catch {
    next(new AppError(401, "INVALID_TOKEN", "Токен недействителен или истёк"));
  }
};
