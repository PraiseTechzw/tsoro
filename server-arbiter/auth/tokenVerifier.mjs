import { AuthError } from "./rbac.mjs";

/**
 * Server-side Firebase ID token extraction and verification.
 *
 * Security invariants:
 *   - Never trusts client-supplied UIDs, emails, or roles in request bodies.
 *   - Never logs raw bearer tokens or Authorization headers.
 *   - Checks token revocation by default when using Firebase Admin Auth.
 */

/**
 * Extracts a raw Bearer token from an Authorization header string.
 * @param {string | undefined | null} authorizationHeader
 * @returns {string}
 */
export function extractBearerToken(authorizationHeader) {
  if (!authorizationHeader || typeof authorizationHeader !== "string") {
    throw new AuthError(401, "MISSING_TOKEN", "Authorization Bearer token is required.");
  }
  const match = authorizationHeader.trim().match(/^Bearer\s+([A-Za-z0-9._-]+)$/);
  if (!match || match[1].length < 20) {
    throw new AuthError(401, "MALFORMED_TOKEN", "Authorization header must contain a valid Bearer token.");
  }
  return match[1];
}

/**
 * Maps a Firebase Admin decoded ID token into a strict minimal identity shape.
 * @param {Record<string, any>} decoded
 */
function normalizeDecodedIdentity(decoded) {
  const uid = typeof decoded?.uid === "string" ? decoded.uid.trim() : "";
  if (!uid) {
    throw new AuthError(401, "INVALID_TOKEN", "Verified token is missing a subject UID.");
  }
  const email =
    typeof decoded.email === "string" && decoded.email.trim().length > 0
      ? decoded.email.trim().toLowerCase()
      : null;
  const providerId =
    typeof decoded.firebase?.sign_in_provider === "string"
      ? decoded.firebase.sign_in_provider
      : "unknown";
  const displayName =
    typeof decoded.name === "string" && decoded.name.trim().length > 0
      ? decoded.name.trim().slice(0, 48)
      : null;

  return Object.freeze({
    uid,
    email,
    emailVerified: Boolean(decoded.email_verified),
    providerId,
    displayName,
  });
}

/**
 * Creates a Firebase ID token verifier with injectable Admin Auth dependency.
 * @param {{
 *   verifyIdToken?: (token: string, checkRevoked: boolean) => Promise<Record<string, any>>,
 *   checkRevoked?: boolean,
 * }} [options]
 */
export function createFirebaseTokenVerifier(options = {}) {
  const checkRevoked = options.checkRevoked ?? true;
  let customVerify = options.verifyIdToken ?? null;

  async function resolveVerifier() {
    if (customVerify) return customVerify;
    const { getAuth } = await import("firebase-admin/auth");
    const auth = getAuth();
    customVerify = (token, revokeCheck) => auth.verifyIdToken(token, revokeCheck);
    return customVerify;
  }

  /**
   * Verifies an Authorization header and returns a trusted identity object.
   * @param {string | undefined | null} authorizationHeader
   */
  async function verifyAuthorizationHeader(authorizationHeader) {
    const rawToken = extractBearerToken(authorizationHeader);
    const verify = await resolveVerifier();
    let decoded;
    try {
      decoded = await verify(rawToken, checkRevoked);
    } catch (err) {
      const code = String(err?.code ?? "");
      if (code.includes("id-token-expired")) {
        throw new AuthError(401, "TOKEN_EXPIRED", "Your session has expired. Please sign in again.");
      }
      if (code.includes("id-token-revoked")) {
        throw new AuthError(401, "TOKEN_REVOKED", "Your session was revoked. Please sign in again.");
      }
      if (code.includes("user-disabled")) {
        throw new AuthError(403, "ACCOUNT_DISABLED", "This account has been disabled.");
      }
      throw new AuthError(401, "INVALID_TOKEN", "Invalid or unverifiable authentication token.");
    }
    return normalizeDecodedIdentity(decoded);
  }

  return Object.freeze({ verifyAuthorizationHeader });
}
