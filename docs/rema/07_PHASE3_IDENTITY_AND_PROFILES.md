# Rema Digital Games — Phase 3: Authentication, Identity & Player Profiles

**Status**: Complete locally (live Neon PostgreSQL & Firebase Console Email/Password activation pending credentials/toggle)  
**Umbrella Brand**: Rema Digital Games · **Android `app_name`**: `Tsoro` (preserved)

---

## 1. Authentication Implementation Report

Existing Firebase Authentication and Google Sign-In (`GoogleAuthHelper.kt` via Jetpack Credential Manager) were preserved without disruption and extended with:

- **Email/Password Registration & Sign-In**: `RemaAuthRepository.kt` with pre-flight format and password strength checks (8+ characters with at least one letter and one number for registration).
- **Email Verification**: Verification emails are sent automatically after registration; players can resend or refresh verification status from the embedded verification panel or profile screen.
- **Password Recovery**: Standard Firebase password reset flow using privacy-preserving confirmation messaging.
- **Session Restoration & Secure Logout**: Reactive auth-state observation (`authStateFlow()`), best-effort Credential Manager cache clearing on sign-out, and cleanup of session metadata while preserving all offline game saves, stats, achievements, and quests.
- **Offline-Safe Initialization**: `Firebase.auth` is resolved lazily in `RemaAuthRepository` so offline play and JVM tests remain unaffected when Firebase services are unavailable.
- **Clear Error Mapping**: `AuthErrorMapper.kt` converts credential, duplicate-account, weak-password, rate-limit, expired-session, disabled-account, network, and provider-configuration failures into plain user guidance without exposing raw tokens or credentials.

## 2. Updated User Journey

1. **Guest / Offline Entry**: Launch `Tsoro` → existing Welcome/Onboarding/Collection Hub → play all 4 games offline with zero sign-in requirement.
2. **Sign In or Create Account**: Open `Account & Profile` from Hub Settings or enter Online Play → choose **Google Sign-In** (preserved official button) or **Email/Password** (Sign In, Create Account, Forgot Password).
3. **Email Verification (Email Accounts)**: Newly registered email users see an inline verification card with **Resend Link** and **Refresh Status** actions while offline gameplay stays accessible.
4. **Optional 7-Step Profile Wizard**: Welcome → Display Name & Username → Country → Language (`English`, `Shona`, `Northern Ndebele`) → Avatar (8 carved-craft options) → Favourite Categories (up to 6 of 14 taxonomy categories) → Review & Enter Games. Every optional step is skippable.
5. **Profile Management**: Edit handle (with availability check), display name, avatar, country, preferred language, optional bio (280-char counter), favourite categories, progress completion bar, assigned role badge, and sync status badge.

## 3. Database Changes

Non-destructive reversible SQL migration pair added (leaving `001` and `002` untouched to preserve checksums):

- `server-arbiter/db/migrations/003_phase3_identity_and_profiles.sql`
- `server-arbiter/db/migrations/003_phase3_identity_and_profiles.down.sql`

Summary of changes:
- Aligns the `roles` constraint to the canonical 6 roles: **`SUPER_ADMIN`, `ADMIN`, `GAME_CURATOR`, `CULTURAL_REVIEWER`, `MODERATOR`, `PLAYER`** (migrating any legacy `CONTRIBUTOR` entries to `GAME_CURATOR`).
- Adds `last_auth_sync_at` and `auth_provider_type` to `users`.
- Adds `onboarding_completed`, `favourite_categories`, `gameplay_preferences`, `profile_completed_at`, and `username_updated_at` to `profiles`.
- Adds functional unique index `idx_profiles_username_lower_unique` on `lower(username)` for case-insensitive handle uniqueness.

## 4. API Documentation & Contract

Updated shared contract: `packages/contracts/openapi.yaml` (version `0.3.0`), replacing `CONTRIBUTOR` with `GAME_CURATOR` and adding:

| Endpoint | Method | Purpose | Key Responses |
| :--- | :--- | :--- | :--- |
| `/v1/auth/sync` | `POST` | Verify Bearer Firebase ID token and idempotently create/sync PostgreSQL user, profile, and default `PLAYER` role (preserving elevated roles) | `200`, `401`, `403` |
| `/v1/me` | `GET` | Return current user context, assigned roles, profile, and completion score | `200`, `401`, `403` |
| `/v1/profiles/username-availability` | `GET` | Validate format/reserved handles and check case-insensitive availability | `200` |
| `/v1/me/profile` | `PATCH` | Update player's own allowed profile fields with audit record | `200`, `400`, `401`, `403`, `409` |
| `/v1/me/onboarding` | `POST` | Complete optional onboarding while applying any supplied fields | `200`, `400`, `401`, `403`, `409` |
| `/v1/admin/users/{userId}/roles` | `POST` | `SUPER_ADMIN`-only role assignment with required audit reason | `200`, `403`, `503` |

## 5. Android Integration Report

- **New modules (`app/src/main/java/com/example/auth/`)**:
  - `RemaAuthModels.kt` — canonical 6 roles, catalog options, validation, completion calculator.
  - `AuthErrorMapper.kt` — user-friendly Firebase/network error mapping.
  - `RemaProfileStore.kt` — dedicated DataStore (`rema_player_profile`), leaving existing offline game stores untouched.
  - `IdentitySyncClient.kt` — Bearer-authenticated REST sync client (returns `NotConfigured` cleanly when backend URL is unset).
  - `RemaAuthRepository.kt` — lazy Firebase Auth email/password, verification, recovery, token refresh, and sign-out operations.
  - `RemaAuthViewModel.kt` — state coordinator with explicit `constructor(application: Application)` for reliable Android `ViewModelProvider` creation, offline-first saves, and single `401` forced token refresh retry.
