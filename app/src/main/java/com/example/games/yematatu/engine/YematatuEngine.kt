package com.example.games.yematatu.engine

import com.example.core.models.PlayerSide
import org.json.JSONArray
import org.json.JSONObject

data class YematatuRules(
    val allowJumping: Boolean = true,
    val allowEarlyPlacementWin: Boolean = true,
    val repetitionLimit: Int = 3
)

enum class YematatuPhase {
    PLACEMENT,
    MOVEMENT,
    FINISHED
}

sealed interface YematatuMove {
    data class Place(val to: Int) : YematatuMove
    data class Slide(val from: Int, val to: Int, val isJump: Boolean = false, val jumpedNode: Int? = null) : YematatuMove
}

data class YematatuState(
    val board: List<PlayerSide?> = List(7) { null },
    val currentPlayer: PlayerSide = PlayerSide.ONE,
    val p1Placed: Int = 0,
    val p2Placed: Int = 0,
    val phase: YematatuPhase = YematatuPhase.PLACEMENT,
    val winner: PlayerSide? = null,
    val winningLine: List<Int>? = null,
    val isDraw: Boolean = false,
    val drawReason: String? = null,
    val rules: YematatuRules = YematatuRules(),
    val moveCount: Int = 0,
    val positionCounts: Map<String, Int> = emptyMap(),
    val moveHistory: List<String> = emptyList(),
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null
) {
    fun piecesRemainingToPlace(player: PlayerSide): Int =
        3 - if (player == PlayerSide.ONE) p1Placed else p2Placed

    fun positionKey(): String {
        val b = buildString(7) {
            board.forEach { append(when (it) { PlayerSide.ONE -> '1'; PlayerSide.TWO -> '2'; null -> '.' }) }
        }
        return "$b:${currentPlayer.ordinal}:${phase.ordinal}"
    }

    fun toJson(): String {
        val arr = JSONArray()
        board.forEach { arr.put(it?.name ?: "") }
        val hist = JSONArray()
        moveHistory.forEach { hist.put(it) }
        val winArr = JSONArray()
        winningLine?.forEach { winArr.put(it) }
        val posObj = JSONObject()
        positionCounts.forEach { (k, v) -> posObj.put(k, v) }
        return JSONObject()
            .put("board", arr)
            .put("currentPlayer", currentPlayer.name)
            .put("p1Placed", p1Placed)
            .put("p2Placed", p2Placed)
            .put("phase", phase.name)
            .put("winner", winner?.name ?: "")
            .put("winningLine", winArr)
            .put("isDraw", isDraw)
            .put("drawReason", drawReason ?: "")
            .put("allowJumping", rules.allowJumping)
            .put("allowEarlyPlacementWin", rules.allowEarlyPlacementWin)
            .put("repetitionLimit", rules.repetitionLimit)
            .put("moveCount", moveCount)
            .put("positionCounts", posObj)
            .put("moveHistory", hist)
            .apply {
                lastMoveFrom?.let { put("lastMoveFrom", it) }
                lastMoveTo?.let { put("lastMoveTo", it) }
            }
            .toString()
    }

    companion object {
        fun fromJson(raw: String): YematatuState? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            val boardArr = o.getJSONArray("board")
            if (boardArr.length() != 7) return null
            val board = List(7) { idx ->
                when (boardArr.getString(idx)) {
                    PlayerSide.ONE.name -> PlayerSide.ONE
                    PlayerSide.TWO.name -> PlayerSide.TWO
                    "" -> null
                    else -> return null
                }
            }
            val p1Placed = o.getInt("p1Placed")
            val p2Placed = o.getInt("p2Placed")
            val p1OnBoard = board.count { it == PlayerSide.ONE }
            val p2OnBoard = board.count { it == PlayerSide.TWO }
            if (p1Placed !in 0..3 || p2Placed !in 0..3) return null
            if (p1OnBoard != p1Placed || p2OnBoard != p2Placed) return null

            val currentPlayer = PlayerSide.valueOf(o.getString("currentPlayer"))
            val phase = YematatuPhase.valueOf(o.getString("phase"))
            if (phase == YematatuPhase.MOVEMENT && (p1Placed != 3 || p2Placed != 3)) return null
            if (phase == YematatuPhase.PLACEMENT && p1Placed == 3 && p2Placed == 3) return null

            val winnerStr = o.optString("winner")
            val winner = winnerStr.takeIf { it.isNotBlank() }?.let { PlayerSide.valueOf(it) }
            val isDraw = o.optBoolean("isDraw", false)
            if (phase != YematatuPhase.FINISHED && (winner != null || isDraw)) return null
            if (phase == YematatuPhase.FINISHED && isDraw && winner != null) return null

            val winArr = o.optJSONArray("winningLine")
            val winLine = if (winArr != null && winArr.length() > 0) {
                if (winArr.length() != 3) return null
                List(3) {
                    val n = winArr.getInt(it)
                    if (n !in 0..6) return null
                    n
                }
            } else null

            val repetitionLimit = o.optInt("repetitionLimit", 3)
            val moveCount = o.optInt("moveCount", 0)
            if (repetitionLimit < 2 || moveCount < 0) return null

            val histArr = o.optJSONArray("moveHistory")
            val history = buildList {
                if (histArr != null) {
                    for (i in 0 until histArr.length()) add(histArr.getString(i))
                }
            }
            val posObj = o.optJSONObject("positionCounts")
            val posCounts = mutableMapOf<String, Int>()
            posObj?.keys()?.forEach { k ->
                val v = posObj.optInt(k, 0)
                if (v > 0) posCounts[k] = v
            }
            val lastMoveFrom = if (o.has("lastMoveFrom") && !o.isNull("lastMoveFrom")) {
                o.getInt("lastMoveFrom").takeIf { it in 0..6 }
            } else null
            val lastMoveTo = if (o.has("lastMoveTo") && !o.isNull("lastMoveTo")) {
                o.getInt("lastMoveTo").takeIf { it in 0..6 }
            } else null

            YematatuState(
                board = board,
                currentPlayer = currentPlayer,
                p1Placed = p1Placed,
                p2Placed = p2Placed,
                phase = phase,
                winner = winner,
                winningLine = winLine,
                isDraw = isDraw,
                drawReason = o.optString("drawReason").takeIf { it.isNotBlank() },
                rules = YematatuRules(
                    allowJumping = o.optBoolean("allowJumping", true),
                    allowEarlyPlacementWin = o.optBoolean("allowEarlyPlacementWin", true),
                    repetitionLimit = repetitionLimit
                ),
                moveCount = moveCount,
                positionCounts = posCounts,
                moveHistory = history,
                lastMoveFrom = lastMoveFrom,
                lastMoveTo = lastMoveTo
            )
        }.getOrNull()
    }
}

