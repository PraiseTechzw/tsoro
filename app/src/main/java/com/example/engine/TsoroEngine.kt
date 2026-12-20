package com.example.engine

import org.json.JSONArray
import org.json.JSONObject

enum class Player {
    BOTTOM,
    TOP;

    fun opponent(): Player = if (this == BOTTOM) TOP else BOTTOM
}

enum class GameMode {
    VS_AI,
    PASS_AND_PLAY
}

enum class AiDifficulty(val label: String, val subtitle: String) {
    CASUAL("Relaxed", "Gentle adaptive pace"),
    TACTICAL("Balanced", "Adapts to your form"),
    GRANDMASTER("Challenger", "Deep tactical play")
}

data class GameRules(
    val pitsPerRow: Int = 8,
    val startingStones: Int = 2
) {
    val totalPitsPerSide: Int get() = pitsPerRow * 2
}

enum class StoneSkin(
    val id: String,
    val displayName: String,
    val isPremium: Boolean
) {
    SOAPSTONE("soapstone", "Soapstone", false),
    TIGERS_EYE("tigers_eye", "Tiger's Eye", true),
    RIVER_JADE("river_jade", "River Jade", true),
    OBSIDIAN("obsidian", "Obsidian", true)
}

data class TsoroBoardState(
    val rules: GameRules = GameRules(),
    val bottomPits: List<Int>,
    val topPits: List<Int>,
    val bottomCaptured: Int = 0,
    val topCaptured: Int = 0,
    val currentTurn: Player = Player.BOTTOM,
    val moveCount: Int = 0,
    val isGameOver: Boolean = false,
    val winner: Player? = null, // null when draw or not game over
    val noCaptureMoves: Int = 0,
    val drawReason: String? = null,
    val moveHistory: List<String> = emptyList(),
    val lastMovePitIdx: Int? = null
) {
    fun pitsFor(player: Player): List<Int> = if (player == Player.BOTTOM) bottomPits else topPits
    fun capturedFor(player: Player): Int = if (player == Player.BOTTOM) bottomCaptured else topCaptured

    fun positionHashKey(): String = buildString(96) {
        append(rules.pitsPerRow).append(':')
        append(currentTurn.ordinal).append(':')
        bottomPits.forEach { append(it).append(',') }
        append('|')
        topPits.forEach { append(it).append(',') }
        append('|')
        append(bottomCaptured).append(':').append(topCaptured)
    }

    fun toJsonObject(): JSONObject {
        val bArr = JSONArray().apply { bottomPits.forEach { put(it) } }
        val tArr = JSONArray().apply { topPits.forEach { put(it) } }
        val histArr = JSONArray().apply { moveHistory.takeLast(80).forEach { put(it) } }
        return JSONObject()
            .put("pitsPerRow", rules.pitsPerRow)
            .put("startingStones", rules.startingStones)
            .put("bottomPits", bArr)
            .put("topPits", tArr)
            .put("bottomCaptured", bottomCaptured)
            .put("topCaptured", topCaptured)
            .put("currentTurn", currentTurn.name)
            .put("moveCount", moveCount)
            .put("isGameOver", isGameOver)
            .put("winner", winner?.name ?: "")
            .put("noCaptureMoves", noCaptureMoves)
            .put("drawReason", drawReason ?: "")
            .put("moveHistory", histArr)
            .apply {
                lastMovePitIdx?.let { put("lastMovePitIdx", it) }
            }
    }

    fun toJson(): String = toJsonObject().toString()

    companion object {
        private val ALLOWED_PITS_PER_ROW = setOf(6, 8)
        private val ALLOWED_STARTING_STONES = 1..6

        fun fromJsonObject(o: JSONObject): TsoroBoardState? = runCatching {
            val pitsPerRow = o.getInt("pitsPerRow")
            if (pitsPerRow !in ALLOWED_PITS_PER_ROW) return null
            val startingStones = o.getInt("startingStones")
            if (startingStones !in ALLOWED_STARTING_STONES) return null
            val expectedLen = pitsPerRow * 2

            val bArr = o.getJSONArray("bottomPits")
            val tArr = o.getJSONArray("topPits")
            if (bArr.length() != expectedLen || tArr.length() != expectedLen) return null

            val bottomPits = List(expectedLen) { i ->
                val v = bArr.getInt(i)
                if (v < 0 || v > 200) return null
                v
            }
            val topPits = List(expectedLen) { i ->
                val v = tArr.getInt(i)
                if (v < 0 || v > 200) return null
                v
            }

            val bottomCaptured = o.optInt("bottomCaptured", 0)
            val topCaptured = o.optInt("topCaptured", 0)
            val moveCount = o.optInt("moveCount", 0)
            val noCaptureMoves = o.optInt("noCaptureMoves", 0)
            if (bottomCaptured < 0 || topCaptured < 0 || moveCount < 0 || noCaptureMoves < 0) return null

            val currentTurn = Player.valueOf(o.getString("currentTurn"))
            val isGameOver = o.optBoolean("isGameOver", false)
            val winnerStr = o.optString("winner", "")
            val winner = winnerStr.takeIf { it.isNotBlank() }?.let { Player.valueOf(it) }
            if (!isGameOver && winner != null) return null
            if (!isGameOver && (bottomPits.sum() == 0 || topPits.sum() == 0)) return null

            val drawReason = o.optString("drawReason", "").takeIf { it.isNotBlank() }
            val histArr = o.optJSONArray("moveHistory")
            val history = buildList {
                if (histArr != null) {
                    for (i in 0 until histArr.length()) {
                        add(histArr.getString(i))
                    }
                }
            }
            val lastMovePitIdx = if (o.has("lastMovePitIdx") && !o.isNull("lastMovePitIdx")) {
                val idx = o.getInt("lastMovePitIdx")
                if (idx !in 0 until expectedLen) return null
                idx
            } else null

            TsoroBoardState(
                rules = GameRules(pitsPerRow = pitsPerRow, startingStones = startingStones),
                bottomPits = bottomPits,
                topPits = topPits,
                bottomCaptured = bottomCaptured,
                topCaptured = topCaptured,
                currentTurn = currentTurn,
                moveCount = moveCount,
                isGameOver = isGameOver,
                winner = winner,
                noCaptureMoves = noCaptureMoves,
                drawReason = drawReason,
                moveHistory = history,
                lastMovePitIdx = lastMovePitIdx
            )
        }.getOrNull()

        fun fromJson(raw: String): TsoroBoardState? = runCatching {
            fromJsonObject(JSONObject(raw))
        }.getOrNull()
    }
}

