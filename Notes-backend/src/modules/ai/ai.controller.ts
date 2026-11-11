import type { Request, Response } from "express";
import { env } from "../../config/env";
import { getUserStyle, saveLearnedStyle } from "../user-style/user-style.service";
import { processNote, processPersonalizedNote } from "./ai.service";
import type { NoteAiMode } from "./ai.prompts";
import { success } from "../../utils/response";

export function getModels(_req: Request, res: Response): void {
  res.set("Cache-Control", "no-store");
  success(res, { availableModels: [env.GEMINI_MODEL], selectedModel: env.GEMINI_MODEL });
}

async function handleNote(req: Request, res: Response, mode: NoteAiMode): Promise<void> {
  const disconnect = new AbortController();
  const cancel = () => disconnect.abort();
  res.once("close", cancel);
  try {
    if (req.body.personalize !== true) {
      const result = await processNote(req.body.text, mode, disconnect.signal);
      if (!disconnect.signal.aborted) success(res, { result });
      return;
    }
    const userId = req.auth!.userId;
    const draft: string | undefined = req.body.manualDraft;
    const current = draft === undefined ? await getUserStyle(userId) : null;
    const { result, observations } = await processPersonalizedNote(
      req.body.text, mode, current ?? { manualText: draft ?? "", traits: {} }, disconnect.signal
    );
    if (disconnect.signal.aborted) return;
    // A DB conflict or failure must not discard a valid note proposal.
    const updatedUserStyle = current && observations
      ? await saveLearnedStyle(userId, current, observations).catch(() => null) : null;
    if (!disconnect.signal.aborted) success(res, { result, updatedUserStyle });
  } catch (error) {
    if (!disconnect.signal.aborted) throw error;
  } finally {
    res.off("close", cancel);
  }
}

export function summarize(req: Request, res: Response): Promise<void> {
  return handleNote(req, res, "SUMMARIZE");
}

export function continueText(req: Request, res: Response): Promise<void> {
  return handleNote(req, res, "CONTINUE");
}
