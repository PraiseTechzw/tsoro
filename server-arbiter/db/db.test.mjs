import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { loadMigrations, migrateDown, migrateUp, getMigrationStatus } from "./migrator.mjs";
import { buildSslConfig, createDatabasePool } from "./pool.mjs";
import { createAuditRepository } from "./repositories/auditRepository.mjs";
import { createCatalogueRepository } from "./repositories/catalogueRepository.mjs";
import { createReviewerRepository } from "./repositories/reviewerRepository.mjs";
import { createSessionRepository } from "./repositories/sessionRepository.mjs";
import { createBackendContext } from "../services/backendFactory.mjs";
import { createMatchPersistenceBridge, resolveGameSlug } from "../services/matchPersistenceBridge.mjs";
import { ROLES } from "../auth/rbac.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const MIGRATIONS_DIR = path.join(__dirname, "migrations");

/**
 * Lightweight mock adapter for testing migrator transactions, locks, and checksums.
 */
function createMockMigrationDb({ failOnVersion = null } = {}) {
  const applied = new Map();
  const events = [];

  async function query(sql, params = []) {
    const trimmed = sql.trim();
    if (trimmed.startsWith("SELECT pg_advisory_lock")) {
      events.push("LOCK");
      return { rows: [] };
    }
    if (trimmed.startsWith("SELECT pg_advisory_unlock")) {
      events.push("UNLOCK");
      return { rows: [] };
    }
    if (failOnVersion && trimmed.includes(failOnVersion)) {
      throw new Error(`Simulated SQL failure in ${failOnVersion}`);
    }
    if (trimmed.includes("CREATE TABLE IF NOT EXISTS schema_migrations")) {
      return { rows: [] };
    }
    if (trimmed.startsWith("SELECT version, checksum, applied_at FROM schema_migrations")) {
      return {
        rows: Array.from(applied.entries())
          .sort(([a], [b]) => a.localeCompare(b))
          .map(([version, row]) => ({ version, checksum: row.checksum, applied_at: row.appliedAt })),
      };
    }
    if (trimmed.startsWith("SELECT version, checksum FROM schema_migrations")) {
      return {
        rows: Array.from(applied.entries()).map(([version, row]) => ({
          version,
          checksum: row.checksum,
        })),
      };
    }
    if (trimmed.startsWith("SELECT version FROM schema_migrations ORDER BY version DESC LIMIT")) {
      const limit = params[0] ?? 1;
      const rows = Array.from(applied.keys())
        .sort((a, b) => b.localeCompare(a))
        .slice(0, limit)
        .map((version) => ({ version }));
      return { rows };
    }
    if (trimmed.startsWith("INSERT INTO schema_migrations")) {
      const [version, checksum] = params;
      applied.set(version, { checksum, appliedAt: new Date().toISOString() });
      events.push(`APPLIED:${version}`);
      return { rows: [] };
    }
    if (trimmed.startsWith("DELETE FROM schema_migrations")) {
      const [version] = params;
      applied.delete(version);
      events.push(`ROLLED_BACK:${version}`);
      return { rows: [] };
    }
    if (failOnVersion && trimmed.includes(failOnVersion)) {
      throw new Error(`Simulated SQL failure in ${failOnVersion}`);
    }
    events.push(`EXEC:${trimmed.slice(0, 24)}`);
    return { rows: [] };
  }

  async function withTransaction(fn) {
    events.push("BEGIN");
    const snapshot = new Map(applied);
    try {
      const result = await fn({ query });
      events.push("COMMIT");
      return result;
    } catch (err) {
      applied.clear();
      for (const [k, v] of snapshot) applied.set(k, v);
      events.push("ROLLBACK");
      throw err;
    }
  }

  return { query, withTransaction, applied, events };
}

test("migrations directory contains ordered reversible SQL pairs", async () => {
  const migrations = await loadMigrations(MIGRATIONS_DIR);
  assert.ok(migrations.length >= 3);
  assert.equal(migrations[0].version, "001_initial_schema");
  assert.equal(migrations[1].version, "002_seed_foundation");
  assert.equal(migrations[2].version, "003_phase3_identity_and_profiles");
  for (const m of migrations) {
    assert.ok(m.downSql, `Migration ${m.version} must include a .down.sql rollback script`);
    assert.match(m.checksum, /^[a-f0-9]{64}$/);
  }
});

