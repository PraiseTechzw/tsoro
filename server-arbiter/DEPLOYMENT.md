# TSORO Server-Authoritative Backend — Deployment Guide

This package is **ready for deployment** to Firebase Cloud Functions 2nd Gen (or Cloud Run) on project `gen-lang-client-0519314115`.
It was **NOT deployed** from the build container because the container lacks GCP deployment credentials.

## What this enforces server-side
- Authoritative validation for **all 4 engines**:
  - `TSORO_FOUR_ROW` (`engines/tsoroEngine.mjs`)
  - `DRAFT` (`engines/draftEngine.mjs`)
  - `YEMATATU` (`engines/yematatuEngine.mjs`)
  - `YEMUTWELVE` (`engines/yemutwelveEngine.mjs`)
- Clients submit only move coordinates + `moveId` + `expectedStateVersion`.
- Clients can never forge board arrays, captured counts, winners, Elo deltas, or leaderboard entries.
- Duplicate `moveId` replays are rejected inside an atomic Firestore transaction.
- Optimistic `stateVersion` checks prevent concurrent move overwrites.
- Rematch creation is atomic so simultaneous taps create exactly one room.
- Abandonment timeout uses the server clock (`90s` threshold).
- App Check is enforced on every callable endpoint (`enforceAppCheck: true`).

## Deployment Steps
1. Ensure Blaze billing plan and Firebase App Check (Play Integrity) are enabled in Firebase Console for `gen-lang-client-0519314115`.
2. Install dependencies and run the automated security/stress test suite:
   ```bash
   cd server-arbiter
   npm install
   npm test
   ```
3. Point `firebase.json` `functions` block at `server-arbiter` (runtime `nodejs20`) and deploy:
   ```bash
   firebase deploy --only functions
   ```
4. Update Android `OnlineTsoroRepository` to invoke the 7 callable endpoints (`tsoroCreateRoom`, `tsoroJoinRoom`, `tsoroEnqueueOrMatch`, `tsoroSubmitMove`, `tsoroClaimTimeout`, `tsoroForfeitMatch`, `tsoroRequestRematch`).
5. **Only after step 4 is shipped to users**, deploy the zero-client-write locked rules:
   ```bash
   cp firestore.production.locked.rules firestore.rules
   firebase deploy --only firestore:rules
   ```
6. Add a separate RTDN / Play Developer API verification endpoint for `tsoro_premium_monthly` so subscription entitlements are verified server-side as well.
