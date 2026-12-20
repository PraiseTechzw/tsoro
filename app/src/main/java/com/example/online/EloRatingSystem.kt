package com.example.online

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.pow
import kotlin.math.roundToInt

enum class MatchResultScore(val score: Double) {
    WIN(1.0),
    DRAW(0.5),
    LOSS(0.0)
}

data class EloUpdate(
    val ratingBefore: Int,
    val ratingAfter: Int,
    val delta: Int,
    val kFactor: Int,
    val seasonPointsEarned: Int
)

/**
 * Pure Kotlin Elo rating & seasonal scoring system shared by all 4 traditional games.
 * Keeps ratings bounded in [100, 4000] to match Firestore security rules.
 */
object EloRatingSystem {

    const val DEFAULT_RATING: Int = 1200
    const val MIN_RATING: Int = 100
    const val MAX_RATING: Int = 4000

    fun kFactor(rating: Int, gamesPlayed: Int): Int = when {
        gamesPlayed < 10 -> 32
        rating >= 2000 -> 16
        else -> 24
    }

    fun expectedScore(playerRating: Int, opponentRating: Int): Double {
        val diff = (opponentRating - playerRating).toDouble()
        return 1.0 / (1.0 + 10.0.pow(diff / 400.0))
    }

    fun calculate(
        playerRating: Int,
        opponentRating: Int,
        playerGamesPlayed: Int,
        result: MatchResultScore
    ): EloUpdate {
        val safePlayer = playerRating.coerceIn(MIN_RATING, MAX_RATING)
        val safeOpponent = opponentRating.coerceIn(MIN_RATING, MAX_RATING)
        val k = kFactor(safePlayer, playerGamesPlayed.coerceAtLeast(0))
        val expected = expectedScore(safePlayer, safeOpponent)
        val rawDelta = (k * (result.score - expected)).roundToInt()
        val nextRating = (safePlayer + rawDelta).coerceIn(MIN_RATING, MAX_RATING)
        val actualDelta = nextRating - safePlayer
        val seasonPoints = when (result) {
            MatchResultScore.WIN -> 30 + (if (safeOpponent > safePlayer) ((safeOpponent - safePlayer) / 25).coerceAtMost(20) else 0)
            MatchResultScore.DRAW -> 12
            MatchResultScore.LOSS -> 5
        }
        return EloUpdate(
            ratingBefore = safePlayer,
            ratingAfter = nextRating,
            delta = actualDelta,
            kFactor = k,
            seasonPointsEarned = seasonPoints
        )
    }

    fun rankTitle(rating: Int): String = when {
        rating >= 2000 -> "Grandmaster"
        rating >= 1750 -> "Champion"
        rating >= 1500 -> "Master"
        rating >= 1350 -> "Tactician"
        rating >= 1200 -> "Challenger"
        else -> "Apprentice"
    }

    fun currentSeasonId(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMs
        }
        val year = cal.get(Calendar.YEAR)
        val quarter = (cal.get(Calendar.MONTH) / 3) + 1
        return "${year}_s$quarter"
    }

    fun allTimeBoardKey(gameId: String): String = "${gameId.lowercase()}_all_time"

    fun seasonalBoardKey(gameId: String, seasonId: String = currentSeasonId()): String =
        "${gameId.lowercase()}_$seasonId"
}