test("003_phase3_identity_and_profiles aligns GAME_CURATOR role, extends profiles, and is reversible", async () => {
  const upSql = await fs.readFile(path.join(MIGRATIONS_DIR, "003_phase3_identity_and_profiles.sql"), "utf8");
  const downSql = await fs.readFile(path.join(MIGRATIONS_DIR, "003_phase3_identity_and_profiles.down.sql"), "utf8");

  assert.ok(upSql.includes("'GAME_CURATOR'"));
  assert.ok(upSql.includes("CONTRIBUTOR"));
  assert.ok(upSql.includes("idx_profiles_username_lower_unique"));
  assert.ok(upSql.includes("onboarding_completed"));
  assert.ok(upSql.includes("favourite_categories"));
  assert.ok(upSql.includes("gameplay_preferences"));
  assert.ok(upSql.includes("last_auth_sync_at"));
  assert.ok(upSql.includes("auth_provider_type"));

  assert.ok(downSql.includes("DROP INDEX IF EXISTS idx_profiles_username_lower_unique"));
  assert.ok(downSql.includes("onboarding_completed"));
  assert.ok(downSql.includes("'CONTRIBUTOR'"));
});

test("001_initial_schema.sql defines core normalized tables and down script drops them safely", async () => {
  const upSql = await fs.readFile(path.join(MIGRATIONS_DIR, "001_initial_schema.sql"), "utf8");
  const downSql = await fs.readFile(path.join(MIGRATIONS_DIR, "001_initial_schema.down.sql"), "utf8");

  const expectedTables = [
    "users",
    "profiles",
    "roles",
    "user_roles",
    "categories",
    "languages",
    "regions",
    "games",
    "game_names",
    "game_categories",
    "game_regions",
    "game_variations",
    "game_rules",
    "cultural_sources",
    "media_assets",
    "seasons",
    "game_sessions",
    "session_players",
    "game_moves",
    "game_results",
    "player_statistics",
    "friends",
    "invitations",
    "achievements",
    "user_achievements",
    "cultural_submissions",
    "submission_reviews",
    "moderation_reports",
    "notifications",
    "audit_logs",
  ];

  for (const table of expectedTables) {
    assert.ok(
      upSql.includes(`CREATE TABLE IF NOT EXISTS ${table}`),
      `Missing table ${table} in 001_initial_schema.sql`
    );
    assert.ok(
      downSql.includes(`DROP TABLE IF EXISTS ${table};`),
      `Missing rollback drop for ${table} in 001_initial_schema.down.sql`
    );
  }
  // Ensure reverse FK drop ordering: audit_logs / game_moves dropped before users / games
  assert.ok(downSql.indexOf("DROP TABLE IF EXISTS game_moves;") < downSql.indexOf("DROP TABLE IF EXISTS game_sessions;"));
  assert.ok(downSql.indexOf("DROP TABLE IF EXISTS user_roles;") < downSql.indexOf("DROP TABLE IF EXISTS users;"));
});

test("002_seed_foundation.sql seeds 6 roles, 14 categories, accurate provenance, and ZERO fabricated reviewers", async () => {
  const seedSql = await fs.readFile(path.join(MIGRATIONS_DIR, "002_seed_foundation.sql"), "utf8");
  // No fabricated users or role assignments
  assert.equal(/INSERT\s+INTO\s+users\b/i.test(seedSql), false);
  assert.equal(/INSERT\s+INTO\s+user_roles\b/i.test(seedSql), false);
  assert.equal(/INSERT\s+INTO\s+cultural_sources\b/i.test(seedSql), false);
  assert.equal(seedSql.includes("APPROVED_DOCUMENTED"), false);
  assert.equal(seedSql.includes("COMMUNITY_VERIFIED"), false);

  // Draft classified accurately as INTERNATIONAL_EXISTING
  assert.ok(seedSql.includes("'draft_eight_by_eight'"));
  assert.ok(seedSql.includes("'INTERNATIONAL_EXISTING'"));
  // Traditional games remain UNVERIFIED pending human cultural verification
  assert.equal((seedSql.match(/'UNVERIFIED'/g) ?? []).length, 3);
  // Idempotent seed inserts
  assert.ok((seedSql.match(/ON CONFLICT .* DO NOTHING/g) ?? []).length >= 5);
});

