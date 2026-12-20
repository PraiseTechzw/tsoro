package com.example

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.games.draft.ai.DraftAi
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftMove
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftPiece
import com.example.games.draft.engine.DraftPreset
import com.example.games.draft.engine.DraftRules
import com.example.games.draft.engine.DraftSquare
import com.example.games.draft.engine.DraftState
import com.example.games.draft.engine.MidJumpCrowning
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
class DraftEngineTest {

    @Test
    fun `initial board has 12 pieces per player on dark squares and 2 empty middle rows`() {
        val state = DraftEngine.newGame()
        assertEquals(12, state.countPieces(PlayerSide.ONE))
        assertEquals(12, state.countPieces(PlayerSide.TWO))
        for (r in 3..4) {
            for (c in 0 until 8) {
                assertNull(state.pieceAt(r, c))
            }
        }
        // Opening moves for player 1 are strictly diagonal forward
        val legal = DraftEngine.getLegalMoves(state)
        assertEquals(7, legal.size)
        assertTrue(legal.all { it.to.row == 4 && it.from.row == 5 })
    }

    @Test
    fun `backward capture by regular piece obeys house rule toggle`() {
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(3, 2) to DraftPiece(PlayerSide.ONE),
                DraftSquare(4, 3) to DraftPiece(PlayerSide.TWO)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(backwardCaptureForMen = true, mandatoryCaptures = true)
        )
        val moves = DraftEngine.getLegalMoves(state)
        assertTrue(moves.any { it.isCapture && it.to == DraftSquare(5, 4) })

