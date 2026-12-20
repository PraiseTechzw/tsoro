package com.example.games.yemutwelve.engine

import com.example.core.models.PlayerSide
import org.json.JSONArray
import org.json.JSONObject

data class YemutwelveRules(
    val piecesPerPlayer: Int = 12,
    val includeDiagonals: Boolean = true,
    val protectMills: Boolean = true,
    val allowFlyingAtThree: Boolean = true,
    val noCaptureMoveLimit: Int = 50
) {
    val label: String
        get() = buildString {
            append(if (includeDiagonals) "12-Node Diagonal" else "Orthogonal Only")
            if (protectMills) append(" · Protected Mills")
        }
}

enum class YemutwelvePhase {
    PLACEMENT,
    MOVEMENT,
    FINISHED
}

sealed interface YemutwelveMove {
    data class Place(val to: Int) : YemutwelveMove
    data class Move(val from: Int, val to: Int, val isFlying: Boolean = false) : YemutwelveMove
    data class Capture(val target: Int) : YemutwelveMove
}

data class YemutwelveState(
    val board: List<PlayerSide?> = List(24) { null },
    val currentPlayer: PlayerSide = PlayerSide.ONE,
    val p1Placed: Int = 0,
    val p2Placed: Int = 0,
    val p1Captured: Int = 0,
    val p2Captured: Int = 0,
    val pendingCapture: Boolean = false,
    val lastMillLine: List<Int>? = null,
    val phase: YemutwelvePhase = YemutwelvePhase.PLACEMENT,
    val winner: PlayerSide? = null,
    val isDraw: Boolean = false,
    val drawReason: String? = null,
    val rules: YemutwelveRules = YemutwelveRules(),
    val moveCount: Int = 0,
    val movesSinceCapture: Int = 0,
    val moveHistory: List<String> = emptyList(),
    val positionCounts: Map<String, Int> = emptyMap()
) {
    fun unplacedCount(player: PlayerSide): Int =
        (rules.piecesPerPlayer - if (player == PlayerSide.ONE) p1Placed else p2Placed).coerceAtLeast(0)

    fun onBoardCount(player: PlayerSide): Int = board.count { it == player }

    fun totalRemaining(player: PlayerSide): Int = unplacedCount(player) + onBoardCount(player)

    fun positionHashKey(): String = buildString(40) {
        board.forEach {
            append(
                when (it) {
                    PlayerSide.ONE -> '1'
                    PlayerSide.TWO -> '2'
                    null -> '.'
                }
            )
        }
        append(':').append(currentPlayer.ordinal)
        append(':').append(phase.ordinal)
        append(':').append(if (pendingCapture) 'C' else 'M')
        append(':').append(p1Placed).append(':').append(p2Placed)
        append(':').append(if (rules.includeDiagonals) 'D' else 'O')
        append(if (rules.protectMills) 'P' else 'N')
        append(if (rules.allowFlyingAtThree) 'F' else 'S')
    }

    fun toJson(): String {
        val boardArr = JSONArray()
        board.forEach { boardArr.put(it?.name ?: "") }
        val histArr = JSONArray()
        moveHistory.takeLast(60).forEach { histArr.put(it) }
        val millArr = JSONArray()
        lastMillLine?.forEach { millArr.put(it) }
        return JSONObject()
            .put("board", boardArr)
            .put("currentPlayer", currentPlayer.name)
            .put("p1Placed", p1Placed)
            .put("p2Placed", p2Placed)
            .put("p1Captured", p1Captured)
            .put("p2Captured", p2Captured)
            .put("pendingCapture", pendingCapture)
            .put("lastMillLine", millArr)
            .put("phase", phase.name)
            .put("winner", winner?.name ?: "")
            .put("isDraw", isDraw)
            .put("drawReason", drawReason ?: "")
            .put("piecesPerPlayer", rules.piecesPerPlayer)
            .put("includeDiagonals", rules.includeDiagonals)
            .put("protectMills", rules.protectMills)
            .put("allowFlyingAtThree", rules.allowFlyingAtThree)
            .put("noCaptureMoveLimit", rules.noCaptureMoveLimit)
            .put("moveCount", moveCount)
            .put("movesSinceCapture", movesSinceCapture)
            .put("moveHistory", histArr)
            .put("positionCounts", JSONObject().apply {
                positionCounts.forEach { (k, v) -> put(k, v) }
            })
            .toString()
    }

    companion object {
        fun fromJson(raw: String): YemutwelveState? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            val arr = o.getJSONArray("board")
            if (arr.length() != 24) return null
            val board = List(24) { idx ->
                when (arr.getString(idx)) {
                    PlayerSide.ONE.name -> PlayerSide.ONE
                    PlayerSide.TWO.name -> PlayerSide.TWO
                    "" -> null
                    else -> return null
                }
            }
            val piecesPerPlayer = o.optInt("piecesPerPlayer", 12)
            if (piecesPerPlayer != 9 && piecesPerPlayer != 12) return null

            val p1Placed = o.getInt("p1Placed")
            val p2Placed = o.getInt("p2Placed")
            val p1Captured = o.getInt("p1Captured")
            val p2Captured = o.getInt("p2Captured")
            val moveCount = o.optInt("moveCount", 0)
            val movesSinceCapture = o.optInt("movesSinceCapture", 0)
            val noCaptureMoveLimit = o.optInt("noCaptureMoveLimit", 50)
            if (p1Placed !in 0..piecesPerPlayer || p2Placed !in 0..piecesPerPlayer) return null
            if (p1Captured < 0 || p2Captured < 0 || moveCount < 0 || movesSinceCapture < 0 || noCaptureMoveLimit <= 0) return null
            if (board.count { it == PlayerSide.ONE } > p1Placed || board.count { it == PlayerSide.TWO } > p2Placed) return null

            val currentPlayer = PlayerSide.valueOf(o.getString("currentPlayer"))
            val phase = YemutwelvePhase.valueOf(o.getString("phase"))
            val pendingCapture = o.optBoolean("pendingCapture", false)
            if (pendingCapture && board.none { it == currentPlayer.opponent() }) return null

            val winner = o.optString("winner").takeIf { it.isNotBlank() }?.let { PlayerSide.valueOf(it) }
            val isDraw = o.optBoolean("isDraw", false)
            if (phase != YemutwelvePhase.FINISHED && (winner != null || isDraw)) return null
            if (phase == YemutwelvePhase.FINISHED && isDraw && winner != null) return null

            val millArr = o.optJSONArray("lastMillLine")
            val lastMillLine = if (millArr != null && millArr.length() > 0) {
                if (millArr.length() != 3) return null
                List(3) { i ->
                    val n = millArr.getInt(i)
                    if (n !in 0..23) return null
                    n
                }
            } else null

            val histArr = o.optJSONArray("moveHistory")
            val history = buildList {
                if (histArr != null) {
                    for (i in 0 until histArr.length()) add(histArr.getString(i))
                }
            }
            val posObj = o.optJSONObject("positionCounts")
            val positionCounts = mutableMapOf<String, Int>()
            posObj?.keys()?.forEach { key ->
                val count = posObj.optInt(key, 0)
                if (count > 0 && key.length <= 128) positionCounts[key] = count
            }
            YemutwelveState(
                board = board,
                currentPlayer = currentPlayer,
                p1Placed = p1Placed,
                p2Placed = p2Placed,
                p1Captured = p1Captured,
                p2Captured = p2Captured,
                pendingCapture = pendingCapture,
                lastMillLine = lastMillLine,
                phase = phase,
                winner = winner,
                isDraw = isDraw,
                drawReason = o.optString("drawReason").takeIf { it.isNotBlank() },
                rules = YemutwelveRules(
                    piecesPerPlayer = piecesPerPlayer,
                    includeDiagonals = o.optBoolean("includeDiagonals", true),
                    protectMills = o.optBoolean("protectMills", true),
                    allowFlyingAtThree = o.optBoolean("allowFlyingAtThree", true),
                    noCaptureMoveLimit = noCaptureMoveLimit
                ),
                moveCount = moveCount,
                movesSinceCapture = movesSinceCapture,
                moveHistory = history,
                positionCounts = positionCounts
            )
        }.getOrNull()
    }
}