test("migrator applies idempotently, detects checksum drift, rolls back cleanly, and unlocks on error", async () => {
  const mock = createMockMigrationDb();
  const firstRun = await migrateUp(mock, MIGRATIONS_DIR);
  assert.deepEqual(firstRun.applied, [
    "001_initial_schema",
    "002_seed_foundation",
    "003_phase3_identity_and_profiles",
  ]);
  assert.deepEqual(firstRun.skipped, []);
  assert.ok(mock.events.includes("LOCK") && mock.events.includes("UNLOCK"));

  const secondRun = await migrateUp(mock, MIGRATIONS_DIR);
  assert.deepEqual(secondRun.applied, []);
  assert.deepEqual(secondRun.skipped, [
    "001_initial_schema",
    "002_seed_foundation",
    "003_phase3_identity_and_profiles",
  ]);

  const status = await getMigrationStatus(mock, MIGRATIONS_DIR);
  assert.ok(status.every((m) => m.applied && m.hasDownScript && !m.checksumMismatch));

  // Drift detection
  mock.applied.set("001_initial_schema", { checksum: "tampered", appliedAt: "now" });
  await assert.rejects(() => migrateUp(mock, MIGRATIONS_DIR), /Checksum mismatch/);

  // Rollback test on clean state
  const rollbackMock = createMockMigrationDb();
  await migrateUp(rollbackMock, MIGRATIONS_DIR);
  const rolled = await migrateDown(rollbackMock, 1, MIGRATIONS_DIR);
  assert.deepEqual(rolled.rolledBack, ["003_phase3_identity_and_profiles"]);
  assert.equal(rollbackMock.applied.has("003_phase3_identity_and_profiles"), false);
  assert.equal(rollbackMock.applied.has("002_seed_foundation"), true);
  assert.equal(rollbackMock.applied.has("001_initial_schema"), true);

  // Failure triggers ROLLBACK and still calls UNLOCK
  const failingMock = createMockMigrationDb({ failOnVersion: "cultural_submissions" });
  await assert.rejects(() => migrateUp(failingMock, MIGRATIONS_DIR), /Simulated SQL failure/);
  assert.equal(failingMock.applied.size, 0);
  assert.ok(failingMock.events.includes("ROLLBACK"));
  assert.equal(failingMock.events.at(-1), "UNLOCK");
});

test("buildSslConfig and createDatabasePool enforce TLS, transactions, and health reporting", async () => {
  assert.deepEqual(
    buildSslConfig("postgresql://u:p@ep-abc-pooler.eu-west-2.aws.neon.tech/db?sslmode=require", true),
    { rejectUnauthorized: true }
  );
  assert.equal(buildSslConfig("postgresql://u:p@localhost:5432/db", false), false);

  let released = false;
  const txQueries = [];
  const fakePool = {
    on() {},
    async query(sql) {
      if (sql.includes("SELECT 1")) return { rows: [{ ok: 1, server_time: "2026-12-22T00:00:00Z" }] };
      return { rows: [] };
    },
    async connect() {
      return {
        async query(sql) {
          txQueries.push(sql);
          return { rows: [] };
        },
        release() {
          released = true;
        },
      };
    },
    async end() {},
  };

  const db = createDatabasePool({
    connectionString: "postgresql://u:secret@ep-abc-pooler.eu-west-2.aws.neon.tech/db?sslmode=require",
    isProdLike: true,
    createPool: () => fakePool,
  });

  const health = await db.healthCheck();
  assert.equal(health.status, "ok");

  await assert.rejects(
    () =>
      db.withTransaction(async () => {
        throw new Error("boom");
      }),
    /boom/
  );
  assert.deepEqual(txQueries, ["BEGIN", "ROLLBACK"]);
  assert.equal(released, true);
  await db.close();
});

