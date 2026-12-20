// Server-authoritative multiplayer arbiter supporting all 4 TSORO game engines.
// Uses an injected transaction store so the exact same code runs in:
//   - Firebase Cloud Functions 2nd Gen / Cloud Run (with firebase-admin Firestore)
//   - Automated node:test unit & concurrency stress suites (with an atomic in-memory adapter)
//
// SECURITY INVARIANT: Clients submit ONLY move coordinates (pitIdx / move object) + moveId + expectedStateVersion.
// Clients NEVER submit resulting boards, captured counts, winners, Elo deltas, or leaderboard updates.

import crypto from 'node:crypto';
import { createInitialTsoroState, executeTsoroMove, isValidTsoroMove } from './engines/tsoroEngine.mjs';
import { createInitialDraftState, applyDraftMove, applyDraftBlowPenalty } from './engines/draftEngine.mjs';
import { createInitialYematatuState, applyYematatuMove } from './engines/yematatuEngine.mjs';
import { createInitialYemutwelveState, applyYemutwelveMove } from './engines/yemutwelveEngine.mjs';
import {
  DEFAULT_RATING,
  MIN_RATING,
  MAX_RATING,
  clamp,
  calculateElo,
  currentSeasonId,
  allTimeBoardKey,
  seasonalBoardKey,
  eloFieldForGame
} from './elo.mjs';

export const ABANDON_TIMEOUT_MS = 90_000;
export const VALID_GAME_IDS = Object.freeze(['TSORO_FOUR_ROW', 'DRAFT', 'YEMATATU', 'YEMUTWELVE']);
const ROOM_CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

export class ArbiterError extends Error {
  constructor(code, message) {
    super(message);
    this.code = code; // e.g., 'unauthenticated', 'permission-denied', 'failed-precondition', 'invalid-argument', 'not-found', 'already-exists'
  }
}

export function isRoomCode(code) {
  return typeof code === 'string' && /^[A-Z0-9]{6}$/.test(code);
}

export function isValidMoveId(moveId) {
  return typeof moveId === 'string' && /^[a-zA-Z0-9_-]{4,128}$/.test(moveId);
}

function generateRoomCode() {
  const bytes = crypto.randomBytes(6);
  let out = '';
  for (let i = 0; i < 6; i += 1) {
    out += ROOM_CODE_ALPHABET[bytes[i] % ROOM_CODE_ALPHABET.length];
  }
  return out;
}

function requireAuth(uid) {
  if (typeof uid !== 'string' || uid.trim().length === 0) {
    throw new ArbiterError('unauthenticated', 'Authentication required.');
  }
  return uid.trim();
}

function safeName(name) {
  const cleaned = typeof name === 'string' ? name.trim() : '';
  return cleaned.length > 0 ? cleaned.slice(0, 50) : 'Player';
}

function defaultProfile(uid, displayName, nowMs) {
  return {
    userId: uid,
    displayName: safeName(displayName),
    gamesPlayed: 0,
    gamesWon: 0,
    gamesLost: 0,
    gamesDrawn: 0,
    totalCaptured: 0,
    eloTsoro: DEFAULT_RATING,
    eloDraft: DEFAULT_RATING,
    eloYematatu: DEFAULT_RATING,
    eloYemutwelve: DEFAULT_RATING,
    seasonId: currentSeasonId(nowMs),
    seasonPoints: 0,
    lastActiveAt: nowMs,
    createdAt: nowMs,
    updatedAt: nowMs
  };
}

function roomToTsoroState(room, actorIsHost) {
  return {
    pitsPerRow: room.pitsPerRow,
    startingStones: room.startingStones,
    bottomPits: (actorIsHost ? room.hostPits : room.guestPits).slice(),
    topPits: (actorIsHost ? room.guestPits : room.hostPits).slice(),
    bottomCaptured: actorIsHost ? room.hostCaptured : room.guestCaptured,
    topCaptured: actorIsHost ? room.guestCaptured : room.hostCaptured,
    currentTurn: 'BOTTOM',
    moveCount: room.moveCount ?? 0,
    isGameOver: room.status === 'FINISHED',
    winner: null,
    noCaptureMoves: room.noCaptureMoves ?? 0,
    drawReason: null,
    lastMovePitIdx: null
  };
}

