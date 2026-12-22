import test from "node:test";
import assert from "node:assert/strict";
import { createFirebaseTokenVerifier, extractBearerToken } from "../auth/tokenVerifier.mjs";
import { ROLES, AuthError } from "../auth/rbac.mjs";
import { createUserRepository, UniqueConstraintError } from "../db/repositories/userRepository.mjs";
import {
  computeProfileCompletion,
  deriveDefaultUsername,
  validateProfilePatch,
  validateUsername,
} from "./profileValidation.mjs";
import { createIdentityService, withTransientRetry } from "./identityService.mjs";
import { createIdentityRouteHandler } from "./identityRoutes.mjs";

const VALID_TOKEN = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.valid_payload_segment.sig12345";

function createInMemoryIdentityDb() {
  const usersByUid = new Map();
  const usersById = new Map();
  const rolesByUserId = new Map();
  const profilesByUserId = new Map();
  const auditEntries = [];
  let seq = 1;

  function makeUserRow(id) {
    return usersById.get(id);
  }

  async function query(sql, params = []) {
    const s = sql.trim();

    if (s.startsWith("INSERT INTO users")) {
      const [uid, email, emailVerified, providerType] = params;
      let row = usersByUid.get(uid);
      if (!row) {
        const id = `user-${seq++}`;
        row = {
          id,
          auth_provider: "firebase",
          auth_provider_uid: uid,
          email,
          email_verified: Boolean(emailVerified),
          status: "active",
          auth_provider_type: providerType,
          created_at: "2026-12-22T00:00:00Z",
          updated_at: "2026-12-22T00:00:00Z",
        };
        usersByUid.set(uid, row);
        usersById.set(id, row);
        rolesByUserId.set(id, new Set());
      } else {
        row.email = email ?? row.email;
        row.email_verified = Boolean(emailVerified);
        if (providerType && providerType !== "unknown") {
          row.auth_provider_type = providerType;
        }
        row.updated_at = "2026-12-22T00:01:00Z";
      }
      return { rows: [{ ...row }] };
    }

    if (s.startsWith("INSERT INTO user_roles")) {
      const [userId, roleCode] = params;
      const set = rolesByUserId.get(userId) ?? new Set();
      set.add(roleCode);
      rolesByUserId.set(userId, set);
      return { rows: [] };
    }

    if (s.startsWith("SELECT role_code FROM user_roles")) {
      const [userId] = params;
      const list = Array.from(rolesByUserId.get(userId) ?? []).sort();
      return { rows: list.map((role_code) => ({ role_code })) };
    }

    if (s.startsWith("INSERT INTO profiles")) {
      const [userId, username, displayName] = params;
      if (!profilesByUserId.has(userId)) {
        profilesByUserId.set(userId, {
          user_id: userId,
          username,
          display_name: displayName,
          avatar_key: "mukwa_default",
          country_code: null,
          preferred_language: "en",
          bio: null,
          onboarding_completed: false,
          favourite_categories: [],
          gameplay_preferences: {},
          profile_completed_at: null,
          username_updated_at: null,
          created_at: "2026-12-22T00:00:00Z",
          updated_at: "2026-12-22T00:00:00Z",
        });
      }
      return { rows: [] };
    }

    if (s.includes("FROM profiles") && s.startsWith("SELECT 1 AS taken")) {
      const lower = String(params[0]).toLowerCase();
      const excludeUserId = params.length > 1 ? params[1] : null;
      for (const [uId, prof] of profilesByUserId.entries()) {
        if (excludeUserId && uId === excludeUserId) continue;
        if (String(prof.username).toLowerCase() === lower) {
          return { rows: [{ taken: 1 }] };
        }
      }
      return { rows: [] };
    }

    if (s.includes("FROM profiles") && s.includes("WHERE user_id = $1")) {
      const prof = profilesByUserId.get(params[0]);
      return { rows: prof ? [{ ...prof }] : [] };
    }

    if (s.startsWith("UPDATE profiles")) {
      const userId = params[0];
      const prof = profilesByUserId.get(userId);
      if (!prof) return { rows: [] };
      const setClause = s.split("SET")[1].split("WHERE")[0];
      const assignments = setClause.split(",").map((part) => part.trim());
      for (const expr of assignments) {
        const match = expr.match(/^([a-z_]+)\s*=\s*\$(\d+)(::[a-z\[\]]+)?$/);
        if (!match) continue;
        const [, col, idxStr, cast] = match;
        const raw = params[Number(idxStr) - 1];
        if (col === "username") {
          for (const [otherId, otherProf] of profilesByUserId.entries()) {
            if (otherId !== userId && String(otherProf.username).toLowerCase() === String(raw).toLowerCase()) {
              const dup = new Error("duplicate key value violates unique constraint");
              dup.code = "23505";
              throw dup;
            }
          }
        }
        prof[col] = cast === "::jsonb" ? JSON.parse(raw) : raw;
      }
      if (s.includes("username_updated_at = NOW()")) {
        prof.username_updated_at = "2026-12-22T00:05:00Z";
      }
      if (s.includes("profile_completed_at = COALESCE") && prof.onboarding_completed && !prof.profile_completed_at) {
        prof.profile_completed_at = "2026-12-22T00:05:00Z";
      }
      prof.updated_at = "2026-12-22T00:05:00Z";
      return { rows: [{ ...prof }] };
    }

    if (s.startsWith("SELECT u.id") && s.includes("WHERE u.auth_provider = 'firebase'")) {
      const row = usersByUid.get(params[0]);
      if (!row) return { rows: [] };
      return { rows: [{ ...row, roles: Array.from(rolesByUserId.get(row.id) ?? []).sort() }] };
    }

    return { rows: [] };
  }

  async function withTransaction(fn) {
    return fn({ query });
  }

  function seedRole(uid, roleCode) {
    const user = usersByUid.get(uid);
    if (!user) throw new Error(`Unknown user uid ${uid}`);
    rolesByUserId.get(user.id).add(roleCode);
  }

  function setStatus(uid, status) {
    const user = usersByUid.get(uid);
    if (user) user.status = status;
  }

  const auditRepo = {
    async record(entry) {
      auditEntries.push(entry);
      return { id: `audit-${auditEntries.length}`, ...entry };
    },
  };

  return { query, withTransaction, seedRole, setStatus, auditEntries, profilesByUserId, usersByUid, makeUserRow };
}

