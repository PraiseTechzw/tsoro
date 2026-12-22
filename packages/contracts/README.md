# Rema Digital Games — Shared Contracts (`packages/contracts/`)

Shared API schemas and contract documentation consumed across:
- `/app/` — Existing Android Kotlin/Compose client (`Tsoro`)
- `/apps/web/` — Future responsive Web client (`Rema Digital Games`)
- `/server-arbiter/` — Authoritative game arbiter, RBAC, and Neon PostgreSQL backend

## Files
- `openapi.yaml` — OpenAPI 3.1 contract defining health, authentication profile sync, catalogue discovery, authoritative match endpoints, human-led cultural review workflow, and SUPER_ADMIN RBAC management endpoints.

Phase 5 will add `engine-conformance/` JSON golden test vectors shared between the Kotlin and Node.js game engines.
