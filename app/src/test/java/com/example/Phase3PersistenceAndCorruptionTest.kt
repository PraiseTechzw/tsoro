package com.example

import com.example.core.models.PlayerSide
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.engine.TsoroSavedMatch
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftMove
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftPiece
import com.example.games.draft.engine.DraftRules
import com.example.games.draft.engine.DraftSquare
import com.example.games.draft.engine.DraftState
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuRules
import com.example.games.yematatu.engine.YematatuState
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelveRules
import com.example.games.yemutwelve.engine.YemutwelveState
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
class Phase3PersistenceAndCorruptionTest {

    @Test
    fun `tsoro 4-row saved match round-trips exact board, metadata, history, and undo stack`() {
        val s0 = TsoroEngine.createInitialState(GameRules(pitsPerRow = 6, startingStones = 2))
        val m1 = TsoroEngine.getValidMoves(s0).first()
        val s1 = TsoroEngine.executeMove(s0, m1).finalState
        val m2 = TsoroEngine.getValidMoves(s1).first()
        val s2 = TsoroEngine.executeMove(s1, m2).finalState

        val payload = TsoroSavedMatch(
            board = s2,
            gameMode = GameMode.VS_AI,
            aiDifficulty = AiDifficulty.GRANDMASTER,
            activeStageId = "stage_3",
            elapsedSeconds = 47L,
            undoStack = listOf(s0, s1)
        )
        val json = payload.toJson()
        val restored = TsoroSavedMatch.fromJson(json)

        assertNotNull(restored)
        assertEquals(s2, restored!!.board)
        assertEquals(GameMode.VS_AI, restored.gameMode)
        assertEquals(AiDifficulty.GRANDMASTER, restored.aiDifficulty)
        assertEquals("stage_3", restored.activeStageId)
        assertEquals(47L, restored.elapsedSeconds)
        assertEquals(listOf(s0, s1), restored.undoStack)

        // Verify next move continues seamlessly from restored board
        val nextMove = TsoroEngine.getValidMoves(restored.board).first()
        val continued = TsoroEngine.executeMove(restored.board, nextMove).finalState
        assertEquals(s2.moveCount + 1, continued.moveCount)
    }

    @Test
    fun `tsoro 4-row rejects corrupted, truncated, and invariant-violating saves`() {
        val valid = TsoroEngine.createInitialState(GameRules(pitsPerRow = 6, startingStones = 2))
        val validJson = valid.toJson()

        assertNull(TsoroSavedMatch.fromJson(""))
        assertNull(TsoroSavedMatch.fromJson("{broken json"))
        assertNull(TsoroBoardState.fromJson("not json at all"))

        // Invalid pitsPerRow (7 is unsupported)
        assertNull(TsoroBoardState.fromJson(validJson.replace("\"pitsPerRow\":6", "\"pitsPerRow\":7")))
        // Negative captured stones
        assertNull(TsoroBoardState.fromJson(validJson.replace("\"bottomCaptured\":0", "\"bottomCaptured\":-1")))
        // Winner set while game is not over
        assertNull(TsoroBoardState.fromJson(validJson.replace("\"winner\":\"\"", "\"winner\":\"BOTTOM\"")))
        // Invalid enum value
        assertNull(TsoroBoardState.fromJson(validJson.replace("\"currentTurn\":\"BOTTOM\"", "\"currentTurn\":\"LEFT\"")))
        // Out-of-bounds lastMovePitIdx
        assertNull(
            TsoroBoardState.fromJson(
                valid.copy(lastMovePitIdx = 0).toJson().replace("\"lastMovePitIdx\":0", "\"lastMovePitIdx\":99")
            )
        )
        // Finished board should not be offered as resumable match
        val finished = valid.copy(isGameOver = true, winner = Player.BOTTOM)
        assertNull(
            TsoroSavedMatch.fromJson(
                TsoroSavedMatch(finished, GameMode.VS_AI, AiDifficulty.CASUAL).toJson()
            )
        )
    }

