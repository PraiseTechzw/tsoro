# Rema Digital Games — Phased Roadmap, Risks, QA Strategy & Implementation Checklist

**Phase**: Phase 0–1 Complete · **Next Step**: User approval before Phase 2

---

## 1. Phased Development Roadmap (Phases 0–12)

Each phase must pass its exit gate before starting the next. Do not run all phases simultaneously.

| Phase | Name | Scope & Deliverables | Exit / Verification Gate |
| :-: | :--- | :--- | :--- |
| **0** | **Repository Discovery & Audit** | Full inventory, Tsoro/Draughts/Yematatu/Yemutwelve audit, bug/debt log, cultural baseline | Completed in `01_REPOSITORY_AUDIT_AND_GAME_INTEGRATION.md` |
| **1** | **Product Requirements & Architecture** | PRD, 14-category taxonomy, cultural workflow, ADRs, PG schema, engine spec, journeys, page map, design direction | Completed in `docs/rema/01..05*.md` (awaiting approval) |
| **2** | **Database & Backend Foundation** | Fix CI (`composeMetrics` / `detekt`), provision PostgreSQL + migrations + API skeleton + OpenAPI spec + staging env | Migrations run cleanly up/down; health & schema tests pass |
| **3** | **Authentication & Player Profiles** | Keep Google Sign-In; add Email/Password, verification, recovery, username handle, avatar selection, session management, PG `users`/`profiles`/`user_roles` sync | Auth integration tests + zero secret leakage check |
| **4** | **Game Catalogue & Discovery** | Seed 14 categories, languages, regions, existing 4 games with accurate provenance (`UNVERIFIED` / `INTERNATIONAL_EXISTING`); build search & facet filters; fix Draft label & Yematatu doc | Catalogue API + UI filter/search tests; zero fabricated cultural claims |
| **5** | **Shared Game Engine Infrastructure** | Implement `GameManifest`, `GameEngine`, `StateCodec`, `AiStrategy`, event bus, shared session coordinator, and cross-runtime `engine-conformance/` JSON vectors | Both Kotlin & Node.js pass 100% shared golden vectors |
| **6** | **Integrate Existing Tsoro & Draughts (+ Siblings)** | Wrap all 4 engines in adapters (zero logic rewrite), unify `PlayerSide`/difficulty/stats stores, split large God-files incrementally, align `Tsoro` `startingStones` parity | All existing 70+ JVM/Robolectric tests still green + adapter tests |
| **7** | **Multiplayer Foundation** | Add `firebase-functions` to Android, route `OnlineTsoroRepository` through `server-arbiter/`, enable online rooms for Draft/Yematatu/Yemutwelve, switch Firestore to `firestore.production.locked.rules` | Illegal/replay/stale/timeout tests pass end-to-end; zero client writes to match/Elo docs |
| **8** | **AI Opponent Infrastructure** | Standardize `AiStrategy`, deterministic seeded difficulty budgets, move hints, adaptive pacing strictly off-ranked | Deterministic benchmark tests across fast/slow CPUs |
| **9** | **Cultural Archive & Community Contributions** | Archive pages, source attribution UI, variation viewer, 6-stage submission/review workflow, contributor credit, immutable audit trail | State-machine & permission tests; AI drafts cannot auto-verify |
| **10** | **Administration & Moderation** | Role-gated Web Admin portal (6 RBAC roles), user/report/catalogue/variation/submission/challenge/audit management | Backend RBAC negative tests (403 on unauthorized roles) |
| **11** | **Analytics & Competitive Features** | Server-verified friends, requests, invitations, presence, notifications (FCM/in-app), seasonal Elo leaderboards, achievements, daily challenges | Rating integrity, block/report, and season rollover tests |
| **12** | **Performance, Security & Deployment** | R8 minification + WebP optimization, low-bandwidth profiling, Crashlytics/Sentry, backups/PITR, security audit, web + Play Store release cutover | Load/disconnect tests, APK size check, clean release build |

---

## 2. Technical Risks & Unresolved Decisions

### 2.1 Risk Register
| Priority | Risk | Mitigation |
| :--- | :--- | :--- |
| **High** | Client-trusted online multiplayer until `server-arbiter/` is deployed and `firestore.production.locked.rules` is active | Prioritize Phase 7 cutover before opening ranked leaderboards publicly |
| **High** | Kotlin ↔ Node.js rule divergence across 4 duplicated engines | Shared JSON golden conformance suite executed in CI on both runtimes |
| **High** | Broken PR CI (`composeMetrics` missing task, `detekt 1.23.4` incompatible with Kotlin `2.4.21` & invalid YAML keys) | Fix/align immediately at start of Phase 2 before feature PRs |
| **High** | Cultural misattribution (Draft currently labeled *"Zimbabwean street & household draughts"*; Yematatu doc says 3×3 vs 7-point) | Correct metadata in Phase 4; enforce `UNVERIFIED`/`DIGITALLY_ADAPTED` until human cultural review |
| **Medium** | Two competing persistence architectures (Firestore vs PostgreSQL) adding sync complexity | Strict boundary: PG = system of record for platform/archive/RBAC/stats; Firestore = ephemeral live room snapshots only |
| **Medium** | Large monolithic files (`OnlineScreens.kt` 2,129 LOC, `TsoroViewModel.kt` 1,166 LOC, etc.) slowing iteration | Refactor incrementally behind adapters only when touching each domain (Phases 5–7) |
| **Medium** | App binary size & data cost on low-end Zimbabwean Android devices (`isMinifyEnabled = false`, JPG textures) | Enable R8, convert large textures to WebP, lazy-load archive media in Phase 12 |
| **Low** | Portrait lock (`screenOrientation="portrait"`) limits tablet/landscape experience | Evaluate responsive unlocked orientation in Phase 6/12 after tablet layout QA |

