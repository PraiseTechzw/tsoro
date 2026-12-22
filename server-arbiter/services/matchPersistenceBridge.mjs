/**
 * Bridge connecting the authoritative server-arbiter engine runtime to
 * durable PostgreSQL persistence.
 *
 * Boundary discipline:
 *   - Firestore holds ephemeral real-time room snapshots during active play.
 *   - PostgreSQL holds durable match sessions, idempotent move history,
 *     verified outcomes, and audit records.
 *   - Zero client writes are trusted for board state, outcomes, or Elo.
 */

export const ENGINE_KEY_TO_GAME_SLUG = Object.freeze({
  TSORO_FOUR_ROW: "tsoro_four_row",
  DRAFT: "draft_eight_by_eight",
  YEMATATU: "tsoro_yematatu",
  YEMUTWELVE: "tsoro_yemutwelve",
});

export function resolveGameSlug(engineKey) {
  const slug = ENGINE_KEY_TO_GAME_SLUG[String(engineKey ?? "").toUpperCase()];
  if (!slug) {
    throw new Error(`Unsupported arbiter engineKey '${engineKey}'.`);
  }
  return slug;
}

/**
 * Creates a persistence bridge backed by injectable repositories.
 */
export function createMatchPersistenceBridge({
  db,
  sessionRepo,
  userRepo,
  auditRepo,
  logger = console,
}) {
  if (!db || !sessionRepo || !auditRepo) {
    throw new Error("db, sessionRepo, and auditRepo are required.");
  }

  /**
   * Resolves a Firebase UID to an internal PostgreSQL user UUID if available.
   */
  async function resolveUserId(firebaseUid) {
    if (!firebaseUid || !userRepo?.findByAuthUid) return null;
    const user = await userRepo.findByAuthUid(firebaseUid);
    return user?.id ?? null;
  }

  /**
   * Persists an accepted server-arbiter move transactionally and idempotently.
   * Safe to retry on transient failures because (session_id, move_id) is unique.
   */
  async function onMoveAccepted({
    firestoreRoomId,
    roomCode = null,
    engineKey,
    mode = "ONLINE_RANKED",
    moveId,
    seqNo,
    actorFirebaseUid = null,
    movePayload = {},
    stateVersionAfter,
    rulesSnapshot = {},
  }) {
    const gameSlug = resolveGameSlug(engineKey);
    const actorUserId = await resolveUserId(actorFirebaseUid);

    return db.withTransaction(async (tx) => {
      const session = await sessionRepo.upsertSession(
        {
          gameSlug,
          firestoreRoomId,
          roomCode,
          mode,
          status: "ACTIVE",
          stateVersion: stateVersionAfter,
          rulesSnapshot,
        },
        tx
      );
      if (!session?.id) {
        throw new Error(`Failed to resolve game_sessions row for game '${gameSlug}'.`);
      }

      const moveResult = await sessionRepo.recordMove(
        {
          sessionId: session.id,
          moveId,
          seqNo,
          actorUserId,
          movePayload,
          stateVersionAfter,
        },
        tx
      );

      return {
        sessionId: session.id,
        duplicate: !moveResult.inserted,
        move: moveResult.move,
      };
    });
  }

  /**
   * Persists a finalized match outcome (normal win, draw, timeout, or forfeit)
   * and appends an immutable audit log record.
   */
  async function onMatchFinished({
    firestoreRoomId,
    roomCode = null,
    engineKey,
    mode = "ONLINE_RANKED",
    outcome,
    winnerFirebaseUid = null,
    stateVersion = 0,
    summary = {},
  }) {
    const gameSlug = resolveGameSlug(engineKey);
    const winnerUserId = await resolveUserId(winnerFirebaseUid);
    const status =
      outcome === "TIMEOUT_WIN"
        ? "ABANDONED"
        : outcome === "FORFEIT_WIN"
          ? "FORFEITED"
          : "FINISHED";

    return db.withTransaction(async (tx) => {
      const session = await sessionRepo.upsertSession(
        {
          gameSlug,
          firestoreRoomId,
          roomCode,
          mode,
          status,
          stateVersion,
        },
        tx
      );
      if (!session?.id) {
        throw new Error(`Failed to resolve game_sessions row for game '${gameSlug}'.`);
      }

      const finalized = await sessionRepo.finalizeResult(
        {
          sessionId: session.id,
          winnerUserId,
          outcome,
          status,
          summary,
        },
        tx
      );

      if (finalized.inserted) {
        await auditRepo.record(
          {
            actorUserId: winnerUserId,
            action: "MATCH_FINALIZED",
            entityType: "game_session",
            entityId: session.id,
            metadata: { firestoreRoomId, engineKey, outcome, stateVersion },
          },
          tx
        );
      } else {
        logger.info?.(
          `[bridge] match already finalized for room=${firestoreRoomId}, ignoring duplicate.`
        );
      }

      return {
        sessionId: session.id,
        duplicate: !finalized.inserted,
        result: finalized.result,
      };
    });
  }

  return Object.freeze({
    onMoveAccepted,
    onMatchFinished,
  });
}
