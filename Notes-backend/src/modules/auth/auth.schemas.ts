import { z } from "zod";
const password = z.string()
  .min(8)
  .max(128)
  .regex(
    /^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!])(?=\S+$).{8,}$/,
    "Пароль должен содержать строчные и заглавные латинские буквы, цифру и спецсимвол"
  );
export const nameSchema = z.string().trim().min(1).max(80);
export const emailSchema = z.string().trim().email().max(254);
export const registerSchema = z.object({ name: nameSchema, email: emailSchema, password });
export const loginSchema = z.object({ email: emailSchema, password: z.string().min(1).max(128) });
export const refreshSchema = z.object({ refreshToken: z.string().min(20).max(300) });
export const logoutSchema = refreshSchema;
