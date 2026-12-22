# Rema Digital Games — Phase 2 Deployment, Migration, Rollback & Recovery Guide

**Phase**: Phase 2 (Database & Backend Foundation) · **Status**: Implemented & locally tested (awaiting live Neon credentials for cloud provisioning)

---

## 1. Neon PostgreSQL Production Readiness Evaluation

Before pointing production traffic at Neon PostgreSQL, validate the following five pillars against your live Neon project:

| Criterion | Configuration / Target | Verification Before Production |
| :--- | :--- | :--- |
| **Deployment Region & Latency** | Existing Firebase Firestore database lives in `europe-west2` (London). Neon supports AWS `eu-west-2` (London) and `eu-central-1` (Frankfurt). Place Neon in **`aws-eu-west-2`** (co-located with Firestore & Cloud Functions) to minimize arbiter-to-DB hop latency, while benchmarking RTT from Zimbabwean mobile networks. | Run p50/p95 ping & `SELECT 1` latency checks from Cloud Run/Functions in `europe-west2` and from a representative Harare/Bulawayo connection. |
| **Connection Pooling** | Use **PgBouncer pooled endpoint** (`-pooler.*.neon.tech`) in `DATABASE_URL` for runtime queries (`PG_POOL_MAX=10`). Use **direct unpooled endpoint** (`DATABASE_URL_UNPOOLED`) strictly for schema migrations so PostgreSQL session-level advisory locks persist safely. | Confirm `loadConfig` passes in `NODE_ENV=production` and that `DATABASE_URL_UNPOOLED` contains no `-pooler` host segment. |
| **Backups & Recovery** | Neon provides instant copy-on-write branching and configurable Point-In-Time Restore (PITR) history windows (plan-dependent). | Verify retention window (recommend ≥ 7 days on production tier), test restoring a branch before launch, and document weekly logical `pg_dump` export to off-site encrypted storage. |
| **Security & Access Controls** | Enforce `sslmode=require` (or `verify-full`) with TLS certificate verification (`rejectUnauthorized: true`). Separate least-privilege DB roles: `rema_migrator` (DDL only, used in CI/deploy jobs) and `rema_app` (DML only: `SELECT/INSERT/UPDATE`, no `DROP`/`ALTER`). Store connection strings solely in server Secrets (never in Android `.env`, `BuildConfig`, or `apps/web/`). | Run `npm run migrate:status` with `rema_migrator`; confirm `rema_app` receives `permission denied` on DDL and cannot access `DATABASE_URL_UNPOOLED`. |
| **Cost at Expected Usage** | Scale-to-zero Free tier works for early development/staging (`0.5 GiB` storage, limited compute hours). Move to Neon Launch/Scale before public launch to eliminate cold-start spikes during ranked matches and retain longer PITR history. | Monitor compute-unit hours, storage growth (`game_moves` JSONB + `audit_logs`), and egress monthly; cap retention alerts at 70% of budget. |

---

## 2. Responsibility Boundary (No Duplication)

- **Firebase Authentication**: Owns user credentials, Google Sign-In, and (Phase 3) Email/Password registration, verification, and password recovery.
- **Neon PostgreSQL**: Relational system of record for `users` (keyed by `auth_provider_uid`), `profiles`, `roles`/`user_roles` RBAC, cultural archive taxonomy, provenance, human-led submissions/reviews, durable match sessions/moves/results, leaderboards, and append-only `audit_logs`.
- **Cloud Firestore (`europe-west2`)**: Dedicated strictly to ephemeral real-time room snapshots during active matches. Existing Android client writes remain unchanged during Phase 2 until Phase 7 cutover.

---

## 3. Environment Variables (Server-Only)

Configure these in your backend secret manager (Cloud Functions / Cloud Run secrets or CI environment). Template: [`server-arbiter/.env.example`](../../server-arbiter/.env.example).

> **Important**: Never place `DATABASE_URL` or `DATABASE_URL_UNPOOLED` in the repository root `.env` / `.env.example`, because the Android Gradle Secrets plugin packs root `.env` entries into Android `BuildConfig`.

Required in `staging` and `production`:
- `NODE_ENV` (`staging` or `production`)
- `DATABASE_URL` (Neon pooled URL with `?sslmode=require`)
- `DATABASE_URL_UNPOOLED` (Neon direct URL with `?sslmode=require` — migrations only)
- `FIREBASE_PROJECT_ID` (`gen-lang-client-0519314115`)
- `FIRESTORE_DATABASE_ID` (`ai-studio-android-tsoro-7d1fb997-8664-47c7-93b1-88085b0b5fad`)
- `CORS_ALLOWED_ORIGINS` (explicit HTTPS origins, comma-separated; wildcards rejected)
- `APP_CHECK_ENFORCED=true`

---

## 4. Deployment & Migration Runbook

### A. Provision Neon Staging & Production Branches
1. Create a Neon project in **`aws-eu-west-2`** with separate `staging` and `production` branches.
2. Create two roles: `rema_migrator` (DDL owner) and `rema_app` (DML only on `public` schema).
3. Copy the pooled URL (`rema_app`) → `DATABASE_URL`, and direct URL (`rema_migrator`) → `DATABASE_URL_UNPOOLED`.

### B. Apply Migrations (Always Test on Staging First)
```bash
cd server-arbiter
npm install
npm test

# Inspect pending migrations
DATABASE_URL_UNPOOLED="$STAGING_MIGRATOR_URL" NODE_ENV=staging npm run migrate:status

# Apply pending migrations inside advisory-locked transactions
DATABASE_URL_UNPOOLED="$STAGING_MIGRATOR_URL" NODE_ENV=staging npm run migrate:up
```