        val noBackward = state.copy(rules = DraftRules(backwardCaptureForMen = false))
        assertFalse(DraftEngine.getLegalMoves(noBackward).any { it.isCapture })
    }

    @Test
    fun `maximum capture forces longer multi-jump chain`() {
        // One path captures 1 piece, another captures 2 pieces!
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(6, 1) to DraftPiece(PlayerSide.ONE),
                DraftSquare(5, 2) to DraftPiece(PlayerSide.TWO), // double jump chain: (6,1)->(4,3)->(2,5)
                DraftSquare(3, 4) to DraftPiece(PlayerSide.TWO),
                DraftSquare(6, 5) to DraftPiece(PlayerSide.ONE),
                DraftSquare(5, 6) to DraftPiece(PlayerSide.TWO)  // single jump only: (6,5)->(4,7)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(mandatoryCaptures = true, maximumCapture = true, backwardCaptureForMen = false)
        )
        val legal = DraftEngine.getLegalMoves(state)
        assertEquals(1, legal.size)
        assertEquals(DraftSquare(6, 1), legal.first().from)
        assertEquals(DraftSquare(4, 3), legal.first().to)

        // Execute first jump -> must lock onto (4,3) for second jump!
        val mid = DraftEngine.applyMove(state, legal.first())
        assertEquals(DraftSquare(4, 3), mid.lockedJumpSquare)
        assertEquals(PlayerSide.ONE, mid.currentPlayer)
        val nextLegal = DraftEngine.getLegalMoves(mid)
        assertEquals(1, nextLegal.size)
        assertEquals(DraftSquare(2, 5), nextLegal.first().to)
    }

    @Test
    fun `flying king slides multiple squares and captures at range`() {
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(7, 0) to DraftPiece(PlayerSide.ONE, isKing = true),
                DraftSquare(4, 3) to DraftPiece(PlayerSide.TWO)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(flyingKings = true, mandatoryCaptures = true)
        )
        val legal = DraftEngine.getLegalMoves(state)
        // Can land on (3,4), (2,5), (1,6), (0,7) after capturing (4,3)
        val landingSquares = legal.filter { it.isCapture }.map { it.to }.toSet()
        assertEquals(
            setOf(DraftSquare(3, 4), DraftSquare(2, 5), DraftSquare(1, 6), DraftSquare(0, 7)),
            landingSquares
        )
    }

    @Test
    fun `mid-jump crowning respects stop vs continue rule`() {
        val pieces = listOf(
            DraftSquare(2, 1) to DraftPiece(PlayerSide.ONE),
            DraftSquare(1, 2) to DraftPiece(PlayerSide.TWO),
            DraftSquare(1, 4) to DraftPiece(PlayerSide.TWO)
        )
        val stopState = DraftEngine.fromBoard(
            pieces = pieces,
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(midJumpCrowning = MidJumpCrowning.STOP_AND_CROWN, flyingKings = false, backwardCaptureForMen = false)
        )
        val jumpMove = DraftMove(DraftSquare(2, 1), DraftSquare(0, 3), captured = DraftSquare(1, 2), promotes = true)
        val afterStop = DraftEngine.applyMove(stopState, jumpMove)
        assertTrue(afterStop.pieceAt(0, 3)?.isKing == true)
        assertNull(afterStop.lockedJumpSquare)
        assertEquals(PlayerSide.TWO, afterStop.currentPlayer)

        val contState = stopState.copy(rules = stopState.rules.copy(midJumpCrowning = MidJumpCrowning.CROWN_AND_CONTINUE))
        val afterCont = DraftEngine.applyMove(contState, jumpMove)
        assertTrue(afterCont.pieceAt(0, 3)?.isKing == true)
        assertEquals(DraftSquare(0, 3), afterCont.lockedJumpSquare)
        assertEquals(PlayerSide.ONE, afterCont.currentPlayer)
    }

    @Test
    fun `kufuridza blowing penalty flags and removes offending piece`() {
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(4, 3) to DraftPiece(PlayerSide.ONE),
                DraftSquare(3, 4) to DraftPiece(PlayerSide.TWO), // capturable!
                DraftSquare(6, 1) to DraftPiece(PlayerSide.ONE)
            ),
            currentPlayer = PlayerSide.ONE,
            rules = DraftRules(mandatoryCaptures = true, blowRuleEnabled = true, backwardCaptureForMen = false)
        )
        // Player ignores capture and moves (6,1) -> (5,0)
        val quietMove = DraftMove(DraftSquare(6, 1), DraftSquare(5, 0))
        val afterMissed = DraftEngine.applyMove(state, quietMove)
        assertNotNull("Expected pending blow penalty for missed capture", afterMissed.pendingBlow)
        assertEquals(DraftSquare(4, 3), afterMissed.pendingBlow!!.offendingSquare)

        val afterBlow = DraftEngine.applyBlowPenalty(afterMissed)
        assertNull(afterBlow.pieceAt(4, 3))
        assertNull(afterBlow.pendingBlow)
        assertEquals(1, afterBlow.p2Captured)
    }

    @Test
    fun `save and restore preserves DraftState accurately`() {
        var state = DraftEngine.newGame(DraftPreset.ZIMBABWE_STREET.rules)
        val first = DraftEngine.getLegalMoves(state).first()
        state = DraftEngine.applyMove(state, first)
        val restored = DraftState.fromJson(state.toJson())
        assertNotNull(restored)
        assertEquals(state.currentPlayer, restored!!.currentPlayer)
        assertEquals(state.countPieces(PlayerSide.ONE), restored.countPieces(PlayerSide.ONE))
        assertEquals(state.rules.flyingKings, restored.rules.flyingKings)
    }

    @Test
    fun `all AI difficulties return legal moves across every preset`() {
        DraftPreset.entries.forEach { preset ->
            val state = DraftEngine.newGame(preset.rules)
            val legal = DraftEngine.getLegalMoves(state)
            CollectionDifficulty.entries.forEach { diff ->
                val chosen = DraftAi.chooseMove(state, diff)
                assertNotNull("AI $diff failed on ${preset.label}", chosen)
                assertTrue("AI $diff returned illegal move on ${preset.label}", chosen in legal)
            }
        }
    }

    @Test
    fun `win detection triggers when last opponent piece is captured`() {
        val state = DraftEngine.fromBoard(
            pieces = listOf(
                DraftSquare(4, 3) to DraftPiece(PlayerSide.ONE),
                DraftSquare(3, 4) to DraftPiece(PlayerSide.TWO)
            ),
            currentPlayer = PlayerSide.ONE
        )
        val move = DraftEngine.getLegalMoves(state).first()
        val end = DraftEngine.applyMove(state, move)
        assertEquals(DraftPhase.FINISHED, end.phase)
        assertEquals(PlayerSide.ONE, end.winner)
    }
}