function initGameRoomFields(gameId, options = {}) {
  if (gameId === 'TSORO_FOUR_ROW') {
    const pitsPerRow = options.pitsPerRow === 6 ? 6 : 8;
    const startingStones = options.startingStones === 3 ? 3 : 2;
    const init = createInitialTsoroState(pitsPerRow, startingStones);
    return {
      gameId,
      pitsPerRow,
      startingStones,
      hostPits: init.bottomPits,
      guestPits: init.topPits,
      hostCaptured: 0,
      guestCaptured: 0,
      noCaptureMoves: 0,
      engineState: null
    };
  }
  if (gameId === 'DRAFT') {
    const init = createInitialDraftState(options.rules ?? {});
    return {
      gameId,
      pitsPerRow: 8,
      startingStones: 2,
      hostPits: Array(16).fill(0),
      guestPits: Array(16).fill(0),
      hostCaptured: 0,
      guestCaptured: 0,
      noCaptureMoves: 0,
      engineState: init
    };
  }
  if (gameId === 'YEMATATU') {
    const init = createInitialYematatuState(options.rules ?? {});
    return {
      gameId,
      pitsPerRow: 6,
      startingStones: 2,
      hostPits: Array(12).fill(0),
      guestPits: Array(12).fill(0),
      hostCaptured: 0,
      guestCaptured: 0,
      noCaptureMoves: 0,
      engineState: init
    };
  }
  if (gameId === 'YEMUTWELVE') {
    const init = createInitialYemutwelveState(options.rules ?? {});
    return {
      gameId,
      pitsPerRow: 8,
      startingStones: 2,
      hostPits: Array(16).fill(0),
      guestPits: Array(16).fill(0),
      hostCaptured: 0,
      guestCaptured: 0,
      noCaptureMoves: 0,
      engineState: init
    };
  }
  throw new ArbiterError('invalid-argument', `Unsupported gameId: ${gameId}`);
}

export class TsoroServerArbiter {
  constructor(store, clock = () => Date.now()) {
    this.store = store;
    this.clock = clock;
  }

