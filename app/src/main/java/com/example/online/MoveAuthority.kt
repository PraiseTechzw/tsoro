package com.example.online

import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine

/**
 * Abstraction for authoritative move validation.
 *
 * Current deployment: Firestore Security Rules enforce turn ownership, membership,
 * monotonic stateVersion/moveCount, duplicate moveId rejection, immutable /moves log,
 * heartbeat timeout claims, and bounded Elo updates. Receiving Android clients also
 * run [LocalDeterministicMoveVerifier] to independently replay every opponent move
 * against [TsoroEngine.executeMove] and flag any state tampering or score forging.
 *
 * Server upgrade path: swap in a Cloud Functions (2nd gen) or Cloud Run / Ktor
 * implementation of [AuthoritativeMoveArbiter] that runs the exact same Kotlin
 * engines server-side with Admin SDK credentials, requiring zero UI or engine edits.
 */
interface AuthoritativeMoveArbiter {
    fun verifyTransition(
        previousRoom: TsoroRoom,
        nextRoom: TsoroRoom,
        actorUid: String,
        pitIdx: Int
    ): MoveVerificationResult
}

sealed interface MoveVerificationResult {
    data class Valid(
        val expectedHostPits: List<Long>,
        val expectedGuestPits: List<Long>,
        val expectedHostCaptured: Long,
        val expectedGuestCaptured: Long,
        val expectedMoveCount: Long,
        val expectedWinnerUid: String,
        val expectedFinished: Boolean
    ) : MoveVerificationResult

    data class Invalid(val reason: String) : MoveVerificationResult
}

object LocalDeterministicMoveVerifier : AuthoritativeMoveArbiter {

    override fun verifyTransition(
        previousRoom: TsoroRoom,
        nextRoom: TsoroRoom,
        actorUid: String,
        pitIdx: Int
    ): MoveVerificationResult {
        if (previousRoom.status != "PLAYING") {
            return MoveVerificationResult.Invalid("Previous room is not in PLAYING state.")
        }
        if (previousRoom.currentTurnUid != actorUid) {
            return MoveVerificationResult.Invalid("Out-of-turn move by $actorUid.")
        }
        if (nextRoom.stateVersion != previousRoom.stateVersion + 1L) {
            return MoveVerificationResult.Invalid("Non-monotonic stateVersion (${previousRoom.stateVersion} -> ${nextRoom.stateVersion}).")
        }
        if (nextRoom.moveCount != previousRoom.moveCount + 1L) {
            return MoveVerificationResult.Invalid("Non-monotonic moveCount (${previousRoom.moveCount} -> ${nextRoom.moveCount}).")
        }
        if (previousRoom.lastMoveId.isNotBlank() && nextRoom.lastMoveId == previousRoom.lastMoveId) {
            return MoveVerificationResult.Invalid("Duplicate moveId replayed: ${nextRoom.lastMoveId}.")
        }

        val actorIsHost = actorUid == previousRoom.hostId
        val boardBefore = roomToActorBoard(previousRoom, actorIsHost)
        if (!TsoroEngine.isValidMove(boardBefore, pitIdx, Player.BOTTOM)) {
            return MoveVerificationResult.Invalid("Illegal pit index $pitIdx for actor $actorUid.")
        }

        val executed = TsoroEngine.executeMove(boardBefore, pitIdx).finalState
        val expectedHostPits = (if (actorIsHost) executed.bottomPits else executed.topPits).map { it.toLong() }
        val expectedGuestPits = (if (actorIsHost) executed.topPits else executed.bottomPits).map { it.toLong() }
        val expectedHostCap = (if (actorIsHost) executed.bottomCaptured else executed.topCaptured).toLong()
        val expectedGuestCap = (if (actorIsHost) executed.topCaptured else executed.bottomCaptured).toLong()
        val opponentUid = if (actorIsHost) previousRoom.guestId else previousRoom.hostId
        val expectedWinnerUid = when (executed.winner) {
            Player.BOTTOM -> actorUid
            Player.TOP -> opponentUid
            null -> ""
        }

        if (nextRoom.hostPits != expectedHostPits || nextRoom.guestPits != expectedGuestPits) {
            return MoveVerificationResult.Invalid("Board pits do not match deterministic Tsoro rules.")
        }
        if (nextRoom.hostCaptured != expectedHostCap || nextRoom.guestCaptured != expectedGuestCap) {
            return MoveVerificationResult.Invalid("Captured counts do not match deterministic Tsoro rules.")
        }
        if ((nextRoom.status == "FINISHED") != executed.isGameOver) {
            return MoveVerificationResult.Invalid("Match termination flag does not match engine outcome.")
        }
        if (nextRoom.winnerUid != expectedWinnerUid) {
            return MoveVerificationResult.Invalid("Reported winner does not match deterministic Tsoro outcome.")
        }

        return MoveVerificationResult.Valid(
            expectedHostPits = expectedHostPits,
            expectedGuestPits = expectedGuestPits,
            expectedHostCaptured = expectedHostCap,
            expectedGuestCaptured = expectedGuestCap,
            expectedMoveCount = executed.moveCount.toLong(),
            expectedWinnerUid = expectedWinnerUid,
            expectedFinished = executed.isGameOver
        )
    }

    private fun roomToActorBoard(room: TsoroRoom, actorIsHost: Boolean): TsoroBoardState {
        val rules = GameRules(
            pitsPerRow = room.pitsPerRow.toInt().let { if (it == 6 || it == 8) it else 8 },
            startingStones = room.startingStones.toInt().let { if (it == 2 || it == 3) it else 2 }
        )
        val sideSize = rules.totalPitsPerSide
        val hostPits = room.hostPits.map { it.toInt() }.let {
            if (it.size == sideSize) it else List(sideSize) { rules.startingStones }
        }
        val guestPits = room.guestPits.map { it.toInt() }.let {
            if (it.size == sideSize) it else List(sideSize) { rules.startingStones }
        }
        return TsoroBoardState(
            rules = rules,
            bottomPits = if (actorIsHost) hostPits else guestPits,
            topPits = if (actorIsHost) guestPits else hostPits,
            bottomCaptured = (if (actorIsHost) room.hostCaptured else room.guestCaptured).toInt(),
            topCaptured = (if (actorIsHost) room.guestCaptured else room.hostCaptured).toInt(),
            currentTurn = Player.BOTTOM,
            moveCount = room.moveCount.toInt(),
            isGameOver = room.status == "FINISHED"
        )
    }
}
