import "dotenv/config";
import { z } from "zod";
const schema = z.object({
  NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
  PORT: z.coerce.number().int().positive().default(3000),
  MONGODB_URI: z.string().min(1).default("mongodb://localhost:27017/notes"),
  JWT_ACCESS_SECRET: z.string().min(32, "JWT_ACCESS_SECRET должен содержать минимум 32 символа").refine((value) => !value.startsWith("CHANGE_ME"), "Замените демонстрационный JWT_ACCESS_SECRET на случайный секрет"),
  JWT_ACCESS_TTL: z.string().default("15m"),
  REFRESH_TOKEN_TTL_DAYS: z.coerce.number().int().positive().default(30),
  CORS_ORIGIN: z.string().default("*"),
  GEMINI_API_KEY: z.string().trim().default(""),
  GEMINI_MODEL: z.string().trim().min(1).default("gemma-4-26b-a4b-it"),
  AI_TIMEOUT_MS: z.coerce.number().int().positive().default(60000),
  LOG_LEVEL: z.string().default("info")
});
const parsed = schema.safeParse(process.env);
if (!parsed.success) {
  console.error("Некорректная конфигурация окружения:", parsed.error.flatten().fieldErrors);
  process.exit(1);
}
export const env = parsed.data;
