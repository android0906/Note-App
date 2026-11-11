import app from "./app";
import { env } from "./config/env";
import { connectDatabase, disconnectDatabase } from "./config/database";
async function start(): Promise<void> {
  await connectDatabase();
  const server = app.listen(env.PORT, "0.0.0.0", () => console.log(`Notes Backend listening on port ${env.PORT}`));
  const shutdown = (signal: string) => {
    console.log(`${signal} received. Shutting down...`);
    server.close(() => { void disconnectDatabase().finally(() => process.exit(0)); });
  };
  process.on("SIGTERM", () => shutdown("SIGTERM"));
  process.on("SIGINT", () => shutdown("SIGINT"));
}
start().catch((error: unknown) => { console.error("Failed to start Notes Backend:", error); process.exit(1); });
