/**
 * Authoritative match session, move log & result persistence repository.
 *
 * Firestore remains the ephemeral live room snapshot store during play;
 * PostgreSQL stores durable session history, idempotent move records,
 * verified results, and rating updates.
 */

export function createSessionRepository(db) {
  /**
   * Upserts a game session keyed by its Firestore room ID.
   */
  async function upsertSession({
    gameSlug,
    firestoreRoomId,
    roomCode = null,
    mode = "ONLINE_RANKED",
    status = "ACTIVE",
    stateVersion = 0,
    rulesSnapshot = {},
  }, tx = db) {
    if (!gameSlug || !firestoreRoomId) {
      throw new Error("gameSlug and firestoreRoomId are required.");
    }

    const result = await tx.query(
      `INSERT INTO game_sessions (game_id, firestore_room_id, room_code, mode, status, state_version, rules_snapshot, started_at)
       SELECT g.id, $2, $3, $4, $5, $6, $7::jsonb, NOW()
       FROM games g
       WHERE g.slug = $1
       ON CONFLICT (firestore_room_id) DO UPDATE
         SET status = EXCLUDED.status,
             state_version = GREATEST(game_sessions.state_version, EXCLUDED.state_version),
             updated_at = NOW()
       RETURNING id, game_id, firestore_room_id, status, state_version`,
      [
        gameSlug,
        firestoreRoomId,
        roomCode,
        mode,
        status,
        stateVersion,
        JSON.stringify(rulesSnapshot),
      ]
    );
    return result.rows?.[0] ?? null;
  }

  /**
   * Persists an authoritative move idempotently keyed by (session_id, move_id).
   */
  async function recordMove({
    sessionId,
    moveId,
    seqNo,
    actorUserId = null,
    movePayload,
    stateVersionAfter,
  }, tx = db) {
    if (!sessionId || !moveId) {
      throw new Error("sessionId and moveId are required.");
    }
    const result = await tx.query(
      `INSERT INTO game_moves (session_id, move_id, seq_no, actor_user_id, move_payload, state_version_after)
       VALUES ($1, $2, $3, $4, $5::jsonb, $6)
       ON CONFLICT (session_id, move_id) DO NOTHING
       RETURNING id, session_id, move_id, seq_no, state_version_after, created_at`,
      [sessionId, moveId, seqNo, actorUserId, JSON.stringify(movePayload ?? {}), stateVersionAfter]
    );
    return {
      inserted: Boolean(result.rows?.[0]),
      move: result.rows?.[0] ?? null,
    };
  }

  /**
   * Records a finalized match result atomically and marks the session finished.
   */
  async function finalizeResult({
    sessionId,
    winnerUserId = null,
    outcome,
    status = "FINISHED",
    summary = {},
  }, tx = db) {
    if (!sessionId || !outcome) {
      throw new Error("sessionId and outcome are required.");
    }

    const resInsert = await tx.query(
      `INSERT INTO game_results (session_id, winner_user_id, outcome, summary_json)
       VALUES ($1, $2, $3, $4::jsonb)
       ON CONFLICT (session_id) DO NOTHING
       RETURNING session_id, winner_user_id, outcome, recorded_at`,
      [sessionId, winnerUserId, outcome, JSON.stringify(summary)]
    );

    await tx.query(
      `UPDATE game_sessions
       SET status = $2, ended_at = COALESCE(ended_at, NOW()), updated_at = NOW()
       WHERE id = $1`,
      [sessionId, status]
    );

    return {
      inserted: Boolean(resInsert.rows?.[0]),
      result: resInsert.rows?.[0] ?? null,
    };
  }

  return Object.freeze({
    upsertSession,
    recordMove,
    finalizeResult,
  });
}
