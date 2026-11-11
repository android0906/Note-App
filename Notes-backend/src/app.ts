import express from "express";
import cors from "cors";
import helmet from "helmet";
import morgan from "morgan";
import mongoose from "mongoose";
import { env } from "./config/env";
import authRoutes from "./modules/auth/auth.routes";
import userRoutes from "./modules/users/user.routes";
import noteRoutes from "./modules/notes/note.routes";
import aiRoutes from "./modules/ai/ai.routes";
import { errorHandler, notFound } from "./middleware/error.middleware";
import { success } from "./utils/response";
const app = express();
app.disable("x-powered-by");
app.use(helmet());
const origins = env.CORS_ORIGIN.split(",").map((v) => v.trim());
app.use(cors({ origin: origins.includes("*") ? true : origins, credentials: false }));
app.use("/api/notes", express.json({ limit: "2mb" }));
app.use(express.json({ limit: "1mb" }));
app.use(express.urlencoded({ extended: false, limit: "32kb" }));
if (env.NODE_ENV !== "test") app.use(morgan(env.NODE_ENV === "production" ? "combined" : "dev"));
app.get("/api/health", (_req, res) => success(res, {
  status: "ok",
  database: mongoose.connection.readyState === 1 ? "connected" : "disconnected",
  timestamp: new Date().toISOString()
}));
app.use("/api/auth", authRoutes);
app.use("/api/users", userRoutes);
app.use("/api/notes", noteRoutes);
app.use("/api/ai", aiRoutes);
app.use(notFound);
app.use(errorHandler);
export default app;