test("token verifier enforces Bearer format and maps expired, revoked, and disabled errors", async () => {
  assert.throws(() => extractBearerToken(null), { statusCode: 401, code: "MISSING_TOKEN" });
  assert.throws(() => extractBearerToken("Basic abc123"), { statusCode: 401, code: "MALFORMED_TOKEN" });
  assert.throws(() => extractBearerToken("Bearer short"), { statusCode: 401, code: "MALFORMED_TOKEN" });
  assert.equal(extractBearerToken(`Bearer ${VALID_TOKEN}`), VALID_TOKEN);

  const okVerifier = createFirebaseTokenVerifier({
    verifyIdToken: async (tok, checkRevoked) => {
      assert.equal(tok, VALID_TOKEN);
      assert.equal(checkRevoked, true);
      return {
        uid: "fb-uid-123",
        email: "Player@Example.COM ",
        email_verified: true,
        name: "Tinashe",
        firebase: { sign_in_provider: "password" },
      };
    },
  });
  const id = await okVerifier.verifyAuthorizationHeader(`Bearer ${VALID_TOKEN}`);
  assert.deepEqual(id, {
    uid: "fb-uid-123",
    email: "player@example.com",
    emailVerified: true,
    providerId: "password",
    displayName: "Tinashe",
  });

  for (const [errCode, statusCode, mappedCode] of [
    ["auth/id-token-expired", 401, "TOKEN_EXPIRED"],
    ["auth/id-token-revoked", 401, "TOKEN_REVOKED"],
    ["auth/user-disabled", 403, "ACCOUNT_DISABLED"],
    ["auth/argument-error", 401, "INVALID_TOKEN"],
  ]) {
    const failing = createFirebaseTokenVerifier({
      verifyIdToken: async () => {
        const e = new Error("sdk failure");
        e.code = errCode;
        throw e;
      },
    });
    await assert.rejects(
      () => failing.verifyAuthorizationHeader(`Bearer ${VALID_TOKEN}`),
      (err) => err instanceof AuthError && err.statusCode === statusCode && err.code === mappedCode
    );
  }
});