/**
 * Versioned persistence wrapper for Tsoro Yematatu including undo history.
 * Backwards-compatible with legacy bare [YematatuState] JSON payloads.
 */
data class YematatuSavedMatch(
    val state: YematatuState,
    val undoStack: List<YematatuState> = emptyList(),
    val schemaVersion: Int = 2
) {
    fun toJson(): String {
        val undoArr = JSONArray()
        undoStack.takeLast(12).forEach { undoArr.put(JSONObject(it.toJson())) }
        return JSONObject()
            .put("schemaVersion", schemaVersion)
            .put("state", JSONObject(state.toJson()))
            .put("undoStack", undoArr)
            .toString()
    }

    companion object {
        fun fromJson(raw: String): YematatuSavedMatch? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            if (o.has("state") && o.has("schemaVersion")) {
                val state = YematatuState.fromJson(o.getJSONObject("state").toString()) ?: return null
                val undoArr = o.optJSONArray("undoStack")
                val undoList = buildList {
                    if (undoArr != null) {
                        for (i in 0 until undoArr.length().coerceAtMost(12)) {
                            val item = undoArr.optJSONObject(i)?.toString() ?: continue
                            YematatuState.fromJson(item)?.let { add(it) }
                        }
                    }
                }
                YematatuSavedMatch(
                    state = state,
                    undoStack = undoList,
                    schemaVersion = o.optInt("schemaVersion", 2)
                )
            } else {
                val legacy = YematatuState.fromJson(raw) ?: return null
                YematatuSavedMatch(state = legacy, undoStack = emptyList(), schemaVersion = 1)
            }
        }.getOrNull()
    }
}

/**
 * Authentic Shona 7-point triangular Tsoro Yematatu engine.
 * Node indices:
 *   0 = Top apex
 *   1 = Mid-left, 2 = Mid-center, 3 = Mid-right
 *   4 = Base-left, 5 = Base-center, 6 = Base-right
 */
object YematatuEngine {

    val nodeLabels: List<String> = listOf(
        "Apex", "Mid-L", "Center", "Mid-R", "Base-L", "Base-M", "Base-R"
    )

    val edges: List<Pair<Int, Int>> = listOf(
        0 to 1, 1 to 4, // left slanted side
        0 to 3, 3 to 6, // right slanted side
        0 to 2, 2 to 5, // vertical median
        1 to 2, 2 to 3, // horizontal mid bar
        4 to 5, 5 to 6  // horizontal base
    )

    val adjacency: Map<Int, Set<Int>> = buildMap {
        for (i in 0..6) put(i, mutableSetOf())
        edges.forEach { (a, b) ->
            (get(a) as MutableSet<Int>).add(b)
            (get(b) as MutableSet<Int>).add(a)
        }
    }

    /** Exact 5 valid straight 3-in-a-row alignments — no arbitrary diagonals. */
    val winningLines: List<List<Int>> = listOf(
        listOf(0, 1, 4), // left slanted side
        listOf(0, 3, 6), // right slanted side
        listOf(0, 2, 5), // vertical median
        listOf(1, 2, 3), // horizontal mid bar
        listOf(4, 5, 6)  // horizontal base bar
    )

    fun newGame(rules: YematatuRules = YematatuRules()): YematatuState {
        return YematatuState(rules = rules)
    }