Verify seeded state on staging:
- `roles`: 6 rows (`PLAYER`, `CONTRIBUTOR`, `CULTURAL_REVIEWER`, `MODERATOR`, `ADMIN`, `SUPER_ADMIN`)
- `categories`: 14 Rema categories
- `languages`: 3 rows (`en`, `sn`, `nd`)
- `games`: 4 rows (`tsoro_four_row`, `tsoro_yematatu`, `tsoro_yemutwelve` as `UNVERIFIED`; `draft_eight_by_eight` as `INTERNATIONAL_EXISTING`)
- `users`, `user_roles`, `cultural_sources`: **0 rows** (zero fabricated reviewer identities or auto-approvals)

### C. Deploy Backend
1. Deploy `server-arbiter/` with `DATABASE_URL`, `FIREBASE_PROJECT_ID`, `FIRESTORE_DATABASE_ID`, `CORS_ALLOWED_ORIGINS`, and `APP_CHECK_ENFORCED=true`.
2. Verify `/health` returns `{ status: "ok", database: { status: "ok" } }` before routing traffic.
3. **Do not** switch Firestore to `firestore.production.locked.rules` until Phase 7 (after the Android app invokes the server-arbiter callables in production).

---

## 5. Rollback & Recovery Procedures

### Schema Rollback
Each migration ships with a verified `.down.sql` script and SHA-256 checksum tracking:
```bash
cd server-arbiter
# Rolls back the single most recent migration (e.g., 002_seed_foundation)
DATABASE_URL_UNPOOLED="$TARGET_MIGRATOR_URL" NODE_ENV=staging npm run migrate:down 1
```
- **Never edit an already-applied `.sql` file** — `migrator.mjs` fails fast on checksum mismatch. Always create a new numbered migration (`003_...sql`).
- In production, prefer forward-fix migrations over `migrate:down` whenever user rows exist.

### Disaster Recovery (PITR / Branch Restore)
1. Freeze backend writes or place API in read-only maintenance mode.
2. In Neon Console, create a recovery branch from a known-good timestamp prior to the incident.
3. Run `migrate:status` and spot-check `audit_logs`, `game_sessions`, and `user_roles` row counts.
4. Update `DATABASE_URL` secret to the verified branch and restart backend instances.
5. Re-run `/health` and smoke-test catalogue read + auth lookup before re-enabling writes.

---

## 6. Monetization Compatibility Audit (Preserved — No Changes Made)

| Surface | Current Implementation | Compatibility with Rema Umbrella Brand | Recommended Phase |
| :--- | :--- | :--- | :--- |
| **AdMob** | `play-services-ads:25.6.0` + UMP `4.0.0`; sample IDs fallback when `ADMOB_*` secrets are unset (`app/build.gradle.kts:27–39`). | Fully compatible with umbrella branding. Keep ads disabled inside educational/cultural reading screens when archive launches, and ensure child-safety/policy checks match audience age ratings. | Phase 4 / 12 |
| **Royal Monthly Subscription** | `billing-ktx:9.2.1`, SKU `tsoro_premium_monthly` (`app/build.gradle.kts:40`). Play Billing Manager has 4 deprecation warnings (`products`, `isAutoRenewing`). | Product ID should remain `tsoro_premium_monthly` for existing subscribers (Play Console IDs are immutable after creation). Update deprecated Billing API calls and add server-side Play Developer API / RTDN verification in PostgreSQL before sharing entitlements across Web & Android. | Phase 3 / 12 |
| **Android Brand Name** | `app_name = "Tsoro"`, `applicationId = "com.aistudio.tsorogame.zqmkvr"`. | Preserved unchanged per Phase 2 decision. Introduce **Rema Digital Games** as the umbrella platform brand in web/docs first; any future Play Store title transition stays ≤ 30 chars. | Gradual (Phase 3+) |

---

## 7. Phase 2 Exit Status & Phase 3 Readiness

**Ready locally (verified in this repo)**:
- CI green baseline: valid Detekt 1.23.x schema with `config: validation: true` + `app/detekt-baseline.xml` (71 pre-existing issues tracked, `maxIssues: 0` on new code), real `:app:composeMetrics` Gradle task generating compiler reports, guarded PR-only `dependency-review`, clean `README.md` without broken screenshot links.
- Backend foundation: fail-closed env validation (`server-arbiter/config/env.mjs`), Neon-ready pool (`db/pool.mjs`), checksum-tracked transactional migrator (`db/migrator.mjs`), migrations `001` & `002` with `.down.sql` rollbacks, 5 parameterized repositories, 6-role RBAC & human-led reviewer guard (`auth/rbac.mjs`), authoritative arbiter persistence bridge (`services/matchPersistenceBridge.mjs`), OpenAPI 3.1 contract (`packages/contracts/openapi.yaml`), and `apps/web/` boundary.
- Automated offline test suites: Android JVM tests, arbiter tests, env tests, RBAC tests, and DB/migration/bridge tests.

**Pending external provisioning (requires your credentials / appointments)**:
- Live Neon PostgreSQL project creation (`aws-eu-west-2`), `npm install` in `server-arbiter/`, and executing `migrate:up` on staging/production.
- Naming and appointing real human Zimbabwean `CULTURAL_REVIEWER`s once Phase 3 accounts exist.

**Phase 3 Gate**: Approved to proceed **only after your explicit sign-off** to begin Authentication & Player Profiles (preserving Google Sign-In and adding Email/Password, verification, recovery, and PostgreSQL `users`/`profiles`/`user_roles` sync).
