import type { Response } from "express";
export function success(res: Response, data: unknown, statusCode = 200): void {
  res.status(statusCode).json({ success: true, data });
}
