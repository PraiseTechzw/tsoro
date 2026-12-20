package com.example.games.yematatu.ai

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuState
import kotlin.random.Random

/**
 * Genuine 3-tier Tsoro Yematatu AI over the exact 7-node triangular board:
 * - BEGINNER: Valid random legal move baseline.
 * - INTERMEDIATE: 3-ply Alpha-Beta Minimax (sees immediate wins & threats, misses deep forks).
 * - EXPERT: Iterative deepening Alpha-Beta (up to depth 10) with a bound-flagged
 *   transposition table and PV ordering — near-exact solved play.
 */
object YematatuAi {

    private enum class TTBound { EXACT, LOWER, UPPER }

    private data class TTEntry(
        val depth: Int,
        val score: Int,
        val bound: TTBound,
        val bestMove: YematatuMove?
    )

    private const val INF = 100_000
    private const val WIN_SCORE = 10_000
    private const val EXPERT_BUDGET_NS = 350_000_000L
    private const val MAX_TT_SIZE = 16_384

    fun chooseMove(
        state: YematatuState,
        difficulty: CollectionDifficulty,
        rng: Random = Random.Default,
        adaptiveSoftenFactor: Float = 0f,
        timeBudgetNs: Long = EXPERT_BUDGET_NS
    ): YematatuMove? {
        if (state.phase == YematatuPhase.FINISHED) return null
        val legal = YematatuEngine.getLegalMoves(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        val soften = adaptiveSoftenFactor.coerceIn(0f, 0.7f)
        if (soften > 0f && rng.nextFloat() < soften) {
            return legal[rng.nextInt(legal.size)]
        }

        val chosen = when (difficulty) {
            CollectionDifficulty.BEGINNER -> legal[rng.nextInt(legal.size)]
            CollectionDifficulty.INTERMEDIATE -> chooseIntermediate(state, legal)
            CollectionDifficulty.EXPERT -> chooseExpert(state, legal, timeBudgetNs)
        }
        return if (chosen in legal) chosen else legal.first()
    }

    private fun chooseIntermediate(state: YematatuState, legal: List<YematatuMove>): YematatuMove {
        val me = state.currentPlayer
        val ordered = orderMoves(legal, pvMove = null)
        var bestMove = ordered.first()
        var bestScore = -INF
        var alpha = -INF

        for (move in ordered) {
            val next = YematatuEngine.applyMove(state, move)
            val score = minimax(
                state = next,
                depth = 2,
                alphaInit = alpha,
                betaInit = INF,
                maximizingPlayer = me,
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
        state: YematatuState,
        legal: List<YematatuMove>,
        timeBudgetNs: Long
    ): YematatuMove {
        val me = state.currentPlayer
        val deadlineNs = System.nanoTime() + timeBudgetNs.coerceAtLeast(80_000_000L)
        val tt = HashMap<String, TTEntry>(2048)

        var orderedRoot = orderMoves(legal, pvMove = null)
        var bestMove = orderedRoot.first()

        for (depth in 1..10) {
            if (depth > 1 && System.nanoTime() >= deadlineNs) break
            var iterBestMove = bestMove
            var iterBestScore = -INF
            var alpha = -INF
            var timedOut = false
            val scoredMoves = ArrayList<Pair<YematatuMove, Int>>(orderedRoot.size)

            for (move in orderedRoot) {
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                val next = YematatuEngine.applyMove(state, move)
                val score = minimax(
                    state = next,
                    depth = depth - 1,
                    alphaInit = alpha,
                    betaInit = INF,
                    maximizingPlayer = me,
                    tt = tt,
                    deadlineNs = deadlineNs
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
                if (iterBestScore >= WIN_SCORE - 50) break // Forced win found
            }
        }
        return bestMove
    }

    private fun minimax(
        state: YematatuState,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        maximizingPlayer: PlayerSide,
        tt: MutableMap<String, TTEntry>?,
        deadlineNs: Long
    ): Int {
        if (state.phase == YematatuPhase.FINISHED) {
            return when (state.winner) {
                maximizingPlayer -> WIN_SCORE + depth * 50
                maximizingPlayer.opponent() -> -WIN_SCORE - depth * 50
                else -> 0
            }
        }
        if (depth <= 0 || System.nanoTime() >= deadlineNs) {
            return evaluate(state, maximizingPlayer)
        }

        val key = if (tt != null) {
            val rulesTag = if (state.rules.allowJumping) "J" else "S"
            val winTag = if (state.rules.allowEarlyPlacementWin) "E" else "L"
            "${state.positionKey()}:$rulesTag$winTag"
        } else null

        var alpha = alphaInit
        var beta = betaInit
        var pvMove: YematatuMove? = null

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

        val rawLegal = YematatuEngine.getLegalMoves(state)
        if (rawLegal.isEmpty()) return 0

        val legal = orderMoves(rawLegal, pvMove)
        val isMax = state.currentPlayer == maximizingPlayer
        var best = if (isMax) -INF else INF
        var bestMove: YematatuMove? = legal.firstOrNull()

        for (move in legal) {
            val score = minimax(
                state = YematatuEngine.applyMove(state, move),
                depth = depth - 1,
                alphaInit = alpha,
                betaInit = beta,
                maximizingPlayer = maximizingPlayer,
                tt = tt,
                deadlineNs = deadlineNs
            )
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

    private fun orderMoves(moves: List<YematatuMove>, pvMove: YematatuMove?): List<YematatuMove> {
        return moves.sortedByDescending { move ->
            if (move == pvMove) return@sortedByDescending 10_000
            val to = when (move) {
                is YematatuMove.Place -> move.to
                is YematatuMove.Slide -> move.to
            }
            var s = when (to) {
                2 -> 30 // Center hub participates in 4 winning lines
                0 -> 20 // Apex participates in 3 winning lines
                else -> 10
            }
            if (move is YematatuMove.Slide && move.isJump) s += 5
            s
        }
    }

    fun evaluate(state: YematatuState, me: PlayerSide): Int {
        val opp = me.opponent()
        var score = 0
        if (state.board[2] == me) score += 28
        if (state.board[2] == opp) score -= 28
        if (state.board[0] == me) score += 18
        if (state.board[0] == opp) score -= 18
        score += countTwoInARow(state.board, me) * 24
        score -= countTwoInARow(state.board, opp) * 24
        return score
    }

    private fun countTwoInARow(board: List<PlayerSide?>, player: PlayerSide): Int {
        return YematatuEngine.winningLines.count { line ->
            val mine = line.count { board[it] == player }
            val empty = line.count { board[it] == null }
            mine == 2 && empty == 1
        }
    }
}
