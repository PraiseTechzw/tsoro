package com.example.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Genuine multi-tier Tsoro 4-Row AI:
 * - CASUAL: Valid random legal baseline (zero lookahead).
 * - TACTICAL: 2-ply Alpha-Beta search with heuristic board evaluation.
 * - GRANDMASTER: Iterative deepening Alpha-Beta (up to depth 5) with a
 *   bound-flagged transposition table, PV/capture move ordering, and capture-threat evaluation.
 */
object TsoroAi {

    private enum class TTBound { EXACT, LOWER, UPPER }

    private data class TTEntry(
        val depth: Int,
        val score: Double,
        val bound: TTBound,
        val bestMove: Int?
    )

    private const val WIN_SCORE = 100_000.0
    private const val GRANDMASTER_BUDGET_NS = 700_000_000L
    private const val MAX_TT_SIZE = 16_384

    fun chooseMove(
        state: TsoroBoardState,
        difficulty: AiDifficulty,
        random: Random = Random.Default,
        adaptiveSoftenFactor: Float = 0f,
        timeBudgetNs: Long = GRANDMASTER_BUDGET_NS
    ): Int? {
        if (state.isGameOver) return null
        val validMoves = TsoroEngine.getValidMoves(state, state.currentTurn)
        if (validMoves.isEmpty()) return null
        if (validMoves.size == 1) return validMoves.first()

        // Adaptive pacing: when player is learning/on a losing streak, occasionally soften
        if (adaptiveSoftenFactor > 0f && random.nextFloat() < adaptiveSoftenFactor.coerceIn(0f, 0.45f)) {
            return validMoves[random.nextInt(validMoves.size)]
        }

        val chosen = when (difficulty) {
            AiDifficulty.CASUAL -> validMoves[random.nextInt(validMoves.size)]
            AiDifficulty.TACTICAL -> chooseTacticalMove(state, validMoves)
            AiDifficulty.GRANDMASTER -> chooseGrandmasterMove(state, validMoves, timeBudgetNs)
        }
        return if (chosen in validMoves) chosen else validMoves.first()
    }

