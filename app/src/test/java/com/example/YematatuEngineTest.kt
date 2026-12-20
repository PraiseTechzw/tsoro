package com.example

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.yematatu.ai.YematatuAi
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuRules
import com.example.games.yematatu.engine.YematatuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YematatuEngineTest {

    @Test
    fun `board topology has 7 nodes, 10 undirected edges, and exactly 5 winning lines`() {
        assertEquals(7, YematatuEngine.adjacency.size)
        assertEquals(10, YematatuEngine.edges.size)
        assertEquals(5, YematatuEngine.winningLines.size)
        // Ensure symmetry of adjacency graph
        YematatuEngine.edges.forEach { (a, b) ->
            assertTrue(b in YematatuEngine.adjacency[a].orEmpty())
            assertTrue(a in YematatuEngine.adjacency[b].orEmpty())
        }
        // No arbitrary diagonal between 1 and 5 or 3 and 5
        assertFalse(5 in YematatuEngine.adjacency[1].orEmpty())
        assertFalse(5 in YematatuEngine.adjacency[3].orEmpty())
    }

    @Test
    fun `all 5 winning lines trigger victory`() {
        YematatuEngine.winningLines.forEach { line ->
            val board = MutableList<PlayerSide?>(7) { null }
            board[line[0]] = PlayerSide.ONE
            board[line[1]] = PlayerSide.ONE
            board[line[2]] = PlayerSide.ONE
            assertEquals(line, YematatuEngine.findWinningLine(board, PlayerSide.ONE))
        }
    }

    @Test
    fun `placement transitions to movement after 6 stones placed with no early win`() {
        var state = YematatuEngine.newGame(YematatuRules(allowEarlyPlacementWin = false))
        val placements = listOf(0, 1, 3, 2, 4, 6)
        placements.forEach { node ->
            state = YematatuEngine.applyMove(state, YematatuMove.Place(node))
        }
        assertEquals(YematatuPhase.MOVEMENT, state.phase)
        assertEquals(1, state.board.count { it == null })
    }

    @Test
    fun `jumping over adjacent piece along straight line is legal when enabled and blocked when disabled`() {
        val board = listOf(
            PlayerSide.ONE,  // 0 apex
            null,            // 1
            PlayerSide.TWO,  // 2 center (occupied by opponent)
            null,            // 3
            PlayerSide.TWO,  // 4
            null,            // 5 base center (empty landing)
            PlayerSide.ONE   // 6
        )
        val jumpingState = YematatuState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 3,
            p2Placed = 3,
            phase = YematatuPhase.MOVEMENT,
            rules = YematatuRules(allowJumping = true)
        )
        val jumpMove = YematatuEngine.getLegalMoves(jumpingState)
            .filterIsInstance<YematatuMove.Slide>()
            .firstOrNull { it.from == 0 && it.to == 5 && it.isJump }
        assertNotNull("Expected legal straight-line jump from 0 over 2 to 5", jumpMove)

        val afterJump = YematatuEngine.applyMove(jumpingState, jumpMove!!)
        // No capture occurs in Tsoro Yematatu!
        assertEquals(PlayerSide.TWO, afterJump.board[2])
        assertEquals(PlayerSide.ONE, afterJump.board[5])
        assertNull(afterJump.board[0])

        val slideOnlyState = jumpingState.copy(rules = YematatuRules(allowJumping = false))
        val blocked = YematatuEngine.getLegalMoves(slideOnlyState)
            .filterIsInstance<YematatuMove.Slide>()
            .firstOrNull { it.from == 0 && it.to == 5 }
        assertNull(blocked)
    }

    @Test
    fun `save and restore preserves exact game state`() {
        var state = YematatuEngine.newGame()
        state = YematatuEngine.applyMove(state, YematatuMove.Place(2))
        state = YematatuEngine.applyMove(state, YematatuMove.Place(0))
        val restored = YematatuState.fromJson(state.toJson())
        assertNotNull(restored)
        assertEquals(state.board, restored!!.board)
        assertEquals(state.currentPlayer, restored.currentPlayer)
        assertEquals(state.moveCount, restored.moveCount)
    }

    @Test
    fun `all AI difficulties return strictly legal moves`() {
        val state = YematatuEngine.newGame()
        val legal = YematatuEngine.getLegalMoves(state)
        CollectionDifficulty.entries.forEach { diff ->
            val move = YematatuAi.chooseMove(state, diff)
            assertNotNull(move)
            assertTrue(move in legal)
        }
    }
}
