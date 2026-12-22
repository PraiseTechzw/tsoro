import { AuthError } from "../auth/rbac.mjs";

/**
 * Framework-agnostic HTTP dispatcher for Phase 3 identity & profile endpoints.
 * Keeps headers/tokens out of logs and maps AuthError to clean JSON responses.
 */
export function createIdentityRouteHandler({ identityService, reviewerRepo, logger = console }) {
  function jsonResponse(status, body) {
    return {
      status,
      headers: { "content-type": "application/json; charset=utf-8" },
      body,
    };
  }

  /**
   * Handles a normalized request object: { method, path, headers, query, body }.
   */
  async function handle(req) {
    const method = String(req?.method ?? "GET").toUpperCase();
    const path = String(req?.path ?? "/");
    const authHeader = req?.headers?.authorization ?? req?.headers?.Authorization ?? null;

    try {
      if (method === "POST" && path === "/v1/auth/sync") {
        const result = await identityService.syncAuthenticatedUser(authHeader);
        return jsonResponse(200, result);
      }

      if (method === "GET" && path === "/v1/me") {
        const result = await identityService.getCurrentUser(authHeader);
        return jsonResponse(200, result);
      }

      if (method === "GET" && path === "/v1/profiles/username-availability") {
        let excludeUserId = null;
        if (authHeader) {
          const { actor } = await identityService.authenticateHeader(authHeader);
          excludeUserId = actor.userId;
        }
        const username = req?.query?.username ?? "";
        const result = await identityService.checkUsernameAvailability(username, excludeUserId);
        return jsonResponse(200, result);
      }

      if (method === "PATCH" && path === "/v1/me/profile") {
        const { actor } = await identityService.authenticateHeader(authHeader);
        const result = await identityService.updateMyProfile(actor, req?.body ?? {});
        return jsonResponse(200, result);
      }

      if (method === "POST" && path === "/v1/me/onboarding") {
        const { actor } = await identityService.authenticateHeader(authHeader);
        const result = await identityService.completeOnboarding(actor, req?.body ?? {});
        return jsonResponse(200, result);
      }

      const roleMatch = path.match(/^\/v1\/admin\/users\/([^/]+)\/roles$/);
      if (method === "POST" && roleMatch) {
        if (!reviewerRepo) {
          return jsonResponse(503, { error: "SERVICE_UNAVAILABLE", message: "Role service unavailable." });
        }
        const { actor } = await identityService.authenticateHeader(authHeader);
        const targetUserId = decodeURIComponent(roleMatch[1]);
        const result = await reviewerRepo.grantRole({
          actor,
          targetUserId,
          roleCode: req?.body?.roleCode,
          reason: req?.body?.reason,
        });
        return jsonResponse(200, result);
      }

      return jsonResponse(404, { error: "NOT_FOUND", message: "Endpoint not found." });
    } catch (err) {
      if (err instanceof AuthError) {
        return jsonResponse(err.statusCode, { error: err.code, message: err.message });
      }
      // Never log authorization headers or request bodies containing personal data.
      logger.error?.(`[identity-api] ${method} ${path} failed: ${err?.message ?? "unknown error"}`);
      return jsonResponse(500, { error: "INTERNAL_ERROR", message: "Unexpected server error." });
    }
  }

  return Object.freeze({ handle });
}