  async createRoom(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const gameId = VALID_GAME_IDS.includes(input.gameId) ? input.gameId : 'TSORO_FOUR_ROW';
    const isPublic = Boolean(input.publicRoom);
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const profilePath = `users/${actorUid}`;
      const existingProfile = await tx.get(profilePath);
      const hostRating = clamp(
        existingProfile?.[eloFieldForGame(gameId)] ?? DEFAULT_RATING,
        MIN_RATING,
        MAX_RATING
      );
      const hostName = safeName(existingProfile?.displayName ?? input.displayName);

      let roomCode = '';
      for (let i = 0; i < 8; i += 1) {
        const candidate = isRoomCode(input.preferredCode) && i === 0 ? input.preferredCode : generateRoomCode();
        const exists = await tx.get(`rooms/${candidate}`);
        if (!exists) {
          roomCode = candidate;
          break;
        }
      }
      if (!roomCode) throw new ArbiterError('resource-exhausted', 'Could not allocate unique room code.');

      const gameFields = initGameRoomFields(gameId, input);
      const room = {
        roomCode,
        ...gameFields,
        hostId: actorUid,
        hostName,
        hostRating,
        guestId: '',
        guestName: '',
        guestRating: DEFAULT_RATING,
        memberUids: [actorUid],
        status: 'WAITING',
        publicRoom: isPublic,
        hostReady: true,
        guestReady: false,
        hostLastSeenAt: nowMs,
        guestLastSeenAt: null,
        hostRematchRequested: false,
        guestRematchRequested: false,
        rematchRoomCode: '',
        currentTurnUid: actorUid,
        moveCount: 0,
        stateVersion: 0,
        lastMovePitIdx: -1,
        lastMoveByUid: '',
        lastMoveId: '',
        winnerUid: '',
        endReason: '',
        drawReason: '',
        createdAt: nowMs,
        updatedAt: nowMs
      };
      tx.set(`rooms/${roomCode}`, room);
      return room;
    });
  }

  async joinRoom(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const roomCode = typeof input.roomCode === 'string' ? input.roomCode.trim().toUpperCase() : '';
    if (!isRoomCode(roomCode)) {
      throw new ArbiterError('invalid-argument', 'Room code must be 6 alphanumeric characters.');
    }
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const roomPath = `rooms/${roomCode}`;
      const room = await tx.get(roomPath);
      if (!room) throw new ArbiterError('not-found', `Room ${roomCode} not found.`);
      if (room.memberUids.includes(actorUid)) return room;
      if (room.status !== 'WAITING' || room.guestId) {
        throw new ArbiterError('failed-precondition', `Room ${roomCode} is already full or finished.`);
      }

      const profile = await tx.get(`users/${actorUid}`);
      const guestRating = clamp(
        profile?.[eloFieldForGame(room.gameId)] ?? DEFAULT_RATING,
        MIN_RATING,
        MAX_RATING
      );
      const guestName = safeName(profile?.displayName ?? input.displayName);

      const updated = {
        ...room,
        guestId: actorUid,
        guestName,
        guestRating,
        guestReady: true,
        guestLastSeenAt: nowMs,
        memberUids: [room.hostId, actorUid],
        status: 'PLAYING',
        updatedAt: nowMs
      };
      tx.set(roomPath, updated);
      return updated;
    });
  }

  async enqueueOrMatch(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const gameId = VALID_GAME_IDS.includes(input.gameId) ? input.gameId : 'TSORO_FOUR_ROW';
    const pitsPerRow = input.pitsPerRow === 6 ? 6 : 8;
    const startingStones = input.startingStones === 3 ? 3 : 2;
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const myProfile = await tx.get(`users/${actorUid}`);
      const myRating = clamp(myProfile?.[eloFieldForGame(gameId)] ?? DEFAULT_RATING, MIN_RATING, MAX_RATING);
      const myName = safeName(myProfile?.displayName ?? input.displayName);

      const searching = await tx.query('matchmaking_queue', (doc) =>
        doc.status === 'SEARCHING' &&
        doc.userId !== actorUid &&
        doc.gameId === gameId &&
        doc.pitsPerRow === pitsPerRow &&
        doc.startingStones === startingStones
      );

      searching.sort((a, b) => Math.abs(a.rating - myRating) - Math.abs(b.rating - myRating));
      const opponentTicket = searching[0];

      if (opponentTicket) {
        let roomCode = '';
        for (let i = 0; i < 8; i += 1) {
          const candidate = generateRoomCode();
          const exists = await tx.get(`rooms/${candidate}`);
          if (!exists) {
            roomCode = candidate;
            break;
          }
        }
        if (!roomCode) throw new ArbiterError('resource-exhausted', 'Could not allocate match room.');

        const oppProfile = await tx.get(`users/${opponentTicket.userId}`);
        const oppRating = clamp(oppProfile?.[eloFieldForGame(gameId)] ?? opponentTicket.rating ?? DEFAULT_RATING, MIN_RATING, MAX_RATING);
        const oppName = safeName(oppProfile?.displayName ?? opponentTicket.displayName);

        const gameFields = initGameRoomFields(gameId, { pitsPerRow, startingStones });
        const room = {
          roomCode,
          ...gameFields,
          hostId: opponentTicket.userId,
          hostName: oppName,
          hostRating: oppRating,
          guestId: actorUid,
          guestName: myName,
          guestRating: myRating,
          memberUids: [opponentTicket.userId, actorUid],
          status: 'PLAYING',
          publicRoom: false,
          hostReady: true,
          guestReady: true,
          hostLastSeenAt: nowMs,
          guestLastSeenAt: nowMs,
          hostRematchRequested: false,
          guestRematchRequested: false,
          rematchRoomCode: '',
          currentTurnUid: opponentTicket.userId,
          moveCount: 0,
          stateVersion: 0,
          lastMovePitIdx: -1,
          lastMoveByUid: '',
          lastMoveId: '',
          winnerUid: '',
          endReason: '',
          drawReason: '',
          createdAt: nowMs,
          updatedAt: nowMs
        };
        tx.set(`rooms/${roomCode}`, room);
        tx.set(`matchmaking_queue/${opponentTicket.userId}`, {
          ...opponentTicket,
          status: 'MATCHED',
          matchedRoomCode: roomCode,
          matchedByUid: actorUid,
          updatedAt: nowMs
        });
        tx.delete(`matchmaking_queue/${actorUid}`);
        return { matched: true, roomCode, room };
      }

      const ticket = {
        userId: actorUid,
        displayName: myName,
        gameId,
        pitsPerRow,
        startingStones,
        rating: myRating,
        status: 'SEARCHING',
        matchedRoomCode: '',
        matchedByUid: '',
        createdAt: nowMs,
        updatedAt: nowMs
      };
      tx.set(`matchmaking_queue/${actorUid}`, ticket);
      return { matched: false, ticket };
    });
  }

  /**
   * Authoritatively validates and applies ONE move for ANY of the 4 supported games.
   * Any forged board/score/winner fields in input are COMPLETELY IGNORED.
   */
  async submitMove(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const roomCode = typeof input.roomCode === 'string' ? input.roomCode.trim().toUpperCase() : '';
    const moveId = input.moveId;
    const expectedStateVersion = input.expectedStateVersion;

    if (!isRoomCode(roomCode)) {
      throw new ArbiterError('invalid-argument', 'Invalid room code.');
    }
    if (!isValidMoveId(moveId)) {
      throw new ArbiterError('invalid-argument', 'Invalid moveId (required for idempotency).');
    }
    if (!Number.isInteger(expectedStateVersion) || expectedStateVersion < 0) {
      throw new ArbiterError('invalid-argument', 'expectedStateVersion must be a non-negative integer.');
    }

    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const roomPath = `rooms/${roomCode}`;
      const movePath = `rooms/${roomCode}/moves/${moveId}`;

      const room = await tx.get(roomPath);
      if (!room) throw new ArbiterError('not-found', `Room ${roomCode} not found.`);

      // Idempotency / replay guard: if moveId already committed, reject duplicate replay
      const existingMove = await tx.get(movePath);
      if (existingMove) {
        throw new ArbiterError('already-exists', `Duplicate moveId rejected: ${moveId}`);
      }
      if (!room.memberUids.includes(actorUid)) {
        throw new ArbiterError('permission-denied', 'You are not a participant in this room.');
      }
      if (room.status !== 'PLAYING') {
        throw new ArbiterError('failed-precondition', 'Match is not active.');
      }
      if (room.stateVersion !== expectedStateVersion) {
        throw new ArbiterError(
          'aborted',
          `State version conflict: expected ${expectedStateVersion}, current ${room.stateVersion}.`
        );
      }
      if (room.currentTurnUid !== actorUid) {
        throw new ArbiterError('permission-denied', 'It is not your turn.');
      }

      const actorIsHost = actorUid === room.hostId;
      const opponentUid = actorIsHost ? room.guestId : room.hostId;
      if (!opponentUid) {
        throw new ArbiterError('failed-precondition', 'Waiting for opponent to join.');
      }

      const nextVersion = room.stateVersion + 1;
      let updatedRoom;
      let capturedCount = 0;
      let pitIdxForLog = -1;

      try {
        if (room.gameId === 'TSORO_FOUR_ROW') {
          const pitIdx = input.pitIdx;
          const boardBefore = roomToTsoroState(room, actorIsHost);
          if (!isValidTsoroMove(boardBefore, pitIdx, 'BOTTOM')) {
            throw new ArbiterError('invalid-argument', `Illegal Tsoro pit index: ${pitIdx}`);
          }
          const result = executeTsoroMove(boardBefore, pitIdx);
          const finalState = result.finalState;
          capturedCount = result.totalCaptured;
          pitIdxForLog = pitIdx;

          const winnerUid =
            finalState.winner === 'BOTTOM'
              ? actorUid
              : finalState.winner === 'TOP'
                ? opponentUid
                : '';

          updatedRoom = {
            ...room,
            hostPits: actorIsHost ? finalState.bottomPits : finalState.topPits,
            guestPits: actorIsHost ? finalState.topPits : finalState.bottomPits,
            hostCaptured: actorIsHost ? finalState.bottomCaptured : finalState.topCaptured,
            guestCaptured: actorIsHost ? finalState.topCaptured : finalState.bottomCaptured,
            noCaptureMoves: finalState.noCaptureMoves,
            currentTurnUid: finalState.isGameOver ? actorUid : opponentUid,
            moveCount: finalState.moveCount,
            stateVersion: nextVersion,
            lastMovePitIdx: pitIdx,
            lastMoveByUid: actorUid,
            lastMoveId: moveId,
            status: finalState.isGameOver ? 'FINISHED' : 'PLAYING',
            winnerUid,
            endReason: finalState.isGameOver ? (winnerUid ? 'NORMAL' : 'DRAW') : '',
            drawReason: finalState.drawReason ?? '',
            updatedAt: nowMs
          };
        } else if (room.gameId === 'DRAFT') {
          const move = input.move;
          const nextEngine =
            move?.type === 'BLOW_PENALTY'
              ? applyDraftBlowPenalty(room.engineState)
              : applyDraftMove(room.engineState, move);
          capturedCount =
            (nextEngine.p1Captured - room.engineState.p1Captured) +
            (nextEngine.p2Captured - room.engineState.p2Captured);
          const finished = nextEngine.phase === 'FINISHED';
          const winnerUid =
            nextEngine.winner === 'ONE'
              ? room.hostId
              : nextEngine.winner === 'TWO'
                ? room.guestId
                : '';
          const nextTurnUid = nextEngine.currentPlayer === 'ONE' ? room.hostId : room.guestId;

          updatedRoom = {
            ...room,
            engineState: nextEngine,
            hostCaptured: nextEngine.p1Captured,
            guestCaptured: nextEngine.p2Captured,
            currentTurnUid: finished ? actorUid : nextTurnUid,
            moveCount: room.moveCount + 1,
            stateVersion: nextVersion,
            lastMovePitIdx: -1,
            lastMoveByUid: actorUid,
            lastMoveId: moveId,
            status: finished ? 'FINISHED' : 'PLAYING',
            winnerUid,
            endReason: finished ? (winnerUid ? 'NORMAL' : 'DRAW') : '',
            drawReason: nextEngine.drawReason ?? '',
            updatedAt: nowMs
          };
        } else if (room.gameId === 'YEMATATU') {
          const nextEngine = applyYematatuMove(room.engineState, input.move ?? {});
          const finished = nextEngine.phase === 'FINISHED';
          const winnerUid =
            nextEngine.winner === 'ONE'
              ? room.hostId
              : nextEngine.winner === 'TWO'
                ? room.guestId
                : '';
          const nextTurnUid = nextEngine.currentPlayer === 'ONE' ? room.hostId : room.guestId;

          updatedRoom = {
            ...room,
            engineState: nextEngine,
            currentTurnUid: finished ? actorUid : nextTurnUid,
            moveCount: nextEngine.moveCount,
            stateVersion: nextVersion,
            lastMovePitIdx: Number.isInteger(input.move?.to) ? input.move.to : -1,
            lastMoveByUid: actorUid,
            lastMoveId: moveId,
            status: finished ? 'FINISHED' : 'PLAYING',
            winnerUid,
            endReason: finished ? (winnerUid ? 'NORMAL' : 'DRAW') : '',
            drawReason: nextEngine.drawReason ?? '',
            updatedAt: nowMs
          };
        } else if (room.gameId === 'YEMUTWELVE') {
          const nextEngine = applyYemutwelveMove(room.engineState, input.move ?? {});
          capturedCount =
            (nextEngine.p1Captured - room.engineState.p1Captured) +
            (nextEngine.p2Captured - room.engineState.p2Captured);
          const finished = nextEngine.phase === 'FINISHED';
          const winnerUid =
            nextEngine.winner === 'ONE'
              ? room.hostId
              : nextEngine.winner === 'TWO'
                ? room.guestId
                : '';
          const nextTurnUid = nextEngine.currentPlayer === 'ONE' ? room.hostId : room.guestId;

          updatedRoom = {
            ...room,
            engineState: nextEngine,
            hostCaptured: nextEngine.p1Captured,
            guestCaptured: nextEngine.p2Captured,
            currentTurnUid: finished ? actorUid : nextTurnUid,
            moveCount: nextEngine.moveCount,
            stateVersion: nextVersion,
            lastMovePitIdx: -1,
            lastMoveByUid: actorUid,
            lastMoveId: moveId,
            status: finished ? 'FINISHED' : 'PLAYING',
            winnerUid,
            endReason: finished ? (winnerUid ? 'NORMAL' : 'DRAW') : '',
            drawReason: nextEngine.drawReason ?? '',
            updatedAt: nowMs
          };
        } else {
          throw new ArbiterError('invalid-argument', `Unsupported gameId: ${room.gameId}`);
        }
      } catch (err) {
        if (err instanceof ArbiterError) throw err;
        throw new ArbiterError('invalid-argument', err.message || 'Illegal move rejected by server engine.');
      }

      if (actorIsHost) updatedRoom.hostLastSeenAt = nowMs;
      else updatedRoom.guestLastSeenAt = nowMs;

      tx.set(roomPath, updatedRoom);
      tx.set(movePath, {
        moveId,
        roomCode,
        actorUid,
        memberUids: room.memberUids,
        pitIdx: pitIdxForLog,
        movePayload: input.move ?? null,
        expectedStateVersion,
        resultingStateVersion: nextVersion,
        moveNumber: updatedRoom.moveCount,
        capturedCount,
        nextTurnUid: updatedRoom.currentTurnUid,
        createdAt: nowMs
      });

      let ratingResult = null;
      if (updatedRoom.status === 'FINISHED') {
        ratingResult = await this.#settleRatingsAndLeaderboards(tx, updatedRoom, nowMs);
      }

      return { room: updatedRoom, ratings: ratingResult };
    });
  }

  async claimAbandonmentTimeout(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const roomCode = typeof input.roomCode === 'string' ? input.roomCode.trim().toUpperCase() : '';
    if (!isRoomCode(roomCode)) throw new ArbiterError('invalid-argument', 'Invalid room code.');
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const roomPath = `rooms/${roomCode}`;
      const room = await tx.get(roomPath);
      if (!room) throw new ArbiterError('not-found', `Room ${roomCode} not found.`);
      if (!room.memberUids.includes(actorUid)) {
        throw new ArbiterError('permission-denied', 'Not a participant.');
      }
      if (room.status !== 'PLAYING') {
        throw new ArbiterError('failed-precondition', 'Match is not active.');
      }

      const amHost = actorUid === room.hostId;
      const oppLastSeen = amHost ? room.guestLastSeenAt : room.hostLastSeenAt;
      if (typeof oppLastSeen !== 'number' || nowMs - oppLastSeen < ABANDON_TIMEOUT_MS) {
        const remainingSec = typeof oppLastSeen === 'number'
          ? Math.ceil((ABANDON_TIMEOUT_MS - (nowMs - oppLastSeen)) / 1000)
          : Math.ceil(ABANDON_TIMEOUT_MS / 1000);
        throw new ArbiterError('failed-precondition', `Opponent has not timed out (${remainingSec}s remaining).`);
      }

      const updated = {
        ...room,
        status: 'FINISHED',
        winnerUid: actorUid,
        endReason: 'ABANDON_TIMEOUT',
        updatedAt: nowMs
      };
      tx.set(roomPath, updated);
      const ratings = await this.#settleRatingsAndLeaderboards(tx, updated, nowMs);
      return { room: updated, ratings };
    });
  }

  async forfeitMatch(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const roomCode = typeof input.roomCode === 'string' ? input.roomCode.trim().toUpperCase() : '';
    if (!isRoomCode(roomCode)) throw new ArbiterError('invalid-argument', 'Invalid room code.');
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const roomPath = `rooms/${roomCode}`;
      const room = await tx.get(roomPath);
      if (!room) throw new ArbiterError('not-found', `Room ${roomCode} not found.`);
      if (!room.memberUids.includes(actorUid)) {
        throw new ArbiterError('permission-denied', 'Not a participant.');
      }
      if (room.status === 'WAITING' && room.hostId === actorUid) {
        const cancelled = { ...room, status: 'CANCELLED', updatedAt: nowMs };
        tx.set(roomPath, cancelled);
        return { room: cancelled, ratings: null };
      }
      if (room.status !== 'PLAYING') {
        throw new ArbiterError('failed-precondition', 'Match is not active.');
      }
      const winnerUid = actorUid === room.hostId ? room.guestId : room.hostId;
      const updated = {
        ...room,
        status: 'FINISHED',
        winnerUid,
        endReason: 'FORFEIT',
        updatedAt: nowMs
      };
      tx.set(roomPath, updated);
      const ratings = await this.#settleRatingsAndLeaderboards(tx, updated, nowMs);
      return { room: updated, ratings };
    });
  }

  /**
   * Race-free rematch creation: runs inside a single transaction so even simultaneous
   * rematch taps from host and guest create exactly ONE rematch room.
   */
  async requestOrAcceptRematch(uid, input = {}) {
    const actorUid = requireAuth(uid);
    const roomCode = typeof input.roomCode === 'string' ? input.roomCode.trim().toUpperCase() : '';
    if (!isRoomCode(roomCode)) throw new ArbiterError('invalid-argument', 'Invalid room code.');
    const nowMs = this.clock();

    return this.store.runTransaction(async (tx) => {
      const roomPath = `rooms/${roomCode}`;
      const room = await tx.get(roomPath);
      if (!room) throw new ArbiterError('not-found', `Room ${roomCode} not found.`);
      if (!room.memberUids.includes(actorUid)) {
        throw new ArbiterError('permission-denied', 'Not a participant.');
      }
      if (room.status !== 'FINISHED') {
        throw new ArbiterError('failed-precondition', 'Rematch is only available after match completion.');
      }
      if (room.rematchRoomCode) {
        return { roomCode: room.rematchRoomCode, created: false };
      }

      const amHost = actorUid === room.hostId;
      const nextHostReq = amHost ? true : Boolean(room.hostRematchRequested);
      const nextGuestReq = amHost ? Boolean(room.guestRematchRequested) : true;

      if (nextHostReq && nextGuestReq) {
        let newCode = '';
        for (let i = 0; i < 8; i += 1) {
          const candidate = generateRoomCode();
          const exists = await tx.get(`rooms/${candidate}`);
          if (!exists) {
            newCode = candidate;
            break;
          }
        }
        if (!newCode) throw new ArbiterError('resource-exhausted', 'Could not allocate rematch room.');

        const gameFields = initGameRoomFields(room.gameId, {
          pitsPerRow: room.pitsPerRow,
          startingStones: room.startingStones
        });
        const newRoom = {
          roomCode: newCode,
          ...gameFields,
          hostId: room.guestId, // Alternate first turn fairly on rematch
          hostName: room.guestName,
          hostRating: room.guestRating,
          guestId: room.hostId,
          guestName: room.hostName,
          guestRating: room.hostRating,
          memberUids: [room.guestId, room.hostId],
          status: 'PLAYING',
          publicRoom: false,
          hostReady: true,
          guestReady: true,
          hostLastSeenAt: nowMs,
          guestLastSeenAt: nowMs,
          hostRematchRequested: false,
          guestRematchRequested: false,
          rematchRoomCode: '',
          currentTurnUid: room.guestId,
          moveCount: 0,
          stateVersion: 0,
          lastMovePitIdx: -1,
          lastMoveByUid: '',
          lastMoveId: '',
          winnerUid: '',
          endReason: '',
          drawReason: '',
          createdAt: nowMs,
          updatedAt: nowMs
        };
        tx.set(`rooms/${newCode}`, newRoom);
        tx.set(roomPath, {
          ...room,
          hostRematchRequested: true,
          guestRematchRequested: true,
          rematchRoomCode: newCode,
          updatedAt: nowMs
        });
        return { roomCode: newCode, created: true, room: newRoom };
      }

      tx.set(roomPath, {
        ...room,
        hostRematchRequested: nextHostReq,
        guestRematchRequested: nextGuestReq,
        updatedAt: nowMs
      });
      return { roomCode: '', created: false };
    });
  }

  async #settleRatingsAndLeaderboards(tx, room, nowMs) {
    if (!room.hostId || !room.guestId) return null;
    const seasonId = currentSeasonId(nowMs);
    const eloField = eloFieldForGame(room.gameId);

    const hostProfile = (await tx.get(`users/${room.hostId}`)) ?? defaultProfile(room.hostId, room.hostName, nowMs);
    const guestProfile = (await tx.get(`users/${room.guestId}`)) ?? defaultProfile(room.guestId, room.guestName, nowMs);

    const hostResult = !room.winnerUid ? 'DRAW' : room.winnerUid === room.hostId ? 'WIN' : 'LOSS';
    const guestResult = !room.winnerUid ? 'DRAW' : room.winnerUid === room.guestId ? 'WIN' : 'LOSS';

    const hostElo = calculateElo(
      hostProfile[eloField] ?? DEFAULT_RATING,
      guestProfile[eloField] ?? DEFAULT_RATING,
      hostProfile.gamesPlayed ?? 0,
      hostResult
    );
    const guestElo = calculateElo(
      guestProfile[eloField] ?? DEFAULT_RATING,
      hostProfile[eloField] ?? DEFAULT_RATING,
      guestProfile.gamesPlayed ?? 0,
      guestResult
    );

    const updateOne = async (profile, oppName, myCap, oppCap, outcome, elo) => {
      const sameSeason = profile.seasonId === seasonId;
      const nextSeasonPoints = (sameSeason ? profile.seasonPoints ?? 0 : 0) + elo.seasonPointsEarned;
      const nextProfile = {
        ...profile,
        gamesPlayed: (profile.gamesPlayed ?? 0) + 1,
        gamesWon: (profile.gamesWon ?? 0) + (outcome === 'WIN' ? 1 : 0),
        gamesLost: (profile.gamesLost ?? 0) + (outcome === 'LOSS' ? 1 : 0),
        gamesDrawn: (profile.gamesDrawn ?? 0) + (outcome === 'DRAW' ? 1 : 0),
        totalCaptured: (profile.totalCaptured ?? 0) + myCap,
        [eloField]: elo.ratingAfter,
        seasonId,
        seasonPoints: nextSeasonPoints,
        lastActiveAt: nowMs,
        updatedAt: nowMs
      };
      tx.set(`users/${profile.userId}`, nextProfile);
      tx.set(`users/${profile.userId}/matches/${room.roomCode}`, {
        mode: 'ONLINE',
        gameId: room.gameId,
        roomCode: room.roomCode,
        opponentName: safeName(oppName),
        playerCaptured: myCap,
        opponentCaptured: oppCap,
        outcome,
        ratingBefore: elo.ratingBefore,
        ratingAfter: elo.ratingAfter,
        seasonId,
        endedReason: room.endReason,
        createdAt: nowMs
      });

      for (const boardKey of [allTimeBoardKey(room.gameId), seasonalBoardKey(room.gameId, seasonId)]) {
        const entryPath = `leaderboards/${boardKey}/entries/${profile.userId}`;
        const existing = await tx.get(entryPath);
        const resetSeason = boardKey.endsWith(seasonId) && existing && existing.seasonId !== seasonId;
        const wins = (resetSeason ? 0 : existing?.wins ?? 0) + (outcome === 'WIN' ? 1 : 0);
        const losses = (resetSeason ? 0 : existing?.losses ?? 0) + (outcome === 'LOSS' ? 1 : 0);
        const draws = (resetSeason ? 0 : existing?.draws ?? 0) + (outcome === 'DRAW' ? 1 : 0);
        tx.set(entryPath, {
          userId: profile.userId,
          boardKey,
          gameId: room.gameId,
          displayName: safeName(profile.displayName),
          rating: elo.ratingAfter,
          gamesPlayed: wins + losses + draws,
          wins,
          losses,
          draws,
          seasonId,
          seasonPoints: (resetSeason ? 0 : existing?.seasonPoints ?? 0) + elo.seasonPointsEarned,
          updatedAt: nowMs
        });
      }
    };

    await updateOne(hostProfile, room.guestName, room.hostCaptured, room.guestCaptured, hostResult, hostElo);
    await updateOne(guestProfile, room.hostName, room.guestCaptured, room.hostCaptured, guestResult, guestElo);

    return {
      host: { uid: room.hostId, ...hostElo, outcome: hostResult },
      guest: { uid: room.guestId, ...guestElo, outcome: guestResult }
    };
  }
}
