# Multiplayer Security & Production Cutover

Tsoro's online multiplayer infrastructure separates **dev/transition Firestore rules** from **server-authoritative production rules**.

## Components

| File / Directory | Purpose |
| :--- | :--- |
| `server-arbiter/` | Cloud Functions 2nd Gen authoritative arbiter validating all 4 game engines, turn ownership, `stateVersion` optimistic concurrency, replay protection, and server-side Elo updates. |
| `firestore.rules` | Hardened transition rules deployed today: verified Google Auth, room ownership checks, pit-bounds validation, 90-second abandonment timeout threshold, and optional key guards. |
| `firestore.production.locked.rules` | **Zero client writes** to match state, Elo ratings, or leaderboard entries. Intended strictly for cutover *after* `server-arbiter/` Cloud Functions are deployed and verified. |
| `firestore.test.js` | Automated Firestore emulator rules tests. |

## Verification Commands

```bash
# Server-authoritative arbiter tests (8/8)
node --test server-arbiter/arbiter.test.mjs

# Firestore security rules emulator tests (6/6)
FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js
```

## Production Cutover Checklist

1. Deploy `server-arbiter/` Cloud Functions 2nd Gen to your Firebase project (`firebase deploy --only functions`).
2. Point the Android client move/claim/rematch calls at the deployed HTTPS callable endpoints.
3. Verify end-to-end smoke tests (create room, join, illegal move rejected, duplicate move ignored, timeout rejected before 90s, Elo updated atomically).
4. Swap Firestore rules to `firestore.production.locked.rules` (`firebase deploy --only firestore:rules`).
5. Monitor Cloud Functions error rates and `ProductionDiagnostics` logs.

> **Important**: Never claim client-side validation equals server authority. Until step 4 is completed, treat `firestore.rules` as hardened client-transition protection only.
