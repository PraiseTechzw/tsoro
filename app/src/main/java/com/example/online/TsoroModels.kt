package com.example.online

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val gamesLost: Long = 0L,
    val gamesDrawn: Long = 0L,
    val totalCaptured: Long = 0L,
    val eloTsoro: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val eloDraft: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val eloYematatu: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val eloYemutwelve: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val seasonId: String = EloRatingSystem.currentSeasonId(),
    val seasonPoints: Long = 0L,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val mode: String = "ONLINE",
    val gameId: String = "TSORO_FOUR_ROW",
    val roomCode: String = "",
    val opponentName: String = "Opponent",
    val playerCaptured: Long = 0L,
    val opponentCaptured: Long = 0L,
    val outcome: String = "DRAW",
    val ratingBefore: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val ratingAfter: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val seasonId: String = EloRatingSystem.currentSeasonId(),
    val endedReason: String = OnlineEndReason.NORMAL,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TsoroRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val gameId: String = "TSORO_FOUR_ROW",
    val hostId: String = "",
    val hostName: String = "Host",
    val hostRating: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val guestId: String = "",
    val guestName: String = "",
    val guestRating: Long = EloRatingSystem.DEFAULT_RATING.toLong(),
    val memberUids: List<String> = emptyList(),
    val status: String = "WAITING",
    val publicRoom: Boolean = true,
    val hostReady: Boolean = false,
    val guestReady: Boolean = false,
    @ServerTimestamp val hostLastSeenAt: Timestamp? = null,
    @ServerTimestamp val guestLastSeenAt: Timestamp? = null,
    val hostRematchRequested: Boolean = false,
    val guestRematchRequested: Boolean = false,
    val rematchRoomCode: String = "",
    val pitsPerRow: Long = 8L,
    val startingStones: Long = 2L,
    val hostPits: List<Long> = emptyList(),
    val guestPits: List<Long> = emptyList(),
    val hostCaptured: Long = 0L,
    val guestCaptured: Long = 0L,
    val currentTurnUid: String = "",
    val lastMovePitIdx: Long = -1L,
    val lastMoveByUid: String = "",
    val lastMoveId: String = "",
    val moveCount: Long = 0L,
    val stateVersion: Long = 0L,
    val winnerUid: String = "",
    val endReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