- **New UI (`app/src/main/java/com/example/ui/screens/`)**:
  - `AuthAccountComponents.kt` — `RemaEmailAuthPanel` embedded below the preserved Google Sign-In button inside `OnlineAuthGateScreen`.
  - `PlayerProfileAndOnboardingScreens.kt` — `RemaProfileScreen` and 7-step optional `RemaProfileOnboardingScreen`.
- **Navigation & Preservation**: Added `PROFILE`, `PROFILE_ONBOARDING`, and `AUTH_MODAL` routes in `TsoroViewModel.kt` / `MainActivity.kt` and entry buttons under Hub Settings in `CollectionHubScreen.kt`. Preserved all 4 game engines, offline autosave, progression, quests, achievements, and `app_name = "Tsoro"`.

## 6. Web Authentication Integration Plan

Added `apps/web/src/auth/remaAuthBoundary.ts` and updated `apps/web/README.md`:
- Shares the **exact same Firebase Authentication project** and backend REST API (`packages/contracts/openapi.yaml`) with zero duplicate auth database.
- Keeps PostgreSQL credentials and Firebase Admin access strictly server-side.
- Mirrors backend username validation and reserved-handle rules.
- Implements Bearer header attachment, single forced token refresh retry on `401`, and strict field filtering before profile updates.
- Next web milestone: connect a lightweight Firebase Web SDK wrapper implementing `FirebaseWebAuthAdapter` and reuse the same 7-step optional onboarding flow.

## 7. Automated Test Results

- **Backend Node tests (`node --test`)**: **35 passed, 0 failed** across:
  - `server-arbiter/arbiter.test.mjs` (8 tests)
  - `server-arbiter/auth/rbac.test.mjs` (5 tests — verifies canonical 6 roles, `GAME_CURATOR`, and rejection of legacy `CONTRIBUTOR`)
  - `server-arbiter/config/env.test.mjs` (6 tests)
  - `server-arbiter/db/db.test.mjs` (10 tests — verifies Migration `001`, `002`, and reversible `003` pair)
  - `server-arbiter/services/identity.test.mjs` (6 tests — token verification, expired/revoked/disabled mapping, idempotent sync, duplicate profile prevention, preserving elevated roles, case-insensitive username collisions & `23505` handling, forbidden field blocking, transient DB retry recovery, onboarding with skipped fields, HTTP status codes `200`/`400`/`401`/`403`/`404`/`409`)
- **Android Gradle verification (`:app:testDebugUnitTest :app:detekt :app:composeMetrics`)**: **BUILD SUCCESSFUL**
  - All **75** JVM & Robolectric tests passed (including 5 new tests in `Phase3AuthAndProfileTest.kt` and full offline launch regression tests).
  - Detekt static analysis passed with **0 new issues** across all 93 Kotlin files (only pre-existing parameter signatures on `CollectionHubScreen` and `TsoroAppRoot` were refreshed in `app/detekt-baseline.xml`).
  - Compose compiler metrics & reports generated successfully.
- **CI/CD Workflows**: Updated `.github/workflows/ci.yml` and `.github/workflows/release.yml` to run `server-arbiter/services/identity.test.mjs`.

## 8. Security & Safety Review

- **Identity Verification**: The server verifies every Firebase ID token (including revocation checks when Firebase Admin Auth is active) and ignores any client-supplied user IDs or role claims.
- **Least-Privilege Roles**: Profile updates accept only an allowlisted set of player-editable fields and block role, status, verification, or identifier changes. Role elevation requires `SUPER_ADMIN` authorization with an audit reason.
- **Safe Data Handling**: Raw tokens, passwords, and authorization headers are never written to logs or echoed in error messages. Database access uses parameterized queries and strictly server-side credentials.
- **Account State Controls**: Suspended or deleted accounts are blocked from protected backend endpoints, and offline play remains safe after sign-out.
- **Unique Handle Integrity**: Case-insensitive uniqueness is enforced both during pre-check and at the database index level.

## 9. Known Issues & Pending External Configuration

- **Live Neon PostgreSQL Credentials**: No live Neon database URL exists in this workspace. Migrations `001`–`003` and the identity sync service were validated against automated in-memory and mock adapters; live staging execution (`npm run migrate:up`) requires Neon credentials.
- **Firebase Console Provider Toggle**: Email/Password sign-in must be enabled in the Firebase Console (`Authentication → Sign-in method`) for project `gen-lang-client-0519314115` before live email registration works end-to-end. Until then, `AuthErrorMapper` surfaces a clear fallback directing users to Google Sign-In.
- **Backend Base URL**: Android `IdentitySyncClient` gracefully saves profiles locally (`PENDING_SYNC`) until a deployed HTTPS backend base URL is supplied.
- **Pre-existing Technical Debt**: Pre-existing baseline Detekt items remain untouched (`app/detekt-baseline.xml`).

## 10. Phase 4 Readiness Assessment

Phase 3 local implementation and verification are complete and ready to enter **Phase 4 (Game Catalogue & Discovery)** once approved. Before public production launch of accounts, complete these two external setup items:
1. Enable Email/Password authentication in the Firebase Console.
2. Provision Neon PostgreSQL staging, run migrations `001`–`003`, and configure the HTTPS backend URL for Android and Web.
