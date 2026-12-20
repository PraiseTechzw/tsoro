// Authoritative server-side Draft 8x8 engine (mirrors DraftEngine.kt exactly).

const ALL_DIRS = [[-1, -1], [-1, 1], [1, -1], [1, 1]];

export const DEFAULT_DRAFT_RULES = Object.freeze({
  mandatoryCaptures: true,
  maximumCapture: true,
  backwardCaptureForMen: true,
  flyingKings: true,
  midJumpCrowning: 'STOP_AND_CROWN', // or 'CROWN_AND_CONTINUE'
  blowRuleEnabled: false,
  touchMoveEnabled: false,
  noProgressMoveLimit: 40,
  endgameMoveLimit: 24
});

function opp(player) {
  return player === 'ONE' ? 'TWO' : 'ONE';
}

function forwardRowDir(player) {
  return player === 'ONE' ? -1 : 1;
}

function promotionRow(player) {
  return player === 'ONE' ? 0 : 7;
}

function inBounds(r, c) {
  return r >= 0 && r <= 7 && c >= 0 && c <= 7;
}

function cloneBoard(board) {
  return board.map((row) => row.map((p) => (p ? { owner: p.owner, isKing: p.isKing } : null)));
}

export function createInitialDraftState(rules = {}) {
  const merged = { ...DEFAULT_DRAFT_RULES, ...rules };
  const board = Array.from({ length: 8 }, (_, r) =>
    Array.from({ length: 8 }, (_, c) => {
      const isDark = (r + c) % 2 === 1;
      if (isDark && r <= 2) return { owner: 'TWO', isKing: false };
      if (isDark && r >= 5) return { owner: 'ONE', isKing: false };
      return null;
    })
  );
  return {
    board,
    currentPlayer: 'ONE',
    phase: 'PLAYING',
    winner: null,
    isDraw: false,
    drawReason: null,
    rules: merged,
    lockedJumpSquare: null,
    pendingBlow: null,
    p1Captured: 0,
    p2Captured: 0,
    moveCount: 0,
    noProgressPlies: 0,
    endgamePlies: 0,
    positionCounts: {}
  };
}

function positionHashKey(state) {
  let key = '';
  for (let r = 0; r < 8; r += 1) {
    for (let c = 0; c < 8; c += 1) {
      if ((r + c) % 2 === 1) {
        const p = state.board[r][c];
        if (!p) key += '.';
        else if (p.owner === 'ONE') key += p.isKing ? 'W' : 'w';
        else key += p.isKing ? 'B' : 'b';
      }
    }
  }
  key += `:${state.currentPlayer === 'ONE' ? 0 : 1}`;
  if (state.lockedJumpSquare) key += `L${state.lockedJumpSquare.row}${state.lockedJumpSquare.col}`;
  return key;
}

function quietMovesFrom(board, from, piece, rules) {
  const dirs = piece.isKing
    ? ALL_DIRS
    : [[forwardRowDir(piece.owner), -1], [forwardRowDir(piece.owner), 1]];
  const moves = [];
  for (const [dr, dc] of dirs) {
    if (piece.isKing && rules.flyingKings) {
      let r = from.row + dr;
      let c = from.col + dc;
      while (inBounds(r, c) && board[r][c] === null) {
        moves.push({ from, to: { row: r, col: c }, captured: null, promotes: false });
        r += dr;
        c += dc;
      }
    } else {
      const r = from.row + dr;
      const c = from.col + dc;
      if (inBounds(r, c) && board[r][c] === null) {
        moves.push({
          from,
          to: { row: r, col: c },
          captured: null,
          promotes: !piece.isKing && r === promotionRow(piece.owner)
        });
      }
    }
  }
  return moves;
}

