package com.example.games.draft.ai

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftMove
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftState
import kotlin.random.Random

/**
 * Zimbabwean Draft AI obeying ALL active house rules.
 * - BEGINNER: Valid random legal move baseline.
 * - INTERMEDIATE: 2-ply Alpha-Beta lookahead with material, king, advancement,
 *   back-rank defense, center control, and mobility evaluation.
 * - EXPERT: Iterative deepening Alpha-Beta (up to depth 6) with bound-flagged
 *   transposition table, PV move ordering, and capture quiescence search.
 */
object DraftAi {

    private enum class TTBound { EXACT, LOWER, UPPER }

    private data class TTEntry(
        val depth: Int,
        val score: Int,
        val bound: TTBound,
        val bestMove: DraftMove?
    )

    private const val INF = 100_000
    private const val WIN_SCORE = 50_000
    private const val EXPERT_BUDGET_NS = 850_000_000L
    private const val MAX_TT_SIZE = 24_576

    fun chooseMove(
        state: DraftState,
        difficulty: CollectionDifficulty,
        rng: Random = Random.Default,
        adaptiveSoftenFactor: Float = 0f,
        timeBudgetNs: Long = EXPERT_BUDGET_NS
    ): DraftMove? {
        if (state.phase == DraftPhase.FINISHED) return null
        val legal = DraftEngine.getLegalMoves(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        val soften = adaptiveSoftenFactor.coerceIn(0f, 0.65f)
        if (soften > 0f && rng.nextFloat() < soften) {
            return chooseAdaptiveCasual(state, legal, rng)
        }

        val chosen = when (difficulty) {
            CollectionDifficulty.BEGINNER -> legal[rng.nextInt(legal.size)]
            CollectionDifficulty.INTERMEDIATE -> chooseIntermediate(state, legal)
            CollectionDifficulty.EXPERT -> chooseExpert(state, legal, timeBudgetNs)
        }
        return if (chosen in legal) chosen else legal.first()
    }

    private fun chooseAdaptiveCasual(
        state: DraftState,
        legal: List<DraftMove>,
        rng: Random
    ): DraftMove {
        val me = state.currentPlayer
        val ranked = legal.shuffled(rng).sortedByDescending { move ->
            val next = DraftEngine.applyMove(state, move)
            var score = evaluate(next, me)
            if (move.isCapture) score += 60
            score
        }
        val poolSize = ranked.size.coerceAtMost(3)
        return ranked[rng.nextInt(poolSize)]
    }

    private fun chooseIntermediate(state: DraftState, legal: List<DraftMove>): DraftMove {
        val me = state.currentPlayer
        val ordered = orderMoves(legal, pvMove = null)
        var bestMove = ordered.first()
        var bestScore = -INF
        var alpha = -INF

        for (move in ordered) {
            val next = DraftEngine.applyMove(state, move)
            // Keep searching full multi-jump chains on the same ply
            val nextDepth = if (next.currentPlayer == me) 2 else 1
            val score = alphaBeta(
                state = next,
                depth = nextDepth,
                alphaInit = alpha,
                betaInit = INF,
                me = me,
                tt = null,
                deadlineNs = Long.MAX_VALUE,
                qDepth = 0
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
            if (score > alpha) alpha = score
        }
        return bestMove
    }

    private fun chooseExpert(
        state: DraftState,
        legal: List<DraftMove>,
        timeBudgetNs: Long
    ): DraftMove {
        val me = state.currentPlayer
        val deadlineNs = System.nanoTime() + timeBudgetNs.coerceAtLeast(100_000_000L)
        val tt = HashMap<String, TTEntry>(4096)

        var orderedRoot = orderMoves(legal, pvMove = null)
        var bestMove = orderedRoot.first()

        for (depth in 1..6) {
            if (depth > 1 && System.nanoTime() >= deadlineNs) break
            var iterBestMove = bestMove
            var iterBestScore = -INF
            var alpha = -INF
            var timedOut = false
            val scoredMoves = ArrayList<Pair<DraftMove, Int>>(orderedRoot.size)

            for (move in orderedRoot) {
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                val next = DraftEngine.applyMove(state, move)
                val nextDepth = if (next.currentPlayer == me) depth else depth - 1
                val score = alphaBeta(
                    state = next,
                    depth = nextDepth,
                    alphaInit = alpha,
                    betaInit = INF,
                    me = me,
                    tt = tt,
                    deadlineNs = deadlineNs,
                    qDepth = 3
                )
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                scoredMoves.add(move to score)
                if (score > iterBestScore) {
                    iterBestScore = score
                    iterBestMove = move
                }
                if (score > alpha) alpha = score
            }
            if (!timedOut && scoredMoves.isNotEmpty()) {
                bestMove = iterBestMove
                orderedRoot = scoredMoves.sortedByDescending { it.second }.map { it.first }
                if (iterBestScore >= WIN_SCORE - 50) break
            }
        }
        return bestMove
    }

    private fun alphaBeta(
        state: DraftState,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        me: PlayerSide,
        tt: MutableMap<String, TTEntry>?,
        deadlineNs: Long,
        qDepth: Int
    ): Int {
        if (state.phase == DraftPhase.FINISHED) {
            return when (state.winner) {
                me -> WIN_SCORE + depth * 100
                me.opponent() -> -WIN_SCORE - depth * 100
                else -> 0
            }
        }
        if (System.nanoTime() >= deadlineNs) {
            return evaluate(state, me)
        }

        val rawLegal = DraftEngine.getLegalMoves(state)
        if (rawLegal.isEmpty()) return evaluate(state, me)

        if (depth <= 0) {
            val captureMoves = rawLegal.filter { it.isCapture }
            if (qDepth <= 0 || captureMoves.isEmpty()) {
                return evaluate(state, me)
            }
            val isMax = state.currentPlayer == me
            var alpha = alphaInit
            var beta = betaInit
            var best = if (isMax) -INF else INF
            for (move in orderMoves(captureMoves, pvMove = null)) {
                val next = DraftEngine.applyMove(state, move)
                val score = alphaBeta(next, 0, alpha, beta, me, tt, deadlineNs, qDepth - 1)
                if (isMax) {
                    if (score > best) best = score
                    if (score > alpha) alpha = score
                } else {
                    if (score < best) best = score
                    if (score < beta) beta = score
                }
                if (beta <= alpha) break
            }
            return best
        }

        val key = if (tt != null) {
            val blowTag = if (state.pendingBlow != null) ":B" else ""
            state.positionHashKey() + blowTag
        } else null

        var alpha = alphaInit
        var beta = betaInit
        var pvMove: DraftMove? = null

        if (tt != null && key != null) {
            val cached = tt[key]
            if (cached != null) {
                pvMove = cached.bestMove
                if (cached.depth >= depth) {
                    when (cached.bound) {
                        TTBound.EXACT -> return cached.score
                        TTBound.LOWER -> if (cached.score > alpha) alpha = cached.score
                        TTBound.UPPER -> if (cached.score < beta) beta = cached.score
                    }
                    if (beta <= alpha) return cached.score
                }
            }
        }

        val legal = orderMoves(rawLegal, pvMove)
        val isMax = state.currentPlayer == me
        var best = if (isMax) -INF else INF
        var bestMove: DraftMove? = legal.firstOrNull()

        for (move in legal) {
            val next = DraftEngine.applyMove(state, move)
            val nextDepth = if (next.currentPlayer == state.currentPlayer) depth else depth - 1
            val score = alphaBeta(next, nextDepth, alpha, beta, me, tt, deadlineNs, qDepth)
            if (isMax) {
                if (score > best) {
                    best = score
                    bestMove = move
                }
                if (score > alpha) alpha = score
            } else {
                if (score < best) {
                    best = score
                    bestMove = move
                }
                if (score < beta) beta = score
            }
            if (beta <= alpha) break
        }

        if (tt != null && key != null && tt.size < MAX_TT_SIZE && System.nanoTime() < deadlineNs) {
            val bound = when {
                best <= alphaInit -> TTBound.UPPER
                best >= betaInit -> TTBound.LOWER
                else -> TTBound.EXACT
            }
            tt[key] = TTEntry(depth, best, bound, bestMove)
        }
        return best
    }

    private fun orderMoves(moves: List<DraftMove>, pvMove: DraftMove?): List<DraftMove> {
        return moves.sortedByDescending { move ->
            if (move == pvMove) return@sortedByDescending 100_000
            var s = 0
            if (move.isCapture) s += 160
            if (move.promotes) s += 110
            if (move.to.row in 2..5 && move.to.col in 2..5) s += 14
            s
        }
    }

    fun evaluate(state: DraftState, me: PlayerSide): Int {
        val kingWeight = if (state.rules.flyingKings) 340 else 220
        var score = 0
        var myMob = 0
        var oppMob = 0
        val board = state.board

        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = board[r][c] ?: continue
                val sign = if (p.owner == me) 1 else -1
                var value = if (p.isKing) kingWeight else 100

                if (!p.isKing) {
                    val adv = if (p.owner == PlayerSide.ONE) (7 - r) else r
                    value += adv * 8
                    if ((p.owner == PlayerSide.ONE && r == 7) || (p.owner == PlayerSide.TWO && r == 0)) {
                        value += 16
                    }
                }
                if (r in 2..5 && c in 2..5) value += 10
                if (r in 3..4 && c in 2..5) value += 8
                score += sign * value

                // Fast local mobility heuristic (empty diagonal steps adjacent to piece)
                val localMob = countImmediateStepTargets(board, r, c, p.owner, p.isKing)
                if (p.owner == me) myMob += localMob else oppMob += localMob
            }
        }
        // Account for pending Kufuridza penalty risk
        state.pendingBlow?.let { blow ->
            score += if (blow.penaltyBy == me) 95 else -95
        }
        return score + (myMob - oppMob) * 5
    }

    private fun countImmediateStepTargets(
        board: List<List<com.example.games.draft.engine.DraftPiece?>>,
        r: Int,
        c: Int,
        owner: PlayerSide,
        isKing: Boolean
    ): Int {
        var count = 0
        val drs = if (isKing) intArrayOf(-1, 1) else if (owner == PlayerSide.ONE) intArrayOf(-1) else intArrayOf(1)
        for (dr in drs) {
            val nr = r + dr
            if (nr !in 0..7) continue
            val c1 = c - 1
            val c2 = c + 1
            if (c1 in 0..7 && board[nr][c1] == null) count++
            if (c2 in 0..7 && board[nr][c2] == null) count++
        }
        return count
    }
}
