import { ROLES } from "../../auth/rbac.mjs";
import { deriveDefaultUsername } from "../../services/profileValidation.mjs";

/**
 * Identity, player profile & RBAC user repository (parameterized SQL only).
 * Links Firebase Auth UIDs to PostgreSQL durable user/profile/role records.
 */

export class UniqueConstraintError extends Error {
  constructor(message, field = "unique") {
    super(message);
    this.name = "UniqueConstraintError";
    this.code = "23505";
    this.field = field;
  }
}

export function createUserRepository(db) {
  /**
   * Finds a user record along with assigned roles by Firebase Auth UID.
   */
  async function findByAuthUid(authProviderUid) {
    if (!authProviderUid || typeof authProviderUid !== "string") {
      return null;
    }
    const result = await db.query(
      `SELECT u.id, u.auth_provider, u.auth_provider_uid, u.email, u.email_verified, u.status,
              u.last_auth_sync_at, u.auth_provider_type, u.created_at, u.updated_at,
              COALESCE(array_agg(ur.role_code) FILTER (WHERE ur.role_code IS NOT NULL), '{}') AS roles
       FROM users u
       LEFT JOIN user_roles ur ON ur.user_id = u.id
       WHERE u.auth_provider = 'firebase' AND u.auth_provider_uid = $1
       GROUP BY u.id`,
      [authProviderUid]
    );
    return result.rows?.[0] ?? null;
  }

  /**
   * Loads the player profile row for a given internal user UUID.
   */
  async function getProfileByUserId(userId, tx = db) {
    if (!userId) return null;
    const result = await tx.query(
      `SELECT user_id, username, display_name, avatar_key, country_code,
              preferred_language, bio, onboarding_completed, favourite_categories,
              gameplay_preferences, profile_completed_at, username_updated_at,
              created_at, updated_at
       FROM profiles
       WHERE user_id = $1`,
      [userId]
    );
    return result.rows?.[0] ?? null;
  }

  /**
   * Checks whether a normalized username is available (case-insensitive).
   */
  async function isUsernameAvailable(normalizedUsername, excludeUserId = null, tx = db) {
    if (!normalizedUsername) return false;
    const params = [normalizedUsername.toLowerCase()];
    let whereSql = "lower(username) = $1";
    if (excludeUserId) {
      params.push(excludeUserId);
      whereSql += ` AND user_id <> $${params.length}`;
    }
    const result = await tx.query(
      `SELECT 1 AS taken FROM profiles WHERE ${whereSql} LIMIT 1`,
      params
    );
    return !(result.rows && result.rows.length > 0);
  }

  /**
   * Ensures a Firebase-authenticated user exists in PostgreSQL with default PLAYER role
   * and an initial profile row. Strictly idempotent; NEVER overwrites elevated roles.
   */
  async function upsertFirebaseUser({
    authProviderUid,
    email = null,
    emailVerified = false,
    providerId = "unknown",
    displayName = null,
  }) {
    if (!authProviderUid || typeof authProviderUid !== "string") {
      throw new Error("authProviderUid is required.");
    }

    return db.withTransaction(async (tx) => {
      const userRes = await tx.query(
        `INSERT INTO users (auth_provider, auth_provider_uid, email, email_verified, auth_provider_type, last_auth_sync_at)
         VALUES ('firebase', $1, $2, $3, $4, NOW())
         ON CONFLICT (auth_provider_uid) DO UPDATE
           SET email = COALESCE(EXCLUDED.email, users.email),
               email_verified = EXCLUDED.email_verified,
               auth_provider_type = COALESCE(NULLIF(EXCLUDED.auth_provider_type, 'unknown'), users.auth_provider_type),
               last_auth_sync_at = NOW(),
               updated_at = NOW()
         RETURNING id, auth_provider, auth_provider_uid, email, email_verified, status, auth_provider_type, created_at`,
        [authProviderUid, email, Boolean(emailVerified), providerId]
      );
      const user = userRes.rows[0];

      // Assign PLAYER role only if absent — never modifies or removes existing roles.
      await tx.query(
        `INSERT INTO user_roles (user_id, role_code, reason)
         VALUES ($1, $2, 'Default registration role')
         ON CONFLICT (user_id, role_code) DO NOTHING`,
        [user.id, ROLES.PLAYER]
      );

      // Ensure an initial profile row exists without overwriting user edits.
      const defaultUsername = deriveDefaultUsername(authProviderUid);
      const defaultDisplayName = (displayName || "Rema Player").slice(0, 48);
      await tx.query(
        `INSERT INTO profiles (user_id, username, display_name, avatar_key, preferred_language)
         VALUES ($1, $2, $3, 'mukwa_default', 'en')
         ON CONFLICT (user_id) DO NOTHING`,
        [user.id, defaultUsername, defaultDisplayName]
      );

      const rolesRes = await tx.query(
        `SELECT role_code FROM user_roles WHERE user_id = $1 ORDER BY role_code ASC`,
        [user.id]
      );
      const profile = await getProfileByUserId(user.id, tx);

      return {
        ...user,
        roles: (rolesRes.rows ?? []).map((r) => r.role_code),
        profile,
      };
    });
  }

  /**
   * Updates permitted profile columns safely, checking case-insensitive username uniqueness.
   */
  async function updateProfile(userId, patch, tx = db) {
    if (patch.username !== undefined) {
      const available = await isUsernameAvailable(patch.username, userId, tx);
      if (!available) {
        throw new UniqueConstraintError("That username is already taken.", "username");
      }
    }

    const sets = [];
    const params = [userId];
    const pushField = (column, value, cast = "") => {
      params.push(value);
      sets.push(`${column} = $${params.length}${cast}`);
    };

    if (patch.username !== undefined) {
      pushField("username", patch.username);
      sets.push("username_updated_at = NOW()");
    }
    if (patch.displayName !== undefined) pushField("display_name", patch.displayName);
    if (patch.avatarKey !== undefined) pushField("avatar_key", patch.avatarKey);
    if (patch.countryCode !== undefined) pushField("country_code", patch.countryCode);
    if (patch.preferredLanguage !== undefined) pushField("preferred_language", patch.preferredLanguage);
    if (patch.bio !== undefined) pushField("bio", patch.bio);
    if (patch.favouriteCategories !== undefined) {
      pushField("favourite_categories", patch.favouriteCategories, "::text[]");
    }
    if (patch.gameplayPreferences !== undefined) {
      pushField("gameplay_preferences", JSON.stringify(patch.gameplayPreferences), "::jsonb");
    }
    if (patch.onboardingCompleted !== undefined) {
      pushField("onboarding_completed", patch.onboardingCompleted);
      if (patch.onboardingCompleted) {
        sets.push("profile_completed_at = COALESCE(profile_completed_at, NOW())");
      }
    }

    if (sets.length === 0) {
      return getProfileByUserId(userId, tx);
    }

    sets.push("updated_at = NOW()");
    try {
      const result = await tx.query(
        `UPDATE profiles
         SET ${sets.join(", ")}
         WHERE user_id = $1
         RETURNING user_id, username, display_name, avatar_key, country_code,
                   preferred_language, bio, onboarding_completed, favourite_categories,
                   gameplay_preferences, profile_completed_at, username_updated_at,
                   created_at, updated_at`,
        params
      );
      return result.rows?.[0] ?? null;
    } catch (err) {
      if (err?.code === "23505") {
        throw new UniqueConstraintError("That username is already taken.", "username");
      }
      throw err;
    }
  }

  /**
   * Returns effective roles for a given PostgreSQL user UUID.
   */
  async function getRoles(userId) {
    const result = await db.query(
      `SELECT role_code FROM user_roles WHERE user_id = $1 ORDER BY role_code ASC`,
      [userId]
    );
    return (result.rows ?? []).map((r) => r.role_code);
  }

  return Object.freeze({
    findByAuthUid,
    getProfileByUserId,
    isUsernameAvailable,
    upsertFirebaseUser,
    updateProfile,
    getRoles,
  });
}