function capturesFrom(board, from, player, rules) {
  const piece = board[from.row]?.[from.col];
  if (!piece || piece.owner !== player) return [];
  const enemy = opp(player);
  const canBack = piece.isKing || rules.backwardCaptureForMen;
  const dirs = canBack ? ALL_DIRS : [[forwardRowDir(player), -1], [forwardRowDir(player), 1]];
  const moves = [];

  for (const [dr, dc] of dirs) {
    if (piece.isKing && rules.flyingKings) {
      let r = from.row + dr;
      let c = from.col + dc;
      while (inBounds(r, c) && board[r][c] === null) {
        r += dr;
        c += dc;
      }
      if (inBounds(r, c) && board[r][c]?.owner === enemy) {
        const enemySq = { row: r, col: c };
        let lr = r + dr;
        let lc = c + dc;
        while (inBounds(lr, lc) && board[lr][lc] === null) {
          moves.push({ from, to: { row: lr, col: lc }, captured: enemySq, promotes: false });
          lr += dr;
          lc += dc;
        }
      }
    } else {
      const mr = from.row + dr;
      const mc = from.col + dc;
      const lr = from.row + dr * 2;
      const lc = from.col + dc * 2;
      if (inBounds(lr, lc) && board[mr]?.[mc]?.owner === enemy && board[lr][lc] === null) {
        moves.push({
          from,
          to: { row: lr, col: lc },
          captured: { row: mr, col: mc },
          promotes: !piece.isKing && lr === promotionRow(player)
        });
      }
    }
  }
  return moves;
}

function maxCaptureLengthAfter(board, move, player, rules, depth) {
  if (depth > 14) return depth;
  const piece = board[move.from.row]?.[move.from.col];
  if (!piece) return depth;
  const next = cloneBoard(board);
  next[move.from.row][move.from.col] = null;
  if (move.captured) next[move.captured.row][move.captured.col] = null;
  if (move.promotes && rules.midJumpCrowning === 'STOP_AND_CROWN') return depth;
  next[move.to.row][move.to.col] = { owner: piece.owner, isKing: piece.isKing || move.promotes };
  const followUps = capturesFrom(next, move.to, player, rules);
  if (followUps.length === 0) return depth;
  return Math.max(...followUps.map((m) => maxCaptureLengthAfter(next, m, player, rules, depth + 1)));
}

function filterToMaxCapture(state, captures) {
  const scored = captures.map((move) => ({
    move,
    len: maxCaptureLengthAfter(state.board, move, state.currentPlayer, state.rules, 1)
  }));
  const maxLen = Math.max(...scored.map((s) => s.len));
  return scored.filter((s) => s.len === maxLen).map((s) => s.move);
}

function findAllCaptures(board, player, rules) {
  const out = [];
  for (let r = 0; r < 8; r += 1) {
    for (let c = 0; c < 8; c += 1) {
      if (board[r][c]?.owner === player) {
        out.push(...capturesFrom(board, { row: r, col: c }, player, rules));
      }
    }
  }
  return out;
}

export function getLegalDraftMoves(state) {
  if (state.phase === 'FINISHED') return [];
  if (state.lockedJumpSquare) {
    return capturesFrom(state.board, state.lockedJumpSquare, state.currentPlayer, state.rules);
  }
  const captures = [];
  const quiets = [];
  for (let r = 0; r < 8; r += 1) {
    for (let c = 0; c < 8; c += 1) {
      const p = state.board[r][c];
      if (!p || p.owner !== state.currentPlayer) continue;
      const from = { row: r, col: c };
      captures.push(...capturesFrom(state.board, from, state.currentPlayer, state.rules));
      quiets.push(...quietMovesFrom(state.board, from, p, state.rules));
    }
  }
  if (captures.length > 0 && state.rules.mandatoryCaptures) {
    const filtered = state.rules.maximumCapture ? filterToMaxCapture(state, captures) : captures;
    return state.rules.blowRuleEnabled ? [...filtered, ...quiets] : filtered;
  }
  return captures.length > 0 ? [...captures, ...quiets] : quiets;
}

function countPieces(board, player) {
  let count = 0;
  for (let r = 0; r < 8; r += 1) {
    for (let c = 0; c < 8; c += 1) {
      if (board[r][c]?.owner === player) count += 1;
    }
  }
  return count;
}

