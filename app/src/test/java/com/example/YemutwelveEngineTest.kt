package com.example

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.yemutwelve.ai.YemutwelveAi
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveRules
import com.example.games.yemutwelve.engine.YemutwelveState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YemutwelveEngineTest {

    @Test
    fun `mill count changes properly with diagonal rules toggle`() {
        assertEquals(20, YemutwelveEngine.millLines(YemutwelveRules(includeDiagonals = true)).size)
        assertEquals(16, YemutwelveEngine.millLines(YemutwelveRules(includeDiagonals = false)).size)
    }

    @Test
    fun `forming a mill triggers pendingCapture and protects opponent mills when other stones exist`() {
        val board = MutableList<PlayerSide?>(24) { null }
        // Player ONE already has 0 and 1, needs 2 to form mill
        board[0] = PlayerSide.ONE
        board[1] = PlayerSide.ONE
        // Player TWO has a protected mill at (8, 9, 10) AND an unprotected stone at 15
        board[8] = PlayerSide.TWO
        board[9] = PlayerSide.TWO
        board[10] = PlayerSide.TWO
        board[15] = PlayerSide.TWO

        val state = YemutwelveState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 2,
            p2Placed = 4,
            rules = YemutwelveRules(protectMills = true)
        )
        val afterMill = YemutwelveEngine.applyMove(state, YemutwelveMove.Place(2))
        assertTrue(afterMill.pendingCapture)
        val capturable = YemutwelveEngine.getCapturableNodes(afterMill)
        assertEquals(listOf(15), capturable)

        val afterCapture = YemutwelveEngine.applyMove(afterMill, YemutwelveMove.Capture(15))
        assertFalse(afterCapture.pendingCapture)
        assertEquals(1, afterCapture.p1Captured)
        assertEquals(PlayerSide.TWO, afterCapture.currentPlayer)
    }

    @Test
    fun `flying rule activates when reduced to exactly 3 pieces after placement`() {
        val board = MutableList<PlayerSide?>(24) { null }
        board[0] = PlayerSide.ONE
        board[4] = PlayerSide.ONE
        board[12] = PlayerSide.ONE
        board[1] = PlayerSide.TWO
        board[2] = PlayerSide.TWO
        board[3] = PlayerSide.TWO
        board[5] = PlayerSide.TWO

        val state = YemutwelveState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 12,
            p2Placed = 12,
            phase = YemutwelvePhase.MOVEMENT,
            rules = YemutwelveRules(allowFlyingAtThree = true)
        )
        val moves = YemutwelveEngine.legalDestinationsFor(state, 0)
        assertTrue(moves.any { it.isFlying && it.to == 21 })
    }

    @Test
    fun `save and restore preserves board and rules`() {
        var state = YemutwelveEngine.newGame(YemutwelveRules(piecesPerPlayer = 12, includeDiagonals = true))
        state = YemutwelveEngine.applyMove(state, YemutwelveMove.Place(0))
        val restored = YemutwelveState.fromJson(state.toJson())
        assertNotNull(restored)
        assertEquals(state.board, restored!!.board)
        assertEquals(state.p1Placed, restored.p1Placed)
    }

    @Test
    fun `all AI difficulties return strictly legal moves`() {
        val state = YemutwelveEngine.newGame()
        val legal = YemutwelveEngine.getLegalMoves(state)
        CollectionDifficulty.entries.forEach { diff ->
            val m = YemutwelveAi.chooseMove(state, diff)
            assertNotNull(m)
            assertTrue(m in legal)
        }
    }
}
