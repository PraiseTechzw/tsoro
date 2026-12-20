package com.example

import com.example.core.models.PlayerSide
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftSavedMatch
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuSavedMatch
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveRules
import com.example.games.yemutwelve.engine.YemutwelveSavedMatch
import com.example.games.yemutwelve.engine.YemutwelveState
import com.example.online.EloRatingSystem
import com.example.online.LocalDeterministicMoveVerifier
import com.example.online.MatchResultScore
import com.example.online.MoveVerificationResult
import com.example.online.TsoroRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4MultiplayerAndPhase3RemainderTest {

    // --- 1. Elo Rating System ---

    @Test
    fun eloRatingSystem_calculatesProvisionalStandardMasterAndBounds() {
        val provWin = EloRatingSystem.calculate(1200, 1200, playerGamesPlayed = 0, MatchResultScore.WIN)
        assertEquals(32, provWin.kFactor)
        assertEquals(1216, provWin.ratingAfter)
        assertEquals(16, provWin.delta)
        assertEquals(30, provWin.seasonPointsEarned)

        val stdDraw = EloRatingSystem.calculate(1400, 1400, playerGamesPlayed = 25, MatchResultScore.DRAW)
        assertEquals(24, stdDraw.kFactor)
        assertEquals(1400, stdDraw.ratingAfter)
        assertEquals(0, stdDraw.delta)
        assertEquals(12, stdDraw.seasonPointsEarned)

        val upsetWin = EloRatingSystem.calculate(1200, 1600, playerGamesPlayed = 25, MatchResultScore.WIN)
        assertTrue("Upset win should award strong gain", upsetWin.delta >= 20)
        assertTrue("Upset win should award bonus season points", upsetWin.seasonPointsEarned > 30)

        val master = EloRatingSystem.calculate(2100, 2100, playerGamesPlayed = 50, MatchResultScore.LOSS)
        assertEquals(16, master.kFactor)
        assertEquals(2092, master.ratingAfter)

        val floored = EloRatingSystem.calculate(102, 102, playerGamesPlayed = 0, MatchResultScore.LOSS)
        assertEquals(EloRatingSystem.MIN_RATING, floored.ratingAfter)

        val ceiling = EloRatingSystem.calculate(3998, 3998, playerGamesPlayed = 0, MatchResultScore.WIN)
        assertEquals(EloRatingSystem.MAX_RATING, ceiling.ratingAfter)

        assertEquals("Grandmaster", EloRatingSystem.rankTitle(2050))
        assertEquals("Apprentice", EloRatingSystem.rankTitle(1100))
        assertEquals("tsoro_four_row_all_time", EloRatingSystem.allTimeBoardKey("TSORO_FOUR_ROW"))
        assertTrue(EloRatingSystem.seasonalBoardKey("TSORO_FOUR_ROW", "2026_s4").endsWith("2026_s4"))
    }

    // --- 2. Deterministic Move Authority & Anti-Tamper Verification ---

    private fun basePlayingRoom(): TsoroRoom {
        val pits = List(12) { 2L }
        return TsoroRoom(
            roomCode = "ROOM01",
            hostId = "host_1",
            hostName = "Host",
            guestId = "guest_1",
            guestName = "Guest",
            memberUids = listOf("host_1", "guest_1"),
            status = "PLAYING",
            publicRoom = true,
            pitsPerRow = 6L,
            startingStones = 2L,
            hostPits = pits,
            guestPits = pits,
            hostCaptured = 0L,
            guestCaptured = 0L,
            currentTurnUid = "host_1",
            moveCount = 0L,
            stateVersion = 0L,
            lastMoveId = ""
        )
    }

    @Test
    fun moveVerifier_acceptsValidEngineMoveAndRejectsTampering() {
        val prev = basePlayingRoom()
        val board = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = prev.hostPits.map { it.toInt() },
            topPits = prev.guestPits.map { it.toInt() },
            currentTurn = Player.BOTTOM,
            moveCount = 0
        )
        val pitIdx = 0
        val res = TsoroEngine.executeMove(board, pitIdx).finalState

        val validNext = prev.copy(
            hostPits = res.bottomPits.map { it.toLong() },
            guestPits = res.topPits.map { it.toLong() },
            hostCaptured = res.bottomCaptured.toLong(),
            guestCaptured = res.topCaptured.toLong(),
            currentTurnUid = "guest_1",
            lastMovePitIdx = pitIdx.toLong(),
            lastMoveByUid = "host_1",
            lastMoveId = "m_1_abc",
            moveCount = 1L,
            stateVersion = 1L,
            status = if (res.isGameOver) "FINISHED" else "PLAYING"
        )

        val ok = LocalDeterministicMoveVerifier.verifyTransition(prev, validNext, "host_1", pitIdx)
        assertTrue(ok is MoveVerificationResult.Valid)

        // Forged capture count
        val forgedCap = validNext.copy(hostCaptured = validNext.hostCaptured + 10L)
        assertTrue(LocalDeterministicMoveVerifier.verifyTransition(prev, forgedCap, "host_1", pitIdx) is MoveVerificationResult.Invalid)

        // Forged winner
        val forgedWin = validNext.copy(status = "FINISHED", winnerUid = "host_1")
        assertTrue(LocalDeterministicMoveVerifier.verifyTransition(prev, forgedWin, "host_1", pitIdx) is MoveVerificationResult.Invalid)

        // Out-of-turn actor
        assertTrue(LocalDeterministicMoveVerifier.verifyTransition(prev, validNext, "guest_1", pitIdx) is MoveVerificationResult.Invalid)

        // Non-monotonic stateVersion
        val badVersion = validNext.copy(stateVersion = 3L)
        assertTrue(LocalDeterministicMoveVerifier.verifyTransition(prev, badVersion, "host_1", pitIdx) is MoveVerificationResult.Invalid)

        // Duplicate moveId replay
        val prevWithMoveId = prev.copy(lastMoveId = "m_1_abc")
        assertTrue(LocalDeterministicMoveVerifier.verifyTransition(prevWithMoveId, validNext, "host_1", pitIdx) is MoveVerificationResult.Invalid)
    }

    // --- 3. Yemutwelve Threefold Repetition Detection ---

    @Test
    fun yemutwelve_detectsThreefoldRepetitionInMovementPhaseAndPersistsCounts() {
        val board = MutableList<PlayerSide?>(24) { null }
        // Place 4 pieces each with zero mills, all in movement phase
        board[0] = PlayerSide.ONE
        board[4] = PlayerSide.ONE
        board[10] = PlayerSide.ONE
        board[18] = PlayerSide.ONE
        board[2] = PlayerSide.TWO
        board[6] = PlayerSide.TWO
        board[14] = PlayerSide.TWO
        board[22] = PlayerSide.TWO

        var s = YemutwelveState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 12,
            p2Placed = 12,
            phase = YemutwelvePhase.MOVEMENT,
            rules = YemutwelveRules(piecesPerPlayer = 12, noCaptureMoveLimit = 200)
        )

        // Shuttle back and forth: P1 (0 <-> 7), P2 (2 <-> 3)
        repeat(6) {
            if (s.phase == YemutwelvePhase.FINISHED) return@repeat
            s = YemutwelveEngine.applyMove(s, YemutwelveMove.Move(0, 7))
            if (s.phase == YemutwelvePhase.FINISHED) return@repeat
            s = YemutwelveEngine.applyMove(s, YemutwelveMove.Move(2, 3))
            if (s.phase == YemutwelvePhase.FINISHED) return@repeat
            s = YemutwelveEngine.applyMove(s, YemutwelveMove.Move(7, 0))
            if (s.phase == YemutwelvePhase.FINISHED) return@repeat
            s = YemutwelveEngine.applyMove(s, YemutwelveMove.Move(3, 2))
        }

        assertEquals(YemutwelvePhase.FINISHED, s.phase)
        assertTrue(s.isDraw)
        assertEquals("Threefold repetition", s.drawReason)
        assertTrue(s.positionCounts.values.any { it >= 3 })

        // Verify positionCounts survives JSON round-trip
        val restored = YemutwelveState.fromJson(s.toJson())
        assertNotNull(restored)
        assertEquals(s.positionCounts, restored!!.positionCounts)
    }

    // --- 4. Undo History Persistence & Backwards Compatibility (Draft, Yematatu, Yemutwelve) ---

    @Test
    fun savedMatchWrappers_persistUndoStacksAndHandleLegacyAndCorruptJson() {
        // Draft
        val d0 = DraftEngine.newGame()
        val dMove1 = DraftEngine.getLegalMoves(d0).first()
        val d1 = DraftEngine.applyMove(d0, dMove1)
        val dJson = DraftSavedMatch(state = d1, undoStack = listOf(d0)).toJson()
        val dRestored = DraftSavedMatch.fromJson(dJson)
        assertNotNull(dRestored)
        assertEquals(d1.moveCount, dRestored!!.state.moveCount)
        assertEquals(1, dRestored.undoStack.size)
        assertEquals(0, dRestored.undoStack.first().moveCount)
        // Legacy bare JSON compatibility
        val dLegacy = DraftSavedMatch.fromJson(d1.toJson())
        assertNotNull(dLegacy)
        assertEquals(1, dLegacy!!.schemaVersion)
        assertTrue(dLegacy.undoStack.isEmpty())
        assertNull(DraftSavedMatch.fromJson("{corrupt"))

        // Yematatu
        val y0 = YematatuEngine.newGame()
        val y1 = YematatuEngine.applyMove(y0, YematatuMove.Place(2))
        val yJson = YematatuSavedMatch(state = y1, undoStack = listOf(y0)).toJson()
        val yRestored = YematatuSavedMatch.fromJson(yJson)
        assertNotNull(yRestored)
        assertEquals(y1.moveCount, yRestored!!.state.moveCount)
        assertEquals(1, yRestored.undoStack.size)
        assertEquals(1, YematatuSavedMatch.fromJson(y1.toJson())!!.schemaVersion)
        assertNull(YematatuSavedMatch.fromJson("{corrupt"))

        // Yemutwelve
        val m0 = YemutwelveEngine.newGame()
        val m1 = YemutwelveEngine.applyMove(m0, YemutwelveMove.Place(0))
        val mJson = YemutwelveSavedMatch(state = m1, undoStack = listOf(m0)).toJson()
        val mRestored = YemutwelveSavedMatch.fromJson(mJson)
        assertNotNull(mRestored)
        assertEquals(m1.moveCount, mRestored!!.state.moveCount)
        assertEquals(1, mRestored.undoStack.size)
        assertEquals(1, YemutwelveSavedMatch.fromJson(m1.toJson())!!.schemaVersion)
        assertNull(YemutwelveSavedMatch.fromJson("{corrupt"))
    }
}