test("catalogueRepository uses parameterized filters and allowlisted sort clauses", async () => {
  const seen = [];
  const fakeDb = {
    async query(sql, params) {
      seen.push({ sql, params });
      return { rows: [] };
    },
  };
  const repo = createCatalogueRepository(fakeDb);
  await repo.listGames({
    categorySlug: "mancala_counting",
    verificationStatus: "UNVERIFIED",
    playableOnly: true,
    search: "Tsoro' OR 1=1 --",
    sort: "name; DROP TABLE games;--",
    limit: 500,
    offset: -10,
  });

  assert.equal(seen.length, 1);
  assert.equal(seen[0].sql.includes("DROP TABLE"), false);
  assert.ok(seen[0].sql.includes("ORDER BY g.canonical_name ASC"));
  assert.equal(seen[0].params.includes("%Tsoro' OR 1=1 --%"), true);
  assert.equal(seen[0].params.at(-2), 100);
  assert.equal(seen[0].params.at(-1), 0);
});

test("reviewerRepository enforces SUPER_ADMIN role grant, default SUBMITTED state, and audited human review", async () => {
  const auditCalls = [];
  const auditRepo = {
    async record(entry) {
      auditCalls.push(entry);
      return { id: "a-1", ...entry };
    },
  };

  const fakeDb = {
    async query(sql) {
      if (sql.includes("INSERT INTO cultural_submissions")) {
        return { rows: [{ id: "sub-1", submitted_by: "u-contrib", proposed_name: "Nhodo", status: "SUBMITTED" }] };
      }
      return { rows: [] };
    },
    async withTransaction(fn) {
      return fn({
        async query(sql) {
          if (sql.includes("SELECT id, submitted_by, status FROM cultural_submissions")) {
            return { rows: [{ id: "sub-1", submitted_by: "u-contrib", status: "SUBMITTED" }] };
          }
          if (sql.includes("INSERT INTO submission_reviews")) {
            return { rows: [{ id: "rev-1", decision: "APPROVE_DOCUMENTED" }] };
          }
          return { rows: [] };
        },
      });
    },
  };

  const repo = createReviewerRepository(fakeDb, auditRepo);

  // Non-super-admin cannot appoint reviewer
  await assert.rejects(
    () =>
      repo.grantRole({
        actor: { userId: "u-admin", authProviderUid: "fb-a", status: "active", roles: [ROLES.ADMIN] },
        targetUserId: "u-target",
        roleCode: ROLES.CULTURAL_REVIEWER,
        reason: "Attempted escalation",
      }),
    { statusCode: 403 }
  );

  // Super admin can appoint reviewer + writes audit log
  await repo.grantRole({
    actor: { userId: "u-super", authProviderUid: "fb-s", status: "active", roles: [ROLES.SUPER_ADMIN] },
    targetUserId: "u-target",
    roleCode: ROLES.CULTURAL_REVIEWER,
    reason: "Appointed human cultural practitioner",
  });
  assert.equal(auditCalls.at(-1).action, "ROLE_GRANTED");

  // Submission defaults to SUBMITTED
  const sub = await repo.createSubmission({
    submittedBy: "u-contrib",
    proposedName: "Nhodo",
    rulesMarkdown: "Stone tossing and catching game rules.",
  });
  assert.equal(sub.status, "SUBMITTED");

  // Self-review blocked
  await assert.rejects(
    () =>
      repo.reviewSubmission({
        actor: { userId: "u-contrib", authProviderUid: "fb-c", status: "active", roles: [ROLES.CULTURAL_REVIEWER] },
        submissionId: "sub-1",
        decision: "APPROVE_DOCUMENTED",
        notes: "Self-approval attempt should fail.",
      }),
    { code: "SELF_REVIEW_FORBIDDEN" }
  );

  // Independent reviewer approval writes audit record
  const reviewed = await repo.reviewSubmission({
    actor: { userId: "u-rev", authProviderUid: "fb-r", status: "active", roles: [ROLES.CULTURAL_REVIEWER] },
    submissionId: "sub-1",
    decision: "APPROVE_DOCUMENTED",
    notes: "Verified against documented community interview.",
  });
  assert.equal(reviewed.status, "APPROVED_DOCUMENTED");
  assert.equal(auditCalls.at(-1).action, "SUBMISSION_REVIEWED");
});