/**
 * Full mid-match persistence wrapper for Tsoro 4-Row so restoring after process death
 * recovers the exact board, ruleset, mode, opponent difficulty, stage, history, timer, and undo stack.
 */
data class TsoroSavedMatch(
    val board: TsoroBoardState,
    val gameMode: GameMode,
    val aiDifficulty: AiDifficulty,
    val activeStageId: String? = null,
    val elapsedSeconds: Long = 0L,
    val undoStack: List<TsoroBoardState> = emptyList()
) {
    fun toJson(): String {
        val undoArr = JSONArray()
        undoStack.takeLast(12).forEach { undoArr.put(it.toJsonObject()) }
        return JSONObject()
            .put("version", SCHEMA_VERSION)
            .put("board", board.toJsonObject())
            .put("gameMode", gameMode.name)
            .put("aiDifficulty", aiDifficulty.name)
            .put("activeStageId", activeStageId ?: "")
            .put("elapsedSeconds", elapsedSeconds.coerceAtLeast(0L))
            .put("undoStack", undoArr)
            .toString()
    }

    companion object {
        const val SCHEMA_VERSION = 1

        fun fromJson(raw: String): TsoroSavedMatch? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            // Backwards compatibility: if raw is a bare TsoroBoardState JSON without wrapper
            if (!o.has("board")) {
                val bareBoard = TsoroBoardState.fromJsonObject(o) ?: return null
                if (bareBoard.isGameOver) return null
                return TsoroSavedMatch(
                    board = bareBoard,
                    gameMode = GameMode.VS_AI,
                    aiDifficulty = AiDifficulty.TACTICAL
                )
            }
            val board = TsoroBoardState.fromJsonObject(o.getJSONObject("board")) ?: return null
            if (board.isGameOver) return null
            val mode = GameMode.valueOf(o.optString("gameMode", GameMode.VS_AI.name))
            val diff = AiDifficulty.valueOf(o.optString("aiDifficulty", AiDifficulty.TACTICAL.name))
            val stageId = o.optString("activeStageId", "").takeIf { it.isNotBlank() }
            val elapsed = o.optLong("elapsedSeconds", 0L).coerceAtLeast(0L)
            val undoArr = o.optJSONArray("undoStack")
            val undoStack = buildList {
                if (undoArr != null) {
                    for (i in 0 until undoArr.length()) {
                        val obj = undoArr.optJSONObject(i) ?: continue
                        val snap = TsoroBoardState.fromJsonObject(obj) ?: return@buildList
                        if (snap.rules == board.rules && !snap.isGameOver) {
                            add(snap)
                        }
                    }
                }
            }.takeLast(12)
            TsoroSavedMatch(
                board = board,
                gameMode = mode,
                aiDifficulty = diff,
                activeStageId = stageId,
                elapsedSeconds = elapsed,
                undoStack = undoStack
            )
        }.getOrNull()
    }
}

