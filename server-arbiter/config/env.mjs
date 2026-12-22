/**
 * Backend environment validation & safe secret redaction.
 *
 * Fails closed in staging/production when required database, Firebase, or CORS
 * configuration is missing or insecure. Never logs raw credentials.
 */

const VALID_ENVS = new Set(["development", "test", "staging", "production"]);
const VALID_LOG_LEVELS = new Set(["debug", "info", "warn", "error"]);
const PROD_LIKE_ENVS = new Set(["staging", "production"]);

export class EnvValidationError extends Error {
  /**
   * @param {string[]} issues
   */
  constructor(issues) {
    super(`Invalid backend environment configuration:\n- ${issues.join("\n- ")}`);
    this.name = "EnvValidationError";
    this.issues = issues;
  }
}

/**
 * Redacts credentials from a PostgreSQL connection string for safe logging.
 * @param {string | undefined | null} rawUrl
 * @returns {string}
 */
export function redactDatabaseUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== "string") return "<unset>";
  try {
    const parsed = new URL(rawUrl);
    if (parsed.username) parsed.username = "***";
    if (parsed.password) parsed.password = "***";
    return parsed.toString();
  } catch {
    return "<invalid-url>";
  }
}

/**
 * Parses a positive integer env var within [min, max].
 * @param {string | undefined} raw
 * @param {number} fallback
 * @param {number} min
 * @param {number} max
 * @param {string} name
 * @param {string[]} issues
 * @returns {number}
 */
function parseBoundedInt(raw, fallback, min, max, name, issues) {
  if (raw === undefined || raw === "") return fallback;
  if (!/^\d+$/.test(String(raw).trim())) {
    issues.push(`${name} must be an integer between ${min} and ${max}.`);
    return fallback;
  }
  const value = Number.parseInt(String(raw).trim(), 10);
  if (value < min || value > max) {
    issues.push(`${name} must be between ${min} and ${max}.`);
    return fallback;
  }
  return value;
}

/**
 * Validates a PostgreSQL URL (Neon pooled or direct).
 * @param {string | undefined} rawUrl
 * @param {string} varName
 * @param {boolean} isProdLike
 * @param {boolean} required
 * @param {string[]} issues
 * @returns {{ valid: boolean, isPooledNeon: boolean, sslMode: string | null }}
 */
function validatePostgresUrl(rawUrl, varName, isProdLike, required, issues) {
  if (!rawUrl || String(rawUrl).trim() === "") {
    if (required) {
      issues.push(`${varName} is required.`);
    }
    return { valid: false, isPooledNeon: false, sslMode: null };
  }

  let parsed;
  try {
    parsed = new URL(String(rawUrl).trim());
  } catch {
    issues.push(`${varName} must be a valid PostgreSQL connection URL.`);
    return { valid: false, isPooledNeon: false, sslMode: null };
  }

  if (parsed.protocol !== "postgres:" && parsed.protocol !== "postgresql:") {
    issues.push(`${varName} must use postgres:// or postgresql:// protocol.`);
    return { valid: false, isPooledNeon: false, sslMode: null };
  }

  if (!parsed.hostname) {
    issues.push(`${varName} must include a hostname.`);
    return { valid: false, isPooledNeon: false, sslMode: null };
  }

  if (!parsed.pathname || parsed.pathname === "/") {
    issues.push(`${varName} must specify a database name.`);
    return { valid: false, isPooledNeon: false, sslMode: null };
  }

  const sslMode = parsed.searchParams.get("sslmode")?.toLowerCase() ?? null;
  const isLocalHost =
    parsed.hostname === "localhost" ||
    parsed.hostname === "127.0.0.1" ||
    parsed.hostname === "::1";

  if (isProdLike && !isLocalHost && sslMode !== "require" && sslMode !== "verify-full") {
    issues.push(
      `${varName} must enforce TLS (sslmode=require or sslmode=verify-full) in staging/production.`
    );
  }

  if (isProdLike && parsed.hostname.endsWith(".neon.tech") && !parsed.username) {
    issues.push(`${varName} for Neon must specify a least-privilege database role.`);
  }

  const isPooledNeon =
    parsed.hostname.includes("-pooler.") && parsed.hostname.endsWith(".neon.tech");

  return { valid: true, isPooledNeon, sslMode };
}

/**
 * Validates and parses CORS allowed origins.
 * Rejects wildcard "*" in staging/production.
 * @param {string | undefined} raw
 * @param {boolean} isProdLike
 * @param {string[]} issues
 * @returns {string[]}
 */
function parseCorsOrigins(raw, isProdLike, issues) {
  if (!raw || raw.trim() === "") {
    if (isProdLike) {
      issues.push("CORS_ALLOWED_ORIGINS must be explicitly set in staging/production.");
    }
    return [];
  }

  const origins = raw
    .split(",")
    .map((entry) => entry.trim())
    .filter(Boolean);

  for (const origin of origins) {
    if (origin === "*") {
      if (isProdLike) {
        issues.push("CORS_ALLOWED_ORIGINS cannot contain wildcard '*' in staging/production.");
      }
      continue;
    }
    let parsed;
    try {
      parsed = new URL(origin);
    } catch {
      issues.push(`CORS_ALLOWED_ORIGINS entry '${origin}' is not a valid URL.`);
      continue;
    }
    if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
      issues.push(`CORS_ALLOWED_ORIGINS entry '${origin}' must use http or https.`);
    }
    if (isProdLike && parsed.protocol !== "https:") {
      issues.push(`CORS_ALLOWED_ORIGINS entry '${origin}' must use https in staging/production.`);
    }
  }

  return origins;
}

