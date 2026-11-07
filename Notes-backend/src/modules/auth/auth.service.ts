import argon2 from "argon2";
import jwt, { type SignOptions } from "jsonwebtoken";
import { createHash, randomBytes, randomUUID } from "node:crypto";
import { Types } from "mongoose";
import { env } from "../../config/env";
import { UserModel } from "../../models/user.model";
import { RefreshSessionModel } from "../../models/refresh-session.model";
import { AppError } from "../../utils/app-error";
function safeUser(user: { _id: unknown; name: string; email: string; createdAt: Date }) {
  return { id: String(user._id), name: user.name, email: user.email, createdAt: user.createdAt };
}
const hashToken = (token: string) => createHash("sha256").update(token).digest("hex");
function accessToken(user: { _id: unknown; email: string }): string {
  return jwt.sign({ email: user.email }, env.JWT_ACCESS_SECRET, {
    subject: String(user._id), jwtid: randomUUID(), expiresIn: env.JWT_ACCESS_TTL as SignOptions["expiresIn"]
  });
}
const refreshTokenFor = (sessionId: string) => `${sessionId}.${randomBytes(48).toString("base64url")}`;
const refreshExpiry = () => new Date(Date.now() + env.REFRESH_TOKEN_TTL_DAYS * 86400000);
async function issueRefresh(userId: string): Promise<string> {
  const sessionId = randomUUID();
  const token = refreshTokenFor(sessionId);
  await RefreshSessionModel.create({
    _id: sessionId,
    userId: new Types.ObjectId(userId),
    tokenHash: hashToken(token),
    expiresAt: refreshExpiry()
  });
  return token;
}
async function tokenPair(user: { _id: unknown; email: string }) {
  return { accessToken: accessToken(user), refreshToken: await issueRefresh(String(user._id)), tokenType: "Bearer" };
}
export async function register(input: { name: string; email: string; password: string }) {
  const email = input.email.toLowerCase().trim();
  if (await UserModel.exists({ email })) throw new AppError(409, "EMAIL_ALREADY_REGISTERED", "Пользователь с таким Email уже существует");
  const passwordHash = await argon2.hash(input.password, { type: argon2.argon2id });
  const user = await UserModel.create({ name: input.name.trim(), email, passwordHash });
  // Registration creates the account only. A separate login request creates a session.
  return safeUser(user);
}
export async function login(input: { email: string; password: string }) {
  const user = await UserModel.findOne({ email: input.email.toLowerCase().trim() }).select("+passwordHash");
  if (!user || !(await argon2.verify(user.passwordHash, input.password))) throw new AppError(401, "INVALID_CREDENTIALS", "Неверный Email или пароль");
  return { user: safeUser(user), ...await tokenPair(user) };
}
export async function refresh(token: string) {
  const dot = token.indexOf(".");
  if (dot < 1) throw new AppError(401, "INVALID_REFRESH_TOKEN", "Refresh token недействителен");
  const sessionId = token.slice(0, dot);
  const session = await RefreshSessionModel.findById(sessionId);
  if (!session || session.revokedAt || session.expiresAt <= new Date()) throw new AppError(401, "INVALID_REFRESH_TOKEN", "Refresh token недействителен или истёк");
  const digest = hashToken(token);
  if (digest !== session.tokenHash) throw new AppError(401, "INVALID_REFRESH_TOKEN", "Refresh token недействителен");
  const user = await UserModel.findById(session.userId);
  if (!user) throw new AppError(401, "USER_NOT_FOUND", "Пользователь не найден");

  const nextAccessToken = accessToken(user);
  const nextRefreshToken = refreshTokenFor(sessionId);
  const result = await RefreshSessionModel.updateOne(
    { _id: sessionId, tokenHash: digest, revokedAt: null, expiresAt: { $gt: new Date() } },
    { $set: { tokenHash: hashToken(nextRefreshToken), expiresAt: refreshExpiry() } }
  );
  if (result.modifiedCount !== 1) throw new AppError(401, "REFRESH_TOKEN_REUSED", "Refresh token уже использован");
  return { accessToken: nextAccessToken, refreshToken: nextRefreshToken, tokenType: "Bearer" };
}
export async function logout(token: string): Promise<void> {
  const dot = token.indexOf(".");
  if (dot < 1) return;
  await RefreshSessionModel.updateOne({ _id: token.slice(0, dot), tokenHash: hashToken(token), revokedAt: null }, { $set: { revokedAt: new Date() } });
}
export async function revokeAllUserSessions(userId: string): Promise<void> {
  await RefreshSessionModel.updateMany({ userId, revokedAt: null }, { $set: { revokedAt: new Date() } });
}