sealed interface SowingStep {
    val board: TsoroBoardState

    data class PickUp(
        val player: Player,
        val pitIdx: Int,
        val stonesPicked: Int,
        val isCascade: Boolean,
        override val board: TsoroBoardState
    ) : SowingStep

    data class Drop(
        val player: Player,
        val pitIdx: Int,
        val stonesRemainingInHand: Int,
        override val board: TsoroBoardState
    ) : SowingStep

    data class Capture(
        val player: Player,
        val landingPitIdx: Int,
        val oppInnerIdx: Int,
        val oppOuterIdx: Int,
        val capturedInner: Int,
        val capturedOuter: Int,
        override val board: TsoroBoardState
    ) : SowingStep
}

data class MoveResult(
    val finalState: TsoroBoardState,
    val steps: List<SowingStep>,
    val totalCaptured: Int,
    val finalLandingPitIdx: Int
)

data class MovePreview(
    val sourcePitIdx: Int,
    val visitedPits: Set<Int>,
    val finalLandingPitIdx: Int,
    val willCapture: Boolean,
    val expectedCaptureCount: Int,
    val cascadeCount: Int
)

object TsoroEngine {

    private const val MAX_CASCADE_SOW_STEPS = 120
    const val MAX_NO_CAPTURE_MOVES = 120

    fun createInitialState(
        rules: GameRules = GameRules(),
        startingPlayer: Player = Player.BOTTOM
    ): TsoroBoardState {
        val count = rules.totalPitsPerSide
        return TsoroBoardState(
            rules = rules,
            bottomPits = List(count) { rules.startingStones },
            topPits = List(count) { rules.startingStones },
            bottomCaptured = 0,
            topCaptured = 0,
            currentTurn = startingPlayer,
            moveCount = 0,
            isGameOver = false,
            winner = null,
            noCaptureMoves = 0,
            drawReason = null,
            moveHistory = emptyList(),
            lastMovePitIdx = null
        )
    }

    /**
     * Converts visual (isInnerRow, visualCol) [0..pitsPerRow-1 left-to-right]
     * into the player's counter-clockwise sowing loop index [0..2*pitsPerRow-1].
     */
    fun toLoopIndex(player: Player, isInnerRow: Boolean, visualCol: Int, pitsPerRow: Int): Int {
        return when (player) {
            Player.BOTTOM -> {
                if (!isInnerRow) visualCol else (2 * pitsPerRow - 1 - visualCol)
            }
            Player.TOP -> {
                if (isInnerRow) visualCol else (2 * pitsPerRow - 1 - visualCol)
            }
        }
    }