/**
 * Loads and validates backend configuration from an environment object.
 * @param {NodeJS.ProcessEnv | Record<string, string | undefined>} [env=process.env]
 * @param {{ requireDatabase?: boolean }} [options]
 * @returns {Readonly<object>}
 */
export function loadConfig(env = process.env, options = {}) {
  const issues = [];
  const rawNodeEnv = (env.NODE_ENV ?? "development").trim().toLowerCase();
  const nodeEnv = VALID_ENVS.has(rawNodeEnv) ? rawNodeEnv : "development";
  if (!VALID_ENVS.has(rawNodeEnv)) {
    issues.push(`NODE_ENV must be one of: ${Array.from(VALID_ENVS).join(", ")}.`);
  }

  const isProdLike = PROD_LIKE_ENVS.has(nodeEnv);
  const requireDatabase = options.requireDatabase ?? isProdLike;

  const port = parseBoundedInt(env.PORT, 8080, 1, 65535, "PORT", issues);
  const pgPoolMax = parseBoundedInt(env.PG_POOL_MAX, 10, 1, 50, "PG_POOL_MAX", issues);
  const pgIdleTimeoutMs = parseBoundedInt(
    env.PG_IDLE_TIMEOUT_MS,
    30000,
    1000,
    300000,
    "PG_IDLE_TIMEOUT_MS",
    issues
  );
  const pgConnectTimeoutMs = parseBoundedInt(
    env.PG_CONNECT_TIMEOUT_MS,
    10000,
    1000,
    60000,
    "PG_CONNECT_TIMEOUT_MS",
    issues
  );

  const databaseUrl = env.DATABASE_URL?.trim() || "";
  const databaseUrlUnpooled = env.DATABASE_URL_UNPOOLED?.trim() || "";

  const pooledMeta = validatePostgresUrl(
    databaseUrl,
    "DATABASE_URL",
    isProdLike,
    requireDatabase,
    issues
  );
  const unpooledMeta = validatePostgresUrl(
    databaseUrlUnpooled,
    "DATABASE_URL_UNPOOLED",
    isProdLike,
    false,
    issues
  );

  if (unpooledMeta.isPooledNeon) {
    issues.push(
      "DATABASE_URL_UNPOOLED must point to the direct Neon endpoint (without '-pooler') so migrations and advisory locks run reliably."
    );
  }

  const firebaseProjectId = env.FIREBASE_PROJECT_ID?.trim() || "";
  if (isProdLike && !firebaseProjectId) {
    issues.push("FIREBASE_PROJECT_ID is required in staging/production.");
  }

  const firestoreDatabaseId = env.FIRESTORE_DATABASE_ID?.trim() || "(default)";

  const corsAllowedOrigins = parseCorsOrigins(env.CORS_ALLOWED_ORIGINS, isProdLike, issues);

  const rawAppCheck = env.APP_CHECK_ENFORCED?.trim().toLowerCase();
  let appCheckEnforced = isProdLike;
  if (rawAppCheck === "true") {
    appCheckEnforced = true;
  } else if (rawAppCheck === "false") {
    if (isProdLike) {
      issues.push("APP_CHECK_ENFORCED cannot be disabled ('false') in staging/production.");
    }
    appCheckEnforced = false;
  } else if (rawAppCheck !== undefined && rawAppCheck !== "") {
    issues.push("APP_CHECK_ENFORCED must be 'true' or 'false'.");
  }

  const rawLogLevel = (env.LOG_LEVEL ?? "info").trim().toLowerCase();
  if (!VALID_LOG_LEVELS.has(rawLogLevel)) {
    issues.push(`LOG_LEVEL must be one of: ${Array.from(VALID_LOG_LEVELS).join(", ")}.`);
  }

  if (issues.length > 0) {
    throw new EnvValidationError(issues);
  }

  return Object.freeze({
    nodeEnv,
    isProdLike,
    port,
    logLevel: rawLogLevel,
    appCheckEnforced,
    firebase: Object.freeze({
      projectId: firebaseProjectId,
      firestoreDatabaseId,
    }),
    corsAllowedOrigins: Object.freeze(corsAllowedOrigins),
    database: Object.freeze({
      url: databaseUrl,
      unpooledUrl: databaseUrlUnpooled || databaseUrl,
      isPooledNeon: pooledMeta.isPooledNeon,
      sslMode: pooledMeta.sslMode,
      poolMax: pgPoolMax,
      idleTimeoutMs: pgIdleTimeoutMs,
      connectTimeoutMs: pgConnectTimeoutMs,
    }),
  });
}

/**
 * Produces a log-safe summary of loaded config with all secrets redacted.
 * @param {ReturnType<typeof loadConfig>} config
 */
export function summarizeConfigForLogs(config) {
  return {
    nodeEnv: config.nodeEnv,
    port: config.port,
    logLevel: config.logLevel,
    appCheckEnforced: config.appCheckEnforced,
    firebaseProjectId: config.firebase.projectId || "<unset>",
    firestoreDatabaseId: config.firebase.firestoreDatabaseId,
    corsOriginsCount: config.corsAllowedOrigins.length,
    databaseUrl: redactDatabaseUrl(config.database.url),
    databaseUnpooledUrl: redactDatabaseUrl(config.database.unpooledUrl),
    isPooledNeon: config.database.isPooledNeon,
    sslMode: config.database.sslMode ?? "default",
    poolMax: config.database.poolMax,
  };
}
