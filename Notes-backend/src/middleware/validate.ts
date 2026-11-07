import type { RequestHandler } from "express";
import type { ZodType } from "zod";
import { AppError } from "../utils/app-error";
export function validateBody(schema: ZodType): RequestHandler {
  return (req, _res, next) => {
    const result = schema.safeParse(req.body);
    if (!result.success) { next(new AppError(400, "VALIDATION_ERROR", "Проверьте переданные данные")); return; }
    req.body = result.data;
    next();
  };
}