/**
 * Versioned persistence wrapper for Yemutwelve including undo history.
 * Backwards-compatible with legacy bare [YemutwelveState] JSON payloads.
 */
data class YemutwelveSavedMatch(
    val state: YemutwelveState,
    val undoStack: List<YemutwelveState> = emptyList(),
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
        fun fromJson(raw: String): YemutwelveSavedMatch? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            if (o.has("state") && o.has("schemaVersion")) {
                val state = YemutwelveState.fromJson(o.getJSONObject("state").toString()) ?: return null
                val undoArr = o.optJSONArray("undoStack")
                val undoList = buildList {
                    if (undoArr != null) {
                        for (i in 0 until undoArr.length().coerceAtMost(12)) {
                            val item = undoArr.optJSONObject(i)?.toString() ?: continue
                            YemutwelveState.fromJson(item)?.let { add(it) }
                        }
                    }
                }
                YemutwelveSavedMatch(
                    state = state,
                    undoStack = undoList,
                    schemaVersion = o.optInt("schemaVersion", 2)
                )
            } else {
                val legacy = YemutwelveState.fromJson(raw) ?: return null
                YemutwelveSavedMatch(state = legacy, undoStack = emptyList(), schemaVersion = 1)
            }
        }.getOrNull()
    }
}

/**
 * Tsoro Yemutwelve (Morris / Morabaraba-family 24-node concentric-square engine).
 *
 * Node numbering:
 *  Outer  square (0..7)  clockwise from top-left
 *  Middle square (8..15) clockwise from top-left
 *  Inner  square (16..23) clockwise from top-left
 */
