import { AuthError } from "../auth/rbac.mjs";

/**
 * Shared server-side profile validation, username rules, and completion scoring.
 *
 * Security:
 *   - Explicitly rejects mass-assignment fields (roles, role, uid, userId, status,
 *     emailVerified, isAdmin, etc.).
 *   - Normalizes usernames to lowercase ASCII [a-z0-9_]{3,24} and blocks reserved handles.
 */

export const USERNAME_REGEX = /^[a-z0-9_]{3,24}$/;
export const COUNTRY_CODE_REGEX = /^[A-Z]{2}$/;

export const ALLOWED_AVATAR_KEYS = Object.freeze([
  "mukwa_default",
  "soapstone_owl",
  "mbira_thumb",
  "baobab_crown",
  "savanna_lion",
  "granite_eagle",
  "terracotta_pot",
  "river_pebble",
]);

export const ALLOWED_LANGUAGES = Object.freeze(["en", "sn", "nd"]);

export const ALLOWED_CATEGORY_SLUGS = Object.freeze([
  "strategy_board",
  "mancala_counting",
  "alignment_mill",
  "draughts_capture",
  "stone_pebble",
  "chasing_running",
  "rhythm_clapping",
  "singing_circle",
  "word_riddle",
  "memory_guessing",
  "dexterity_skill",
  "roleplay_social",
  "educational_numeric",
  "international_adapted",
]);

export const RESERVED_USERNAMES = Object.freeze(
  new Set([
    "admin",
    "administrator",
    "superadmin",
    "super_admin",
    "moderator",
    "curator",
    "reviewer",
    "rema",
    "rema_admin",
    "tsoro",
    "tsoro_admin",
    "support",
    "system",
    "official",
    "security",
    "help",
  ])
);

const FORBIDDEN_PROFILE_FIELDS = Object.freeze([
  "id",
  "userId",
  "user_id",
  "uid",
  "authProviderUid",
  "auth_provider_uid",
  "roles",
  "role",
  "roleCode",
  "role_code",
  "isAdmin",
  "status",
  "emailVerified",
  "email_verified",
]);

/**
 * Validates and normalizes a username handle.
 * @param {unknown} raw
 * @returns {{ valid: boolean, normalized: string, reason: string | null }}
 */
export function validateUsername(raw) {
  if (typeof raw !== "string") {
    return { valid: false, normalized: "", reason: "Username must be a string." };
  }
  const normalized = raw.trim().toLowerCase();
  if (!USERNAME_REGEX.test(normalized)) {
    return {
      valid: false,
      normalized,
      reason: "Username must be 3-24 characters using lowercase letters, numbers, or underscores.",
    };
  }
  if (RESERVED_USERNAMES.has(normalized)) {
    return {
      valid: false,
      normalized,
      reason: "This username is reserved. Please choose another handle.",
    };
  }
  return { valid: true, normalized, reason: null };
}

/**
 * Generates a valid deterministic fallback username derived from a Firebase UID.
 * Never exposes emails.
 * @param {string} uid
 * @returns {string}
 */
export function deriveDefaultUsername(uid) {
  const clean = String(uid ?? "")
    .toLowerCase()
    .replace(/[^a-z0-9]/g, "");
  const suffix = (clean.slice(0, 10) || "player").padEnd(6, "0");
  return `rema_${suffix}`.slice(0, 24);
}

/**
 * Rejects any forbidden privilege/identity fields in client profile patches.
 */
export function assertNoForbiddenProfileFields(payload) {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    throw new AuthError(400, "INVALID_PAYLOAD", "Profile payload must be a JSON object.");
  }
  const forbidden = FORBIDDEN_PROFILE_FIELDS.filter((key) =>
    Object.prototype.hasOwnProperty.call(payload, key)
  );
  if (forbidden.length > 0) {
    throw new AuthError(
      403,
      "FORBIDDEN_FIELD_MUTATION",
      `Clients cannot modify protected fields: ${forbidden.join(", ")}.`
    );
  }
}

/**
 * Validates and normalizes a partial or full profile update payload.
 * @param {Record<string, unknown>} payload
 */