    fun isInnerPit(player: Player, loopIdx: Int, pitsPerRow: Int): Boolean {
        return when (player) {
            Player.BOTTOM -> loopIdx >= pitsPerRow
            Player.TOP -> loopIdx < pitsPerRow
        }
    }

    /**
     * Given a player's inner-row loop index, returns the opponent's directly opposite
     * inner-row loop index and the outer-row loop index behind it.
     */
    fun oppositeOpponentPits(loopIdx: Int, pitsPerRow: Int): Pair<Int, Int> {
        val oppInner = 2 * pitsPerRow - 1 - loopIdx
        val oppOuter = loopIdx
        return oppInner to oppOuter
    }

    fun getValidMoves(state: TsoroBoardState, player: Player = state.currentTurn): List<Int> {
        if (state.isGameOver) return emptyList()
        val pits = state.pitsFor(player)
        return pits.indices.filter { pits[it] > 0 }
    }

    fun isValidMove(state: TsoroBoardState, pitIdx: Int, player: Player = state.currentTurn): Boolean {
        if (state.isGameOver) return false
        val pits = state.pitsFor(player)
        return pitIdx in pits.indices && pits[pitIdx] > 0
    }

    fun previewMove(state: TsoroBoardState, pitIdx: Int): MovePreview? {
        if (!isValidMove(state, pitIdx, state.currentTurn)) return null
        val result = executeMove(state, pitIdx)
        val visited = result.steps.filterIsInstance<SowingStep.Drop>().map { it.pitIdx }.toSet()
        val cascades = result.steps.count { it is SowingStep.PickUp && it.isCascade }
        return MovePreview(
            sourcePitIdx = pitIdx,
            visitedPits = visited,
            finalLandingPitIdx = result.finalLandingPitIdx,
            willCapture = result.totalCaptured > 0,
            expectedCaptureCount = result.totalCaptured,
            cascadeCount = cascades
        )
    }

