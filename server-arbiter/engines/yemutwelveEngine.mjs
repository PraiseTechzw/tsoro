// Authoritative server-side Tsoro Yemutwelve engine (mirrors YemutwelveEngine.kt exactly).

export const DEFAULT_YEMUTWELVE_RULES = Object.freeze({
  piecesPerPlayer: 12,
  includeDiagonals: true,
  protectMills: true,
  allowFlyingAtThree: true,
  noCaptureMoveLimit: 50
});

const BASE_EDGES = [];
for (const b of [0, 8, 16]) {
  for (let i = 0; i < 8; i += 1) {
    BASE_EDGES.push([b + i, b + ((i + 1) % 8)]);
  }
}
for (const s of [1, 3, 5, 7]) {
  BASE_EDGES.push([s, s + 8], [s + 8, s + 16]);
}

const DIAGONAL_EDGES = [0, 2, 4, 6].flatMap((c) => [[c, c + 8], [c + 8, c + 16]]);

const BASE_MILLS = [];
for (const b of [0, 8, 16]) {
  BASE_MILLS.push([b, b + 1, b + 2], [b + 2, b + 3, b + 4], [b + 4, b + 5, b + 6], [b + 6, b + 7, b]);
}
for (const s of [1, 3, 5, 7]) {
  BASE_MILLS.push([s, s + 8, s + 16]);
}

const DIAGONAL_MILLS = [
  [0, 8, 16],
  [2, 10, 18],
  [4, 12, 20],
  [6, 14, 22]
];

function opp(player) {
  return player === 'ONE' ? 'TWO' : 'ONE';
}

function millLines(rules) {
  return rules.includeDiagonals ? [...BASE_MILLS, ...DIAGONAL_MILLS] : BASE_MILLS;
}

function neighbors(node, rules) {
  const edges = rules.includeDiagonals ? [...BASE_EDGES, ...DIAGONAL_EDGES] : BASE_EDGES;
  const set = new Set();
  for (const [a, b] of edges) {
    if (a === node) set.add(b);
    if (b === node) set.add(a);
  }
  return [...set];
}

function isInMill(board, node, player, rules) {
  return millLines(rules).some((line) => line.includes(node) && line.every((i) => board[i] === player));
}

function findFormedMill(board, changedNode, player, rules) {
  return millLines(rules).find((line) => line.includes(changedNode) && line.every((i) => board[i] === player)) ?? null;
}

function onBoardCount(board, player) {
  return board.filter((p) => p === player).length;
}

function positionHashKey(state) {
  const b = state.board.map((p) => (p === 'ONE' ? '1' : p === 'TWO' ? '2' : '.')).join('');
  const pOrd = state.currentPlayer === 'ONE' ? 0 : 1;
  const phOrd = state.phase === 'PLACEMENT' ? 0 : state.phase === 'MOVEMENT' ? 1 : 2;
  return `${b}:${pOrd}:${phOrd}:${state.pendingCapture ? 'C' : 'M'}:${state.p1Placed}:${state.p2Placed}:${state.rules.includeDiagonals ? 'D' : 'O'}${state.rules.protectMills ? 'P' : 'N'}${state.rules.allowFlyingAtThree ? 'F' : 'S'}`;
}

export function createInitialYemutwelveState(rules = {}) {
  return {
    board: Array(24).fill(null),
    currentPlayer: 'ONE',
    p1Placed: 0,
    p2Placed: 0,
    p1Captured: 0,
    p2Captured: 0,
    pendingCapture: false,
    lastMillLine: null,
    phase: 'PLACEMENT',
    winner: null,
    isDraw: false,
    drawReason: null,
    rules: { ...DEFAULT_YEMUTWELVE_RULES, ...rules },
    moveCount: 0,
    movesSinceCapture: 0,
    positionCounts: {}
  };
}

export function getCapturableNodes(state, capturer = state.currentPlayer) {
  const enemy = opp(capturer);
  const oppNodes = [];
  for (let i = 0; i < 24; i += 1) {
    if (state.board[i] === enemy) oppNodes.push(i);
  }
  if (!state.rules.protectMills) return oppNodes;
  const unprotected = oppNodes.filter((n) => !isInMill(state.board, n, enemy, state.rules));
  return unprotected.length > 0 ? unprotected : oppNodes;
}

export function getLegalYemutwelveMoves(state) {
  if (state.phase === 'FINISHED') return [];
  if (state.pendingCapture) {
    return getCapturableNodes(state).map((target) => ({ type: 'CAPTURE', target }));
  }
  const player = state.currentPlayer;
  if (state.phase === 'PLACEMENT') {
    const placed = player === 'ONE' ? state.p1Placed : state.p2Placed;
    if (state.rules.piecesPerPlayer - placed <= 0) return [];
    const out = [];
    for (let i = 0; i < 24; i += 1) {
      if (state.board[i] === null) out.push({ type: 'PLACE', to: i });
    }
    return out;
  }
  const canFly = state.rules.allowFlyingAtThree && onBoardCount(state.board, player) === 3;
  const empties = [];
  for (let i = 0; i < 24; i += 1) {
    if (state.board[i] === null) empties.push(i);
  }
  const moves = [];
  for (let from = 0; from < 24; from += 1) {
    if (state.board[from] !== player) continue;
    const targets = canFly ? empties : neighbors(from, state.rules).filter((n) => state.board[n] === null);
    for (const to of targets) {
      moves.push({ type: 'MOVE', from, to, isFlying: canFly });
    }
  }
  return moves;
}

