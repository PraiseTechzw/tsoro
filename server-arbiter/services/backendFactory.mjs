import { loadConfig, summarizeConfigForLogs } from "../config/env.mjs";
import { createFirebaseTokenVerifier } from "../auth/tokenVerifier.mjs";
import { createDatabasePool } from "../db/pool.mjs";
import { createAuditRepository } from "../db/repositories/auditRepository.mjs";
import { createCatalogueRepository } from "../db/repositories/catalogueRepository.mjs";
import { createReviewerRepository } from "../db/repositories/reviewerRepository.mjs";
import { createSessionRepository } from "../db/repositories/sessionRepository.mjs";
import { createUserRepository } from "../db/repositories/userRepository.mjs";
import { createIdentityRouteHandler } from "./identityRoutes.mjs";
import { createIdentityService } from "./identityService.mjs";
import { createMatchPersistenceBridge } from "./matchPersistenceBridge.mjs";

/**
 * Single composition root for Rema Digital Games backend services.
 * Connects validated environment config, pooled Neon PostgreSQL access,
 * parameterized repositories, verified Firebase ID token sync,
 * RBAC-gated reviewer ops, and the arbiter bridge.
 */
export function createBackendContext({
  env = process.env,
  requireDatabase = undefined,
  createPool = null,
  verifyIdToken = null,
  logger = console,
} = {}) {
  const config = loadConfig(env, { requireDatabase });
  const db = config.database.url
    ? createDatabasePool({
        connectionString: config.database.url,
        isProdLike: config.isProdLike,
        poolMax: config.database.poolMax,
        idleTimeoutMs: config.database.idleTimeoutMs,
        connectTimeoutMs: config.database.connectTimeoutMs,
        logger,
        createPool,
      })
    : null;

  const auditRepo = db ? createAuditRepository(db) : null;
  const userRepo = db ? createUserRepository(db) : null;
  const catalogueRepo = db ? createCatalogueRepository(db) : null;
  const sessionRepo = db ? createSessionRepository(db) : null;
  const reviewerRepo = db && auditRepo ? createReviewerRepository(db, auditRepo) : null;
  const tokenVerifier = createFirebaseTokenVerifier({ verifyIdToken });
  const identityService =
    db && userRepo
      ? createIdentityService({ db, userRepo, auditRepo, tokenVerifier })
      : null;
  const identityRoutes = identityService
    ? createIdentityRouteHandler({ identityService, reviewerRepo, logger })
    : null;
  const matchBridge =
    db && sessionRepo && auditRepo
      ? createMatchPersistenceBridge({ db, sessionRepo, userRepo, auditRepo, logger })
      : null;

  async function health() {
    if (!db) {
      return {
        status: "degraded",
        service: "rema-server-arbiter",
        database: { status: "unconfigured" },
      };
    }
    const dbHealth = await db.healthCheck();
    return {
      status: dbHealth.status === "ok" ? "ok" : "error",
      service: "rema-server-arbiter",
      database: dbHealth,
    };
  }

  return Object.freeze({
    config,
    configSummary: summarizeConfigForLogs(config),
    db,
    repos: Object.freeze({
      audit: auditRepo,
      users: userRepo,
      catalogue: catalogueRepo,
      sessions: sessionRepo,
      reviewers: reviewerRepo,
    }),
    tokenVerifier,
    identityService,
    identityRoutes,
    matchBridge,
    health,
    close: async () => {
      if (db) await db.close();
    },
  });
}
