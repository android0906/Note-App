import type { Request, Response } from "express";
import { success } from "../../utils/response";
import { getUserStyle, manualStyleSchema, saveManualStyle, styleResponse } from "./user-style.service";

export async function getStyle(req: Request, res: Response): Promise<void> {
  res.set("Cache-Control", "no-store");
  success(res, styleResponse(await getUserStyle(req.auth!.userId)));
}

export async function putStyle(req: Request, res: Response): Promise<void> {
  res.set("Cache-Control", "no-store");
  success(res, await saveManualStyle(req.auth!.userId, manualStyleSchema.parse(req.body)));
}
