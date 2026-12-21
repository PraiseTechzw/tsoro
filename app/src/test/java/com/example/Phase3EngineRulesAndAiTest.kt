package com.example

import com.example.core.models.CollectionDifficulty
import com.example.core.models.PlayerSide
import com.example.engine.AiDifficulty
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroAi
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.games.draft.ai.DraftAi
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftPreset
import com.example.games.yematatu.ai.YematatuAi
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuState
import com.example.games.yemutwelve.ai.YemutwelveAi
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelvePhase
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
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3EngineRulesAndAiTest {

    @Test
    fun `tsoro 4-row conserves total stones across full AI match`() {
        val rules = GameRules(pitsPerRow = 6, startingStones = 2)
        val initial = TsoroEngine.createInitialState(rules)
        val totalStones = initial.bottomPits.sum() + initial.topPits.sum()
        val rng = Random(42)
        var state = initial

        var plies = 0
        while (!state.isGameOver && plies < 160) {
            val diff = if (state.currentTurn == Player.BOTTOM) AiDifficulty.TACTICAL else AiDifficulty.CASUAL
            val move = TsoroAi.chooseMove(state, diff, random = rng)
            assertNotNull("AI must return a legal move when game is not over", move)
            assertTrue(move in TsoroEngine.getValidMoves(state))
            state = TsoroEngine.executeMove(state, move!!).finalState
            val currentTotal = state.bottomPits.sum() + state.topPits.sum() + state.bottomCaptured + state.topCaptured
            assertEquals("Stone conservation violated at ply $plies", totalStones, currentTotal)
            plies++
        }
        assertTrue("Match should conclude cleanly", state.isGameOver)
        assertNull("Terminal state AI move must be null", TsoroAi.chooseMove(state, AiDifficulty.GRANDMASTER))
    }

    @Test
    fun `tsoro 4-row triggers no-capture draw guard cleanly at limit`() {
        val bottom = MutableList(12) { 0 }.apply { this[0] = 1 }
        val top = MutableList(12) { 0 }.apply { this[6] = 1 }
        val nearLimit = TsoroBoardState(
            rules = GameRules(pitsPerRow = 6, startingStones = 2),
            bottomPits = bottom,
            topPits = top,
            currentTurn = Player.BOTTOM,
            noCaptureMoves = TsoroEngine.MAX_NO_CAPTURE_MOVES - 1
        )
        val res = TsoroEngine.executeMove(nearLimit, 0).finalState
        assertTrue(res.isGameOver)
        assertNull(res.winner)
        assertNotNull(res.drawReason)
    }

    @Test
    fun `tsoro 4-row grandmaster outperforms casual in self-play tournament`() {
        val rules = GameRules(pitsPerRow = 6, startingStones = 2)
        val rng = Random(123)
        var gmWins = 0
        var casualWins = 0

        repeat(4) { gameIdx ->
            var state = TsoroEngine.createInitialState(rules)
            val gmSide = if (gameIdx % 2 == 0) Player.BOTTOM else Player.TOP
            var plies = 0
            while (!state.isGameOver && plies < 140) {
                val diff = if (state.currentTurn == gmSide) AiDifficulty.GRANDMASTER else AiDifficulty.CASUAL
                val move = TsoroAi.chooseMove(
                    state = state,
                    difficulty = diff,
                    random = rng,
                    timeBudgetNs = 150_000_000L
                )!!
                state = TsoroEngine.executeMove(state, move).finalState
                plies++
            }
            when (state.winner) {
                gmSide -> gmWins++
                gmSide.opponent() -> casualWins++
                else -> Unit
            }
        }
        assertTrue(
            "Expected GRANDMASTER ($gmWins) to outperform CASUAL ($casualWins)",
            gmWins >= 2 && gmWins > casualWins
        )
    }

    @Test
    fun `draft AI handles terminal states and expert stays legal across presets`() {
        DraftPreset.entries.forEach { preset ->
            val state = DraftEngine.newGame(preset.rules)
            val legal = DraftEngine.getLegalMoves(state)
            val expertMove = DraftAi.chooseMove(state, CollectionDifficulty.EXPERT, timeBudgetNs = 150_000_000L)
            assertNotNull(expertMove)
            assertTrue(expertMove in legal)
        }
        val finished = DraftEngine.newGame().copy(phase = DraftPhase.FINISHED, winner = PlayerSide.ONE)
        assertNull(DraftAi.chooseMove(finished, CollectionDifficulty.EXPERT))
    }

    @Test
    fun `draft expert outperforms beginner in self-play games`() {
        val rng = Random(99)
        var expertScore = 0
        var beginnerScore = 0

        repeat(2) { idx ->
            var state = DraftEngine.newGame(DraftPreset.ZIMBABWE_STREET.rules)
            val expertSide = if (idx % 2 == 0) PlayerSide.ONE else PlayerSide.TWO
            var plies = 0
            while (state.phase == DraftPhase.PLAYING && plies < 100) {
                val diff = if (state.currentPlayer == expertSide) CollectionDifficulty.EXPERT else CollectionDifficulty.BEGINNER
                val move = DraftAi.chooseMove(state, diff, rng = rng, timeBudgetNs = 120_000_000L)!!
                state = DraftEngine.applyMove(state, move)
                plies++
            }
            expertScore += state.countPieces(expertSide) + state.countKings(expertSide) * 2
            beginnerScore += state.countPieces(expertSide.opponent()) + state.countKings(expertSide.opponent()) * 2
        }
        assertTrue(
            "Expected EXPERT material/king score ($expertScore) > BEGINNER ($beginnerScore)",
            expertScore > beginnerScore
        )
    }

    @Test
    fun `yematatu draws on exact move 40 and expert never loses to beginner`() {
        // Move-40 exact draw check (previously triggered on 41)
        val board = listOf(
            PlayerSide.ONE, PlayerSide.TWO, null,
            PlayerSide.ONE, PlayerSide.TWO, PlayerSide.ONE, PlayerSide.TWO
        )
        val move39 = YematatuState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 3,
            p2Placed = 3,
            phase = YematatuPhase.MOVEMENT,
            moveCount = 39
        )
        val move40Move = YematatuEngine.getLegalMoves(move39).first()
        val after40 = YematatuEngine.applyMove(move39, move40Move)
        assertEquals(40, after40.moveCount)
        assertEquals(YematatuPhase.FINISHED, after40.phase)
        assertTrue(after40.isDraw)
        assertNull(YematatuAi.chooseMove(after40, CollectionDifficulty.EXPERT))

        // Expert vs Beginner tournament
        val rng = Random(7)
        var expertLosses = 0
        repeat(8) { idx ->
            var state = YematatuEngine.newGame()
            val expertSide = if (idx % 2 == 0) PlayerSide.ONE else PlayerSide.TWO
            var plies = 0
            while (state.phase != YematatuPhase.FINISHED && plies < 45) {
                val diff = if (state.currentPlayer == expertSide) CollectionDifficulty.EXPERT else CollectionDifficulty.BEGINNER
                val move = YematatuAi.chooseMove(state, diff, rng = rng, timeBudgetNs = 150_000_000L)!!
                state = YematatuEngine.applyMove(state, move)
                plies++
            }
            if (state.winner == expertSide.opponent()) expertLosses++
        }
        assertEquals("EXPERT Yematatu AI must not lose to BEGINNER", 0, expertLosses)
    }

    @Test
    fun `yematatu expert blocks opponent immediate win and takes forced win`() {
        // Player ONE has 0 and 1, needs 4 to win immediately
        val board = MutableList<PlayerSide?>(7) { null }.apply {
            this[0] = PlayerSide.ONE
            this[1] = PlayerSide.ONE
            this[2] = PlayerSide.TWO
        }
        val winState = YematatuState(board = board, currentPlayer = PlayerSide.ONE, p1Placed = 2, p2Placed = 1)
        assertEquals(YematatuMove.Place(4), YematatuAi.chooseMove(winState, CollectionDifficulty.EXPERT))

        // Now it's Player TWO's turn -> must block node 4!
        val blockState = winState.copy(currentPlayer = PlayerSide.TWO)
        assertEquals(YematatuMove.Place(4), YematatuAi.chooseMove(blockState, CollectionDifficulty.EXPERT))
    }

    @Test
    fun `yemutwelve expert finds mill completion at high node index 23`() {
        // Previously unsorted rawMoves.take(16) could blind AI to nodes 16..23!
        val board = MutableList<PlayerSide?>(24) { null }.apply {
            this[16] = PlayerSide.ONE
            this[22] = PlayerSide.ONE
            // Missing node 23 completes inner mill (22, 23, 16)
            this[0] = PlayerSide.TWO
            this[8] = PlayerSide.TWO
            // Block inner-ring fork squares (17 and 20) so node 23 is uniquely optimal at every search depth
            this[17] = PlayerSide.TWO
            this[20] = PlayerSide.TWO
        }
        val state = YemutwelveState(
            board = board,
            currentPlayer = PlayerSide.ONE,
            p1Placed = 2,
            p2Placed = 4,
            phase = YemutwelvePhase.PLACEMENT,
            rules = YemutwelveRules(piecesPerPlayer = 12, includeDiagonals = false)
        )
        val move = YemutwelveAi.chooseMove(state, CollectionDifficulty.EXPERT, timeBudgetNs = 200_000_000L)
        assertEquals(YemutwelveMove.Place(23), move)
        val moveDeep = YemutwelveAi.chooseMove(state, CollectionDifficulty.EXPERT, timeBudgetNs = 2_000_000_000L)
        assertEquals(YemutwelveMove.Place(23), moveDeep)

        val afterMill = YemutwelveEngine.applyMove(state, move!!)
        assertTrue(afterMill.pendingCapture)
        val capture = YemutwelveAi.chooseMove(afterMill, CollectionDifficulty.EXPERT, timeBudgetNs = 150_000_000L)
        assertTrue(capture is YemutwelveMove.Capture)

        val finished = state.copy(phase = YemutwelvePhase.FINISHED, winner = PlayerSide.ONE)
        assertNull(YemutwelveAi.chooseMove(finished, CollectionDifficulty.EXPERT))
    }
}