### 2.2 Unresolved Decisions (Require Your Approval Before Phase 2)
1. **Web Client Stack & Repo Layout**: Should we add a Web app (recommended: Next.js + TypeScript + PostgreSQL API) in a monorepo (`apps/web`, `services/api`, keeping `app/` untouched), or stay Android-first until Phase 7 multiplayer cutover is complete?
2. **PostgreSQL Hosting Provider**: Cloud SQL (same GCP project as Firebase, `europe-west2`), Supabase, or Neon?
3. **Auth Provider Strategy**: Extend existing Firebase Auth with Email/Password + verification + recovery (recommended — zero disruption to Google Sign-In), or migrate to a custom backend auth system?
4. **App Branding / Rename Timing**: Keep Android `app_name = "Tsoro"` for now and introduce **Rema** as the umbrella platform name later, or prepare a formal rebrand plan (`Rema` / `Rema Digital Games` — note Play Store 30-char title limit)? *(No rename was performed in Phase 0.)*
5. **Initial Cultural Verification Governance**: Who are the named human `CULTURAL_REVIEWER`s / community advisors who can approve games from `UNVERIFIED` → `DOCUMENTED`?
6. **Monetization Model Under Rema**: Keep existing AdMob + Royal Monthly subscription model (with `isPremium` verified server-side via Play Developer API), or revise monetization for cultural/educational positioning?
7. **Detekt / CI Fix Approval**: Confirm whether to upgrade/remove `detekt 1.23.4` and the missing `:app:composeMetrics` step in `ci.yml` at the start of Phase 2.

---

## 3. Testing & Quality Assurance Strategy

| Test Layer | Scope | Tooling |
| :--- | :--- | :--- |
| **Game Rules Unit Tests** | Deterministic moves, captures, win/draw, invalid input, edge cases | JUnit 4 (existing) + Node `node:test` |
| **State Transition & Parity Tests** | Identical inputs produce identical state/events on Kotlin & Node | Shared JSON golden vectors in CI |
| **Persistence & Corruption Tests** | Autosave, schema migrations, malformed JSON recovery | Existing `Phase3PersistenceAndCorruptionTest.kt` + PG migration tests |
| **API & Backend Integration** | Auth, RBAC, catalogue filtering, submissions state machine | Supertest / Vitest + ephemeral PostgreSQL |
| **Multiplayer Concurrency & Faults** | Race conditions, duplicate `moveId`, stale `stateVersion`, 90s timeout, disconnect/reconnect | `server-arbiter/arbiter.test.mjs` + Firestore Emulator (`firestore.test.js`) |
| **Security & Authorization** | Unauthorized role access (403), client Elo tamper rejection, input fuzzing, rate limits | Automated negative RBAC + rules tests |
| **UI, Responsive & Accessibility** | Compact/normal/tablet sizes, cutouts, font scaling, TalkBack `contentDescription`, `48.dp` targets, Compose `testTag` flows | Robolectric Compose tests (existing) + Playwright (future Web) |

*(Per environment policy: no traditional emulator/espresso tests in `androidTest/` — rely on local JVM + Robolectric + Node tests.)*

---

## 4. Implementation Checklist (Phases 0–12)

### Phase 0 — Repository Discovery & Audit
- [x] Map full repository tree, file counts, and line counts (35,133 Kotlin LOC, 2,051 test LOC, 2,216 arbiter LOC)
- [x] Audit Tsoro 4-Row engine, AI, UI, persistence, and online wiring
- [x] Audit Draft 8×8 engine, AI, house rules, persistence, and cultural classification
- [x] Audit sibling games (Tsoro Yematatu, Tsoro Yemutwelve) and `server-arbiter/`
- [x] Identify technical debt, CI defects (`composeMetrics`, `detekt`), doc mismatches, and missing screenshots
- [x] Inventory functionality that must be preserved
- [x] Establish cultural accuracy baseline without fabricating sources

### Phase 1 — Product Requirements & Architecture
- [x] Product Requirements Document (`02_PRD_AND_CULTURAL_ARCHIVE.md`)
- [x] 14-category taxonomy + 4-tier verification status model
- [x] System architecture document + ADRs + Mermaid diagrams (`03_SYSTEM_ARCHITECTURE_AND_DATABASE.md`)
- [x] Proposed relational PostgreSQL schema + Firestore migration mapping
- [x] Mechanic-agnostic Game Engine Architecture spec + adapter strategy (`04_GAME_ENGINE_ARCHITECTURE.md`)
- [x] User journey maps (First match, Multiplayer, Cultural contribution)
- [x] Complete page & navigation inventory (existing Android + target Rema routes)
- [x] Design direction grounded in existing `DesignTokens.kt`
- [x] Phased roadmap, risk register, unresolved decisions & QA strategy (`05_ROADMAP_RISKS_AND_CHECKLIST.md`)
- [ ] **User review & approval of ADRs and unresolved decisions (§2.2)**

