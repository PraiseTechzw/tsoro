import { redactDatabaseUrl } from "../config/env.mjs";

/**
 * Neon-compatible PostgreSQL connection pool manager.
 *
 * Uses dynamic import of 'pg' by default so modules stay testable offline
 * without requiring installed network packages during unit tests.
 */

export class DatabaseError extends Error {
  /**
   * @param {string} message
   * @param {unknown} [cause]
   */
  constructor(message, cause) {
    super(message);
    this.name = "DatabaseError";
    if (cause !== undefined) {
      this.cause = cause;
    }
  }
}

/**
 * Default loader for node-postgres ('pg').
 * @returns {Promise<{ Pool: new (opts: object) => object }>}
 */
async function loadDefaultPgDriver() {
  const mod = await import("pg");
  return mod.default ?? mod;
}

/**
 * Resolves TLS configuration for Neon / production PostgreSQL endpoints.
 * @param {string} connectionString
 * @param {boolean} isProdLike
 * @returns {boolean | { rejectUnauthorized: boolean }}
 */
export function buildSslConfig(connectionString, isProdLike) {
  if (!connectionString) return false;
  try {
    const parsed = new URL(connectionString);
    const sslMode = parsed.searchParams.get("sslmode")?.toLowerCase();
    const isLocal =
      parsed.hostname === "localhost" ||
      parsed.hostname === "127.0.0.1" ||
      parsed.hostname === "::1";
    if (sslMode === "disable" && !isProdLike) return false;
    if (isProdLike || !isLocal || sslMode === "require" || sslMode === "verify-full") {
      return { rejectUnauthorized: true };
    }
    return false;
  } catch {
    return isProdLike ? { rejectUnauthorized: true } : false;
  }
}

/**
 * Creates a pooled DB wrapper with safe query/transaction/health helpers.
 *
 * @param {{
 *   connectionString: string,
 *   isProdLike?: boolean,
 *   poolMax?: number,
 *   idleTimeoutMs?: number,
 *   connectTimeoutMs?: number,
 *   logger?: { info?: Function, warn?: Function, error?: Function },
 *   createPool?: (opts: object) => object | Promise<object>,
 * }} options
 */
export function createDatabasePool(options) {
  const {
    connectionString,
    isProdLike = false,
    poolMax = 10,
    idleTimeoutMs = 30000,
    connectTimeoutMs = 10000,
    logger = console,
    createPool = null,
  } = options ?? {};

  if (!connectionString || typeof connectionString !== "string") {
    throw new DatabaseError("A valid PostgreSQL connectionString is required.");
  }

  let poolPromise = null;

  async function getPool() {
    if (!poolPromise) {
      poolPromise = (async () => {
        const poolConfig = {
          connectionString,
          max: poolMax,
          idleTimeoutMillis: idleTimeoutMs,
          connectionTimeoutMillis: connectTimeoutMs,
          ssl: buildSslConfig(connectionString, isProdLike),
          application_name: "rema_server_arbiter",
        };
        const pool = createPool
          ? await createPool(poolConfig)
          : new (await loadDefaultPgDriver()).Pool(poolConfig);

        if (typeof pool.on === "function") {
          pool.on("error", (err) => {
            logger.error?.(
              `[db] idle pool error on ${redactDatabaseUrl(connectionString)}: ${err?.message ?? err}`
            );
          });
        }
        return pool;
      })();
    }
    return poolPromise;
  }

  /**
   * Executes a parameterized SQL statement against the pool.
   * @param {string} sql
   * @param {unknown[]} [params=[]]
   */
  async function query(sql, params = []) {
    if (typeof sql !== "string" || sql.trim() === "") {
      throw new DatabaseError("SQL query must be a non-empty string.");
    }
    if (!Array.isArray(params)) {
      throw new DatabaseError("SQL query parameters must be passed as an array.");
    }
    const pool = await getPool();
    return pool.query(sql, params);
  }

  /**
   * Runs a callback inside an explicit ACID transaction (BEGIN / COMMIT / ROLLBACK).
   * @template T
   * @param {(client: { query: (sql: string, params?: unknown[]) => Promise<any> }) => Promise<T>} fn
   * @returns {Promise<T>}
   */
  async function withTransaction(fn) {
    const pool = await getPool();
    const client = await pool.connect();
    try {
      await client.query("BEGIN");
      const result = await fn(client);
      await client.query("COMMIT");
      return result;
    } catch (err) {
      try {
        await client.query("ROLLBACK");
      } catch (rollbackErr) {
        logger.error?.(`[db] rollback failed: ${rollbackErr?.message ?? rollbackErr}`);
      }
      throw err;
    } finally {
      if (typeof client.release === "function") {
        client.release();
      }
    }
  }

  /**
   * Checks database reachability and server timestamp.
   */
  async function healthCheck() {
    const started = Date.now();
    try {
      const res = await query("SELECT 1 AS ok, NOW() AS server_time");
      return {
        status: "ok",
        latencyMs: Date.now() - started,
        serverTime: res.rows?.[0]?.server_time ?? null,
      };
    } catch (err) {
      logger.error?.(
        `[db] health check failed on ${redactDatabaseUrl(connectionString)}: ${err?.message ?? err}`
      );
      return {
        status: "error",
        latencyMs: Date.now() - started,
        error: "Database unreachable",
      };
    }
  }

  async function close() {
    if (!poolPromise) return;
    const pool = await poolPromise;
    poolPromise = null;
    if (typeof pool.end === "function") {
      await pool.end();
    }
  }

  return Object.freeze({
    query,
    withTransaction,
    healthCheck,
    close,
  });
}
