package com.example.games.draft.engine

import com.example.core.models.PlayerSide
import org.json.JSONArray
import org.json.JSONObject

enum class MidJumpCrowning(val label: String) {
    STOP_AND_CROWN("Stop & Crown"),
    CROWN_AND_CONTINUE("Crown & Continue")
}

enum class DraftPreset(val label: String, val rules: DraftRules) {
    ZIMBABWE_STREET(
        "Zimbabwe Street",
        DraftRules(
            mandatoryCaptures = true,
            maximumCapture = true,
            backwardCaptureForMen = true,
            flyingKings = true,
            midJumpCrowning = MidJumpCrowning.STOP_AND_CROWN,
            blowRuleEnabled = false,
            touchMoveEnabled = false,
            noProgressMoveLimit = 40,
            endgameMoveLimit = 24
        )
    ),
    STREET_KUFURIDZA(
        "Kufuridza Casual",
        DraftRules(
            mandatoryCaptures = true,
            maximumCapture = false,
            backwardCaptureForMen = true,
            flyingKings = true,
            midJumpCrowning = MidJumpCrowning.CROWN_AND_CONTINUE,
            blowRuleEnabled = true,
            touchMoveEnabled = false,
            noProgressMoveLimit = 40,
            endgameMoveLimit = 24
        )
    ),
    CLASSIC_SHORT(
        "Short Kings",
        DraftRules(
            mandatoryCaptures = true,
            maximumCapture = false,
            backwardCaptureForMen = false,
            flyingKings = false,
            midJumpCrowning = MidJumpCrowning.STOP_AND_CROWN,
            blowRuleEnabled = false,
            touchMoveEnabled = true,
            noProgressMoveLimit = 40,
            endgameMoveLimit = 20
        )
    )
}

data class DraftRules(
    val mandatoryCaptures: Boolean = true,
    val maximumCapture: Boolean = true,
    val backwardCaptureForMen: Boolean = true,
    val flyingKings: Boolean = true,
    val midJumpCrowning: MidJumpCrowning = MidJumpCrowning.STOP_AND_CROWN,
    val blowRuleEnabled: Boolean = false,
    val touchMoveEnabled: Boolean = false,
    val noProgressMoveLimit: Int = 40,
    val endgameMoveLimit: Int = 24
) {
    val summaryLabel: String
        get() = buildString {
            append(if (flyingKings) "Flying Kings" else "Short Kings")
            if (blowRuleEnabled) append(" · Kufuridza")
            else if (mandatoryCaptures && maximumCapture) append(" · Max Capture")
        }
}

data class DraftSquare(val row: Int, val col: Int) {
    val isDark: Boolean get() = (row + col) % 2 == 1
    val notation: String get() = "${('a' + col)}${8 - row}"
}

data class DraftPiece(val owner: PlayerSide, val isKing: Boolean = false)

/** Single step move or jump in a turn (multi-jumps chain via lockedJumpSquare). */
data class DraftMove(
    val from: DraftSquare,
    val to: DraftSquare,
    val captured: DraftSquare? = null,
    val promotes: Boolean = false,
    val isBlowPenalty: Boolean = false
) {
    val isCapture: Boolean get() = captured != null
}

data class DraftBlowCandidate(
    val offendingSquare: DraftSquare,
    val offender: PlayerSide,
    val penaltyBy: PlayerSide
)

enum class DraftPhase {
    PLAYING,
    FINISHED
}

