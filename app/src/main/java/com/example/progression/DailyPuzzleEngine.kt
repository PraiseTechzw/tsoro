package com.example.progression

import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine

/**
 * Curated daily rotating Tsoro 4-Row tactical puzzles (6x4 mini board for crisp mobile display).
 * Winning pit and capture count are computed live via TsoroEngine so every puzzle is guaranteed solvable.
 */
data class DailyTsoroPuzzle(
    val id: String,
    val title: String,
    val prompt: String,
    val hint: String,
    val board: TsoroBoardState,
    val bestPitLoopIdx: Int,
    val bestCaptureCount: Int,
    val rewardXp: Int = 85
)

object DailyPuzzleEngine {

    private data class PuzzleSeed(
        val id: String,
        val title: String,
        val prompt: String,
        val hint: String,
        val bottomPits: List<Int>,
        val topPits: List<Int>
    )

    private val seeds = listOf(
        PuzzleSeed(
            id = "puzzle_double_strike",
            title = "Double Column Strike",
            prompt = "Find the move that lands in an empty front pit to capture the largest column.",
            hint = "Look at your outer row pit near the center that drops straight into your empty inner pit.",
            bottomPits = listOf(0, 1, 3, 2, 1, 0, 2, 0, 1, 2, 0, 1),
            topPits = listOf(1, 3, 2, 0, 1, 2, 2, 1, 4, 3, 1, 2)
        ),
        PuzzleSeed(
            id = "puzzle_cascade_sweep",
            title = "Cascade Harvest",
            prompt = "Chain a sow through your occupied pits for the biggest single-turn capture.",
            hint = "A pit with 2 or 3 stones can chain into a rich front-row landing.",
            bottomPits = listOf(2, 0, 2, 1, 0, 3, 1, 2, 0, 1, 2, 0),
            topPits = listOf(3, 1, 2, 3, 2, 1, 1, 4, 2, 1, 3, 2)
        ),
        PuzzleSeed(
            id = "puzzle_kraal_ambush",
            title = "Kraal Ambush",
            prompt = "Spot the strongest tactical sowing pit and raid the rival's back row.",
            hint = "Check which empty inner pit faces the tallest stack across the Capture Line.",
            bottomPits = listOf(1, 2, 0, 3, 1, 0, 0, 2, 1, 0, 3, 1),
            topPits = listOf(2, 4, 1, 2, 3, 1, 2, 1, 3, 2, 2, 4)
        ),
        PuzzleSeed(
            id = "puzzle_river_bend",
            title = "River Bend Turn",
            prompt = "Curve around the end of your row to trigger the highest capture.",
            hint = "Remember: your outer-right pit wraps directly into your inner-right pit!",
            bottomPits = listOf(0, 2, 1, 0, 2, 2, 0, 1, 2, 0, 1, 2),
            topPits = listOf(2, 1, 3, 2, 4, 1, 3, 2, 2, 3, 1, 2)
        ),
        PuzzleSeed(
            id = "puzzle_granary_raid",
            title = "Granary Raid",
            prompt = "Your rival left a treasure column exposed. Find the winning pit!",
            hint = "Focus on pits in the left half of your front row.",
            bottomPits = listOf(2, 1, 0, 2, 0, 1, 1, 0, 3, 2, 1, 0),
            topPits = listOf(4, 2, 1, 3, 2, 1, 2, 3, 4, 1, 2, 1)
        ),
        PuzzleSeed(
            id = "puzzle_corner_trap",
            title = "Corner Trap",
            prompt = "Use a single smart drop to unlock the biggest opposite-column capture.",
            hint = "Test the outer pit holding exactly 1 or 2 stones.",
            bottomPits = listOf(1, 0, 2, 1, 2, 1, 0, 2, 1, 0, 2, 1),
            topPits = listOf(1, 3, 4, 1, 2, 3, 3, 2, 1, 4, 2, 1)
        ),
        PuzzleSeed(
            id = "puzzle_sunday_master",
            title = "Master's Sweep",
            prompt = "Read the chain reaction carefully and claim the maximum capture!",
            hint = "Look for a move that cascades once before settling empty on your front row.",
            bottomPits = listOf(2, 1, 2, 0, 1, 2, 2, 0, 1, 3, 0, 1),
            topPits = listOf(2, 2, 3, 4, 1, 2, 3, 1, 2, 2, 4, 2)
        )
    )

    fun puzzleForDay(epochDay: Long = ProgressionEngine.todayEpochDay()): DailyTsoroPuzzle {
        val idx = ((epochDay % seeds.size) + seeds.size).toInt() % seeds.size
        return buildPuzzle(seeds[idx])
    }

    fun allPuzzles(): List<DailyTsoroPuzzle> = seeds.map { buildPuzzle(it) }

    private fun buildPuzzle(seed: PuzzleSeed): DailyTsoroPuzzle {
        val rules = GameRules(pitsPerRow = 6, startingStones = 2)
        val board = TsoroBoardState(
            rules = rules,
            bottomPits = seed.bottomPits,
            topPits = seed.topPits,
            currentTurn = Player.BOTTOM
        )
        val validMoves = TsoroEngine.getValidMoves(board, Player.BOTTOM)
        var bestPit = validMoves.firstOrNull() ?: 0
        var bestCapture = -1
        validMoves.forEach { pit ->
            val preview = TsoroEngine.previewMove(board, pit)
            val cap = preview?.expectedCaptureCount ?: 0
            if (cap > bestCapture) {
                bestCapture = cap
                bestPit = pit
            }
        }
        return DailyTsoroPuzzle(
            id = seed.id,
            title = seed.title,
            prompt = seed.prompt,
            hint = seed.hint,
            board = board,
            bestPitLoopIdx = bestPit,
            bestCaptureCount = bestCapture.coerceAtLeast(0),
            rewardXp = 85
        )
    }

    fun evaluateAttempt(puzzle: DailyTsoroPuzzle, chosenPitLoopIdx: Int): Pair<Boolean, Int> {
        val preview = TsoroEngine.previewMove(puzzle.board, chosenPitLoopIdx) ?: return false to 0
        val captured = preview.expectedCaptureCount
        val isSolved = captured >= puzzle.bestCaptureCount && captured > 0
        return isSolved to captured
    }
}