function advanceTurn(state) {
  const nextPlayer = opp(state.currentPlayer);
  const allPlaced = state.p1Placed >= state.rules.piecesPerPlayer && state.p2Placed >= state.rules.piecesPerPlayer;
  const nextPhase = allPlaced ? 'MOVEMENT' : 'PLACEMENT';

  if (allPlaced && onBoardCount(state.board, nextPlayer) < 3) {
    return { ...state, phase: 'FINISHED', winner: state.currentPlayer, currentPlayer: nextPlayer };
  }

  const candidate = { ...state, currentPlayer: nextPlayer, phase: nextPhase };
  const nextLegal = getLegalYemutwelveMoves(candidate);

  let updatedCounts = candidate.positionCounts ?? {};
  let seen = 0;
  if (nextPhase === 'MOVEMENT') {
    const key = positionHashKey(candidate);
    updatedCounts = { ...updatedCounts };
    seen = (updatedCounts[key] ?? 0) + 1;
    updatedCounts[key] = seen;
  }

  if (nextLegal.length === 0 && nextPhase === 'PLACEMENT' && state.board.every((c) => c !== null)) {
    return {
      ...candidate,
      phase: 'FINISHED',
      isDraw: true,
      drawReason: 'Board filled with no mills — standoff draw'
    };
  }
  if (nextLegal.length === 0) {
    return { ...candidate, phase: 'FINISHED', winner: state.currentPlayer };
  }
  if (seen >= 3) {
    return {
      ...candidate,
      phase: 'FINISHED',
      isDraw: true,
      drawReason: 'Threefold repetition',
      positionCounts: updatedCounts
    };
  }
  if (state.movesSinceCapture >= state.rules.noCaptureMoveLimit) {
    return {
      ...candidate,
      phase: 'FINISHED',
      isDraw: true,
      drawReason: `No-capture limit (${state.rules.noCaptureMoveLimit} plies)`,
      positionCounts: updatedCounts
    };
  }
  return { ...candidate, positionCounts: updatedCounts };
}

export function applyYemutwelveMove(state, moveInput) {
  if (state.phase === 'FINISHED') throw new Error('Yemutwelve game already finished');
  const legal = getLegalYemutwelveMoves(state);
  const move = legal.find((m) =>
    m.type === moveInput.type &&
    ((m.type === 'PLACE' && m.to === moveInput.to) ||
      (m.type === 'MOVE' && m.from === moveInput.from && m.to === moveInput.to) ||
      (m.type === 'CAPTURE' && m.target === moveInput.target))
  );
  if (!move) throw new Error('Illegal Yemutwelve move');

  const player = state.currentPlayer;
  const nextBoard = state.board.slice();

  if (move.type === 'PLACE') {
    nextBoard[move.to] = player;
    const p1Placed = state.p1Placed + (player === 'ONE' ? 1 : 0);
    const p2Placed = state.p2Placed + (player === 'TWO' ? 1 : 0);
    const mill = findFormedMill(nextBoard, move.to, player, state.rules);
    if (mill && nextBoard.some((c) => c === opp(player))) {
      return {
        ...state,
        board: nextBoard,
        p1Placed,
        p2Placed,
        pendingCapture: true,
        lastMillLine: mill,
        moveCount: state.moveCount + 1
      };
    }
    return advanceTurn({
      ...state,
      board: nextBoard,
      p1Placed,
      p2Placed,
      pendingCapture: false,
      lastMillLine: null,
      moveCount: state.moveCount + 1,
      movesSinceCapture: state.movesSinceCapture + 1
    });
  }

  if (move.type === 'MOVE') {
    nextBoard[move.from] = null;
    nextBoard[move.to] = player;
    const mill = findFormedMill(nextBoard, move.to, player, state.rules);
    if (mill && nextBoard.some((c) => c === opp(player))) {
      return {
        ...state,
        board: nextBoard,
        pendingCapture: true,
        lastMillLine: mill,
        moveCount: state.moveCount + 1
      };
    }
    return advanceTurn({
      ...state,
      board: nextBoard,
      pendingCapture: false,
      lastMillLine: null,
      moveCount: state.moveCount + 1,
      movesSinceCapture: state.movesSinceCapture + 1
    });
  }

  // CAPTURE
  nextBoard[move.target] = null;
  return advanceTurn({
    ...state,
    board: nextBoard,
    p1Captured: state.p1Captured + (player === 'ONE' ? 1 : 0),
    p2Captured: state.p2Captured + (player === 'TWO' ? 1 : 0),
    pendingCapture: false,
    lastMillLine: null,
    moveCount: state.moveCount + 1,
    movesSinceCapture: 0,
    positionCounts: {}
  });
}
