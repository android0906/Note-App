import type { ErrorRequestHandler, RequestHandler } from "express";
import mongoose from "mongoose";
import { ZodError } from "zod";
import { AppError } from "../utils/app-error";
export const notFound: RequestHandler = (_req, _res, next) => next(new AppError(404, "NOT_FOUND", "Маршрут не найден"));
export const errorHandler: ErrorRequestHandler = (error, _req, res, _next) => {
  if (error instanceof AppError) { res.status(error.statusCode).json({ success: false, error: { code: error.code, message: error.message } }); return; }
  // Body-parser errors may carry the submitted body.
  if (error?.type === "entity.parse.failed" || error?.type === "entity.too.large" || error?.type === "request.aborted" || error?.type === "request.size.invalid") {
    const status = error.type === "entity.too.large" ? 413 : 400;
    res.status(status).json({ success: false, error: { code: "VALIDATION_ERROR", message: "Проверьте переданные данные" } });
    return;
  }
  if (error instanceof ZodError) {
    res.status(400).json({ success: false, error: { code: "VALIDATION_ERROR", message: "Проверьте переданные данные", details: error.issues.map((issue) => ({ path: issue.path.join("."), message: issue.message })) } });
    return;
  }
  if (error instanceof mongoose.Error.ValidationError) { res.status(400).json({ success: false, error: { code: "DATABASE_VALIDATION_ERROR", message: "Некорректные данные" } }); return; }
  if (error && typeof error === "object" && "code" in error && error.code === 11000) { res.status(409).json({ success: false, error: { code: "ALREADY_EXISTS", message: "Запись с такими данными уже существует" } }); return; }
  console.error(error);
  res.status(500).json({ success: false, error: { code: "INTERNAL_ERROR", message: "Внутренняя ошибка сервера" } });
};
