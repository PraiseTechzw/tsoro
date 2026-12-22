/**
 * Append-only audit log repository (parameterized SQL only).
 */

export function createAuditRepository(db) {
  /**
   * Appends an immutable audit entry.
   * @param {{
   *   actorUserId?: string | null,
   *   actorRole?: string | null,
   *   action: string,
   *   entityType: string,
   *   entityId?: string | null,
   *   metadata?: Record<string, unknown>,
   * }} entry
   * @param {{ query: Function }} [tx=db]
   */
  async function record(entry, tx = db) {
    const {
      actorUserId = null,
      actorRole = null,
      action,
      entityType,
      entityId = null,
      metadata = {},
    } = entry ?? {};

    if (!action || !entityType) {
      throw new Error("Audit log requires non-empty action and entityType.");
    }

    const result = await tx.query(
      `INSERT INTO audit_logs (actor_user_id, actor_role, action, entity_type, entity_id, metadata_json)
       VALUES ($1, $2, $3, $4, $5, $6::jsonb)
       RETURNING id, action, entity_type, entity_id, created_at`,
      [actorUserId, actorRole, action, entityType, entityId, JSON.stringify(metadata)]
    );
    return result.rows?.[0] ?? null;
  }

  /**
   * Reads recent audit log entries for authorized admins.
   */
  async function listRecent({ entityType = null, entityId = null, limit = 50 } = {}) {
    const safeLimit = Math.min(Math.max(Number.parseInt(String(limit), 10) || 50, 1), 200);
    const conditions = [];
    const params = [];

    if (entityType) {
      params.push(entityType);
      conditions.push(`entity_type = $${params.length}`);
    }
    if (entityId) {
      params.push(entityId);
      conditions.push(`entity_id = $${params.length}`);
    }

    params.push(safeLimit);
    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(" AND ")}` : "";

    const result = await db.query(
      `SELECT id, actor_user_id, actor_role, action, entity_type, entity_id, metadata_json, created_at
       FROM audit_logs
       ${whereClause}
       ORDER BY created_at DESC
       LIMIT $${params.length}`,
      params
    );
    return result.rows ?? [];
  }

  return Object.freeze({ record, listRecent });
}