object YemutwelveEngine {

    val baseEdges: List<Pair<Int, Int>> = buildList {
        listOf(0, 8, 16).forEach { b ->
            for (i in 0 until 8) add((b + i) to (b + (i + 1) % 8))
        }
        // Orthogonal midpoint spokes
        listOf(1, 3, 5, 7).forEach { s ->
            add(s to (s + 8))
            add((s + 8) to (s + 16))
        }
    }

    val diagonalEdges: List<Pair<Int, Int>> = listOf(0, 2, 4, 6).flatMap { c ->
        listOf(c to (c + 8), (c + 8) to (c + 16))
    }

    private val baseMills: List<List<Int>> = buildList {
        listOf(0, 8, 16).forEach { b ->
            add(listOf(b, b + 1, b + 2))
            add(listOf(b + 2, b + 3, b + 4))
            add(listOf(b + 4, b + 5, b + 6))
            add(listOf(b + 6, b + 7, b))
        }
        listOf(1, 3, 5, 7).forEach { s ->
            add(listOf(s, s + 8, s + 16))
        }
    }

    private val diagonalMills: List<List<Int>> = listOf(
        listOf(0, 8, 16),
        listOf(2, 10, 18),
        listOf(4, 12, 20),
        listOf(6, 14, 22)
    )

    fun edges(rules: YemutwelveRules): List<Pair<Int, Int>> =
        if (rules.includeDiagonals) baseEdges + diagonalEdges else baseEdges

    fun millLines(rules: YemutwelveRules): List<List<Int>> =
        if (rules.includeDiagonals) baseMills + diagonalMills else baseMills

    fun neighbors(node: Int, rules: YemutwelveRules): Set<Int> {
        val result = mutableSetOf<Int>()
        edges(rules).forEach { (a, b) ->
            if (a == node) result.add(b)
            if (b == node) result.add(a)
        }
        return result
    }

    fun newGame(rules: YemutwelveRules = YemutwelveRules()): YemutwelveState =
        YemutwelveState(rules = rules)

    fun isInMill(board: List<PlayerSide?>, node: Int, player: PlayerSide, rules: YemutwelveRules): Boolean {
        return millLines(rules).any { line -> node in line && line.all { board[it] == player } }
    }

