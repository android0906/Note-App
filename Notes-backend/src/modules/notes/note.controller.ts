import type { Request, Response } from "express";
import { z } from "zod";
import * as service from "./note.service";
import { success } from "../../utils/response";
import { AppError } from "../../utils/app-error";
export async function list(req: Request, res: Response): Promise<void> { success(res, await service.listNotes(req.auth!.userId)); }
export async function create(req: Request, res: Response): Promise<void> { success(res, await service.createNote(req.auth!.userId, req.body), 201); }
export async function getOne(req: Request, res: Response): Promise<void> { success(res, await service.getNote(req.auth!.userId, req.params.id)); }
export async function update(req: Request, res: Response): Promise<void> { success(res, await service.updateNote(req.auth!.userId, req.params.id, req.body)); }
export async function remove(req: Request, res: Response): Promise<void> {
  success(
    res,
    await service.deleteNote(
      req.auth!.userId,
      req.params.id,
      req.body?.clientUpdatedAt
    )
  );
}
export async function sync(req: Request, res: Response): Promise<void> {
  const raw = req.query.since;
  let since: Date | undefined;
  if (raw !== undefined) {
    const parsed = z.string().datetime({ offset: true }).safeParse(raw);
    if (!parsed.success) throw new AppError(400, "INVALID_SINCE", "Параметр since должен быть ISO-датой");
    since = new Date(parsed.data);
  }
  success(res, await service.getSyncChanges(req.auth!.userId, since));
}
