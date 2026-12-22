import { loadConfig, redactDatabaseUrl } from "../config/env.mjs";
import { createDatabasePool } from "./pool.mjs";
import { getMigrationStatus, migrateDown, migrateUp } from "./migrator.mjs";

const command = process.argv[2] ?? "status";
const stepsArg = Number.parseInt(process.argv[3] ?? "1", 10);

async function main() {
  const config = loadConfig(process.env, { requireDatabase: true });
  // Migrations always prefer the direct unpooled Neon connection string.
  const db = createDatabasePool({
    connectionString: config.database.unpooledUrl,
    isProdLike: config.isProdLike,
    poolMax: 2,
    idleTimeoutMs: config.database.idleTimeoutMs,
    connectTimeoutMs: config.database.connectTimeoutMs,
  });

  console.log(
    `[migrate] env=${config.nodeEnv} command=${command} target=${redactDatabaseUrl(config.database.unpooledUrl)}`
  );

  try {
    if (command === "up") {
      const result = await migrateUp(db);
      console.log(JSON.stringify({ ok: true, command, ...result }, null, 2));
    } else if (command === "down") {
      const result = await migrateDown(db, Number.isInteger(stepsArg) && stepsArg > 0 ? stepsArg : 1);
      console.log(JSON.stringify({ ok: true, command, ...result }, null, 2));
    } else if (command === "status") {
      const status = await getMigrationStatus(db);
      console.log(JSON.stringify({ ok: true, command, migrations: status }, null, 2));
    } else {
      throw new Error(`Unknown migration command '${command}'. Use: up | down [steps] | status`);
    }
  } finally {
    await db.close();
  }
}

main().catch((err) => {
  console.error(`[migrate] failed: ${err?.message ?? err}`);
  process.exitCode = 1;
});
