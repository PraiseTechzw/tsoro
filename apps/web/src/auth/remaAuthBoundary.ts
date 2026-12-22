/**
 * Rema Digital Games — Web Authentication & Identity Sync Boundary (Phase 3)
 *
 * Architectural contract for the upcoming `apps/web/` client:
 *  - Uses the SAME Firebase Authentication project as Android (Google Sign-In +
 *    Email/Password, email verification, and password recovery).
 *  - NEVER imports PostgreSQL drivers, DATABASE_URL, or Firebase Admin credentials.
 *  - Exchanges Firebase ID tokens exclusively over HTTPS Authorization: Bearer headers
 *    with the authoritative backend API defined in `packages/contracts/openapi.yaml`.
 *  - Performs a single forced token refresh retry on HTTP 401 responses.
 */

export type RemaRole =
  | "SUPER_ADMIN"
  | "ADMIN"
  | "GAME_CURATOR"
  | "CULTURAL_REVIEWER"
  | "MODERATOR"
  | "PLAYER";

export type RemaLanguageCode = "en" | "sn" | "nd";

export interface RemaPlayerProfile {
  userId: string;
  username: string | null;
  displayName: string | null;
  avatarKey: string | null;
  countryCode: string | null;
  preferredLanguage: RemaLanguageCode;
  bio: string | null;
  onboardingCompleted: boolean;
  favouriteCategories: string[];
  gameplayPreferences: Record<string, unknown>;
  profileCompletedAt: string | null;
  usernameUpdatedAt: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface RemaProfileCompletion {
  percentage: number;
  completedFields: number;
  totalFields: number;
  missingFields: string[];
}

export interface RemaUserContext {
  user: {
    id: string;
    authProviderUid: string;
    email: string | null;
    emailVerified: boolean;
    authProviderType: string;
    status: "active" | "suspended" | "deleted";
    createdAt: string | null;
  };
  roles: RemaRole[];
  profile: RemaPlayerProfile | null;
  completion: RemaProfileCompletion;
}

export interface ProfilePatchRequest {
  username?: string;
  displayName?: string;
  avatarKey?: string;
  countryCode?: string;
  preferredLanguage?: RemaLanguageCode;
  bio?: string;
  favouriteCategories?: string[];
  gameplayPreferences?: Record<string, unknown>;
}

export interface UsernameAvailabilityResponse {
  username: string;
  available: boolean;
  reason: string | null;
}

/**
 * Adapter implemented by the web Firebase Auth SDK wrapper (browser memory/session).
 * Tokens must never be logged or persisted in localStorage outside Firebase Auth's own storage.
 */
export interface FirebaseWebAuthAdapter {
  getIdToken(forceRefresh?: boolean): Promise<string | null>;
  signInWithGoogle(): Promise<void>;
  registerWithEmail(email: string, password: string, displayName: string): Promise<void>;
  signInWithEmail(email: string, password: string): Promise<void>;
  sendVerificationEmail(): Promise<void>;
  sendPasswordReset(email: string): Promise<void>;
  signOut(): Promise<void>;
}

export class RemaApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.name = "RemaApiError";
    this.status = status;
    this.code = code;
  }
}

export interface RemaIdentityClientOptions {
  apiBaseUrl: string;
  authAdapter: FirebaseWebAuthAdapter;
  fetchImpl?: typeof fetch;
}

const USERNAME_PATTERN = /^[a-z0-9_]{3,24}$/;

const RESERVED_USERNAMES = new Set([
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
]);

export function normalizeUsername(raw: string): string {
  return raw.trim().replace(/^@+/, "").toLowerCase();
}