test("matchPersistenceBridge maps all 4 engines and handles duplicate moves/results idempotently", async () => {
  assert.equal(resolveGameSlug("TSORO_FOUR_ROW"), "tsoro_four_row");
  assert.equal(resolveGameSlug("DRAFT"), "draft_eight_by_eight");
  assert.equal(resolveGameSlug("YEMATATU"), "tsoro_yematatu");
  assert.equal(resolveGameSlug("YEMUTWELVE"), "tsoro_yemutwelve");
  assert.throws(() => resolveGameSlug("UNKNOWN_GAME"), /Unsupported arbiter engineKey/);

  const seenMoves = new Set();
  const seenResults = new Set();
  const auditEvents = [];

  const fakeDb = {
    async withTransaction(fn) {
      return fn({
        async query(sql, params) {
          if (sql.includes("INSERT INTO game_sessions")) {
            return { rows: [{ id: "sess-1", game_id: "g-1", firestore_room_id: params[1], status: params[4], state_version: params[5] }] };
          }
          if (sql.includes("INSERT INTO game_moves")) {
            const key = `${params[0]}:${params[1]}`;
            if (seenMoves.has(key)) return { rows: [] };
            seenMoves.add(key);
            return { rows: [{ id: "mv-1", session_id: params[0], move_id: params[1], seq_no: params[2], state_version_after: params[5] }] };
          }
          if (sql.includes("INSERT INTO game_results")) {
            if (seenResults.has(params[0])) return { rows: [] };
            seenResults.add(params[0]);
            return { rows: [{ session_id: params[0], outcome: params[2] }] };
          }
          if (sql.includes("INSERT INTO audit_logs")) {
            auditEvents.push(params);
            return { rows: [{ id: "aud-1" }] };
          }
          return { rows: [] };
        },
      });
    },
  };

  const bridge = createMatchPersistenceBridge({
    db: fakeDb,
    sessionRepo: createSessionRepository(fakeDb),
    userRepo: { async findByAuthUid() { return { id: "u-1" }; } },
    auditRepo: createAuditRepository(fakeDb),
    logger: { info() {} },
  });

  const m1 = await bridge.onMoveAccepted({
    firestoreRoomId: "room-42",
    engineKey: "TSORO_FOUR_ROW",
    moveId: "move-001",
    seqNo: 1,
    actorFirebaseUid: "fb-1",
    stateVersionAfter: 1,
  });
  const m2 = await bridge.onMoveAccepted({
    firestoreRoomId: "room-42",
    engineKey: "TSORO_FOUR_ROW",
    moveId: "move-001",
    seqNo: 1,
    actorFirebaseUid: "fb-1",
    stateVersionAfter: 1,
  });
  assert.equal(m1.duplicate, false);
  assert.equal(m2.duplicate, true);

  const f1 = await bridge.onMatchFinished({
    firestoreRoomId: "room-42",
    engineKey: "TSORO_FOUR_ROW",
    outcome: "PLAYER_ONE_WIN",
    winnerFirebaseUid: "fb-1",
    stateVersion: 12,
  });
  const f2 = await bridge.onMatchFinished({
    firestoreRoomId: "room-42",
    engineKey: "TSORO_FOUR_ROW",
    outcome: "PLAYER_ONE_WIN",
    winnerFirebaseUid: "fb-1",
    stateVersion: 12,
  });
  assert.equal(f1.duplicate, false);
  assert.equal(f2.duplicate, true);
  assert.equal(auditEvents.length, 1);
});

test("backendFactory reports degraded without DB and ok with healthy DB", async () => {
  const unconfigured = createBackendContext({ env: { NODE_ENV: "development" } });
  const degraded = await unconfigured.health();
  assert.equal(degraded.status, "degraded");

  const configured = createBackendContext({
    env: {
      NODE_ENV: "development",
      DATABASE_URL: "postgresql://u:secret@localhost:5432/rema_dev",
    },
    createPool: () => ({
      on() {},
      async query() {
        return { rows: [{ ok: 1, server_time: "2026-12-22T00:00:00Z" }] };
      },
      async end() {},
    }),
  });
  const okHealth = await configured.health();
  assert.equal(okHealth.status, "ok");
  assert.equal(JSON.stringify(configured.configSummary).includes("secret"), false);
  await configured.close();
});