    private fun chooseTacticalMove(state: TsoroBoardState, validMoves: List<Int>): Int {
        val aiPlayer = state.currentTurn
        val ordered = orderMoves(state, validMoves, pvMove = null)
        var bestMove = ordered.first()
        var bestScore = Double.NEGATIVE_INFINITY
        var alpha = Double.NEGATIVE_INFINITY

        for (move in ordered) {
            val child = TsoroEngine.executeMove(state, move).finalState
            // 2-ply search: evaluates our move plus opponent's strongest reply
            val score = alphaBeta(
                state = child,
                depth = 1,
                alphaInit = alpha,
                betaInit = Double.POSITIVE_INFINITY,
                maximizingPlayer = aiPlayer,
                tt = null,
                deadlineNs = Long.MAX_VALUE
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
            alpha = max(alpha, bestScore)
        }
        return bestMove
    }

    private fun chooseGrandmasterMove(
        state: TsoroBoardState,
        validMoves: List<Int>,
        timeBudgetNs: Long
    ): Int {
        val aiPlayer = state.currentTurn
        val deadlineNs = System.nanoTime() + timeBudgetNs.coerceAtLeast(100_000_000L)
        val tt = HashMap<String, TTEntry>(4096)

        var orderedRoot = orderMoves(state, validMoves, pvMove = null)
        var bestMove = orderedRoot.first()
        val maxDepth = if (validMoves.size <= 8) 5 else 4

        for (depth in 1..maxDepth) {
            if (depth > 1 && System.nanoTime() >= deadlineNs) break

            var iterBestMove = bestMove
            var iterBestScore = Double.NEGATIVE_INFINITY
            var alpha = Double.NEGATIVE_INFINITY
            var timedOut = false
            val scoredMoves = ArrayList<Pair<Int, Double>>(orderedRoot.size)

            for (move in orderedRoot) {
                if (depth > 1 && System.nanoTime() >= deadlineNs) {
                    timedOut = true
                    break
                }
                val child = TsoroEngine.executeMove(state, move).finalState
                val score = alphaBeta(
                    state = child,
                    depth = depth - 1,
                    alphaInit = alpha,
                    betaInit = Double.POSITIVE_INFINITY,
                    maximizingPlayer = aiPlayer,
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
                alpha = max(alpha, iterBestScore)
            }

            if (!timedOut && scoredMoves.isNotEmpty()) {
                bestMove = iterBestMove
                orderedRoot = scoredMoves.sortedByDescending { it.second }.map { it.first }
                if (iterBestScore >= WIN_SCORE - 100.0) break // Forced win found
            }
        }
        return bestMove
    }

    private fun alphaBeta(
        state: TsoroBoardState,
        depth: Int,
        alphaInit: Double,
        betaInit: Double,
        maximizingPlayer: Player,
        tt: MutableMap<String, TTEntry>?,
        deadlineNs: Long
    ): Double {
        if (state.isGameOver) {
            return terminalScore(state, maximizingPlayer, depth)
        }
        if (depth <= 0 || System.nanoTime() >= deadlineNs) {
            return evaluateState(state, maximizingPlayer)
        }

        val key = if (tt != null) state.positionHashKey() else null
        var ttBestMove: Int? = null
        var alpha = alphaInit
        var beta = betaInit

        if (tt != null && key != null) {
            val entry = tt[key]
            if (entry != null) {
                ttBestMove = entry.bestMove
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

        val rawMoves = TsoroEngine.getValidMoves(state, state.currentTurn)
        if (rawMoves.isEmpty()) {
            return evaluateState(state, maximizingPlayer)
        }

        val ordered = orderMoves(state, rawMoves, pvMove = ttBestMove)
        val isMax = state.currentTurn == maximizingPlayer
        var bestScore = if (isMax) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY
        var bestMove: Int? = ordered.firstOrNull()

        for (move in ordered) {
            val child = TsoroEngine.executeMove(state, move).finalState
            val eval = alphaBeta(child, depth - 1, alpha, beta, maximizingPlayer, tt, deadlineNs)
            if (isMax) {
                if (eval > bestScore) {
                    bestScore = eval
                    bestMove = move
                }
                if (eval > alpha) alpha = eval
            } else {
                if (eval < bestScore) {
                    bestScore = eval
                    bestMove = move
                }
                if (eval < beta) beta = eval
            }
            if (beta <= alpha) break
        }

        if (tt != null && key != null && tt.size < MAX_TT_SIZE && System.nanoTime() < deadlineNs) {
            val bound = when {
                bestScore <= alphaInit -> TTBound.UPPER
                bestScore >= betaInit -> TTBound.LOWER
                else -> TTBound.EXACT
            }
            tt[key] = TTEntry(depth = depth, score = bestScore, bound = bound, bestMove = bestMove)
        }
        return bestScore
    }

    private fun orderMoves(
        state: TsoroBoardState,
        moves: List<Int>,
        pvMove: Int?
    ): List<Int> {
        val player = state.currentTurn
        return moves.sortedByDescending { move ->
            if (move == pvMove) return@sortedByDescending 1_000_000.0
            val res = TsoroEngine.executeMove(state, move)
            var score = res.totalCaptured * 20.0
            if (res.finalState.isGameOver && res.finalState.winner == player) score += 50_000.0
            score += res.steps.count { it is SowingStep.PickUp && it.isCascade } * 1.5
            score
        }
    }

    private fun terminalScore(state: TsoroBoardState, aiPlayer: Player, depth: Int): Double {
        val opp = aiPlayer.opponent()
        val delta = (state.capturedFor(aiPlayer) - state.capturedFor(opp)) * 10.0
        return when (state.winner) {
            aiPlayer -> WIN_SCORE + depth * 50.0 + delta
            opp -> -WIN_SCORE - depth * 50.0 + delta
            else -> delta
        }
    }

    fun evaluateState(state: TsoroBoardState, aiPlayer: Player): Double {
        val opp = aiPlayer.opponent()
        if (state.isGameOver) {
            return terminalScore(state, aiPlayer, depth = 0)
        }

        val aiCaptured = state.capturedFor(aiPlayer)
        val oppCaptured = state.capturedFor(opp)
        val aiPits = state.pitsFor(aiPlayer)
        val oppPits = state.pitsFor(opp)
        val aiStones = aiPits.sum()
        val oppStones = oppPits.sum()
        val aiActivePits = aiPits.count { it > 0 }
        val oppActivePits = oppPits.count { it > 0 }
        val cols = state.rules.pitsPerRow

        // Count empty inner pits opposite non-empty opponent inner pits (ambush potential)
        val aiAmbush = (0 until cols).count { visualCol ->
            val aiIdx = TsoroEngine.toLoopIndex(aiPlayer, isInnerRow = true, visualCol = visualCol, pitsPerRow = cols)
            val (oppIn, oppOut) = TsoroEngine.oppositeOpponentPits(aiIdx, cols)
            aiPits[aiIdx] == 0 && (oppPits[oppIn] > 0 || oppPits[oppOut] > 0)
        }
        val oppAmbush = (0 until cols).count { visualCol ->
            val oppIdx = TsoroEngine.toLoopIndex(opp, isInnerRow = true, visualCol = visualCol, pitsPerRow = cols)
            val (aiIn, aiOut) = TsoroEngine.oppositeOpponentPits(oppIdx, cols)
            oppPits[oppIdx] == 0 && (aiPits[aiIn] > 0 || aiPits[aiOut] > 0)
        }

        // Immediate capture threat for whoever is to move right now
        val turnImmediateCap = bestImmediateCapture(state)
        val threatScore = if (state.currentTurn == aiPlayer) turnImmediateCap * 2.2 else -turnImmediateCap * 2.2

        return (aiCaptured - oppCaptured) * 14.0 +
            (aiStones - oppStones) * 0.9 +
            (aiActivePits - oppActivePits) * 1.4 +
            (aiAmbush - oppAmbush) * 0.8 +
            threatScore
    }

    private fun bestImmediateCapture(state: TsoroBoardState): Int {
        val valid = TsoroEngine.getValidMoves(state, state.currentTurn)
        var best = 0
        for (m in valid) {
            val res = TsoroEngine.executeMove(state, m)
            if (res.totalCaptured > best) best = res.totalCaptured
        }
        return best
    }
}