    fun findFormedMill(board: List<PlayerSide?>, changedNode: Int, player: PlayerSide, rules: YemutwelveRules): List<Int>? {
        return millLines(rules).firstOrNull { line ->
            changedNode in line && line.all { board[it] == player }
        }
    }

    fun getCapturableNodes(state: YemutwelveState, capturer: PlayerSide = state.currentPlayer): List<Int> {
        val opp = capturer.opponent()
        val oppNodes = state.board.indices.filter { state.board[it] == opp }
        if (!state.rules.protectMills) return oppNodes
        val unprotected = oppNodes.filter { !isInMill(state.board, it, opp, state.rules) }
        return unprotected.ifEmpty { oppNodes }
    }

    fun getLegalMoves(state: YemutwelveState): List<YemutwelveMove> {
        if (state.phase == YemutwelvePhase.FINISHED) return emptyList()
        if (state.pendingCapture) {
            return getCapturableNodes(state).map { YemutwelveMove.Capture(it) }
        }

        val player = state.currentPlayer
        return when (state.phase) {
            YemutwelvePhase.PLACEMENT -> {
                if (state.unplacedCount(player) <= 0) return emptyList()
                state.board.indices
                    .filter { state.board[it] == null }
                    .map { YemutwelveMove.Place(it) }
            }
            YemutwelvePhase.MOVEMENT -> {
                val canFly = state.rules.allowFlyingAtThree && state.onBoardCount(player) == 3
                val moves = mutableListOf<YemutwelveMove>()
                val empties = state.board.indices.filter { state.board[it] == null }
                for (from in 0 until 24) {
                    if (state.board[from] != player) continue
                    val targets = if (canFly) empties else neighbors(from, state.rules).filter { state.board[it] == null }
                    targets.forEach { to ->
                        moves += YemutwelveMove.Move(from, to, isFlying = canFly)
                    }
                }
                moves
            }
            YemutwelvePhase.FINISHED -> emptyList()
        }
    }

    fun legalDestinationsFor(state: YemutwelveState, from: Int): List<YemutwelveMove.Move> =
        getLegalMoves(state).filterIsInstance<YemutwelveMove.Move>().filter { it.from == from }

    fun applyMove(state: YemutwelveState, move: YemutwelveMove): YemutwelveState {
        require(state.phase != YemutwelvePhase.FINISHED) { "Game is already finished" }
        val legal = getLegalMoves(state)
        require(move in legal) { "Illegal Yemutwelve move: $move" }

        val player = state.currentPlayer
        val nextBoard = state.board.toMutableList()

        return when (move) {
            is YemutwelveMove.Place -> {
                nextBoard[move.to] = player
                val p1p = state.p1Placed + if (player == PlayerSide.ONE) 1 else 0
                val p2p = state.p2Placed + if (player == PlayerSide.TWO) 1 else 0
                val mill = findFormedMill(nextBoard, move.to, player, state.rules)
                val note = "P${player.ordinal + 1} + #${move.to + 1}" + if (mill != null) " (MILL!)" else ""
                if (mill != null && nextBoard.any { it == player.opponent() }) {
                    state.copy(
                        board = nextBoard,
                        p1Placed = p1p,
                        p2Placed = p2p,
                        pendingCapture = true,
                        lastMillLine = mill,
                        moveCount = state.moveCount + 1,
                        moveHistory = state.moveHistory + note
                    )
                } else {
                    advanceTurn(
                        state.copy(
                            board = nextBoard,
                            p1Placed = p1p,
                            p2Placed = p2p,
                            pendingCapture = false,
                            lastMillLine = null,
                            moveCount = state.moveCount + 1,
                            movesSinceCapture = state.movesSinceCapture + 1,
                            moveHistory = state.moveHistory + note
                        )
                    )
                }
            }
            is YemutwelveMove.Move -> {
                nextBoard[move.from] = null
                nextBoard[move.to] = player
                val mill = findFormedMill(nextBoard, move.to, player, state.rules)
                val verb = if (move.isFlying) "✈" else "→"
                val note = "P${player.ordinal + 1} #${move.from + 1} $verb #${move.to + 1}" + if (mill != null) " (MILL!)" else ""
                if (mill != null && nextBoard.any { it == player.opponent() }) {
                    state.copy(
                        board = nextBoard,
                        pendingCapture = true,
                        lastMillLine = mill,
                        moveCount = state.moveCount + 1,
                        moveHistory = state.moveHistory + note
                    )
                } else {
                    advanceTurn(
                        state.copy(
                            board = nextBoard,
                            pendingCapture = false,
                            lastMillLine = null,
                            moveCount = state.moveCount + 1,
                            movesSinceCapture = state.movesSinceCapture + 1,
                            moveHistory = state.moveHistory + note
                        )
                    )
                }
            }
            is YemutwelveMove.Capture -> {
                nextBoard[move.target] = null
                val p1c = state.p1Captured + if (player == PlayerSide.ONE) 1 else 0
                val p2c = state.p2Captured + if (player == PlayerSide.TWO) 1 else 0
                val note = "P${player.ordinal + 1} ✕ #${move.target + 1}"
                advanceTurn(
                    state.copy(
                        board = nextBoard,
                        p1Captured = p1c,
                        p2Captured = p2c,
                        pendingCapture = false,
                        lastMillLine = null,
                        moveCount = state.moveCount + 1,
                        movesSinceCapture = 0,
                        positionCounts = emptyMap(),
                        moveHistory = state.moveHistory + note
                    )
                )
            }
        }
    }

