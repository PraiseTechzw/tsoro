import test from "node:test";
import assert from "node:assert/strict";
import {
  EnvValidationError,
  loadConfig,
  redactDatabaseUrl,
  summarizeConfigForLogs,
} from "./env.mjs";

const VALID_PROD_ENV = {
  NODE_ENV: "production",
  PORT: "8080",
  DATABASE_URL:
    "postgresql://rema_app:supersecretpass@ep-cool-pooler.eu-west-2.aws.neon.tech/rema_db?sslmode=require",
  DATABASE_URL_UNPOOLED:
    "postgresql://rema_migrator:migratorsecret@ep-cool.eu-west-2.aws.neon.tech/rema_db?sslmode=require",
  FIREBASE_PROJECT_ID: "gen-lang-client-0519314115",
  FIRESTORE_DATABASE_ID: "ai-studio-android-tsoro-7d1fb997-8664-47c7-93b1-88085b0b5fad",
  CORS_ALLOWED_ORIGINS: "https://remagames.example,https://admin.remagames.example",
  APP_CHECK_ENFORCED: "true",
  LOG_LEVEL: "info",
};

test("loadConfig accepts valid Neon production configuration", () => {
  const cfg = loadConfig(VALID_PROD_ENV);
  assert.equal(cfg.nodeEnv, "production");
  assert.equal(cfg.isProdLike, true);
  assert.equal(cfg.database.isPooledNeon, true);
  assert.equal(cfg.database.sslMode, "require");
  assert.equal(cfg.appCheckEnforced, true);
  assert.deepEqual(cfg.corsAllowedOrigins, [
    "https://remagames.example",
    "https://admin.remagames.example",
  ]);
});

test("loadConfig fails closed in production when required secrets or settings are missing", () => {
  assert.throws(
    () => loadConfig({ NODE_ENV: "production" }),
    (err) => {
      assert.ok(err instanceof EnvValidationError);
      assert.ok(err.issues.some((i) => i.includes("DATABASE_URL")));
      assert.ok(err.issues.some((i) => i.includes("FIREBASE_PROJECT_ID")));
      assert.ok(err.issues.some((i) => i.includes("CORS_ALLOWED_ORIGINS")));
      return true;
    }
  );
});

test("loadConfig rejects insecure TLS, pooled unpooled URL, wildcard CORS, and disabled App Check in production", () => {
  assert.throws(
    () =>
      loadConfig({
        ...VALID_PROD_ENV,
        DATABASE_URL:
          "postgresql://rema_app:secret@ep-cool-pooler.eu-west-2.aws.neon.tech/rema_db?sslmode=disable",
        DATABASE_URL_UNPOOLED:
          "postgresql://rema_migrator:secret@ep-cool-pooler.eu-west-2.aws.neon.tech/rema_db?sslmode=require",
        CORS_ALLOWED_ORIGINS: "*",
        APP_CHECK_ENFORCED: "false",
      }),
    (err) => {
      assert.ok(err instanceof EnvValidationError);
      assert.ok(err.issues.some((i) => i.includes("TLS")));
      assert.ok(err.issues.some((i) => i.includes("direct Neon endpoint")));
      assert.ok(err.issues.some((i) => i.includes("wildcard")));
      assert.ok(err.issues.some((i) => i.includes("APP_CHECK_ENFORCED")));
      return true;
    }
  );
});

test("loadConfig allows minimal development environment without DB when optional", () => {
  const cfg = loadConfig({ NODE_ENV: "development" });
  assert.equal(cfg.nodeEnv, "development");
  assert.equal(cfg.isProdLike, false);
  assert.equal(cfg.database.url, "");
  assert.equal(cfg.appCheckEnforced, false);
});

test("redactDatabaseUrl and summarizeConfigForLogs never leak credentials", () => {
  const cfg = loadConfig(VALID_PROD_ENV);
  const redacted = redactDatabaseUrl(VALID_PROD_ENV.DATABASE_URL);
  assert.equal(redacted.includes("supersecretpass"), false);
  assert.equal(redacted.includes("rema_app"), false);

  const summary = JSON.stringify(summarizeConfigForLogs(cfg));
  assert.equal(summary.includes("supersecretpass"), false);
  assert.equal(summary.includes("migratorsecret"), false);
  assert.equal(redactDatabaseUrl(""), "<unset>");
  assert.equal(redactDatabaseUrl("not-a-url"), "<invalid-url>");
});

test("loadConfig rejects invalid numeric bounds and protocols", () => {
  assert.throws(
    () =>
      loadConfig({
        NODE_ENV: "development",
        PORT: "99999",
        PG_POOL_MAX: "0",
        DATABASE_URL: "mysql://user:pass@host/db",
      }),
    (err) => {
      assert.ok(err instanceof EnvValidationError);
      assert.ok(err.issues.some((i) => i.includes("PORT")));
      assert.ok(err.issues.some((i) => i.includes("PG_POOL_MAX")));
      assert.ok(err.issues.some((i) => i.includes("postgres://")));
      return true;
    }
  );
});