    fun getLegalMoves(state: YematatuState): List<YematatuMove> {
        if (state.phase == YematatuPhase.FINISHED) return emptyList()
        return when (state.phase) {
            YematatuPhase.PLACEMENT -> {
                state.board.indices
                    .filter { state.board[it] == null }
                    .map { YematatuMove.Place(it) }
            }
            YematatuPhase.MOVEMENT -> {
                val moves = mutableListOf<YematatuMove>()
                val player = state.currentPlayer
                for (from in 0..6) {
                    if (state.board[from] != player) continue
                    // Adjacent slides along connected edges
                    adjacency[from].orEmpty().forEach { to ->
                        if (state.board[to] == null) {
                            moves += YematatuMove.Slide(from, to, isJump = false)
                        }
                    }
                    // Straight-line jumps over any adjacent piece (no capture!)
                    if (state.rules.allowJumping) {
                        for (line in winningLines) {
                            val (a, b, c) = line
                            if (from == a && state.board[b] != null && state.board[c] == null) {
                                moves += YematatuMove.Slide(a, c, isJump = true, jumpedNode = b)
                            } else if (from == c && state.board[b] != null && state.board[a] == null) {
                                moves += YematatuMove.Slide(c, a, isJump = true, jumpedNode = b)
                            }
                        }
                    }
                }
                moves
            }
            YematatuPhase.FINISHED -> emptyList()
        }
    }

    fun legalDestinationsFor(state: YematatuState, from: Int): List<YematatuMove.Slide> {
        return getLegalMoves(state)
            .filterIsInstance<YematatuMove.Slide>()
            .filter { it.from == from }
    }

    fun findWinningLine(board: List<PlayerSide?>, player: PlayerSide): List<Int>? {
        return winningLines.firstOrNull { line ->
            line.all { board[it] == player }
        }
    }

    fun applyMove(state: YematatuState, move: YematatuMove): YematatuState {
        require(state.phase != YematatuPhase.FINISHED) { "Game already finished" }
        val legal = getLegalMoves(state)
        require(move in legal) { "Illegal Tsoro Yematatu move: $move" }

        val player = state.currentPlayer
        val nextBoard = state.board.toMutableList()
        var p1Placed = state.p1Placed
        var p2Placed = state.p2Placed
        var lastFrom: Int? = null
        val lastTo: Int
        val notation: String

        when (move) {
            is YematatuMove.Place -> {
                nextBoard[move.to] = player
                if (player == PlayerSide.ONE) p1Placed++ else p2Placed++
                lastTo = move.to
                notation = "P${player.ordinal + 1} → ${nodeLabels[move.to]}"
            }
            is YematatuMove.Slide -> {
                nextBoard[move.from] = null
                nextBoard[move.to] = player
                lastFrom = move.from
                lastTo = move.to
                val verb = if (move.isJump) "↷" else "→"
                notation = "P${player.ordinal + 1} ${nodeLabels[move.from]} $verb ${nodeLabels[move.to]}"
            }
        }

        val allPlaced = p1Placed == 3 && p2Placed == 3
        val winCheckAllowed = state.rules.allowEarlyPlacementWin || allPlaced || state.phase == YematatuPhase.MOVEMENT
        val winLine = if (winCheckAllowed) findWinningLine(nextBoard, player) else null

        if (winLine != null) {
            return state.copy(
                board = nextBoard,
                p1Placed = p1Placed,
                p2Placed = p2Placed,
                phase = YematatuPhase.FINISHED,
                winner = player,
                winningLine = winLine,
                isDraw = false,
                drawReason = null,
                moveCount = state.moveCount + 1,
                moveHistory = state.moveHistory + notation,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo
            )
        }

        val nextPhase = if (allPlaced) YematatuPhase.MOVEMENT else YematatuPhase.PLACEMENT
        val nextPlayer = player.opponent()
        val tempState = state.copy(
            board = nextBoard,
            currentPlayer = nextPlayer,
            p1Placed = p1Placed,
            p2Placed = p2Placed,
            phase = nextPhase,
            moveCount = state.moveCount + 1,
            moveHistory = state.moveHistory + notation,
            lastMoveFrom = lastFrom,
            lastMoveTo = lastTo
        )

        val key = tempState.positionKey()
        val updatedCounts = state.positionCounts.toMutableMap()
        val seenCount = (updatedCounts[key] ?: 0) + 1
        updatedCounts[key] = seenCount

        val nextHasMoves = getLegalMoves(tempState).isNotEmpty()
        return when {
            !nextHasMoves -> tempState.copy(
                phase = YematatuPhase.FINISHED,
                isDraw = true,
                drawReason = "No legal moves left",
                positionCounts = updatedCounts
            )
            nextPhase == YematatuPhase.MOVEMENT && seenCount >= state.rules.repetitionLimit -> tempState.copy(
                phase = YematatuPhase.FINISHED,
                isDraw = true,
                drawReason = "Threefold repetition",
                positionCounts = updatedCounts
            )
            nextPhase == YematatuPhase.MOVEMENT && tempState.moveCount >= 40 -> tempState.copy(
                phase = YematatuPhase.FINISHED,
                isDraw = true,
                drawReason = "Move limit reached",
                positionCounts = updatedCounts
            )
            else -> tempState.copy(positionCounts = updatedCounts)
        }
    }
}
