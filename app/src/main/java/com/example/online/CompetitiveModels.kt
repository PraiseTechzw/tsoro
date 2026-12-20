package com.example.online

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OpponentConnectionStatus {
    UNKNOWN,
    ONLINE,
    LAGGING,
    DISCONNECTED,
    ABANDONABLE
}

object OnlineEndReason {
    const val NORMAL = "NORMAL"
    const val FORFEIT = "FORFEIT"
    const val ABANDON_TIMEOUT = "ABANDON_TIMEOUT"
    const val DRAW = "DRAW"
    const val TAMPER_DETECTED = "TAMPER_DETECTED"
}

@Keep
@IgnoreExtraProperties
data class OnlineMoveRecord(
    @DocumentId val id: String = "",
    val moveId: String = "",
    val roomCode: String = "",
    val actorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val pitIdx: Long = -1L,
    val expectedStateVersion: Long = 0L,
    val resultingStateVersion: Long = 0L,
    val moveNumber: Long = 0L,
    val capturedCount: Long = 0L,
    val nextTurnUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchmakingTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val gameId: String = "TSORO_FOUR_ROW",
    val pitsPerRow: Long = 8L,
    val startingStones: Long = 2L,
    val rating: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val status: String = "SEARCHING",
    val matchedRoomCode: String = "",
    val matchedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val boardKey: String = "",
    val gameId: String = "TSORO_FOUR_ROW",
    val displayName: String = "Player",
    val rating: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val gamesPlayed: Long = 0L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val seasonId: String = EloRatingSystem.currentSeasonId(),
    val seasonPoints: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SeasonInfo(
    @DocumentId val id: String = "",
    val seasonId: String = EloRatingSystem.currentSeasonId(),
    val title: String = "Season",
    val active: Boolean = true,
    val startsAt: Timestamp? = null,
    val endsAt: Timestamp? = null
)