### Phase 2 — Database & Backend Foundation *(local foundation complete; live Neon provisioning pending credentials)*
- [x] Repair `ci.yml` (real `:app:composeMetrics` task, valid Detekt schema with baseline, PR-only `dependency-review`, all backend test suites)
- [x] Add Neon PostgreSQL config/env validator, connection pool, checksum-tracked transactional migrator, reversible SQL migrations (`001_initial_schema`, `002_seed_foundation` + `.down.sql`), repositories, RBAC layer, and arbiter persistence bridge
- [x] Document monorepo boundaries (`apps/web/`, `packages/contracts/openapi.yaml`) and deployment/migration/rollback/recovery guide (`06_PHASE2_DEPLOYMENT_AND_RECOVERY.md`)
- [x] Replace broken screenshot references in `README.md` and sync CI/CD workflow trigger docs
- [ ] Provision live Neon PostgreSQL staging + production instances and execute `npm run migrate:up` *(requires live Neon credentials)*
- [ ] Appoint named human `CULTURAL_REVIEWER`s after Phase 3 authentication is live *(zero fabricated identities)*

### Phase 3 — Authentication & Player Profiles *(local implementation complete; live Neon sync & Firebase Console toggle pending)*
- [x] Add Email/Password registration, login, verification, password recovery (preserving Google Sign-In & offline play)
- [x] Implement unique username validation, country/language onboarding, avatar selection, favourite categories, optional 7-step wizard, and safe sign-out
- [x] Build backend Firebase ID token verification, idempotent PostgreSQL `users`/`profiles`/`user_roles` sync, Migration `003` (`GAME_CURATOR` alignment + `lower(username)` unique index), OpenAPI `0.3.0`, and `apps/web/` auth boundary
- [x] Pass all 35 Node backend tests, 75 Android JVM/Robolectric tests, Detekt, and Compose compiler metrics
- [ ] Enable Email/Password sign-in toggle in Firebase Console & run Migrations `001`–`003` against live Neon staging *(requires external credentials/console access)*

### Phase 4 — Game Catalogue & Discovery
- [ ] Seed 14 categories, languages, Zimbabwean provinces/regions
- [ ] Seed 4 existing games with accurate provenance (fix Draft classification & Yematatu 7-point doc)
- [ ] Implement search & multi-facet filters + Game Detail & Variation pages

### Phase 5 — Shared Game Engine Infrastructure
- [ ] Implement `GameManifest`, `GameEngine`, `StateCodec`, `AiStrategy`, event bus & registry
- [ ] Build `engine-conformance/` golden JSON vectors for all 4 existing games

### Phase 6 — Integrate Existing Tsoro & Draughts (+ Siblings)
- [ ] Wrap `TsoroEngine`, `DraftEngine`, `YematatuEngine`, `YemutwelveEngine` in adapters (preserve behavior)
- [ ] Consolidate duplicate enums (`Player`/`PlayerSide`, difficulties) and legacy `TsoroPreferences` stats
- [ ] Incrementally split oversized UI/ViewModel files where touched

### Phase 7 — Multiplayer Foundation
- [ ] Add `firebase-functions` to Android and deploy `server-arbiter/`
- [ ] Replace direct Firestore writes in `OnlineTsoroRepository.kt` with server-arbiter HTTPS callables
- [ ] Enable online multiplayer UI for Draft, Yematatu, and Yemutwelve
- [ ] Cut over Firestore rules to `firestore.production.locked.rules`

### Phase 8 — AI Opponent Infrastructure
- [ ] Standardize `AiStrategy` adapters with deterministic seed & time-budget enforcement
- [ ] Restrict adaptive softening strictly to non-ranked modes

### Phase 9 — Cultural Archive & Community Contributions
- [ ] Implement cultural archive views with source citations & verification badges
- [ ] Build 6-stage submission/review workflow with immutable audit logs

### Phase 10 — Administration & Moderation
- [ ] Build backend-enforced 6-role RBAC middleware + negative tests
- [ ] Build Admin portal for users, games, taxonomy, rules, variations, submissions, reports, analytics & audit logs

### Phase 11 — Analytics & Competitive Features
- [ ] Implement friends, requests, invitations, blocking/reporting, presence, notifications
- [ ] Move Elo leaderboards, achievements, and daily challenges to server-verified storage

### Phase 12 — Performance, Security & Deployment
- [ ] Enable R8 shrinking + WebP asset optimization + low-bandwidth delta profiling
- [ ] Wire production crash reporting, monitoring, automated PG backups/PITR, and security review
- [ ] Verify end-to-end release builds (Android + Web) and rollout checklist