test("profile validation enforces username rules, reserved handles, and blocks mass-assignment", () => {
  assert.equal(validateUsername("  Tsoro_King99 ").valid, true);
  assert.equal(validateUsername("  Tsoro_King99 ").normalized, "tsoro_king99");
  assert.equal(validateUsername("ab").valid, false);
  assert.equal(validateUsername("bad-handle!").valid, false);
  assert.equal(validateUsername("admin").valid, false);
  assert.equal(validateUsername("rema_admin").valid, false);

  const fallback = deriveDefaultUsername("FirebaseUID-ABC-123");
  assert.match(fallback, /^rema_[a-z0-9]+$/);
  assert.equal(fallback.includes("@"), false);

  for (const forbidden of [
    { roles: ["SUPER_ADMIN"] },
    { role: "ADMIN" },
    { uid: "spoofed" },
    { userId: "spoofed" },
    { emailVerified: true },
    { status: "active" },
  ]) {
    assert.throws(
      () => validateProfilePatch(forbidden),
      (err) => err instanceof AuthError && err.statusCode === 403 && err.code === "FORBIDDEN_FIELD_MUTATION"
    );
  }

  const valid = validateProfilePatch({
    username: "  Chipo_ZW ",
    displayName: " Chipo Moyo ",
    avatarKey: "mbira_thumb",
    countryCode: "zw",
    preferredLanguage: "sn",
    bio: "Traditional strategy fan.",
    favouriteCategories: ["mancala_counting", "mancala_counting", "alignment_mill"],
    gameplayPreferences: { soundEnabled: false, preferredDifficulty: "grandmaster", hacked: true },
  });
  assert.equal(valid.username, "chipo_zw");
  assert.equal(valid.countryCode, "ZW");
  assert.deepEqual(valid.favouriteCategories, ["mancala_counting", "alignment_mill"]);
  assert.deepEqual(valid.gameplayPreferences, { soundEnabled: false, preferredDifficulty: "GRANDMASTER" });

  assert.throws(
    () => validateProfilePatch({ favouriteCategories: ["nonexistent_cat"] }),
    { statusCode: 400, code: "VALIDATION_ERROR" }
  );
  assert.throws(
    () => validateProfilePatch({ avatarKey: "hacked_avatar" }),
    { statusCode: 400, code: "VALIDATION_ERROR" }
  );
});

