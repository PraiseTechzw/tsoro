# Rema Digital Games — Web Client (`apps/web/`)

This directory holds the monorepo boundary and Phase 3 authentication/profile integration layer for the responsive **Rema Digital Games** web experience.

## Architectural Boundaries
- **No database credentials in browser bundles**: `apps/web/` never connects directly to Neon PostgreSQL and never receives `DATABASE_URL`, `DATABASE_URL_UNPOOLED`, or Firebase Admin credentials.
- **Shared Identity Provider**: Uses the exact same Firebase Authentication project as the Android app (Google Sign-In + Email/Password with email verification and password recovery). No duplicate auth database is permitted.
- **API communication**: All durable platform reads/writes (identity sync, profiles, cultural archive, submissions, admin RBAC, match history) go through the versioned backend API defined in `packages/contracts/openapi.yaml`.
- **Real-time play**: Live multiplayer room state uses the authoritative `server-arbiter/` backend and Firestore room snapshots.
- **Android preservation**: The existing Android Kotlin/Compose app remains untouched in `/app/`.

## Phase 3 Module (`src/auth/remaAuthBoundary.ts`)
Provides the typed, framework-agnostic client adapter shared by the upcoming web UI:
- `FirebaseWebAuthAdapter` interface (Google Sign-In, Email/Password registration & sign-in, verification email, password recovery, secure sign-out, token retrieval).
- `createRemaWebIdentityClient()` covering:
  - `POST /v1/auth/sync` (idempotent identity synchronization with Bearer token)
  - `GET /v1/me` (current user, canonical 6 roles, profile, completion score)
  - `GET /v1/profiles/username-availability` (pre-check before submit)
  - `PATCH /v1/me/profile` (strict field allowlist matching backend rules)
  - `POST /v1/me/onboarding` (optional onboarding completion)
- Automatic single retry with forced Firebase ID token refresh on HTTP `401`.
- Client-side username format/reserved validation matching `server-arbiter/services/profileValidation.mjs`.
- Zero logging of tokens, passwords, or Authorization headers.

## Planned Web Auth UI Integration (Phase 4+)
1. Wire a lightweight Firebase Web SDK wrapper implementing `FirebaseWebAuthAdapter`.
2. Reuse the exact same onboarding steps (Welcome → Display Name & Username → Country → Language → Avatar → Favourite Categories → Review & Enter Games), keeping every optional step skippable.
3. Gate authenticated profile editing, cultural submissions, and reviewer dashboards behind verified Firebase sessions and backend RBAC roles (`SUPER_ADMIN`, `ADMIN`, `GAME_CURATOR`, `CULTURAL_REVIEWER`, `MODERATOR`, `PLAYER`).