function evaluateEndgameAndDraws(state) {
  const p1 = countPieces(state.board, 'ONE');
  const p2 = countPieces(state.board, 'TWO');
  if (p1 === 0) return { ...state, phase: 'FINISHED', winner: 'TWO' };
  if (p2 === 0) return { ...state, phase: 'FINISHED', winner: 'ONE' };

  if (getLegalDraftMoves(state).length === 0) {
    return { ...state, phase: 'FINISHED', winner: opp(state.currentPlayer) };
  }

  const key = positionHashKey(state);
  const counts = { ...(state.positionCounts ?? {}) };
  const seen = (counts[key] ?? 0) + 1;
  counts[key] = seen;

  const fewPieces = (p1 + p2) <= 4;
  const endgamePlies = fewPieces ? (state.endgamePlies ?? 0) + 1 : 0;

  if (seen >= 3) {
    return { ...state, phase: 'FINISHED', isDraw: true, drawReason: 'Threefold repetition', positionCounts: counts };
  }
  if (state.noProgressPlies >= state.rules.noProgressMoveLimit) {
    return {
      ...state,
      phase: 'FINISHED',
      isDraw: true,
      drawReason: `No-progress limit (${state.rules.noProgressMoveLimit} plies)`,
      positionCounts: counts
    };
  }
  if (fewPieces && endgamePlies >= state.rules.endgameMoveLimit) {
    return {
      ...state,
      phase: 'FINISHED',
      isDraw: true,
      drawReason: `Endgame move limit (${state.rules.endgameMoveLimit} plies)`,
      positionCounts: counts,
      endgamePlies
    };
  }
  return { ...state, positionCounts: counts, endgamePlies };
}

export function applyDraftMove(state, moveInput) {
  if (state.phase === 'FINISHED') throw new Error('Draft game already finished');
  const legal = getLegalDraftMoves(state);
  const move = legal.find(
    (m) =>
      m.from.row === moveInput.from?.row &&
      m.from.col === moveInput.from?.col &&
      m.to.row === moveInput.to?.row &&
      m.to.col === moveInput.to?.col
  );
  if (!move) throw new Error('Illegal Draft move');

  const player = state.currentPlayer;
  const rules = state.rules;
  const movingPiece = state.board[move.from.row][move.from.col];

  let newBlow = null;
  if (!move.captured && rules.mandatoryCaptures && rules.blowRuleEnabled && !state.lockedJumpSquare) {
    const allCaps = findAllCaptures(state.board, player, rules);
    if (allCaps.length > 0) {
      const samePiece = allCaps.find((c) => c.from.row === move.from.row && c.from.col === move.from.col);
      newBlow = {
        offendingSquare: samePiece ? move.to : allCaps[0].from,
        offender: player,
        penaltyBy: opp(player)
      };
    }
  }

  const nextBoard = cloneBoard(state.board);
  nextBoard[move.from.row][move.from.col] = null;
  if (move.captured) nextBoard[move.captured.row][move.captured.col] = null;
  nextBoard[move.to.row][move.to.col] = {
    owner: movingPiece.owner,
    isKing: movingPiece.isKing || move.promotes
  };

  const canContinue =
    move.captured !== null &&
    !(move.promotes && rules.midJumpCrowning === 'STOP_AND_CROWN') &&
    capturesFrom(nextBoard, move.to, player, rules).length > 0;

  const base = {
    ...state,
    board: nextBoard,
    p1Captured: state.p1Captured + (move.captured && player === 'ONE' ? 1 : 0),
    p2Captured: state.p2Captured + (move.captured && player === 'TWO' ? 1 : 0),
    pendingBlow: canContinue ? null : newBlow,
    moveCount: state.moveCount + (canContinue ? 0 : 1),
    noProgressPlies: move.captured || !movingPiece.isKing ? 0 : state.noProgressPlies + 1
  };

  if (canContinue) {
    return { ...base, lockedJumpSquare: move.to };
  }
  return evaluateEndgameAndDraws({ ...base, currentPlayer: opp(player), lockedJumpSquare: null });
}

export function applyDraftBlowPenalty(state) {
  if (state.phase === 'FINISHED') throw new Error('Draft game already finished');
  const blow = state.pendingBlow;
  if (!blow) throw new Error('No pending Kufuridza blow penalty');
  const nextBoard = cloneBoard(state.board);
  const removed = nextBoard[blow.offendingSquare.row]?.[blow.offendingSquare.col];
  if (!removed || removed.owner !== blow.offender) {
    return { ...state, pendingBlow: null };
  }
  nextBoard[blow.offendingSquare.row][blow.offendingSquare.col] = null;
  return evaluateEndgameAndDraws({
    ...state,
    board: nextBoard,
    pendingBlow: null,
    p1Captured: state.p1Captured + (blow.penaltyBy === 'ONE' ? 1 : 0),
    p2Captured: state.p2Captured + (blow.penaltyBy === 'TWO' ? 1 : 0),
    noProgressPlies: 0
  });
}