    fun executeMove(state: TsoroBoardState, startPitIdx: Int): MoveResult {
        val player = state.currentTurn
        val cols = state.rules.pitsPerRow
        val sideSize = state.rules.totalPitsPerSide

        val ownPits = state.pitsFor(player).toMutableList()
        val oppPits = state.pitsFor(player.opponent()).toMutableList()
        require(startPitIdx in ownPits.indices && ownPits[startPitIdx] > 0) {
            "Invalid move at pit $startPitIdx for $player"
        }

        var bottomCap = state.bottomCaptured
        var topCap = state.topCaptured
        val steps = mutableListOf<SowingStep>()

        fun snapshot(turn: Player = player, over: Boolean = false, win: Player? = null): TsoroBoardState {
            return TsoroBoardState(
                rules = state.rules,
                bottomPits = if (player == Player.BOTTOM) ownPits.toList() else oppPits.toList(),
                topPits = if (player == Player.TOP) ownPits.toList() else oppPits.toList(),
                bottomCaptured = bottomCap,
                topCaptured = topCap,
                currentTurn = turn,
                moveCount = state.moveCount,
                isGameOver = over,
                winner = win
            )
        }

        var currentIdx = startPitIdx
        var isCascade = false
        var sowLaps = 0
        var lastLandingIdx = startPitIdx
        var totalCapturedThisTurn = 0

        while (sowLaps < MAX_CASCADE_SOW_STEPS) {
            val hand = ownPits[currentIdx]
            if (hand <= 0) break
            ownPits[currentIdx] = 0
            steps += SowingStep.PickUp(
                player = player,
                pitIdx = currentIdx,
                stonesPicked = hand,
                isCascade = isCascade,
                board = snapshot()
            )

            var remaining = hand
            var cursor = currentIdx
            var wasOccupiedBeforeLanding = false

            while (remaining > 0) {
                cursor = (cursor + 1) % sideSize
                wasOccupiedBeforeLanding = ownPits[cursor] > 0
                ownPits[cursor] = ownPits[cursor] + 1
                remaining--
                steps += SowingStep.Drop(
                    player = player,
                    pitIdx = cursor,
                    stonesRemainingInHand = remaining,
                    board = snapshot()
                )
            }

            lastLandingIdx = cursor
            sowLaps++

            if (wasOccupiedBeforeLanding) {
                // Cascading turn: continue sowing from this occupied pit
                currentIdx = cursor
                isCascade = true
            } else {
                // Landed in a previously empty pit (now has 1 stone)
                if (isInnerPit(player, cursor, cols)) {
                    val (oppInnerIdx, oppOuterIdx) = oppositeOpponentPits(cursor, cols)
                    val oppInnerStones = oppPits[oppInnerIdx]
                    if (oppInnerStones > 0) {
                        val oppOuterStones = oppPits[oppOuterIdx]
                        oppPits[oppInnerIdx] = 0
                        oppPits[oppOuterIdx] = 0
                        val gained = oppInnerStones + oppOuterStones
                        totalCapturedThisTurn += gained
                        if (player == Player.BOTTOM) {
                            bottomCap += gained
                        } else {
                            topCap += gained
                        }
                        steps += SowingStep.Capture(
                            player = player,
                            landingPitIdx = cursor,
                            oppInnerIdx = oppInnerIdx,
                            oppOuterIdx = oppOuterIdx,
                            capturedInner = oppInnerStones,
                            capturedOuter = oppOuterStones,
                            board = snapshot()
                        )
                    }
                }
                break
            }
        }

        val nextPlayer = player.opponent()
        val nextHasMoves = oppPits.any { it > 0 }
        val ownHasMoves = ownPits.any { it > 0 }
        val nextNoCaptureMoves = if (totalCapturedThisTurn > 0) 0 else state.noCaptureMoves + 1
        val noCaptureDraw = nextNoCaptureMoves >= MAX_NO_CAPTURE_MOVES
        val gameOver = !nextHasMoves || !ownHasMoves || noCaptureDraw

        val winner = if (gameOver) {
            when {
                bottomCap > topCap -> Player.BOTTOM
                topCap > bottomCap -> Player.TOP
                else -> null
            }
        } else {
            null
        }
        val drawReason = when {
            gameOver && winner == null && noCaptureDraw -> "No-capture limit ($MAX_NO_CAPTURE_MOVES moves)"
            gameOver && winner == null -> "Equal captures draw"
            else -> null
        }
        val moveNote = buildString {
            append(if (player == Player.BOTTOM) "P1" else "P2")
            append(" P").append(startPitIdx + 1)
            append(" → P").append(lastLandingIdx + 1)
            if (totalCapturedThisTurn > 0) append(" (+").append(totalCapturedThisTurn).append(")")
        }

        val finalState = TsoroBoardState(
            rules = state.rules,
            bottomPits = if (player == Player.BOTTOM) ownPits.toList() else oppPits.toList(),
            topPits = if (player == Player.TOP) ownPits.toList() else oppPits.toList(),
            bottomCaptured = bottomCap,
            topCaptured = topCap,
            currentTurn = if (gameOver) player else nextPlayer,
            moveCount = state.moveCount + 1,
            isGameOver = gameOver,
            winner = winner,
            noCaptureMoves = nextNoCaptureMoves,
            drawReason = drawReason,
            moveHistory = (state.moveHistory + moveNote).takeLast(80),
            lastMovePitIdx = lastLandingIdx
        )

        return MoveResult(
            finalState = finalState,
            steps = steps,
            totalCaptured = totalCapturedThisTurn,
            finalLandingPitIdx = lastLandingIdx
        )
    }
}