    private fun advanceTurn(state: YemutwelveState): YemutwelveState {
        val nextPlayer = state.currentPlayer.opponent()
        val allPlaced = state.p1Placed >= state.rules.piecesPerPlayer && state.p2Placed >= state.rules.piecesPerPlayer
        val nextPhase = if (allPlaced) YemutwelvePhase.MOVEMENT else YemutwelvePhase.PLACEMENT

        // Check win by reducing opponent below 3 total pieces after placement
        if (allPlaced) {
            val oppCount = state.onBoardCount(nextPlayer)
            if (oppCount < 3) {
                return state.copy(
                    phase = YemutwelvePhase.FINISHED,
                    winner = state.currentPlayer,
                    currentPlayer = nextPlayer
                )
            }
        }

        val candidate = state.copy(currentPlayer = nextPlayer, phase = nextPhase)
        val nextLegal = getLegalMoves(candidate)

        // Track threefold repetition during movement phase (placement is strictly monotonic)
        val updatedCounts: Map<String, Int>
        val seenCount: Int
        if (nextPhase == YemutwelvePhase.MOVEMENT) {
            val key = candidate.positionHashKey()
            val mutable = candidate.positionCounts.toMutableMap()
            seenCount = (mutable[key] ?: 0) + 1
            mutable[key] = seenCount
            updatedCounts = mutable
        } else {
            updatedCounts = candidate.positionCounts
            seenCount = 0
        }

        return when {
            nextLegal.isEmpty() && nextPhase == YemutwelvePhase.PLACEMENT && state.board.none { it == null } -> {
                // Full 24/24 board stalemate during placement (possible in 12-piece Yemutwelve if zero mills formed)
                candidate.copy(
                    phase = YemutwelvePhase.FINISHED,
                    isDraw = true,
                    drawReason = "Board filled with no mills — standoff draw"
                )
            }
            nextLegal.isEmpty() -> {
                candidate.copy(
                    phase = YemutwelvePhase.FINISHED,
                    winner = state.currentPlayer
                )
            }
            seenCount >= 3 -> {
                candidate.copy(
                    phase = YemutwelvePhase.FINISHED,
                    isDraw = true,
                    drawReason = "Threefold repetition",
                    positionCounts = updatedCounts
                )
            }
            state.movesSinceCapture >= state.rules.noCaptureMoveLimit -> {
                candidate.copy(
                    phase = YemutwelvePhase.FINISHED,
                    isDraw = true,
                    drawReason = "No-capture limit (${state.rules.noCaptureMoveLimit} plies)",
                    positionCounts = updatedCounts
                )
            }
            else -> candidate.copy(positionCounts = updatedCounts)
        }
    }
}
