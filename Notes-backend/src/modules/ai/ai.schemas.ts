import { z } from "zod";
import { MAX_NOTE_TEXT_LENGTH } from "../notes/note.schemas";

import { MAX_STYLE_LENGTH } from "../user-style/user-style.service";

export const aiTextSchema = z.object({
  text: z.string().max(MAX_NOTE_TEXT_LENGTH).refine((text) => text.trim().length > 0),
  personalize: z.literal(true).optional(),
  manualDraft: z.string().max(MAX_STYLE_LENGTH).optional()
});
