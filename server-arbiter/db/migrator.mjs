import crypto from "node:crypto";
import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

/**
 * Transactional, checksum-verified PostgreSQL schema migration runner.
 *
 * Uses a PostgreSQL advisory lock (when running against a real server) so
 * concurrent deployments never race on schema changes.
 * Always pair migrations with an unpooled Neon connection string
 * (DATABASE_URL_UNPOOLED) so session-level advisory locks persist safely.
 */

const ADVISORY_LOCK_KEY_1 = 202612;
const ADVISORY_LOCK_KEY_2 = 100201;

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
export const DEFAULT_MIGRATIONS_DIR = path.join(__dirname, "migrations");

/**
 * Computes SHA-256 checksum for migration drift detection.
 * @param {string} content
 * @returns {string}
 */
export function computeChecksum(content) {
  return crypto.createHash("sha256").update(content, "utf8").digest("hex");
}

/**
 * Discovers ordered *.sql up/down migration pairs from disk.
 * @param {string} [migrationsDir=DEFAULT_MIGRATIONS_DIR]
 */
export async function loadMigrations(migrationsDir = DEFAULT_MIGRATIONS_DIR) {
  const entries = await fs.readdir(migrationsDir, { withFileTypes: true });
  const upFiles = entries
    .filter((entry) => entry.isFile() && /^\d+_[a-z0-9_]+\.sql$/i.test(entry.name))
    .map((entry) => entry.name)
    .sort((a, b) => a.localeCompare(b));

  const migrations = [];
  for (const fileName of upFiles) {
    const version = fileName.replace(/\.sql$/i, "");
    const upPath = path.join(migrationsDir, fileName);
    const downFileName = `${version}.down.sql`;
    const downPath = path.join(migrationsDir, downFileName);

    const upSql = await fs.readFile(upPath, "utf8");
    let downSql = null;
    try {
      downSql = await fs.readFile(downPath, "utf8");
    } catch {
      downSql = null;
    }

    migrations.push({
      version,
      fileName,
      downFileName: downSql ? downFileName : null,
      upSql,
      downSql,
      checksum: computeChecksum(upSql),
    });
  }
  return migrations;
}

/**
 * Ensures the migration metadata table exists.
 * @param {{ query: Function }} db
 */
async function ensureMigrationsTable(db) {
  await db.query(`
    CREATE TABLE IF NOT EXISTS schema_migrations (
      version TEXT PRIMARY KEY,
      checksum TEXT NOT NULL,
      applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);
}

async function withAdvisoryLock(db, fn) {
  await db.query("SELECT pg_advisory_lock($1, $2)", [ADVISORY_LOCK_KEY_1, ADVISORY_LOCK_KEY_2]);
  try {
    return await fn();
  } finally {
    await db.query("SELECT pg_advisory_unlock($1, $2)", [ADVISORY_LOCK_KEY_1, ADVISORY_LOCK_KEY_2]);
  }
}

/**
 * Returns status of all discovered migrations against the database.
 */
export async function getMigrationStatus(db, migrationsDir = DEFAULT_MIGRATIONS_DIR) {
  await ensureMigrationsTable(db);
  const disk = await loadMigrations(migrationsDir);
  const appliedResult = await db.query(
    "SELECT version, checksum, applied_at FROM schema_migrations ORDER BY version ASC"
  );
  const appliedMap = new Map((appliedResult.rows ?? []).map((row) => [row.version, row]));

  return disk.map((m) => {
    const applied = appliedMap.get(m.version);
    const checksumMismatch = Boolean(applied && applied.checksum !== m.checksum);
    return {
      version: m.version,
      hasDownScript: Boolean(m.downSql),
      applied: Boolean(applied),
      appliedAt: applied?.applied_at ?? null,
      checksumMismatch,
    };
  });
}

/**
 * Applies all pending up migrations in deterministic order inside transactions.
 */
export async function migrateUp(db, migrationsDir = DEFAULT_MIGRATIONS_DIR) {
  const migrations = await loadMigrations(migrationsDir);
  return withAdvisoryLock(db, async () => {
    await ensureMigrationsTable(db);
    const existing = await db.query("SELECT version, checksum FROM schema_migrations");
    const appliedMap = new Map((existing.rows ?? []).map((row) => [row.version, row.checksum]));

    const applied = [];
    const skipped = [];

    for (const migration of migrations) {
      const priorChecksum = appliedMap.get(migration.version);
      if (priorChecksum !== undefined) {
        if (priorChecksum !== migration.checksum) {
          throw new Error(
            `Checksum mismatch for applied migration '${migration.version}'. Do not edit applied migrations; add a new numbered migration instead.`
          );
        }
        skipped.push(migration.version);
        continue;
      }

      await db.withTransaction(async (tx) => {
        await tx.query(migration.upSql);
        await tx.query(
          "INSERT INTO schema_migrations (version, checksum) VALUES ($1, $2)",
          [migration.version, migration.checksum]
        );
      });
      applied.push(migration.version);
    }

    return { applied, skipped };
  });
}

/**
 * Rolls back the most recently applied migration(s) using their .down.sql scripts.
 */
export async function migrateDown(db, steps = 1, migrationsDir = DEFAULT_MIGRATIONS_DIR) {
  if (!Number.isInteger(steps) || steps < 1) {
    throw new Error("Rollback steps must be a positive integer.");
  }
  const migrations = await loadMigrations(migrationsDir);
  const byVersion = new Map(migrations.map((m) => [m.version, m]));

  return withAdvisoryLock(db, async () => {
    await ensureMigrationsTable(db);
    const result = await db.query(
      "SELECT version FROM schema_migrations ORDER BY version DESC LIMIT $1",
      [steps]
    );
    const rows = result.rows ?? [];
    const rolledBack = [];

    for (const row of rows) {
      const migration = byVersion.get(row.version);
      if (!migration || !migration.downSql) {
        throw new Error(`No rollback (.down.sql) script found for migration '${row.version}'.`);
      }

      await db.withTransaction(async (tx) => {
        await tx.query(migration.downSql);
        await tx.query("DELETE FROM schema_migrations WHERE version = $1", [migration.version]);
      });
      rolledBack.push(migration.version);
    }

    return { rolledBack };
  });
}