test("identity sync is idempotent, creates one profile, preserves elevated roles, and rejects inactive users", async () => {
  const db = createInMemoryIdentityDb();
  const userRepo = createUserRepository(db);
  const verifier = createFirebaseTokenVerifier({
    verifyIdToken: async (tok) => {
      if (tok === VALID_TOKEN) {
        return {
          uid: "fb-alice",
          email: "alice@example.com",
          email_verified: false,
          name: "Alice",
          firebase: { sign_in_provider: "google.com" },
        };
      }
      return {
        uid: "fb-bob",
        email: "bob@example.com",
        email_verified: true,
        name: "Bob",
        firebase: { sign_in_provider: "password" },
      };
    },
  });
  const service = createIdentityService({ db, userRepo, auditRepo: db.auditRepo, tokenVerifier: verifier });

  const first = await service.syncAuthenticatedUser(`Bearer ${VALID_TOKEN}`);
  assert.equal(first.user.authProviderUid, "fb-alice");
  assert.deepEqual(first.roles, [ROLES.PLAYER]);
  assert.equal(first.profile.displayName, "Alice");
  assert.equal(db.usersByUid.size, 1);
  assert.equal(db.profilesByUserId.size, 1);

  // Grant elevated role then re-sync: elevated role must be preserved and profile not reset
  db.seedRole("fb-alice", ROLES.GAME_CURATOR);
  const actorAlice = (await service.authenticateHeader(`Bearer ${VALID_TOKEN}`)).actor;
  await service.updateMyProfile(actorAlice, { username: "alice_tactics", countryCode: "ZW" });

  const second = await service.syncAuthenticatedUser(`Bearer ${VALID_TOKEN}`);
  assert.equal(db.usersByUid.size, 1);
  assert.equal(db.profilesByUserId.size, 1);
  assert.deepEqual(second.roles, [ROLES.GAME_CURATOR, ROLES.PLAYER]);
  assert.equal(second.profile.username, "alice_tactics");

  // Case-insensitive username collision returns 409
  const bobToken = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.bob_payload_segment.sig98765";
  const bobAuth = await service.authenticateHeader(`Bearer ${bobToken}`);
  await assert.rejects(
    () => service.updateMyProfile(bobAuth.actor, { username: "ALICE_TACTICS" }),
    (err) => err instanceof AuthError && err.statusCode === 409 && err.code === "USERNAME_TAKEN"
  );

  // Self availability check allows Alice to keep her own username
  const selfCheck = await service.checkUsernameAvailability("alice_tactics", actorAlice.userId);
  assert.equal(selfCheck.available, true);
  const otherCheck = await service.checkUsernameAvailability("ALICE_TACTICS", bobAuth.actor.userId);
  assert.equal(otherCheck.available, false);

  // Suspended account rejected fail-closed
  db.setStatus("fb-alice", "suspended");
  await assert.rejects(
    () => service.getCurrentUser(`Bearer ${VALID_TOKEN}`),
    (err) => err instanceof AuthError && err.statusCode === 403 && err.code === "ACCOUNT_INACTIVE"
  );
});

test("userRepository wraps race-condition 23505 unique errors into UniqueConstraintError", async () => {
  const racingDb = {
    async query(sql) {
      if (sql.includes("SELECT 1 AS taken")) return { rows: [] };
      if (sql.includes("UPDATE profiles")) {
        const err = new Error("duplicate key");
        err.code = "23505";
        throw err;
      }
      return { rows: [] };
    },
  };
  const repo = createUserRepository(racingDb);
  await assert.rejects(
    () => repo.updateProfile("u-1", { username: "taken_race" }),
    (err) => err instanceof UniqueConstraintError && err.code === "23505"
  );
});

test("withTransientRetry recovers from transient errors and does not retry permanent ones", async () => {
  let attempts = 0;
  const result = await withTransientRetry(
    async () => {
      attempts += 1;
      if (attempts < 3) {
        const err = new Error("deadlock");
        err.code = "40P01";
        throw err;
      }
      return "ok";
    },
    { retries: 2, baseDelayMs: 1 }
  );
  assert.equal(result, "ok");
  assert.equal(attempts, 3);

  let permanentAttempts = 0;
  await assert.rejects(
    () =>
      withTransientRetry(
        async () => {
          permanentAttempts += 1;
          const err = new Error("constraint");
          err.code = "23505";
          throw err;
        },
        { retries: 2, baseDelayMs: 1 }
      ),
    /constraint/
  );
  assert.equal(permanentAttempts, 1);
});

