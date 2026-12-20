// Authoritative server-side Tsoro Yematatu engine (mirrors YematatuEngine.kt exactly).

export const DEFAULT_YEMATATU_RULES = Object.freeze({
  allowJumping: true,
  allowEarlyPlacementWin: true,
  repetitionLimit: 3
});

export const YEMATATU_EDGES = [
  [0, 1], [1, 4],
  [0, 3], [3, 6],
  [0, 2], [2, 5],
  [1, 2], [2, 3],
  [4, 5], [5, 6]
];

export const YEMATATU_WINNING_LINES = [
  [0, 1, 4],
  [0, 3, 6],
  [0, 2, 5],
  [1, 2, 3],
  [4, 5, 6]
];

const ADJACENCY = Array.from({ length: 7 }, () => new Set());
for (const [a, b] of YEMATATU_EDGES) {
  ADJACENCY[a].add(b);
  ADJACENCY[b].add(a);
}

function opp(player) {
  return player === 'ONE' ? 'TWO' : 'ONE';
}

export function createInitialYematatuState(rules = {}) {
  return {
    board: Array(7).fill(null),
    currentPlayer: 'ONE',
    p1Placed: 0,
    p2Placed: 0,
    phase: 'PLACEMENT',
    winner: null,
    winningLine: null,
    isDraw: false,
    drawReason: null,
    rules: { ...DEFAULT_YEMATATU_RULES, ...rules },
    moveCount: 0,
    positionCounts: {}
  };
}

function positionKey(state) {
  const b = state.board.map((p) => (p === 'ONE' ? '1' : p === 'TWO' ? '2' : '.')).join('');
  const pOrd = state.currentPlayer === 'ONE' ? 0 : 1;
  const phOrd = state.phase === 'PLACEMENT' ? 0 : state.phase === 'MOVEMENT' ? 1 : 2;
  return `${b}:${pOrd}:${phOrd}`;
}

export function getLegalYematatuMoves(state) {
  if (state.phase === 'FINISHED') return [];
  if (state.phase === 'PLACEMENT') {
    const out = [];
    for (let i = 0; i < 7; i += 1) {
      if (state.board[i] === null) out.push({ type: 'PLACE', to: i });
    }
    return out;
  }
  const moves = [];
  for (let from = 0; from < 7; from += 1) {
    if (state.board[from] !== state.currentPlayer) continue;
    for (const to of ADJACENCY[from]) {
      if (state.board[to] === null) {
        moves.push({ type: 'SLIDE', from, to, isJump: false, jumpedNode: null });
      }
    }
    if (state.rules.allowJumping) {
      for (const [a, b, c] of YEMATATU_WINNING_LINES) {
        if (from === a && state.board[b] !== null && state.board[c] === null) {
          moves.push({ type: 'SLIDE', from: a, to: c, isJump: true, jumpedNode: b });
        } else if (from === c && state.board[b] !== null && state.board[a] === null) {
          moves.push({ type: 'SLIDE', from: c, to: a, isJump: true, jumpedNode: b });
        }
      }
    }
  }
  return moves;
}

export function applyYematatuMove(state, moveInput) {
  if (state.phase === 'FINISHED') throw new Error('Yematatu game already finished');
  const legal = getLegalYematatuMoves(state);
  const move = legal.find((m) =>
    m.type === moveInput.type &&
    m.to === moveInput.to &&
    (m.type === 'PLACE' || m.from === moveInput.from)
  );
  if (!move) throw new Error('Illegal Yematatu move');

  const player = state.currentPlayer;
  const nextBoard = state.board.slice();
  let p1Placed = state.p1Placed;
  let p2Placed = state.p2Placed;

  if (move.type === 'PLACE') {
    nextBoard[move.to] = player;
    if (player === 'ONE') p1Placed += 1;
    else p2Placed += 1;
  } else {
    nextBoard[move.from] = null;
    nextBoard[move.to] = player;
  }

  const allPlaced = p1Placed === 3 && p2Placed === 3;
  const winAllowed = state.rules.allowEarlyPlacementWin || allPlaced || state.phase === 'MOVEMENT';
  const winLine = winAllowed
    ? YEMATATU_WINNING_LINES.find((line) => line.every((i) => nextBoard[i] === player)) ?? null
    : null;

  if (winLine) {
    return {
      ...state,
      board: nextBoard,
      p1Placed,
      p2Placed,
      phase: 'FINISHED',
      winner: player,
      winningLine: winLine,
      isDraw: false,
      drawReason: null,
      moveCount: state.moveCount + 1
    };
  }

  const nextPhase = allPlaced ? 'MOVEMENT' : 'PLACEMENT';
  const temp = {
    ...state,
    board: nextBoard,
    currentPlayer: opp(player),
    p1Placed,
    p2Placed,
    phase: nextPhase,
    moveCount: state.moveCount + 1
  };

  const key = positionKey(temp);
  const counts = { ...(state.positionCounts ?? {}) };
  const seen = (counts[key] ?? 0) + 1;
  counts[key] = seen;

  if (getLegalYematatuMoves(temp).length === 0) {
    return { ...temp, phase: 'FINISHED', isDraw: true, drawReason: 'No legal moves left', positionCounts: counts };
  }
  if (nextPhase === 'MOVEMENT' && seen >= state.rules.repetitionLimit) {
    return { ...temp, phase: 'FINISHED', isDraw: true, drawReason: 'Threefold repetition', positionCounts: counts };
  }
  if (nextPhase === 'MOVEMENT' && temp.moveCount >= 40) {
    return { ...temp, phase: 'FINISHED', isDraw: true, drawReason: 'Move limit reached', positionCounts: counts };
  }
  return { ...temp, positionCounts: counts };
}
