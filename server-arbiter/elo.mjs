// Mirrors EloRatingSystem.kt exactly for server-authoritative rating & season updates.

export const DEFAULT_RATING = 1200;
export const MIN_RATING = 100;
export const MAX_RATING = 4000;

export const SCORE = Object.freeze({
  WIN: 1.0,
  DRAW: 0.5,
  LOSS: 0.0
});

export function clamp(val, min, max) {
  return Math.max(min, Math.min(max, val));
}

export function kFactor(rating, gamesPlayed) {
  if (gamesPlayed < 10) return 32;
  if (rating >= 2000) return 16;
  return 24;
}

export function expectedScore(playerRating, opponentRating) {
  return 1.0 / (1.0 + Math.pow(10.0, (opponentRating - playerRating) / 400.0));
}

export function calculateElo(playerRating, opponentRating, playerGamesPlayed, resultKey) {
  const safePlayer = clamp(Math.trunc(playerRating), MIN_RATING, MAX_RATING);
  const safeOpponent = clamp(Math.trunc(opponentRating), MIN_RATING, MAX_RATING);
  const k = kFactor(safePlayer, Math.max(0, Math.trunc(playerGamesPlayed)));
  const expected = expectedScore(safePlayer, safeOpponent);
  const score = SCORE[resultKey];
  if (score === undefined) throw new Error(`Invalid result key: ${resultKey}`);

  const rawDelta = Math.round(k * (score - expected));
  const ratingAfter = clamp(safePlayer + rawDelta, MIN_RATING, MAX_RATING);
  const seasonPointsEarned =
    resultKey === 'WIN'
      ? 30 + (safeOpponent > safePlayer ? Math.min(20, Math.trunc((safeOpponent - safePlayer) / 25)) : 0)
      : resultKey === 'DRAW'
        ? 12
        : 5;

  return {
    ratingBefore: safePlayer,
    ratingAfter,
    delta: ratingAfter - safePlayer,
    kFactor: k,
    seasonPointsEarned
  };
}

export function currentSeasonId(nowMs = Date.now()) {
  const d = new Date(nowMs);
  const year = d.getUTCFullYear();
  const quarter = Math.floor(d.getUTCMonth() / 3) + 1;
  return `${year}_s${quarter}`;
}

export function allTimeBoardKey(gameId) {
  return `${String(gameId).toLowerCase()}_all_time`;
}

export function seasonalBoardKey(gameId, seasonId = currentSeasonId()) {
  return `${String(gameId).toLowerCase()}_${seasonId}`;
}

export function eloFieldForGame(gameId) {
  switch (gameId) {
    case 'DRAFT': return 'eloDraft';
    case 'YEMATATU': return 'eloYematatu';
    case 'YEMUTWELVE': return 'eloYemutwelve';
    default: return 'eloTsoro';
  }
}
