/**
 * Backend-enforced Role-Based Access Control (RBAC) for Rema Digital Games.
 *
 * Canonical 6 roles (aligned with Phase 3 & architecture docs):
 *   - SUPER_ADMIN
 *   - ADMIN
 *   - GAME_CURATOR
 *   - CULTURAL_REVIEWER
 *   - MODERATOR
 *   - PLAYER
 *
 * Security invariants:
 *   - Deny by default (fail closed) on missing auth context or unknown roles.
 *   - No hardcoded admin emails, UIDs, or fabricated reviewer accounts.
 *   - Cultural submissions ALWAYS start SUBMITTED / UNVERIFIED and can only be
 *     moved to APPROVED_DOCUMENTED by a human-appointed CULTURAL_REVIEWER
 *     (or SUPER_ADMIN with explicit audit reason).
 *   - Granting/revoking elevated roles requires SUPER_ADMIN privilege.
 */

export const ROLES = Object.freeze({
  SUPER_ADMIN: "SUPER_ADMIN",
  ADMIN: "ADMIN",
  GAME_CURATOR: "GAME_CURATOR",
  CULTURAL_REVIEWER: "CULTURAL_REVIEWER",
  MODERATOR: "MODERATOR",
  PLAYER: "PLAYER",
});

export const ALL_ROLES = Object.freeze(Object.values(ROLES));

export const PERMISSIONS = Object.freeze({
  CATALOGUE_READ: "catalogue:read",
  CATALOGUE_CURATE: "catalogue:curate",
  CATALOGUE_WRITE: "catalogue:write",
  PROFILE_SELF_WRITE: "profile:self:write",
  MATCH_PLAY: "match:play",
  SUBMISSION_CREATE: "submission:create",
  SUBMISSION_REVIEW: "submission:review",
  SUBMISSION_APPROVE_DOCUMENTED: "submission:approve_documented",
  MODERATION_READ: "moderation:read",
  MODERATION_RESOLVE: "moderation:resolve",
  AUDIT_READ: "audit:read",
  USER_SUSPEND: "user:suspend",
  ROLE_MANAGE: "role:manage",
  REVIEWER_APPOINT: "reviewer:appoint",
});

const ROLE_PERMISSION_MAP = Object.freeze({
  [ROLES.PLAYER]: Object.freeze([
    PERMISSIONS.CATALOGUE_READ,
    PERMISSIONS.PROFILE_SELF_WRITE,
    PERMISSIONS.MATCH_PLAY,
  ]),
  [ROLES.GAME_CURATOR]: Object.freeze([
    PERMISSIONS.CATALOGUE_READ,
    PERMISSIONS.CATALOGUE_CURATE,
    PERMISSIONS.PROFILE_SELF_WRITE,
    PERMISSIONS.MATCH_PLAY,
    PERMISSIONS.SUBMISSION_CREATE,
  ]),
  [ROLES.CULTURAL_REVIEWER]: Object.freeze([
    PERMISSIONS.CATALOGUE_READ,
    PERMISSIONS.PROFILE_SELF_WRITE,
    PERMISSIONS.MATCH_PLAY,
    PERMISSIONS.SUBMISSION_CREATE,
    PERMISSIONS.SUBMISSION_REVIEW,
    PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED,
  ]),
  [ROLES.MODERATOR]: Object.freeze([
    PERMISSIONS.CATALOGUE_READ,
    PERMISSIONS.PROFILE_SELF_WRITE,
    PERMISSIONS.MATCH_PLAY,
    PERMISSIONS.MODERATION_READ,
    PERMISSIONS.MODERATION_RESOLVE,
    PERMISSIONS.USER_SUSPEND,
  ]),
  [ROLES.ADMIN]: Object.freeze([
    PERMISSIONS.CATALOGUE_READ,
    PERMISSIONS.CATALOGUE_CURATE,
    PERMISSIONS.CATALOGUE_WRITE,
    PERMISSIONS.PROFILE_SELF_WRITE,
    PERMISSIONS.MATCH_PLAY,
    PERMISSIONS.SUBMISSION_CREATE,
    PERMISSIONS.MODERATION_READ,
    PERMISSIONS.MODERATION_RESOLVE,
    PERMISSIONS.USER_SUSPEND,
    PERMISSIONS.AUDIT_READ,
  ]),
  [ROLES.SUPER_ADMIN]: Object.freeze(Object.values(PERMISSIONS)),
});

export class AuthError extends Error {
  /**
   * @param {number} statusCode
   * @param {string} code
   * @param {string} message
   */
  constructor(statusCode, code, message) {
    super(message);
    this.name = "AuthError";
    this.statusCode = statusCode;
    this.code = code;
  }
}