export function validateProfilePatch(payload) {
  assertNoForbiddenProfileFields(payload);
  const patch = {};
  const errors = [];

  if (payload.username !== undefined) {
    const res = validateUsername(payload.username);
    if (!res.valid) errors.push(res.reason);
    else patch.username = res.normalized;
  }

  if (payload.displayName !== undefined) {
    if (typeof payload.displayName !== "string") {
      errors.push("Display name must be a string.");
    } else {
      const cleaned = payload.displayName.trim();
      if (cleaned.length < 1 || cleaned.length > 48) {
        errors.push("Display name must be between 1 and 48 characters.");
      } else {
        patch.displayName = cleaned;
      }
    }
  }

  if (payload.avatarKey !== undefined) {
    if (typeof payload.avatarKey !== "string" || !ALLOWED_AVATAR_KEYS.includes(payload.avatarKey)) {
      errors.push("Selected avatar is not supported.");
    } else {
      patch.avatarKey = payload.avatarKey;
    }
  }

  if (payload.countryCode !== undefined && payload.countryCode !== null && payload.countryCode !== "") {
    if (typeof payload.countryCode !== "string") {
      errors.push("Country code must be a 2-letter ISO code.");
    } else {
      const cc = payload.countryCode.trim().toUpperCase();
      if (!COUNTRY_CODE_REGEX.test(cc)) {
        errors.push("Country code must be a valid 2-letter ISO code (e.g., ZW).");
      } else {
        patch.countryCode = cc;
      }
    }
  } else if (payload.countryCode === null || payload.countryCode === "") {
    patch.countryCode = null;
  }

  if (payload.preferredLanguage !== undefined) {
    if (
      typeof payload.preferredLanguage !== "string" ||
      !ALLOWED_LANGUAGES.includes(payload.preferredLanguage.trim().toLowerCase())
    ) {
      errors.push(`Preferred language must be one of: ${ALLOWED_LANGUAGES.join(", ")}.`);
    } else {
      patch.preferredLanguage = payload.preferredLanguage.trim().toLowerCase();
    }
  }

  if (payload.bio !== undefined) {
    if (payload.bio === null || payload.bio === "") {
      patch.bio = null;
    } else if (typeof payload.bio !== "string" || payload.bio.trim().length > 280) {
      errors.push("Bio must be 280 characters or fewer.");
    } else {
      patch.bio = payload.bio.trim();
    }
  }

  if (payload.favouriteCategories !== undefined) {
    if (!Array.isArray(payload.favouriteCategories)) {
      errors.push("Favourite categories must be an array.");
    } else {
      const allowedSet = new Set(ALLOWED_CATEGORY_SLUGS);
      const unique = Array.from(
        new Set(
          payload.favouriteCategories
            .filter((item) => typeof item === "string")
            .map((item) => item.trim())
        )
      );
      if (unique.length > 6) {
        errors.push("Select at most 6 favourite game categories.");
      } else if (unique.some((slug) => !allowedSet.has(slug))) {
        errors.push("One or more selected categories are invalid.");
      } else {
        patch.favouriteCategories = unique;
      }
    }
  }

  if (payload.gameplayPreferences !== undefined) {
    if (
      typeof payload.gameplayPreferences !== "object" ||
      payload.gameplayPreferences === null ||
      Array.isArray(payload.gameplayPreferences)
    ) {
      errors.push("Gameplay preferences must be an object.");
    } else {
      const safe = {};
      if (typeof payload.gameplayPreferences.soundEnabled === "boolean") {
        safe.soundEnabled = payload.gameplayPreferences.soundEnabled;
      }
      if (typeof payload.gameplayPreferences.hapticsEnabled === "boolean") {
        safe.hapticsEnabled = payload.gameplayPreferences.hapticsEnabled;
      }
      if (typeof payload.gameplayPreferences.darkStoneMode === "boolean") {
        safe.darkStoneMode = payload.gameplayPreferences.darkStoneMode;
      }
      if (typeof payload.gameplayPreferences.preferredDifficulty === "string") {
        const diff = payload.gameplayPreferences.preferredDifficulty.toUpperCase();
        if (["CASUAL", "TACTICAL", "GRANDMASTER"].includes(diff)) {
          safe.preferredDifficulty = diff;
        }
      }
      patch.gameplayPreferences = safe;
    }
  }

  if (payload.onboardingCompleted !== undefined) {
    if (typeof payload.onboardingCompleted !== "boolean") {
      errors.push("onboardingCompleted must be a boolean.");
    } else {
      patch.onboardingCompleted = payload.onboardingCompleted;
    }
  }

  if (errors.length > 0) {
    throw new AuthError(400, "VALIDATION_ERROR", errors.join(" "));
  }
  return patch;
}

/**
 * Computes transparent profile completion percentage & remaining optional items.
 */
export function computeProfileCompletion(profile) {
  if (!profile) {
    return { percent: 0, isComplete: false, missingFields: ["username", "displayName", "countryCode", "preferredLanguage", "avatarKey", "favouriteCategories"] };
  }
  const checks = [
    ["username", Boolean(profile.username && !String(profile.username).startsWith("rema_"))],
    ["displayName", Boolean(profile.display_name || profile.displayName)],
    ["countryCode", Boolean(profile.country_code || profile.countryCode)],
    ["preferredLanguage", Boolean(profile.preferred_language || profile.preferredLanguage)],
    ["avatarKey", Boolean((profile.avatar_key || profile.avatarKey) && (profile.avatar_key || profile.avatarKey) !== "mukwa_default")],
    ["favouriteCategories", Array.isArray(profile.favourite_categories ?? profile.favouriteCategories) && (profile.favourite_categories ?? profile.favouriteCategories).length > 0],
  ];
  const completed = checks.filter(([, ok]) => ok).length;
  const missingFields = checks.filter(([, ok]) => !ok).map(([key]) => key);
  const percent = Math.round((completed / checks.length) * 100);
  return {
    percent,
    isComplete: missingFields.length === 0,
    missingFields,
  };
}
