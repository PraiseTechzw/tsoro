import test from "node:test";
import assert from "node:assert/strict";
import {
  ALL_ROLES,
  AuthError,
  assertCanManageRole,
  assertCanReviewSubmission,
  hasPermission,
  hasRole,
  normalizeRoles,
  PERMISSIONS,
  requireAnyRole,
  requireAuth,
  requirePermission,
  ROLES,
} from "./rbac.mjs";

const player = { userId: "u-player", authProviderUid: "fb-1", status: "active", roles: [ROLES.PLAYER] };
const gameCurator = {
  userId: "u-curator",
  authProviderUid: "fb-2",
  status: "active",
  roles: [ROLES.PLAYER, ROLES.GAME_CURATOR],
};
const reviewer = {
  userId: "u-rev",
  authProviderUid: "fb-3",
  status: "active",
  roles: [ROLES.PLAYER, ROLES.CULTURAL_REVIEWER],
};
const moderator = {
  userId: "u-mod",
  authProviderUid: "fb-4",
  status: "active",
  roles: [ROLES.PLAYER, ROLES.MODERATOR],
};
const admin = {
  userId: "u-admin",
  authProviderUid: "fb-5",
  status: "active",
  roles: [ROLES.PLAYER, ROLES.ADMIN],
};
const superAdmin = {
  userId: "u-super",
  authProviderUid: "fb-6",
  status: "active",
  roles: [ROLES.SUPER_ADMIN],
};

test("defines exact six Rema RBAC roles and strips unknown/legacy entries", () => {
  assert.deepEqual(ALL_ROLES, [
    "SUPER_ADMIN",
    "ADMIN",
    "GAME_CURATOR",
    "CULTURAL_REVIEWER",
    "MODERATOR",
    "PLAYER",
  ]);
  assert.deepEqual(
    normalizeRoles(["PLAYER", "CONTRIBUTOR", "ROOT_GOD", 123, "PLAYER", null]),
    ["PLAYER"]
  );
});

test("fails closed for unauthenticated or suspended actors", () => {
  assert.throws(
    () => requireAuth(null),
    (err) => err instanceof AuthError && err.statusCode === 401
  );
  assert.throws(
    () => requireAuth({ userId: "u-1", authProviderUid: "fb-x", status: "suspended", roles: [ROLES.SUPER_ADMIN] }),
    (err) => err instanceof AuthError && err.statusCode === 403
  );
  assert.equal(
    hasRole({ userId: "u-1", status: "suspended", roles: [ROLES.ADMIN] }, ROLES.ADMIN),
    false
  );
  assert.equal(
    hasPermission({ userId: "u-1", status: "deleted", roles: [ROLES.SUPER_ADMIN] }, PERMISSIONS.ROLE_MANAGE),
    false
  );
});

test("enforces strict least-privilege permission matrix across all six roles", () => {
  // PLAYER cannot submit, curate, review, moderate, or manage roles
  assert.equal(hasPermission(player, PERMISSIONS.MATCH_PLAY), true);
  assert.equal(hasPermission(player, PERMISSIONS.SUBMISSION_CREATE), false);
  assert.equal(hasPermission(player, PERMISSIONS.CATALOGUE_CURATE), false);
  assert.equal(hasPermission(player, PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED), false);
  assert.throws(() => requirePermission(player, PERMISSIONS.MODERATION_RESOLVE), { statusCode: 403 });

  // GAME_CURATOR can submit & curate drafts but cannot approve cultural records or manage roles
  assert.equal(hasPermission(gameCurator, PERMISSIONS.SUBMISSION_CREATE), true);
  assert.equal(hasPermission(gameCurator, PERMISSIONS.CATALOGUE_CURATE), true);
  assert.equal(hasPermission(gameCurator, PERMISSIONS.SUBMISSION_REVIEW), false);
  assert.equal(hasPermission(gameCurator, PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED), false);
  assert.equal(hasPermission(gameCurator, PERMISSIONS.ROLE_MANAGE), false);

  // MODERATOR resolves reports but cannot approve cultural records or manage roles
  assert.equal(hasPermission(moderator, PERMISSIONS.MODERATION_RESOLVE), true);
  assert.equal(hasPermission(moderator, PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED), false);
  assert.equal(hasPermission(moderator, PERMISSIONS.ROLE_MANAGE), false);

  // ADMIN manages catalogue and reads audits but cannot assign privileged roles or auto-approve cultural records
  assert.equal(hasPermission(admin, PERMISSIONS.CATALOGUE_WRITE), true);
  assert.equal(hasPermission(admin, PERMISSIONS.AUDIT_READ), true);
  assert.equal(hasPermission(admin, PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED), false);
  assert.equal(hasPermission(admin, PERMISSIONS.ROLE_MANAGE), false);

  // SUPER_ADMIN holds role management
  assert.equal(hasPermission(superAdmin, PERMISSIONS.ROLE_MANAGE), true);
  assert.doesNotThrow(() => requireAnyRole(admin, [ROLES.ADMIN, ROLES.SUPER_ADMIN]));
  assert.throws(() => requireAnyRole(gameCurator, [ROLES.ADMIN, ROLES.SUPER_ADMIN]), { statusCode: 403 });
});

test("cultural submission review forbids self-review, short notes, and non-reviewers", () => {
  // Non-reviewer rejected
  assert.throws(
    () =>
      assertCanReviewSubmission({
        actor: admin,
        submissionOwnerUserId: gameCurator.userId,
        decision: "APPROVE_DOCUMENTED",
        notes: "Reviewed with verified community citation.",
      }),
    { statusCode: 403 }
  );

  // Self-review forbidden even for CULTURAL_REVIEWER
  assert.throws(
    () =>
      assertCanReviewSubmission({
        actor: reviewer,
        submissionOwnerUserId: reviewer.userId,
        decision: "APPROVE_DOCUMENTED",
        notes: "Trying to approve my own submission.",
      }),
    (err) => err instanceof AuthError && err.code === "SELF_REVIEW_FORBIDDEN"
  );

  // Explanatory notes required
  assert.throws(
    () =>
      assertCanReviewSubmission({
        actor: reviewer,
        submissionOwnerUserId: gameCurator.userId,
        decision: "REQUEST_CHANGES",
        notes: "short",
      }),
    (err) => err instanceof AuthError && err.code === "REVIEW_NOTES_REQUIRED"
  );

  // Valid human reviewer approval passes
  assert.doesNotThrow(() =>
    assertCanReviewSubmission({
      actor: reviewer,
      submissionOwnerUserId: gameCurator.userId,
      decision: "APPROVE_DOCUMENTED",
      notes: "Confirmed rules against recorded interview with community elder.",
    })
  );
});

test("only SUPER_ADMIN with an audit reason can grant roles", () => {
  assert.throws(
    () =>
      assertCanManageRole({
        actor: admin,
        targetUserId: gameCurator.userId,
        roleCode: ROLES.CULTURAL_REVIEWER,
        reason: "Appointed by council.",
      }),
    { statusCode: 403 }
  );
  assert.throws(
    () =>
      assertCanManageRole({
        actor: superAdmin,
        targetUserId: gameCurator.userId,
        roleCode: ROLES.CULTURAL_REVIEWER,
        reason: "short",
      }),
    (err) => err instanceof AuthError && err.code === "REASON_REQUIRED"
  );
  assert.doesNotThrow(() =>
    assertCanManageRole({
      actor: superAdmin,
      targetUserId: gameCurator.userId,
      roleCode: ROLES.CULTURAL_REVIEWER,
      reason: "Human cultural practitioner appointed after verification.",
    })
  );
});