test("identity HTTP route handler returns accurate status codes and supports optional onboarding", async () => {
  const db = createInMemoryIdentityDb();
  const userRepo = createUserRepository(db);
  const verifier = createFirebaseTokenVerifier({
    verifyIdToken: async (tok) => {
      if (tok !== VALID_TOKEN) {
        const e = new Error("bad token");
        e.code = "auth/id-token-expired";
        throw e;
      }
      return {
        uid: "fb-route-user",
        email: "route@example.com",
        email_verified: true,
        name: "Rudo",
        firebase: { sign_in_provider: "password" },
      };
    },
  });
  const service = createIdentityService({ db, userRepo, auditRepo: db.auditRepo, tokenVerifier: verifier });
  const handler = createIdentityRouteHandler({
    identityService: service,
    reviewerRepo: {
      async grantRole() {
        throw new AuthError(403, "FORBIDDEN", "Missing required role.");
      },
    },
    logger: { error() {} },
  });

  // Unauthenticated /v1/auth/sync -> 401
  const noAuth = await handler.handle({ method: "POST", path: "/v1/auth/sync", headers: {} });
  assert.equal(noAuth.status, 401);

  // Sync with spoofed body uid/roles -> ignores body, returns verified PLAYER
  const synced = await handler.handle({
    method: "POST",
    path: "/v1/auth/sync",
    headers: { authorization: `Bearer ${VALID_TOKEN}` },
    body: { uid: "evil-uid", roles: ["SUPER_ADMIN"] },
  });
  assert.equal(synced.status, 200);
  assert.equal(synced.body.user.authProviderUid, "fb-route-user");
  assert.deepEqual(synced.body.roles, [ROLES.PLAYER]);

  // Complete onboarding while skipping optional fields -> 200
  const onboarded = await handler.handle({
    method: "POST",
    path: "/v1/me/onboarding",
    headers: { authorization: `Bearer ${VALID_TOKEN}` },
    body: { preferredLanguage: "nd" },
  });
  assert.equal(onboarded.status, 200);
  assert.equal(onboarded.body.profile.onboardingCompleted, true);
  assert.equal(onboarded.body.profile.preferredLanguage, "nd");

  // Full profile completion -> 100%
  const fullUpdate = await handler.handle({
    method: "PATCH",
    path: "/v1/me/profile",
    headers: { authorization: `Bearer ${VALID_TOKEN}` },
    body: {
      username: "rudo_plays",
      displayName: "Rudo",
      countryCode: "ZW",
      preferredLanguage: "sn",
      avatarKey: "baobab_crown",
      favouriteCategories: ["mancala_counting", "strategy_board"],
    },
  });
  assert.equal(fullUpdate.status, 200);
  assert.equal(fullUpdate.body.completion.percent, 100);
  assert.equal(fullUpdate.body.completion.isComplete, true);
  assert.equal(computeProfileCompletion(fullUpdate.body.profile).isComplete, true);

  // Forbidden field in PATCH -> 403
  const massAssign = await handler.handle({
    method: "PATCH",
    path: "/v1/me/profile",
    headers: { authorization: `Bearer ${VALID_TOKEN}` },
    body: { roles: ["SUPER_ADMIN"] },
  });
  assert.equal(massAssign.status, 403);

  // Availability check -> 200
  const avail = await handler.handle({
    method: "GET",
    path: "/v1/profiles/username-availability",
    query: { username: "rudo_plays" },
    headers: {},
  });
  assert.equal(avail.status, 200);
  assert.equal(avail.body.available, false);

  // Non-super-admin role grant -> 403
  const roleRes = await handler.handle({
    method: "POST",
    path: "/v1/admin/users/user-1/roles",
    headers: { authorization: `Bearer ${VALID_TOKEN}` },
    body: { roleCode: "ADMIN", reason: "Trying escalation." },
  });
  assert.equal(roleRes.status, 403);

  // Unknown path -> 404
  const missing = await handler.handle({ method: "GET", path: "/v1/unknown", headers: {} });
  assert.equal(missing.status, 404);
});
