package com.example.games.yemutwelve.ai

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveState
import kotlin.random.Random

/**
 * Genuine 3-tier Tsoro Yemutwelve (Morris / Morabaraba) AI:
 * - BEGINNER: Valid random legal move baseline.
 * - INTERMEDIATE: 2-ply Alpha-Beta search with full tactical move ordering.
 * - EXPERT: Iterative deepening Alpha-Beta (up to depth 5) with a bound-flagged
 *   transposition table, PV/mill/capture/block move ordering, and double-mill evaluation.
 */
object YemutwelveAi {

    private enum class TTBound { EXACT, LOWER, UPPER }

    private data class TTEntry(
        val depth: Int,
        val score: Int,
        val bound: TTBound,
        val bestMove: YemutwelveMove?
    )

    private const val INF = 100_000
    private const val WIN_SCORE = 50_000
    private const val EXPERT_BUDGET_NS = 800_000_000L
    private const val MAX_TT_SIZE = 24_576

    fun chooseMove(
        state: YemutwelveState,
        difficulty: CollectionDifficulty,
        rng: Random = Random.Default,
        adaptiveSoftenFactor: Float = 0f,
        timeBudgetNs: Long = EXPERT_BUDGET_NS
    ): YemutwelveMove? {
        if (state.phase == YemutwelvePhase.FINISHED) return null
        val legal = YemutwelveEngine.getLegalMoves(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        val soften = adaptiveSoftenFactor.coerceIn(0f, 0.7f)
        if (soften > 0f && rng.nextFloat() < soften) {
            val me = state.currentPlayer
            val ranked = legal.shuffled(rng).sortedByDescending {
                evaluate(YemutwelveEngine.applyMove(state, it), me)
            }
            return ranked[rng.nextInt(ranked.size.coerceAtMost(3))]
        }

        val chosen = when (difficulty) {
            CollectionDifficulty.BEGINNER -> legal[rng.nextInt(legal.size)]
            CollectionDifficulty.INTERMEDIATE -> chooseIntermediate(state, legal)
            CollectionDifficulty.EXPERT -> chooseExpert(state, legal, timeBudgetNs)
        }
        return if (chosen in legal) chosen else legal.first()
    }

    private fun chooseIntermediate(state: YemutwelveState, legal: List<YemutwelveMove>): YemutwelveMove {
        val me = state.currentPlayer
        val ordered = orderMoves(state, legal, pvMove = null)
        var bestMove = ordered.first()
        var bestScore = -INF
        var alpha = -INF

        for (move in ordered) {
            val next = YemutwelveEngine.applyMove(state, move)
            // Keep same ply when capturing after forming a mill
            val nextDepth = if (next.pendingCapture && next.currentPlayer == me) 2 else 1
            val score = alphaBeta(
                state = next,
                depth = nextDepth,
                alphaInit = alpha,
                betaInit = INF,
                me = me,
                tt = null,
                deadlineNs = Long.MAX_VALUE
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
        state: YemutwelveState,
        legal: List<YemutwelveMove>,
        timeBudgetNs: Long
    ): YemutwelveMove {
        val me = state.currentPlayer
        val deadlineNs = System.nanoTime() + timeBudgetNs.coerceAtLeast(100_000_000L)
        val tt = HashMap<String, TTEntry>(4096)

        var orderedRoot = orderMoves(state, legal, pvMove = null)
        var bestMove = orderedRoot.first()
        val maxDepth = if (state.phase == YemutwelvePhase.PLACEMENT) 4 else 5

        for (depth in 1..maxDepth) {
            if (depth > 1 && System.nanoTime() >= deadlineNs) break
            var iterBestMove = bestMove
            var iterBestScore = -INF
            var alpha = -INF
            var timedOut = false
            val scoredMoves = ArrayList<Pair<YemutwelveMove, Int>>(orderedRoot.size)

            for (move in orderedRoot) {
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                val next = YemutwelveEngine.applyMove(state, move)
                val nextDepth = if (next.currentPlayer == me) depth else depth - 1
                val score = alphaBeta(
                    state = next,
                    depth = nextDepth,
                    alphaInit = alpha,
                    betaInit = INF,
                    me = me,
                    tt = tt,
                    deadlineNs = if (depth == 1) Long.MAX_VALUE else deadlineNs
                )
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                val adjustedScore = if (next.pendingCapture && next.currentPlayer == me) score + 2 else score
                scoredMoves.add(move to adjustedScore)
                if (adjustedScore > iterBestScore) {
                    iterBestScore = adjustedScore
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

    private fun orderMoves(
        state: YemutwelveState,
        moves: List<YemutwelveMove>,
        pvMove: YemutwelveMove?
    ): List<YemutwelveMove> {
        val me = state.currentPlayer
        val opp = me.opponent()
        val oppThreatCount = countPairs(state.board, opp, state)
        return moves.sortedByDescending { move ->
            if (move == pvMove) return@sortedByDescending 1_000_000
            val next = YemutwelveEngine.applyMove(state, move)
            var priority = evaluate(next, me)
            if (next.phase == YemutwelvePhase.FINISHED && next.winner == me) priority += 50_000
            if (next.pendingCapture && next.currentPlayer == me) priority += 260
            if (move is YemutwelveMove.Capture) priority += 200
            if (countPairs(next.board, opp, next) < oppThreatCount) priority += 120
            priority
        }
    }

    private fun alphaBeta(
        state: YemutwelveState,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        me: PlayerSide,
        tt: MutableMap<String, TTEntry>?,
        deadlineNs: Long
    ): Int {
        if (state.phase == YemutwelvePhase.FINISHED) {
            return when (state.winner) {
                me -> WIN_SCORE + depth * 100
                me.opponent() -> -WIN_SCORE - depth * 100
                else -> 0
            }
        }
        if (depth <= 0 || System.nanoTime() >= deadlineNs) {
            return evaluate(state, me)
        }

        val key = if (tt != null) state.positionHashKey() else null
        var alpha = alphaInit
        var beta = betaInit
        var pvMove: YemutwelveMove? = null

        if (tt != null && key != null) {
            val entry = tt[key]
            if (entry != null) {
                pvMove = entry.bestMove
                if (entry.depth >= depth) {
                    when (entry.bound) {
                        TTBound.EXACT -> return entry.score
                        TTBound.LOWER -> if (entry.score > alpha) alpha = entry.score
                        TTBound.UPPER -> if (entry.score < beta) beta = entry.score
                    }
                    if (beta <= alpha) return entry.score
                }
            }
        }

        val rawMoves = YemutwelveEngine.getLegalMoves(state)
        if (rawMoves.isEmpty()) return evaluate(state, me)

        // Always order ALL moves before capping beam width so winning mills/blocks are never pruned away
        val ordered = orderMoves(state, rawMoves, pvMove)
        val moves = when {
            state.pendingCapture -> ordered
            depth >= 2 && ordered.size > 14 -> ordered.take(14)
            ordered.size > 18 -> ordered.take(18)
            else -> ordered
        }

        val isMax = state.currentPlayer == me
        var best = if (isMax) -INF else INF
        var bestMove: YemutwelveMove? = moves.firstOrNull()

        for (move in moves) {
            val next = YemutwelveEngine.applyMove(state, move)
            val nextDepth = if (next.currentPlayer == state.currentPlayer) depth else depth - 1
            val score = alphaBeta(next, nextDepth, alpha, beta, me, tt, deadlineNs)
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

    fun evaluate(state: YemutwelveState, me: PlayerSide): Int {
        val opp = me.opponent()
        val material = (state.totalRemaining(me) - state.totalRemaining(opp)) * 60
        val myMills = countMills(state.board, me, state)
        val oppMills = countMills(state.board, opp, state)
        val myPairs = countPairs(state.board, me, state)
        val oppPairs = countPairs(state.board, opp, state)
        val pendingBonus = if (state.pendingCapture) {
            if (state.currentPlayer == me) 90 else -90
        } else 0

        val mobilityBonus = if (state.phase == YemutwelvePhase.MOVEMENT) {
            val myMob = if (state.rules.allowFlyingAtThree && state.onBoardCount(me) == 3) 12 else countAdjacentEmpty(state, me)
            val oppMob = if (state.rules.allowFlyingAtThree && state.onBoardCount(opp) == 3) 12 else countAdjacentEmpty(state, opp)
            (myMob - oppMob) * 6
        } else 0

        // Double-mill fork threat: player with 2+ open pairs has a forced capture sequence
        val forkBonus = (if (myPairs >= 2) 22 else 0) - (if (oppPairs >= 2) 22 else 0)

        return material +
            (myMills - oppMills) * 36 +
            (myPairs - oppPairs) * 18 +
            forkBonus +
            mobilityBonus +
            pendingBonus
    }

    private fun countAdjacentEmpty(state: YemutwelveState, p: PlayerSide): Int {
        val edges = YemutwelveEngine.edges(state.rules)
        var count = 0
        for ((a, b) in edges) {
            if (state.board[a] == p && state.board[b] == null) count++
            else if (state.board[b] == p && state.board[a] == null) count++
        }
        return count
    }

    private fun countMills(board: List<PlayerSide?>, p: PlayerSide, state: YemutwelveState): Int =
        YemutwelveEngine.millLines(state.rules).count { line -> line.all { board[it] == p } }

    private fun countPairs(board: List<PlayerSide?>, p: PlayerSide, state: YemutwelveState): Int =
        YemutwelveEngine.millLines(state.rules).count { line ->
            line.count { board[it] == p } == 2 && line.count { board[it] == null } == 1
        }
}