/**
 * Normalizes a role list to unique valid role strings only.
 * Unknown or malformed entries are dropped (fail closed).
 * @param {unknown} roles
 * @returns {string[]}
 */
export function normalizeRoles(roles) {
  if (!Array.isArray(roles)) return [];
  const valid = new Set(ALL_ROLES);
  const out = new Set();
  for (const r of roles) {
    if (typeof r === "string" && valid.has(r)) {
      out.add(r);
    }
  }
  return Array.from(out);
}

/**
 * Computes effective permission set for an actor's roles.
 * @param {unknown} roles
 * @returns {Set<string>}
 */
export function getPermissionsForRoles(roles) {
  const perms = new Set();
  for (const role of normalizeRoles(roles)) {
    for (const perm of ROLE_PERMISSION_MAP[role] ?? []) {
      perms.add(perm);
    }
  }
  return perms;
}

/**
 * Checks whether an actor holds a given role.
 */
export function hasRole(actor, role) {
  if (!actor?.userId || actor.status === "suspended" || actor.status === "deleted") {
    return false;
  }
  return normalizeRoles(actor.roles).includes(role);
}

/**
 * Checks whether an actor holds a given permission.
 */
export function hasPermission(actor, permission) {
  if (!actor?.userId || actor.status === "suspended" || actor.status === "deleted") {
    return false;
  }
  return getPermissionsForRoles(actor.roles).has(permission);
}

/**
 * Requires an authenticated, active user context.
 */
export function requireAuth(actor) {
  if (!actor || !actor.userId || !actor.authProviderUid) {
    throw new AuthError(401, "UNAUTHENTICATED", "Authentication is required.");
  }
  if (actor.status === "suspended" || actor.status === "deleted") {
    throw new AuthError(403, "ACCOUNT_INACTIVE", "Account is not active.");
  }
  return actor;
}

/**
 * Requires at least one of the listed roles.
 */
export function requireAnyRole(actor, allowedRoles) {
  requireAuth(actor);
  const actorRoles = new Set(normalizeRoles(actor.roles));
  const allowed = Array.isArray(allowedRoles) ? allowedRoles : [allowedRoles];
  if (!allowed.some((role) => actorRoles.has(role))) {
    throw new AuthError(403, "FORBIDDEN_ROLE", "Insufficient role privileges.");
  }
  return actor;
}

/**
 * Requires a specific permission (fail closed).
 */
export function requirePermission(actor, permission) {
  requireAuth(actor);
  if (!hasPermission(actor, permission)) {
    throw new AuthError(403, "FORBIDDEN", `Missing required permission: ${permission}`);
  }
  return actor;
}

/**
 * Validates that a cultural submission state transition is human-led and allowed.
 */
export function assertCanReviewSubmission({
  actor,
  submissionOwnerUserId,
  decision,
  notes,
}) {
  requirePermission(actor, PERMISSIONS.SUBMISSION_REVIEW);
  if (!submissionOwnerUserId) {
    throw new AuthError(400, "INVALID_SUBMISSION", "Submission owner is required.");
  }
  if (actor.userId === submissionOwnerUserId) {
    throw new AuthError(
      403,
      "SELF_REVIEW_FORBIDDEN",
      "Curators cannot review or approve their own cultural submissions."
    );
  }
  if (decision === "APPROVE_DOCUMENTED") {
    requirePermission(actor, PERMISSIONS.SUBMISSION_APPROVE_DOCUMENTED);
  }
  const allowedDecisions = new Set([
    "START_REVIEW",
    "REQUEST_CHANGES",
    "APPROVE_DOCUMENTED",
    "REJECT",
  ]);
  if (!allowedDecisions.has(decision)) {
    throw new AuthError(400, "INVALID_DECISION", `Unsupported review decision: ${decision}`);
  }
  if (typeof notes !== "string" || notes.trim().length < 10) {
    throw new AuthError(
      400,
      "REVIEW_NOTES_REQUIRED",
      "Human review decisions require explanatory notes (at least 10 characters)."
    );
  }
}

/**
 * Authorizes granting or revoking an RBAC role. Only SUPER_ADMIN can modify roles.
 */
export function assertCanManageRole({ actor, targetUserId, roleCode, reason }) {
  requirePermission(actor, PERMISSIONS.ROLE_MANAGE);
  if (!ALL_ROLES.includes(roleCode)) {
    throw new AuthError(400, "INVALID_ROLE", `Unknown role code: ${roleCode}`);
  }
  if (!targetUserId) {
    throw new AuthError(400, "INVALID_TARGET", "Target userId is required.");
  }
  if (typeof reason !== "string" || reason.trim().length < 8) {
    throw new AuthError(
      400,
      "REASON_REQUIRED",
      "An audit reason (at least 8 characters) is required for role changes."
    );
  }
}