data class DraftState(
    val board: List<List<DraftPiece?>>,
    val currentPlayer: PlayerSide = PlayerSide.ONE,
    val phase: DraftPhase = DraftPhase.PLAYING,
    val winner: PlayerSide? = null,
    val isDraw: Boolean = false,
    val drawReason: String? = null,
    val rules: DraftRules = DraftRules(),
    val lockedJumpSquare: DraftSquare? = null,
    val pendingBlow: DraftBlowCandidate? = null,
    val p1Captured: Int = 0,
    val p2Captured: Int = 0,
    val moveCount: Int = 0,
    val noProgressPlies: Int = 0,
    val endgamePlies: Int = 0,
    val positionCounts: Map<String, Int> = emptyMap(),
    val moveHistory: List<String> = emptyList(),
    val lastMoveFrom: DraftSquare? = null,
    val lastMoveTo: DraftSquare? = null
) {
    fun pieceAt(sq: DraftSquare): DraftPiece? = board.getOrNull(sq.row)?.getOrNull(sq.col)
    fun pieceAt(r: Int, c: Int): DraftPiece? = board.getOrNull(r)?.getOrNull(c)

    fun countPieces(player: PlayerSide): Int = board.sumOf { row -> row.count { it?.owner == player } }
    fun countKings(player: PlayerSide): Int = board.sumOf { row -> row.count { it?.owner == player && it.isKing } }

    fun positionHashKey(): String = buildString(68) {
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                if ((r + c) % 2 == 1) {
                    val p = board[r][c]
                    append(
                        when {
                            p == null -> '.'
                            p.owner == PlayerSide.ONE && p.isKing -> 'W'
                            p.owner == PlayerSide.ONE -> 'w'
                            p.isKing -> 'B'
                            else -> 'b'
                        }
                    )
                }
            }
        }
        append(':')
        append(currentPlayer.ordinal)
        if (lockedJumpSquare != null) append("L${lockedJumpSquare.row}${lockedJumpSquare.col}")
    }

    fun toJson(): String {
        val boardArr = JSONArray()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = board[r][c]
                if (p != null) {
                    boardArr.put(JSONObject().put("r", r).put("c", c).put("o", p.owner.name).put("k", p.isKing))
                }
            }
        }
        val histArr = JSONArray()
        moveHistory.takeLast(80).forEach { histArr.put(it) }
        val rObj = JSONObject()
            .put("mandatoryCaptures", rules.mandatoryCaptures)
            .put("maximumCapture", rules.maximumCapture)
            .put("backwardCaptureForMen", rules.backwardCaptureForMen)
            .put("flyingKings", rules.flyingKings)
            .put("midJumpCrowning", rules.midJumpCrowning.name)
            .put("blowRuleEnabled", rules.blowRuleEnabled)
            .put("touchMoveEnabled", rules.touchMoveEnabled)
            .put("noProgressMoveLimit", rules.noProgressMoveLimit)
            .put("endgameMoveLimit", rules.endgameMoveLimit)
        val posObj = JSONObject()
        positionCounts.forEach { (k, v) -> posObj.put(k, v) }
        val root = JSONObject()
            .put("board", boardArr)
            .put("currentPlayer", currentPlayer.name)
            .put("phase", phase.name)
            .put("winner", winner?.name ?: "")
            .put("isDraw", isDraw)
            .put("drawReason", drawReason ?: "")
            .put("rules", rObj)
            .put("p1Captured", p1Captured)
            .put("p2Captured", p2Captured)
            .put("moveCount", moveCount)
            .put("noProgressPlies", noProgressPlies)
            .put("endgamePlies", endgamePlies)
            .put("positionCounts", posObj)
            .put("moveHistory", histArr)
        lastMoveFrom?.let {
            root.put("lastFromR", it.row).put("lastFromC", it.col)
        }
        lastMoveTo?.let {
            root.put("lastToR", it.row).put("lastToC", it.col)
        }
        lockedJumpSquare?.let {
            root.put("lockR", it.row).put("lockC", it.col)
        }
        pendingBlow?.let {
            root.put(
                "pendingBlow",
                JSONObject()
                    .put("r", it.offendingSquare.row)
                    .put("c", it.offendingSquare.col)
                    .put("offender", it.offender.name)
                    .put("penaltyBy", it.penaltyBy.name)
            )
        }
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String): DraftState? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            val grid = MutableList(8) { MutableList<DraftPiece?>(8) { null } }
            val bArr = o.getJSONArray("board")
            val seenSquares = mutableSetOf<Int>()
            for (i in 0 until bArr.length()) {
                val p = bArr.getJSONObject(i)
                val r = p.getInt("r")
                val c = p.getInt("c")
                if (r !in 0..7 || c !in 0..7 || (r + c) % 2 != 1) return null
                val sqKey = r * 8 + c
                if (!seenSquares.add(sqKey)) return null
                grid[r][c] = DraftPiece(
                    owner = PlayerSide.valueOf(p.getString("o")),
                    isKing = p.getBoolean("k")
                )
            }
            val rObj = o.getJSONObject("rules")
            val noProgressLimit = rObj.optInt("noProgressMoveLimit", 40)
            val endgameLimit = rObj.optInt("endgameMoveLimit", 24)
            if (noProgressLimit <= 0 || endgameLimit <= 0) return null
            val rules = DraftRules(
                mandatoryCaptures = rObj.optBoolean("mandatoryCaptures", true),
                maximumCapture = rObj.optBoolean("maximumCapture", true),
                backwardCaptureForMen = rObj.optBoolean("backwardCaptureForMen", true),
                flyingKings = rObj.optBoolean("flyingKings", true),
                midJumpCrowning = runCatching {
                    MidJumpCrowning.valueOf(rObj.optString("midJumpCrowning", MidJumpCrowning.STOP_AND_CROWN.name))
                }.getOrDefault(MidJumpCrowning.STOP_AND_CROWN),
                blowRuleEnabled = rObj.optBoolean("blowRuleEnabled", false),
                touchMoveEnabled = rObj.optBoolean("touchMoveEnabled", false),
                noProgressMoveLimit = noProgressLimit,
                endgameMoveLimit = endgameLimit
            )
            val currentPlayer = PlayerSide.valueOf(o.getString("currentPlayer"))
            val phase = DraftPhase.valueOf(o.getString("phase"))
            val winner = o.optString("winner").takeIf { it.isNotBlank() }?.let { PlayerSide.valueOf(it) }
            val isDraw = o.optBoolean("isDraw", false)
            if (phase == DraftPhase.PLAYING && (winner != null || isDraw)) return null
            if (phase == DraftPhase.FINISHED && isDraw && winner != null) return null

            val p1Captured = o.optInt("p1Captured", 0)
            val p2Captured = o.optInt("p2Captured", 0)
            val moveCount = o.optInt("moveCount", 0)
            val noProgressPlies = o.optInt("noProgressPlies", 0)
            val endgamePlies = o.optInt("endgamePlies", 0)
            if (p1Captured < 0 || p2Captured < 0 || moveCount < 0 || noProgressPlies < 0 || endgamePlies < 0) return null

            val histArr = o.optJSONArray("moveHistory")
            val hist = buildList {
                if (histArr != null) for (i in 0 until histArr.length()) add(histArr.getString(i))
            }
            val posObj = o.optJSONObject("positionCounts")
            val posCounts = mutableMapOf<String, Int>()
            posObj?.keys()?.forEach { k ->
                val count = posObj.optInt(k, 0)
                if (count > 0) posCounts[k] = count
            }

            val locked = if (o.has("lockR") && o.has("lockC")) {
                val lr = o.getInt("lockR")
                val lc = o.getInt("lockC")
                if (lr !in 0..7 || lc !in 0..7 || (lr + lc) % 2 != 1) return null
                if (grid[lr][lc]?.owner != currentPlayer) return null
                DraftSquare(lr, lc)
            } else null

            val blow = o.optJSONObject("pendingBlow")?.let { bo ->
                val br = bo.getInt("r")
                val bc = bo.getInt("c")
                if (br !in 0..7 || bc !in 0..7 || (br + bc) % 2 != 1) return null
                val offender = PlayerSide.valueOf(bo.getString("offender"))
                val penaltyBy = PlayerSide.valueOf(bo.getString("penaltyBy"))
                if (grid[br][bc]?.owner != offender) return null
                DraftBlowCandidate(
                    offendingSquare = DraftSquare(br, bc),
                    offender = offender,
                    penaltyBy = penaltyBy
                )
            }

            val lastFrom = if (o.has("lastFromR") && o.has("lastFromC")) {
                val r = o.getInt("lastFromR")
                val c = o.getInt("lastFromC")
                if (r in 0..7 && c in 0..7) DraftSquare(r, c) else null
            } else null
            val lastTo = if (o.has("lastToR") && o.has("lastToC")) {
                val r = o.getInt("lastToR")
                val c = o.getInt("lastToC")
                if (r in 0..7 && c in 0..7) DraftSquare(r, c) else null
            } else null

            val p1Count = grid.sumOf { row -> row.count { it?.owner == PlayerSide.ONE } }
            val p2Count = grid.sumOf { row -> row.count { it?.owner == PlayerSide.TWO } }
            if (phase == DraftPhase.PLAYING && (p1Count == 0 || p2Count == 0)) return null
            if (p1Count > 12 || p2Count > 12) return null

            DraftState(
                board = grid.map { it.toList() },
                currentPlayer = currentPlayer,
                phase = phase,
                winner = winner,
                isDraw = isDraw,
                drawReason = o.optString("drawReason").takeIf { it.isNotBlank() },
                rules = rules,
                lockedJumpSquare = locked,
                pendingBlow = blow,
                p1Captured = p1Captured,
                p2Captured = p2Captured,
                moveCount = moveCount,
                noProgressPlies = noProgressPlies,
                endgamePlies = endgamePlies,
                positionCounts = posCounts,
                moveHistory = hist,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo
            )
        }.getOrNull()
    }
}

