// Authoritative server-side Tsoro 4-Row engine (mirrors TsoroEngine.kt exactly).

export const MAX_CASCADE_SOW_STEPS = 120;
export const MAX_NO_CAPTURE_MOVES = 120;

export function createInitialTsoroState(pitsPerRow = 8, startingStones = 2) {
  if (pitsPerRow !== 6 && pitsPerRow !== 8) {
    throw new Error(`Invalid pitsPerRow: ${pitsPerRow}`);
  }
  if (startingStones < 1 || startingStones > 6) {
    throw new Error(`Invalid startingStones: ${startingStones}`);
  }
  const sideSize = pitsPerRow * 2;
  return {
    pitsPerRow,
    startingStones,
    bottomPits: Array(sideSize).fill(startingStones),
    topPits: Array(sideSize).fill(startingStones),
    bottomCaptured: 0,
    topCaptured: 0,
    currentTurn: 'BOTTOM',
    moveCount: 0,
    isGameOver: false,
    winner: null,
    noCaptureMoves: 0,
    drawReason: null,
    lastMovePitIdx: null
  };
}

export function isInnerPit(player, loopIdx, pitsPerRow) {
  return player === 'BOTTOM' ? loopIdx >= pitsPerRow : loopIdx < pitsPerRow;
}

export function oppositeOpponentPits(loopIdx, pitsPerRow) {
  return [2 * pitsPerRow - 1 - loopIdx, loopIdx];
}

export function isValidTsoroMove(state, pitIdx, player = state.currentTurn) {
  if (state.isGameOver) return false;
  const pits = player === 'BOTTOM' ? state.bottomPits : state.topPits;
  return Number.isInteger(pitIdx) && pitIdx >= 0 && pitIdx < pits.length && pits[pitIdx] > 0;
}

export function executeTsoroMove(state, startPitIdx) {
  const player = state.currentTurn;
  const cols = state.pitsPerRow;
  const sideSize = cols * 2;
  const ownPits = (player === 'BOTTOM' ? state.bottomPits : state.topPits).slice();
  const oppPits = (player === 'BOTTOM' ? state.topPits : state.bottomPits).slice();

  if (!Number.isInteger(startPitIdx) || startPitIdx < 0 || startPitIdx >= sideSize || ownPits[startPitIdx] <= 0) {
    throw new Error(`Illegal Tsoro move at pit ${startPitIdx}`);
  }

  let bottomCap = state.bottomCaptured;
  let topCap = state.topCaptured;
  let currentIdx = startPitIdx;
  let sowLaps = 0;
  let lastLandingIdx = startPitIdx;
  let totalCaptured = 0;

  while (sowLaps < MAX_CASCADE_SOW_STEPS) {
    const hand = ownPits[currentIdx];
    if (hand <= 0) break;
    ownPits[currentIdx] = 0;

    let remaining = hand;
    let cursor = currentIdx;
    let wasOccupiedBeforeLanding = false;

    while (remaining > 0) {
      cursor = (cursor + 1) % sideSize;
      wasOccupiedBeforeLanding = ownPits[cursor] > 0;
      ownPits[cursor] += 1;
      remaining -= 1;
    }

    lastLandingIdx = cursor;
    sowLaps += 1;

    if (wasOccupiedBeforeLanding) {
      currentIdx = cursor;
    } else {
      if (isInnerPit(player, cursor, cols)) {
        const [oppInnerIdx, oppOuterIdx] = oppositeOpponentPits(cursor, cols);
        const oppInnerStones = oppPits[oppInnerIdx];
        if (oppInnerStones > 0) {
          const oppOuterStones = oppPits[oppOuterIdx];
          oppPits[oppInnerIdx] = 0;
          oppPits[oppOuterIdx] = 0;
          const gained = oppInnerStones + oppOuterStones;
          totalCaptured += gained;
          if (player === 'BOTTOM') bottomCap += gained;
          else topCap += gained;
        }
      }
      break;
    }
  }

  const nextPlayer = player === 'BOTTOM' ? 'TOP' : 'BOTTOM';
  const nextHasMoves = oppPits.some((c) => c > 0);
  const ownHasMoves = ownPits.some((c) => c > 0);
  const nextNoCaptureMoves = totalCaptured > 0 ? 0 : (state.noCaptureMoves ?? 0) + 1;
  const noCaptureDraw = nextNoCaptureMoves >= MAX_NO_CAPTURE_MOVES;
  const isGameOver = !nextHasMoves || !ownHasMoves || noCaptureDraw;

  let winner = null;
  if (isGameOver) {
    if (bottomCap > topCap) winner = 'BOTTOM';
    else if (topCap > bottomCap) winner = 'TOP';
  }

  const drawReason = isGameOver && winner === null
    ? (noCaptureDraw ? `No-capture limit (${MAX_NO_CAPTURE_MOVES} moves)` : 'Equal captures draw')
    : null;

  return {
    totalCaptured,
    finalLandingPitIdx: lastLandingIdx,
    finalState: {
      pitsPerRow: cols,
      startingStones: state.startingStones,
      bottomPits: player === 'BOTTOM' ? ownPits : oppPits,
      topPits: player === 'TOP' ? ownPits : oppPits,
      bottomCaptured: bottomCap,
      topCaptured: topCap,
      currentTurn: isGameOver ? player : nextPlayer,
      moveCount: (state.moveCount ?? 0) + 1,
      isGameOver,
      winner,
      noCaptureMoves: nextNoCaptureMoves,
      drawReason,
      lastMovePitIdx: lastLandingIdx
    }
  };
}
