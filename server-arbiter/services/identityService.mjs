import { AuthError, requireAuth, requirePermission, PERMISSIONS } from "../auth/rbac.mjs";
import { UniqueConstraintError } from "../db/repositories/userRepository.mjs";
import {
  computeProfileCompletion,
  validateProfilePatch,
  validateUsername,
} from "./profileValidation.mjs";

/**
 * Identity synchronization & player profile domain service.
 *
 * Enforces:
 *   Firebase Auth ID Token -> Server Verification -> Idempotent PostgreSQL User/Profile/PLAYER Sync.
 *   Never trusts client-supplied UIDs or self-assigned roles.
 */

const TRANSIENT_PG_CODES = new Set(["40001", "40P01", "53300", "57P03", "ECONNRESET", "ETIMEDOUT"]);

/**
 * Retries transient database/network errors with bounded exponential backoff.
 * @template T
 * @param {() => Promise<T>} fn
 * @param {{ retries?: number, baseDelayMs?: number }} [opts]
 * @returns {Promise<T>}
 */
export async function withTransientRetry(fn, { retries = 2, baseDelayMs = 20 } = {}) {
  let attempt = 0;
  while (true) {
    try {
      return await fn();
    } catch (err) {
      const code = String(err?.code ?? "");
      const isTransient = TRANSIENT_PG_CODES.has(code);
      if (!isTransient || attempt >= retries) {
        throw err;
      }
      attempt += 1;
      const waitMs = baseDelayMs * 2 ** (attempt - 1);
      await new Promise((resolve) => setTimeout(resolve, waitMs));
    }
  }
}

function serializeProfile(profile) {
  if (!profile) return null;
  return {
    userId: profile.user_id,
    username: profile.username,
    displayName: profile.display_name,
    avatarKey: profile.avatar_key,
    countryCode: profile.country_code,
    preferredLanguage: profile.preferred_language,
    bio: profile.bio,
    onboardingCompleted: Boolean(profile.onboarding_completed),
    favouriteCategories: profile.favourite_categories ?? [],
    gameplayPreferences: profile.gameplay_preferences ?? {},
    profileCompletedAt: profile.profile_completed_at ?? null,
    usernameUpdatedAt: profile.username_updated_at ?? null,
    createdAt: profile.created_at ?? null,
    updatedAt: profile.updated_at ?? null,
  };
}

function serializeUserContext(record, profileOverride = null) {
  const profile = profileOverride ?? record.profile ?? null;
  const serializedProfile = serializeProfile(profile);
  return {
    user: {
      id: record.id,
      authProviderUid: record.auth_provider_uid,
      email: record.email ?? null,
      emailVerified: Boolean(record.email_verified),
      authProviderType: record.auth_provider_type ?? "unknown",
      status: record.status ?? "active",
      createdAt: record.created_at ?? null,
    },
    roles: record.roles ?? [],
    profile: serializedProfile,
    completion: computeProfileCompletion(profile),
  };
}

/**
 * Creates the Phase 3 identity synchronization & profile service.
 */
export function createIdentityService({
  db,
  userRepo,
  auditRepo,
  tokenVerifier,
}) {
  if (!db || !userRepo || !tokenVerifier) {
    throw new Error("db, userRepo, and tokenVerifier are required.");
  }

  /**
   * Verifies a Bearer ID token and returns the synchronized actor record.
   * Rejects suspended/deleted accounts fail-closed.
   */
  async function authenticateHeader(authorizationHeader) {
    const verified = await tokenVerifier.verifyAuthorizationHeader(authorizationHeader);
    const synced = await withTransientRetry(() =>
      userRepo.upsertFirebaseUser({
        authProviderUid: verified.uid,
        email: verified.email,
        emailVerified: verified.emailVerified,
        providerId: verified.providerId,
        displayName: verified.displayName,
      })
    );

    if (synced.status === "suspended" || synced.status === "deleted") {
      throw new AuthError(403, "ACCOUNT_INACTIVE", "This account is not active.");
    }

    return {
      verified,
      actor: {
        userId: synced.id,
        authProviderUid: synced.auth_provider_uid,
        email: synced.email,
        emailVerified: synced.email_verified,
        status: synced.status,
        roles: synced.roles,
      },
      record: synced,
    };
  }

  /**
   * Idempotent auth sync endpoint handler.
   * Explicitly ignores any client-provided UID or role claims.
   */
  async function syncAuthenticatedUser(authorizationHeader) {
    const { record } = await authenticateHeader(authorizationHeader);
    return serializeUserContext(record);
  }

  /**
   * Returns current authenticated user, profile, roles, and completion score.
   */
  async function getCurrentUser(authorizationHeader) {
    const { record } = await authenticateHeader(authorizationHeader);
    return serializeUserContext(record);
  }

  /**
   * Validates and checks username availability (case-insensitive).
   */
  async function checkUsernameAvailability(rawUsername, excludeUserId = null) {
    const check = validateUsername(rawUsername);
    if (!check.valid) {
      return {
        username: check.normalized,
        available: false,
        reason: check.reason,
      };
    }
    const available = await userRepo.isUsernameAvailable(check.normalized, excludeUserId);
    return {
      username: check.normalized,
      available,
      reason: available ? null : "That username is already taken.",
    };
  }

  /**
   * Updates the authenticated player's own profile with strict mass-assignment
   * protection, username uniqueness check, and audit trail.
   */
  async function updateMyProfile(actor, rawPayload) {
    requireAuth(actor);
    requirePermission(actor, PERMISSIONS.PROFILE_SELF_WRITE);
    const patch = validateProfilePatch(rawPayload);

    try {
      const updated = await withTransientRetry(() =>
        db.withTransaction(async (tx) => {
          const profile = await userRepo.updateProfile(actor.userId, patch, tx);
          if (auditRepo?.record) {
            await auditRepo.record(
              {
                actorUserId: actor.userId,
                actorRole: actor.roles?.[0] ?? "PLAYER",
                action: "PROFILE_UPDATED",
                entityType: "profile",
                entityId: actor.userId,
                metadata: { updatedFields: Object.keys(patch) },
              },
              tx
            );
          }
          return profile;
        })
      );

      return {
        profile: serializeProfile(updated),
        completion: computeProfileCompletion(updated),
      };
    } catch (err) {
      if (err instanceof UniqueConstraintError || err?.code === "23505") {
        throw new AuthError(409, "USERNAME_TAKEN", "That username is already taken.");
      }
      throw err;
    }
  }

  /**
   * Marks optional Rema profile onboarding completed while applying any
   * provided fields. Players may skip any optional fields.
   */
  async function completeOnboarding(actor, rawPayload = {}) {
    return updateMyProfile(actor, {
      ...rawPayload,
      onboardingCompleted: true,
    });
  }

  return Object.freeze({
    authenticateHeader,
    syncAuthenticatedUser,
    getCurrentUser,
    checkUsernameAvailability,
    updateMyProfile,
    completeOnboarding,
  });
}
