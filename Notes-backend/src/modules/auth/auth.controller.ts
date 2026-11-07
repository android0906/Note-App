import type { Request, Response } from "express";
import * as service from "./auth.service";
import { success } from "../../utils/response";
export async function register(req: Request, res: Response): Promise<void> { success(res, await service.register(req.body), 201); }
export async function login(req: Request, res: Response): Promise<void> { success(res, await service.login(req.body)); }
export async function refresh(req: Request, res: Response): Promise<void> { success(res, await service.refresh(req.body.refreshToken)); }
export async function logout(req: Request, res: Response): Promise<void> { await service.logout(req.body.refreshToken); success(res, { message: "Сессия завершена" }); }