export function validateUsernameFormat(raw: string): {
  valid: boolean;
  normalized: string;
  reason: string | null;
} {
  const normalized = normalizeUsername(raw);
  if (!USERNAME_PATTERN.test(normalized)) {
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
 * Strips any server-controlled identity or RBAC properties before sending updates.
 * The backend independently rejects these fields with HTTP 403 as defense in depth.
 */
function sanitizeProfilePatch(patch: ProfilePatchRequest): ProfilePatchRequest {
  const out: ProfilePatchRequest = {};
  if (patch.username !== undefined) out.username = normalizeUsername(patch.username);
  if (patch.displayName !== undefined) out.displayName = patch.displayName.trim();
  if (patch.avatarKey !== undefined) out.avatarKey = patch.avatarKey;
  if (patch.countryCode !== undefined) out.countryCode = patch.countryCode.trim().toUpperCase();
  if (patch.preferredLanguage !== undefined) out.preferredLanguage = patch.preferredLanguage;
  if (patch.bio !== undefined) out.bio = patch.bio.trim();
  if (patch.favouriteCategories !== undefined) out.favouriteCategories = [...patch.favouriteCategories];
  if (patch.gameplayPreferences !== undefined) out.gameplayPreferences = { ...patch.gameplayPreferences };
  return out;
}

/**
 * Creates a typed client for the Rema Digital Games identity & profile REST API.
 */
export function createRemaWebIdentityClient(options: RemaIdentityClientOptions) {
  const baseUrl = options.apiBaseUrl.replace(/\/+$/, "");
  const doFetch = options.fetchImpl ?? globalThis.fetch.bind(globalThis);

  async function request<T>(
    path: string,
    init: RequestInit = {},
    requiresAuth = true,
    allowRetry = true
  ): Promise<T> {
    const headers = new Headers(init.headers);
    if (init.body !== undefined && !headers.has("content-type")) {
      headers.set("content-type", "application/json");
    }

    if (requiresAuth) {
      const token = await options.authAdapter.getIdToken(false);
      if (!token) {
        throw new RemaApiError(401, "UNAUTHENTICATED", "Please sign in to continue.");
      }
      headers.set("authorization", `Bearer ${token}`);
    }

    const res = await doFetch(`${baseUrl}${path}`, {
      ...init,
      headers,
    });

    if (res.status === 401 && requiresAuth && allowRetry) {
      const refreshed = await options.authAdapter.getIdToken(true);
      if (refreshed) {
        headers.set("authorization", `Bearer ${refreshed}`);
        const retryRes = await doFetch(`${baseUrl}${path}`, { ...init, headers });
        if (!retryRes.ok) {
          throw await parseApiError(retryRes);
        }
        return (await retryRes.json()) as T;
      }
    }

    if (!res.ok) {
      throw await parseApiError(res);
    }
    return (await res.json()) as T;
  }

  async function parseApiError(res: Response): Promise<RemaApiError> {
    let code = "REQUEST_FAILED";
    let message = "Unable to complete request.";
    try {
      const data = (await res.json()) as { error?: string; message?: string };
      if (data.error) code = data.error;
      if (data.message) message = data.message;
    } catch {
      // Keep safe generic fallback message.
    }
    return new RemaApiError(res.status, code, message);
  }

  return Object.freeze({
    syncIdentity(): Promise<RemaUserContext> {
      return request<RemaUserContext>("/v1/auth/sync", { method: "POST" }, true);
    },

    getCurrentUser(): Promise<RemaUserContext> {
      return request<RemaUserContext>("/v1/me", { method: "GET" }, true);
    },

    async checkUsernameAvailability(
      rawUsername: string,
      includeAuth = false
    ): Promise<UsernameAvailabilityResponse> {
      const format = validateUsernameFormat(rawUsername);
      if (!format.valid) {
        return {
          username: format.normalized,
          available: false,
          reason: format.reason,
        };
      }
      const query = encodeURIComponent(format.normalized);
      return request<UsernameAvailabilityResponse>(
        `/v1/profiles/username-availability?username=${query}`,
        { method: "GET" },
        includeAuth
      );
    },

    updateProfile(patch: ProfilePatchRequest): Promise<{
      profile: RemaPlayerProfile;
      completion: RemaProfileCompletion;
    }> {
      return request(
        "/v1/me/profile",
        {
          method: "PATCH",
          body: JSON.stringify(sanitizeProfilePatch(patch)),
        },
        true
      );
    },

    completeOnboarding(patch: ProfilePatchRequest = {}): Promise<{
      profile: RemaPlayerProfile;
      completion: RemaProfileCompletion;
    }> {
      return request(
        "/v1/me/onboarding",
        {
          method: "POST",
          body: JSON.stringify(sanitizeProfilePatch(patch)),
        },
        true
      );
    },
  });
}
