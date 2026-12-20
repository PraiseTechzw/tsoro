package com.example

import com.example.engine.AiDifficulty
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.SowingStep
import com.example.engine.TsoroAi
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TsoroEngineTest {

    @Test
    fun `initial state creates symmetric 4-row board`() {
        val state = TsoroEngine.createInitialState(GameRules(pitsPerRow = 8, startingStones = 2))
        assertEquals(16, state.bottomPits.size)
        assertEquals(16, state.topPits.size)
        assertEquals(32, state.bottomPits.sum())
        assertEquals(32, state.topPits.sum())
        assertEquals(Player.BOTTOM, state.currentTurn)
    }

    @Test
    fun `cascading turn continues sowing when landing in occupied pit`() {
        // Bottom starts with 2 stones in every pit; pit 0 sows into pit 1 (occupied -> 3) and pit 2 (occupied -> 3)
        // So it cascades from pit 2!
        val state = TsoroEngine.createInitialState(GameRules(pitsPerRow = 6, startingStones = 2))
        val result = TsoroEngine.executeMove(state, 0)
        val cascadePickups = result.steps.count { it is SowingStep.PickUp && it.isCascade }
        assertTrue("Expected at least one cascading pickup", cascadePickups >= 1)
        assertEquals(Player.TOP, result.finalState.currentTurn)
    }

    @Test
    fun `landing in empty inner pit captures opposite inner and outer opponent pits`() {
        // Setup 6-pit-per-row board (12 pits per side).
        // For BOTTOM, loop indices 6..11 are inner row.
        // Loop index 7 -> opposite TOP inner = 12 - 1 - 7 = 4; opposite TOP outer = 7.
        val bottom = MutableList(12) { 0 }
        val top = MutableList(12) { 0 }
        bottom[6] = 1 // sow 1 stone from pit 6 -> lands in empty inner pit 7
        top[4] = 5    // opponent opposite inner
        top[7] = 3    // opponent outer behind it
        top[0] = 2    // keep opponent alive with another move

        val state = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = bottom,
            topPits = top,
            currentTurn = Player.BOTTOM
        )

        val preview = TsoroEngine.previewMove(state, 6)!!
        assertTrue(preview.willCapture)
        assertEquals(8, preview.expectedCaptureCount)
        assertEquals(7, preview.finalLandingPitIdx)

        val result = TsoroEngine.executeMove(state, 6)
        assertEquals(8, result.totalCaptured)
        assertEquals(8, result.finalState.bottomCaptured)
        assertEquals(0, result.finalState.topPits[4])
        assertEquals(0, result.finalState.topPits[7])
        assertEquals(1, result.finalState.bottomPits[7])
        assertFalse(result.finalState.isGameOver)
    }

    @Test
    fun `landing in empty outer pit does not capture`() {
        // For BOTTOM (6 cols), loop index 1 is outer row.
        val bottom = MutableList(12) { 0 }
        val top = MutableList(12) { 3 }
        bottom[0] = 1 // sows into outer pit 1 (empty)

        val state = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = bottom,
            topPits = top,
            currentTurn = Player.BOTTOM
        )

        val result = TsoroEngine.executeMove(state, 0)
        assertEquals(0, result.totalCaptured)
        assertEquals(0, result.finalState.bottomCaptured)
    }

    @Test
    fun `game ends when opponent has no valid moves left`() {
        val bottom = MutableList(12) { 0 }
        val top = MutableList(12) { 0 }
        bottom[6] = 1
        top[4] = 4 // will be captured, leaving TOP with 0 stones!

        val state = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = bottom,
            topPits = top,
            currentTurn = Player.BOTTOM
        )

        val result = TsoroEngine.executeMove(state, 6)
        assertTrue(result.finalState.isGameOver)
        assertEquals(Player.BOTTOM, result.finalState.winner)
        assertEquals(4, result.finalState.bottomCaptured)
    }

    @Test
    fun `tactical and grandmaster AI pick capturing move`() {
        val bottom = MutableList(12) { 1 }
        val top = MutableList(12) { 0 }
        // For TOP (6 cols), inner row is 0..5.
        // TOP pit 2 -> lands in TOP inner pit 3 (empty).
        // Opposite BOTTOM inner = 12 - 1 - 3 = 8; BOTTOM outer = 3.
        top[2] = 1
        top[9] = 2 // non-capturing alternative
        bottom[8] = 6
        bottom[3] = 4

        val state = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = bottom,
            topPits = top,
            currentTurn = Player.TOP
        )

        val tacticalMove = TsoroAi.chooseMove(state, AiDifficulty.TACTICAL)
        val grandmasterMove = TsoroAi.chooseMove(state, AiDifficulty.GRANDMASTER)

        assertEquals(2, tacticalMove)
        assertEquals(2, grandmasterMove)
    }
}
