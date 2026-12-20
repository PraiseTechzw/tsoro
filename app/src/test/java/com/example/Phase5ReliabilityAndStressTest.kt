package com.example

import com.example.core.models.PlayerSide
import com.example.diagnostics.ProductionDiagnostics
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroEngine
import com.example.engine.TsoroSavedMatch
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftPiece
import com.example.games.draft.engine.DraftSavedMatch
import com.example.games.draft.engine.DraftSquare
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuSavedMatch
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelveSavedMatch
import com.example.online.EloRatingSystem
import com.example.online.LocalDeterministicMoveVerifier
import com.example.online.MatchResultScore
import com.example.online.MoveVerificationResult
import com.example.online.TsoroRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Phase5ReliabilityAndStressTest {

    @Before
    fun setup() {
        ProductionDiagnostics.clearForTesting()
    }

    @Test
    fun processDeathRecovery_allFourGamesAndIncompleteWrites() {
        // 1. Tsoro 4-Row with undo stack
        val t0 = TsoroEngine.createInitialState(GameRules(pitsPerRow = 8, startingStones = 2))
        val t1 = TsoroEngine.executeMove(t0, 0).finalState
        val t2 = TsoroEngine.executeMove(t1, 1).finalState
        val tSaved = TsoroSavedMatch(
            board = t2,
            gameMode = GameMode.VS_AI,
            aiDifficulty = AiDifficulty.GRANDMASTER,
            activeStageId = "stage_7",
            elapsedSeconds = 142L,
            undoStack = listOf(t0, t1)
        )
        val tJson = tSaved.toJson()
        val tRestored = TsoroSavedMatch.fromJson(tJson)
        assertNotNull(tRestored)
        assertEquals(t2, tRestored!!.board)
        assertEquals(2, tRestored.undoStack.size)
        assertEquals(142L, tRestored.elapsedSeconds)
        // Truncated/corrupted write simulation
        assertNull(TsoroSavedMatch.fromJson(tJson.take(tJson.length / 2)))
        assertNull(TsoroSavedMatch.fromJson("{corrupt"))

        // 2. Draft 8x8 mid-chain multi-jump lock
        val dInit = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(5, 2) to DraftPiece(PlayerSide.ONE),
                DraftSquare(4, 3) to DraftPiece(PlayerSide.TWO),
                DraftSquare(2, 3) to DraftPiece(PlayerSide.TWO)
            )
        )
        val dLegal = DraftEngine.getLegalMoves(dInit)
        val dJump1 = DraftEngine.applyMove(dInit, dLegal.first())
        assertNotNull(dJump1.lockedJumpSquare)
        val dSaved = DraftSavedMatch(state = dJump1, undoStack = listOf(dInit))
        val dJson = dSaved.toJson()
        val dRestored = DraftSavedMatch.fromJson(dJson)
        assertNotNull(dRestored)
        assertEquals(dJump1.lockedJumpSquare, dRestored!!.state.lockedJumpSquare)
        assertEquals(1, dRestored.undoStack.size)
        assertNull(DraftSavedMatch.fromJson(dJson.take(30)))

        // 3. Yematatu mid-game
        val y0 = YematatuEngine.newGame()
        val y1 = YematatuEngine.applyMove(y0, YematatuMove.Place(0))
        val y2 = YematatuEngine.applyMove(y1, YematatuMove.Place(2))
        val ySaved = YematatuSavedMatch(state = y2, undoStack = listOf(y0, y1))
        val yRestored = YematatuSavedMatch.fromJson(ySaved.toJson())
        assertNotNull(yRestored)
        assertEquals(2, yRestored!!.undoStack.size)
        assertEquals(y2.board, yRestored.state.board)
        assertNull(YematatuSavedMatch.fromJson("[]"))

        // 4. Yemutwelve pendingCapture after mill
        var ym = YemutwelveEngine.newGame()
        ym = YemutwelveEngine.applyMove(ym, YemutwelveMove.Place(0))
        ym = YemutwelveEngine.applyMove(ym, YemutwelveMove.Place(8))
        ym = YemutwelveEngine.applyMove(ym, YemutwelveMove.Place(1))
        ym = YemutwelveEngine.applyMove(ym, YemutwelveMove.Place(9))
        ym = YemutwelveEngine.applyMove(ym, YemutwelveMove.Place(2))
        assertTrue(ym.pendingCapture)
        val ymSaved = YemutwelveSavedMatch(state = ym, undoStack = listOf(YemutwelveEngine.newGame()))
        val ymRestored = YemutwelveSavedMatch.fromJson(ymSaved.toJson())
        assertNotNull(ymRestored)
        assertTrue(ymRestored!!.state.pendingCapture)
        assertEquals(1, ymRestored.undoStack.size)
        assertNull(YemutwelveSavedMatch.fromJson("truncated"))
    }

    @Test
    fun clientVerifier_rejectsForgedBoardScoreWinnerReplayAndOutOfTurn() {
        val init = TsoroEngine.createInitialState(GameRules(pitsPerRow = 8, startingStones = 2))
        val validNext = TsoroEngine.executeMove(init, 0).finalState

        val prevRoom = TsoroRoom(
            roomCode = "ABC123",
            hostId = "host",
            guestId = "guest",
            memberUids = listOf("host", "guest"),
            status = "PLAYING",
            pitsPerRow = 8L,
            startingStones = 2L,
            hostPits = init.bottomPits.map { it.toLong() },
            guestPits = init.topPits.map { it.toLong() },
            hostCaptured = 0L,
            guestCaptured = 0L,
            currentTurnUid = "host",
            moveCount = 0L,
            stateVersion = 0L,
            lastMoveId = "m_0"
        )
        val legitRoom = prevRoom.copy(
            hostPits = validNext.bottomPits.map { it.toLong() },
            guestPits = validNext.topPits.map { it.toLong() },
            hostCaptured = validNext.bottomCaptured.toLong(),
            guestCaptured = validNext.topCaptured.toLong(),
            currentTurnUid = "guest",
            moveCount = 1L,
            stateVersion = 1L,
            lastMoveId = "m_1",
            lastMoveByUid = "host",
            lastMovePitIdx = 0L
        )
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(prevRoom, legitRoom, "host", 0)
                is MoveVerificationResult.Valid
        )
        // Forged score
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(
                prevRoom,
                legitRoom.copy(hostCaptured = 12L),
                "host",
                0
            ) is MoveVerificationResult.Invalid
        )
        // Forged winner
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(
                prevRoom,
                legitRoom.copy(status = "FINISHED", winnerUid = "host"),
                "host",
                0
            ) is MoveVerificationResult.Invalid
        )
        // Replay duplicate moveId
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(
                prevRoom,
                legitRoom.copy(lastMoveId = "m_0"),
                "host",
                0
            ) is MoveVerificationResult.Invalid
        )
        // Out of turn
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(
                prevRoom,
                legitRoom,
                "guest",
                0
            ) is MoveVerificationResult.Invalid
        )
        // Non-monotonic stateVersion
        assertTrue(
            LocalDeterministicMoveVerifier.verifyTransition(
                prevRoom,
                legitRoom.copy(stateVersion = 3L),
                "host",
                0
            ) is MoveVerificationResult.Invalid
        )
    }

    @Test
    fun productionDiagnostics_sanitizesPiiCapsBufferAndForwardsSink() {
        var forwarded = 0
        ProductionDiagnostics.nonFatalSink = { _, _, _ -> forwarded++ }

        ProductionDiagnostics.recordNonFatal(
            "Auth",
            "Failed for user@example.com token=abc123SECRET password:pw1",
            IllegalStateException("boom")
        )
        val first = ProductionDiagnostics.recentEvents().single()
        assertEquals(1, forwarded)
        assertTrue(!first.message.contains("user@example.com"))
        assertTrue(!first.message.contains("abc123SECRET"))
        assertTrue(!first.message.contains("pw1"))
        assertTrue(first.message.contains("[redacted-email]"))
        assertEquals("IllegalStateException", first.errorType)

        // Stress cap at 100 events
        repeat(150) { i ->
            ProductionDiagnostics.recordInfo("Stress", "event_$i")
        }
        val buffered = ProductionDiagnostics.recentEvents()
        assertEquals(100, buffered.size)
        assertEquals("event_149", buffered.last().message)
    }

    @Test
    fun eloStressTest_remainsBoundedAcrossThousandMatches() {
        var rating = EloRatingSystem.DEFAULT_RATING
        repeat(500) { i ->
            val u = EloRatingSystem.calculate(rating, rating, i, MatchResultScore.WIN)
            rating = u.ratingAfter
            assertTrue(rating in EloRatingSystem.MIN_RATING..EloRatingSystem.MAX_RATING)
        }
        assertEquals(EloRatingSystem.MAX_RATING, rating)

        repeat(1000) { i ->
            val u = EloRatingSystem.calculate(rating, 2400, i + 500, MatchResultScore.LOSS)
            rating = u.ratingAfter
            assertTrue(rating in EloRatingSystem.MIN_RATING..EloRatingSystem.MAX_RATING)
        }
        assertTrue(rating >= EloRatingSystem.MIN_RATING)
    }
}
