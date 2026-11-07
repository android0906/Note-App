import { Router } from "express";
import { rateLimit } from "express-rate-limit";
import { validateBody } from "../../middleware/validate";
import { asyncHandler } from "../../utils/async-handler";
import * as controller from "./auth.controller";
import { loginSchema, logoutSchema, refreshSchema, registerSchema } from "./auth.schemas";
const router = Router();
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 10,
  standardHeaders: "draft-7",
  legacyHeaders: false,
  handler: (_req, res) => res.status(429).json({
    success: false,
    error: { code: "TOO_MANY_REQUESTS", message: "Слишком много запросов. Попробуйте позже" }
  })
});
router.post("/register", limiter, validateBody(registerSchema), asyncHandler(controller.register));
router.post("/login", limiter, validateBody(loginSchema), asyncHandler(controller.login));
router.post("/refresh", limiter, validateBody(refreshSchema), asyncHandler(controller.refresh));
router.post("/logout", validateBody(logoutSchema), asyncHandler(controller.logout));
export default router;