    @Test
    fun `tsoro 4-row supports backwards-compatible bare TsoroBoardState json`() {
        val s0 = TsoroEngine.createInitialState(GameRules(pitsPerRow = 8, startingStones = 2))
        val s1 = TsoroEngine.executeMove(s0, 0).finalState
        val restored = TsoroSavedMatch.fromJson(s1.toJson())
        assertNotNull(restored)
        assertEquals(s1, restored!!.board)
        assertEquals(GameMode.VS_AI, restored.gameMode)
    }

    @Test
    fun `draft save restores positionCounts, lastMove squares, and pending Kufuridza blow`() {
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(4, 3) to DraftPiece(PlayerSide.ONE),
                DraftSquare(3, 4) to DraftPiece(PlayerSide.TWO),
                DraftSquare(6, 1) to DraftPiece(PlayerSide.ONE)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(mandatoryCaptures = true, blowRuleEnabled = true, backwardCaptureForMen = false)
        )
        val afterMissed = DraftEngine.applyMove(state, DraftMove(DraftSquare(6, 1), DraftSquare(5, 0)))
        assertNotNull(afterMissed.pendingBlow)

        val restored = DraftState.fromJson(afterMissed.toJson())
        assertNotNull(restored)
        assertEquals(afterMissed.positionCounts, restored!!.positionCounts)
        assertEquals(afterMissed.lastMoveFrom, restored.lastMoveFrom)
        assertEquals(afterMissed.lastMoveTo, restored.lastMoveTo)
        assertEquals(afterMissed.pendingBlow, restored.pendingBlow)
        assertEquals(afterMissed.moveHistory, restored.moveHistory)
    }

    @Test
    fun `draft rejects corrupted and invariant-violating saves`() {
        val state = DraftEngine.newGame()
        val json = state.toJson()

        assertNull(DraftState.fromJson(""))
        assertNull(DraftState.fromJson("{corrupt"))
        // Piece placed on a light square (0,0)
        assertNull(DraftState.fromJson(json.replace("{\"r\":0,\"c\":1", "{\"r\":0,\"c\":0")))
        // Negative capture count
        assertNull(DraftState.fromJson(json.replace("\"p1Captured\":0", "\"p1Captured\":-3")))
        // Non-positive progress limit
        assertNull(DraftState.fromJson(json.replace("\"noProgressMoveLimit\":40", "\"noProgressMoveLimit\":0")))
        // Playing state with missing pieces for P2
        val emptyP2 = DraftEngine.fromBoard(
            pieces = listOf(DraftSquare(5, 0) to DraftPiece(PlayerSide.ONE)),
            currentPlayer = PlayerSide.ONE
        )
        assertNull(DraftState.fromJson(emptyP2.toJson()))
        // Locked jump square pointing to empty square
        assertNull(
            DraftState.fromJson(
                json.replace("}", ",\"lockR\":3,\"lockC\":2}")
            )
        )
    }

    @Test
    fun `draft threefold repetition survives mid-match save and restore`() {
        // Two kings shuttle between two diagonals, saving after appearance #2
        var s = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(3, 2) to DraftPiece(PlayerSide.ONE, isKing = true),
                DraftSquare(2, 5) to DraftPiece(PlayerSide.TWO, isKing = true)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(flyingKings = false, noProgressMoveLimit = 40, endgameMoveLimit = 40)
        )
        // Cycle 1 -> back to starting position (count = 1)
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(3, 2), DraftSquare(2, 1)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(2, 5), DraftSquare(3, 4)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(2, 1), DraftSquare(3, 2)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(3, 4), DraftSquare(2, 5)))
        // Cycle 2 -> count = 2
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(3, 2), DraftSquare(2, 1)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(2, 5), DraftSquare(3, 4)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(2, 1), DraftSquare(3, 2)))
        s = DraftEngine.applyMove(s, DraftMove(DraftSquare(3, 4), DraftSquare(2, 5)))

        // Simulate app kill & restore!
        val restored = DraftState.fromJson(s.toJson())!!
        assertEquals(s.positionCounts, restored.positionCounts)

        // Cycle 3 -> very first move reproduces the (2,1)/(2,5) position for the 3rd time!
        val r = DraftEngine.applyMove(restored, DraftMove(DraftSquare(3, 2), DraftSquare(2, 1)))
        assertEquals(DraftPhase.FINISHED, r.phase)
        assertTrue("Expected threefold repetition draw after restore", r.isDraw)
        assertEquals("Threefold repetition", r.drawReason)
    }

    @Test
    fun `yematatu save preserves repetitionLimit and lastMove indices and rejects corrupt data`() {
        var s = YematatuEngine.newGame(YematatuRules(allowJumping = false, repetitionLimit = 4))
        s = YematatuEngine.applyMove(s, YematatuMove.Place(2))
        s = YematatuEngine.applyMove(s, YematatuMove.Place(0))
        val restored = YematatuState.fromJson(s.toJson())
        assertNotNull(restored)
        assertEquals(4, restored!!.rules.repetitionLimit)
        assertEquals(s.lastMoveTo, restored.lastMoveTo)
        assertEquals(s.positionCounts, restored.positionCounts)

        assertNull(YematatuState.fromJson(""))
        assertNull(YematatuState.fromJson("{bad"))
        // Board wrong length
        assertNull(YematatuState.fromJson(s.toJson().replace("[\"TWO\",\"\",\"ONE\",\"\",\"\",\"\",\"\"]", "[\"TWO\",\"\",\"ONE\"]")))
        // Mismatched p1Placed
        assertNull(YematatuState.fromJson(s.toJson().replace("\"p1Placed\":1", "\"p1Placed\":2")))
        // MOVEMENT phase with < 3 placed
        assertNull(YematatuState.fromJson(s.toJson().replace("\"phase\":\"PLACEMENT\"", "\"phase\":\"MOVEMENT\"")))
        // Invalid repetitionLimit
        assertNull(YematatuState.fromJson(s.toJson().replace("\"repetitionLimit\":4", "\"repetitionLimit\":1")))
    }

    @Test
    fun `yemutwelve save preserves lastMillLine during pendingCapture and rejects corrupt data`() {
        val board = MutableList<PlayerSide?>(24) { null }
        board[0] = PlayerSide.ONE
        board[1] = PlayerSide.ONE
        board[15] = PlayerSide.TWO
        val state = YemutwelveState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 2,
            p2Placed = 1,
            rules = YemutwelveRules(protectMills = true)
        )
        val afterMill = YemutwelveEngine.applyMove(state, YemutwelveMove.Place(2))
        assertTrue(afterMill.pendingCapture)
        assertEquals(listOf(0, 1, 2), afterMill.lastMillLine)

        val restored = YemutwelveState.fromJson(afterMill.toJson())
        assertNotNull(restored)
        assertTrue(restored!!.pendingCapture)
        assertEquals(listOf(0, 1, 2), restored.lastMillLine)

        // Continue capture after restore
        val afterCap = YemutwelveEngine.applyMove(restored, YemutwelveMove.Capture(15))
        assertEquals(1, afterCap.p1Captured)
        assertEquals(PlayerSide.TWO, afterCap.currentPlayer)

        // Corrupt cases
        assertNull(YemutwelveState.fromJson(""))
        assertNull(YemutwelveState.fromJson("{oops"))
        assertNull(YemutwelveState.fromJson(afterMill.toJson().replace("\"piecesPerPlayer\":12", "\"piecesPerPlayer\":10")))
        assertNull(YemutwelveState.fromJson(afterMill.toJson().replace("\"lastMillLine\":[0,1,2]", "\"lastMillLine\":[0,1,99]")))
        assertNull(YemutwelveState.fromJson(afterMill.toJson().replace("\"p1Placed\":3", "\"p1Placed\":1")))
        // pendingCapture with zero enemy stones on board
        val noEnemy = state.copy(board = board.mapIndexed { idx, p -> if (idx == 15) null else p }, pendingCapture = true)
        assertNull(YemutwelveState.fromJson(noEnemy.toJson()))
    }
}