/**
 * Versioned persistence wrapper for Draft 8x8 including undo history.
 * Backwards-compatible with legacy bare [DraftState] JSON payloads.
 */
data class DraftSavedMatch(
    val state: DraftState,
    val undoStack: List<DraftState> = emptyList(),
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
        fun fromJson(raw: String): DraftSavedMatch? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            if (o.has("state") && o.has("schemaVersion")) {
                val state = DraftState.fromJson(o.getJSONObject("state").toString()) ?: return null
                val undoArr = o.optJSONArray("undoStack")
                val undoList = buildList {
                    if (undoArr != null) {
                        for (i in 0 until undoArr.length().coerceAtMost(12)) {
                            val item = undoArr.optJSONObject(i)?.toString() ?: continue
                            DraftState.fromJson(item)?.let { add(it) }
                        }
                    }
                }
                DraftSavedMatch(
                    state = state,
                    undoStack = undoList,
                    schemaVersion = o.optInt("schemaVersion", 2)
                )
            } else {
                val legacy = DraftState.fromJson(raw) ?: return null
                DraftSavedMatch(state = legacy, undoStack = emptyList(), schemaVersion = 1)
            }
        }.getOrNull()
    }
}

object DraftEngine {

    private val allDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)

    fun newGame(rules: DraftRules = DraftRules()): DraftState {
        val board = MutableList(8) { r ->
            MutableList<DraftPiece?>(8) { c ->
                val isDark = (r + c) % 2 == 1
                when {
                    isDark && r in 0..2 -> DraftPiece(PlayerSide.TWO, isKing = false)
                    isDark && r in 5..7 -> DraftPiece(PlayerSide.ONE, isKing = false)
                    else -> null
                }
            }
        }
        return DraftState(board = board.map { it.toList() }, rules = rules)
    }

    fun fromBoard(
        pieces: List<Pair<DraftSquare, DraftPiece>>,
        currentPlayer: PlayerSide = PlayerSide.ONE,
        rules: DraftRules = DraftRules()
    ): DraftState {
        val board = MutableList(8) { MutableList<DraftPiece?>(8) { null } }
        pieces.forEach { (sq, p) ->
            require(sq.row in 0..7 && sq.col in 0..7) { "Square out of bounds: $sq" }
            board[sq.row][sq.col] = p
        }
        return DraftState(board = board.map { it.toList() }, currentPlayer = currentPlayer, rules = rules)
    }

    private fun forwardRowDir(player: PlayerSide): Int = if (player == PlayerSide.ONE) -1 else 1
    private fun promotionRow(player: PlayerSide): Int = if (player == PlayerSide.ONE) 0 else 7

    fun getLegalMoves(state: DraftState): List<DraftMove> {
        if (state.phase == DraftPhase.FINISHED) return emptyList()
        val player = state.currentPlayer
        val rules = state.rules

        // Mid-chain multi-jump lock: only continuation captures from lockedJumpSquare are legal
        val locked = state.lockedJumpSquare
        if (locked != null) {
            return capturesFrom(state.board, locked, player, rules)
        }

        val captures = mutableListOf<DraftMove>()
        val quiets = mutableListOf<DraftMove>()

        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c] ?: continue
                if (p.owner != player) continue
                val from = DraftSquare(r, c)
                captures += capturesFrom(state.board, from, player, rules)
                quiets += quietMovesFrom(state.board, from, p, rules)
            }
        }

        if (captures.isNotEmpty() && rules.mandatoryCaptures) {
            val filteredCaptures = if (rules.maximumCapture) {
                filterToMaxCapture(state, captures)
            } else {
                captures
            }
            // In Kufuridza house mode, player may make a quiet move and risk having the offending piece blown!
            return if (rules.blowRuleEnabled) filteredCaptures + quiets else filteredCaptures
        }
        return if (captures.isNotEmpty()) captures + quiets else quiets
    }

    fun legalMovesFrom(state: DraftState, from: DraftSquare): List<DraftMove> =
        getLegalMoves(state).filter { it.from == from }

    private fun quietMovesFrom(
        board: List<List<DraftPiece?>>,
        from: DraftSquare,
        piece: DraftPiece,
        rules: DraftRules
    ): List<DraftMove> {
        val dirs = if (piece.isKing) allDirs else listOf(forwardRowDir(piece.owner) to -1, forwardRowDir(piece.owner) to 1)
        val moves = mutableListOf<DraftMove>()
        for ((dr, dc) in dirs) {
            if (piece.isKing && rules.flyingKings) {
                var r = from.row + dr
                var c = from.col + dc
                while (r in 0..7 && c in 0..7 && board[r][c] == null) {
                    moves += DraftMove(from, DraftSquare(r, c), captured = null, promotes = false)
                    r += dr
                    c += dc
                }
            } else {
                val r = from.row + dr
                val c = from.col + dc
                if (r in 0..7 && c in 0..7 && board[r][c] == null) {
                    val promotes = !piece.isKing && r == promotionRow(piece.owner)
                    moves += DraftMove(from, DraftSquare(r, c), captured = null, promotes = promotes)
                }
            }
        }
        return moves
    }

    private fun capturesFrom(
        board: List<List<DraftPiece?>>,
        from: DraftSquare,
        player: PlayerSide,
        rules: DraftRules
    ): List<DraftMove> {
        val piece = board[from.row][from.col] ?: return emptyList()
        if (piece.owner != player) return emptyList()
        val opp = player.opponent()
        val canCaptureBackward = piece.isKing || rules.backwardCaptureForMen
        val dirs = if (canCaptureBackward) allDirs else listOf(forwardRowDir(player) to -1, forwardRowDir(player) to 1)
        val moves = mutableListOf<DraftMove>()

        for ((dr, dc) in dirs) {
            if (piece.isKing && rules.flyingKings) {
                var r = from.row + dr
                var c = from.col + dc
                while (r in 0..7 && c in 0..7 && board[r][c] == null) {
                    r += dr
                    c += dc
                }
                if (r in 0..7 && c in 0..7 && board[r][c]?.owner == opp) {
                    val enemySq = DraftSquare(r, c)
                    var lr = r + dr
                    var lc = c + dc
                    while (lr in 0..7 && lc in 0..7 && board[lr][lc] == null) {
                        moves += DraftMove(from, DraftSquare(lr, lc), captured = enemySq, promotes = false)
                        lr += dr
                        lc += dc
                    }
                }
            } else {
                val mr = from.row + dr
                val mc = from.col + dc
                val lr = from.row + dr * 2
                val lc = from.col + dc * 2
                if (lr in 0..7 && lc in 0..7 && board[mr][mc]?.owner == opp && board[lr][lc] == null) {
                    val promotes = !piece.isKing && lr == promotionRow(player)
                    moves += DraftMove(from, DraftSquare(lr, lc), captured = DraftSquare(mr, mc), promotes = promotes)
                }
            }
        }
        return moves
    }

    private fun filterToMaxCapture(state: DraftState, captures: List<DraftMove>): List<DraftMove> {
        var maxLen = 0
        val lengths = captures.map { move ->
            val len = maxCaptureLengthAfter(state.board, move, state.currentPlayer, state.rules, depth = 1)
            if (len > maxLen) maxLen = len
            move to len
        }
        return lengths.filter { it.second == maxLen }.map { it.first }
    }

    private fun maxCaptureLengthAfter(
        board: List<List<DraftPiece?>>,
        move: DraftMove,
        player: PlayerSide,
        rules: DraftRules,
        depth: Int
    ): Int {
        if (depth > 14) return depth
        val piece = board[move.from.row][move.from.col] ?: return depth
        val next = board.map { it.toMutableList() }
        next[move.from.row][move.from.col] = null
        move.captured?.let { next[it.row][it.col] = null }
        val becomesKing = piece.isKing || move.promotes
        if (move.promotes && rules.midJumpCrowning == MidJumpCrowning.STOP_AND_CROWN) {
            return depth
        }
        next[move.to.row][move.to.col] = piece.copy(isKing = becomesKing)
        val followUps = capturesFrom(next, move.to, player, rules)
        if (followUps.isEmpty()) return depth
        return followUps.maxOf { maxCaptureLengthAfter(next, it, player, rules, depth + 1) }
    }

    /** Executes the Kufuridza (blow) penalty removing the opponent's offending piece. */
    fun applyBlowPenalty(state: DraftState): DraftState {
        val blow = state.pendingBlow ?: return state
        require(state.phase == DraftPhase.PLAYING) { "Game already finished" }
        val next = state.board.map { it.toMutableList() }
        val removed = next[blow.offendingSquare.row][blow.offendingSquare.col]
        if (removed?.owner != blow.offender) {
            return state.copy(pendingBlow = null)
        }
        next[blow.offendingSquare.row][blow.offendingSquare.col] = null
        val p1Cap = state.p1Captured + if (blow.penaltyBy == PlayerSide.ONE) 1 else 0
        val p2Cap = state.p2Captured + if (blow.penaltyBy == PlayerSide.TWO) 1 else 0
        val note = "P${blow.penaltyBy.ordinal + 1} BLOWS ${blow.offendingSquare.notation}!"
        return evaluateEndgameAndDraws(
            state.copy(
                board = next.map { it.toList() },
                pendingBlow = null,
                p1Captured = p1Cap,
                p2Captured = p2Cap,
                noProgressPlies = 0,
                moveHistory = state.moveHistory + note
            )
        )
    }

    fun dismissBlowPenalty(state: DraftState): DraftState = state.copy(pendingBlow = null)

    fun applyMove(state: DraftState, move: DraftMove): DraftState {
        require(state.phase == DraftPhase.PLAYING) { "Game already finished" }
        val legal = getLegalMoves(state)
        require(move in legal) { "Illegal Draft move: $move" }

        val player = state.currentPlayer
        val rules = state.rules
        val movingPiece = state.board[move.from.row][move.from.col] ?: error("No piece at ${move.from}")

        // Detect missed compulsory capture BEFORE moving (for Kufuridza!)
        var newBlow: DraftBlowCandidate? = null
        if (!move.isCapture && rules.mandatoryCaptures && rules.blowRuleEnabled && state.lockedJumpSquare == null) {
            val allCaptures = findAllCaptures(state.board, player, rules)
            if (allCaptures.isNotEmpty()) {
                val offenderSq = allCaptures.firstOrNull { it.from == move.from }?.to?.let { move.to }
                    ?: allCaptures.first().from
                newBlow = DraftBlowCandidate(
                    offendingSquare = offenderSq,
                    offender = player,
                    penaltyBy = player.opponent()
                )
            }
        }

        val next = state.board.map { it.toMutableList() }
        next[move.from.row][move.from.col] = null
        move.captured?.let { next[it.row][it.col] = null }

        val becomesKing = movingPiece.isKing || move.promotes
        next[move.to.row][move.to.col] = movingPiece.copy(isKing = becomesKing)

        val p1Cap = state.p1Captured + if (move.isCapture && player == PlayerSide.ONE) 1 else 0
        val p2Cap = state.p2Captured + if (move.isCapture && player == PlayerSide.TWO) 1 else 0
        val notation = buildString {
            append("P${player.ordinal + 1} ${move.from.notation}")
            append(if (move.isCapture) "×" else "→")
            append(move.to.notation)
            if (move.promotes) append(" K")
        }

        val nextBoardImmutable = next.map { it.toList() }

        // Check if multi-jump chain must continue
        val canContinueChain = move.isCapture &&
            !(move.promotes && rules.midJumpCrowning == MidJumpCrowning.STOP_AND_CROWN) &&
            capturesFrom(nextBoardImmutable, move.to, player, rules).isNotEmpty()

        val baseState = state.copy(
            board = nextBoardImmutable,
            p1Captured = p1Cap,
            p2Captured = p2Cap,
            pendingBlow = if (canContinueChain) null else newBlow,
            moveCount = state.moveCount + if (canContinueChain) 0 else 1,
            noProgressPlies = if (move.isCapture || !movingPiece.isKing) 0 else state.noProgressPlies + 1,
            moveHistory = state.moveHistory + notation,
            lastMoveFrom = move.from,
            lastMoveTo = move.to
        )

        if (canContinueChain) {
            return baseState.copy(lockedJumpSquare = move.to)
        }

        val swapped = baseState.copy(
            currentPlayer = player.opponent(),
            lockedJumpSquare = null
        )
        return evaluateEndgameAndDraws(swapped)
    }

    private fun findAllCaptures(board: List<List<DraftPiece?>>, player: PlayerSide, rules: DraftRules): List<DraftMove> {
        val out = mutableListOf<DraftMove>()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = board[r][c] ?: continue
                if (p.owner == player) out += capturesFrom(board, DraftSquare(r, c), player, rules)
            }
        }
        return out
    }

    private fun evaluateEndgameAndDraws(state: DraftState): DraftState {
        val p1Pieces = state.countPieces(PlayerSide.ONE)
        val p2Pieces = state.countPieces(PlayerSide.TWO)
        if (p1Pieces == 0) return state.copy(phase = DraftPhase.FINISHED, winner = PlayerSide.TWO)
        if (p2Pieces == 0) return state.copy(phase = DraftPhase.FINISHED, winner = PlayerSide.ONE)

        val nextLegal = getLegalMoves(state)
        if (nextLegal.isEmpty()) {
            return state.copy(phase = DraftPhase.FINISHED, winner = state.currentPlayer.opponent())
        }

        val key = state.positionHashKey()
        val counts = state.positionCounts.toMutableMap()
        val seen = (counts[key] ?: 0) + 1
        counts[key] = seen

        val isFewPiecesEndgame = (p1Pieces + p2Pieces) <= 4
        val nextEndgamePlies = if (isFewPiecesEndgame) state.endgamePlies + 1 else 0

        return when {
            seen >= 3 -> state.copy(
                phase = DraftPhase.FINISHED,
                isDraw = true,
                drawReason = "Threefold repetition",
                positionCounts = counts
            )
            state.noProgressPlies >= state.rules.noProgressMoveLimit -> state.copy(
                phase = DraftPhase.FINISHED,
                isDraw = true,
                drawReason = "No-progress limit (${state.rules.noProgressMoveLimit} plies)",
                positionCounts = counts
            )
            isFewPiecesEndgame && nextEndgamePlies >= state.rules.endgameMoveLimit -> state.copy(
                phase = DraftPhase.FINISHED,
                isDraw = true,
                drawReason = "Endgame move limit (${state.rules.endgameMoveLimit} plies)",
                positionCounts = counts,
                endgamePlies = nextEndgamePlies
            )
            else -> state.copy(positionCounts = counts, endgamePlies = nextEndgamePlies)
        }
    }
}
