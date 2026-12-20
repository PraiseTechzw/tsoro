package com.example.online

import android.content.Context
import com.example.R
import com.example.engine.GameRules
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

sealed interface QuickMatchResult {
    data class MatchedRoom(val roomCode: String) : QuickMatchResult
    data object Queued : QuickMatchResult
}

class OnlineTsoroRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use online multiplayer.")
    }

    private fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        return if (raw.isNotBlank()) raw.take(48) else "Player"
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeMatches(userId: String): Flow<List<MatchRecord>> = flow {
        val path = "users/$userId/matches"
        emitAll(
            db.collection("users").document(userId).collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePublicWaitingRooms(userId: String): Flow<List<TsoroRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("status", "WAITING")
                .whereEqualTo("publicRoom", true)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    /**
     * Observes active WAITING/PLAYING rooms that the signed-in user belongs to
     * so interrupted matches can be reconnected after app backgrounding or restart.
     */
    fun observeActiveRoomsForUser(userId: String): Flow<List<TsoroRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", userId)
                .limit(10)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "WAITING" || it.status == "PLAYING" }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMatchmakingTicket(userId: String): Flow<MatchmakingTicket?> = flow {
        val path = "matchmaking_queue/$userId"
        emitAll(
            db.collection("matchmaking_queue").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MatchmakingTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaderboard(boardKey: String, userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboards/$boardKey/entries"
        emitAll(
            db.collection("leaderboards").document(boardKey).collection("entries")
                .orderBy("rating", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String, userId: String): Flow<TsoroRoom?> = flow {
        val normalized = roomCode.trim().uppercase()
        val path = "rooms/$normalized"
        emitAll(
            db.collection("rooms").document(normalized)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            val seasonId = EloRatingSystem.currentSeasonId()
            if (!snap.exists()) {
                val defaultElo = EloRatingSystem.DEFAULT_RATING.toLong()
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to currentDisplayName(),
                    "gamesPlayed" to 0L,
                    "gamesWon" to 0L,
                    "gamesLost" to 0L,
                    "gamesDrawn" to 0L,
                    "totalCaptured" to 0L,
                    "eloTsoro" to defaultElo,
                    "eloDraft" to defaultElo,
                    "eloYematatu" to defaultElo,
                    "eloYemutwelve" to defaultElo,
                    "seasonId" to seasonId,
                    "seasonPoints" to 0L,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a completed match outcome, updates per-game Elo ratings, and updates
     * real all-time and seasonal leaderboard entries inside owner-scoped paths.
     */
    suspend fun recordMatchOutcome(
        mode: String,
        opponentName: String,
        playerCaptured: Int,
        opponentCaptured: Int,
        outcome: String,
        gameId: String = "TSORO_FOUR_ROW",
        roomCode: String = "",
        opponentRating: Int = EloRatingSystem.DEFAULT_RATING,
        endedReason: String = OnlineEndReason.NORMAL,
        updateLeaderboard: Boolean = (mode == "ONLINE")
    ): Result<EloUpdate?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profilePath = "users/$uid"
        return try {
            ensureUserProfile().getOrThrow()
            val cleanOpponent = opponentName.trim().ifBlank { "Opponent" }.take(60)
            val safeOutcome = if (outcome in listOf("WIN", "LOSS", "DRAW")) outcome else "DRAW"
            val safeMode = if (mode in listOf("VS_AI", "PASS_AND_PLAY", "ONLINE")) mode else "ONLINE"
            val safeGameId = if (gameId in listOf("TSORO_FOUR_ROW", "DRAFT", "YEMATATU", "YEMUTWELVE")) gameId else "TSORO_FOUR_ROW"
            val seasonId = EloRatingSystem.currentSeasonId()
            val resultScore = when (safeOutcome) {
                "WIN" -> MatchResultScore.WIN
                "LOSS" -> MatchResultScore.LOSS
                else -> MatchResultScore.DRAW
            }
            val profileRef = db.collection("users").document(uid)
            val matchRef = profileRef.collection("matches").document()
            val eloField = eloFieldForGame(safeGameId)

            val eloUpdate: EloUpdate = db.runTransaction { tx ->
                val profileSnap = tx.get(profileRef)
                val existing = profileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val currentRating = when (safeGameId) {
                    "DRAFT" -> existing?.eloDraft
                    "YEMATATU" -> existing?.eloYematatu
                    "YEMUTWELVE" -> existing?.eloYemutwelve
                    else -> existing?.eloTsoro
                }?.toInt()?.coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING)
                    ?: EloRatingSystem.DEFAULT_RATING
                val currentGames = (existing?.gamesPlayed ?: 0L).toInt()
                val computed = EloRatingSystem.calculate(
                    playerRating = currentRating,
                    opponentRating = opponentRating,
                    playerGamesPlayed = currentGames,
                    result = resultScore
                )
                val sameSeason = existing?.seasonId == seasonId
                val nextSeasonPoints = (if (sameSeason) existing?.seasonPoints ?: 0L else 0L) +
                    if (updateLeaderboard) computed.seasonPointsEarned.toLong() else 0L

                val matchPayload = mutableMapOf<String, Any>(
                    "mode" to safeMode,
                    "gameId" to safeGameId,
                    "opponentName" to cleanOpponent,
                    "playerCaptured" to playerCaptured.coerceIn(0, 300).toLong(),
                    "opponentCaptured" to opponentCaptured.coerceIn(0, 300).toLong(),
                    "outcome" to safeOutcome,
                    "ratingBefore" to computed.ratingBefore.toLong(),
                    "ratingAfter" to computed.ratingAfter.toLong(),
                    "seasonId" to seasonId,
                    "endedReason" to endedReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (Regex("^[A-Z0-9]{6}$").matches(roomCode)) {
                    matchPayload["roomCode"] = roomCode
                }
                tx.set(matchRef, matchPayload)

                val profileUpdates = mutableMapOf<String, Any>(
                    "gamesPlayed" to ((existing?.gamesPlayed ?: 0L) + 1L),
                    "gamesWon" to ((existing?.gamesWon ?: 0L) + if (safeOutcome == "WIN") 1L else 0L),
                    "gamesLost" to ((existing?.gamesLost ?: 0L) + if (safeOutcome == "LOSS") 1L else 0L),
                    "gamesDrawn" to ((existing?.gamesDrawn ?: 0L) + if (safeOutcome == "DRAW") 1L else 0L),
                    "totalCaptured" to ((existing?.totalCaptured ?: 0L) + playerCaptured.coerceIn(0, 300).toLong()),
                    "seasonId" to seasonId,
                    "seasonPoints" to nextSeasonPoints,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (updateLeaderboard) {
                    profileUpdates[eloField] = computed.ratingAfter.toLong()
                }
                tx.update(profileRef, profileUpdates)
                computed
            }.await()

            if (updateLeaderboard) {
                syncLeaderboardEntry(
                    boardKey = EloRatingSystem.allTimeBoardKey(safeGameId),
                    gameId = safeGameId,
                    seasonId = seasonId,
                    outcome = safeOutcome,
                    newRating = eloUpdate.ratingAfter,
                    seasonPointsEarned = eloUpdate.seasonPointsEarned
                )
                syncLeaderboardEntry(
                    boardKey = EloRatingSystem.seasonalBoardKey(safeGameId, seasonId),
                    gameId = safeGameId,
                    seasonId = seasonId,
                    outcome = safeOutcome,
                    newRating = eloUpdate.ratingAfter,
                    seasonPointsEarned = eloUpdate.seasonPointsEarned
                )
            }
            Result.success(if (updateLeaderboard) eloUpdate else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardEntry(
        boardKey: String,
        gameId: String,
        seasonId: String,
        outcome: String,
        newRating: Int,
        seasonPointsEarned: Int
    ) {
        val uid = auth.currentUser?.uid ?: return
        val entryRef = db.collection("leaderboards").document(boardKey)
            .collection("entries").document(uid)
        runCatching {
            db.runTransaction { tx ->
                val snap = tx.get(entryRef)
                val existing = if (snap.exists()) {
                    snap.toObject(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                val baseRating = existing?.rating?.toInt() ?: EloRatingSystem.DEFAULT_RATING
                val clampedRating = newRating.coerceIn(baseRating - 80, baseRating + 80)
                    .coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING)
                val nextGames = (existing?.gamesPlayed ?: 0L) + 1L
                val nextWins = (existing?.wins ?: 0L) + if (outcome == "WIN") 1L else 0L
                val nextLosses = (existing?.losses ?: 0L) + if (outcome == "LOSS") 1L else 0L
                val nextDraws = (existing?.draws ?: 0L) + if (outcome == "DRAW") 1L else 0L
                val nextSeasonPoints = (existing?.seasonPoints ?: 0L) + seasonPointsEarned.toLong()

                val payload = mapOf(
                    "userId" to uid,
                    "boardKey" to boardKey,
                    "gameId" to gameId,
                    "displayName" to currentDisplayName(),
                    "rating" to clampedRating.toLong(),
                    "gamesPlayed" to nextGames,
                    "wins" to nextWins,
                    "losses" to nextLosses,
                    "draws" to nextDraws,
                    "seasonId" to seasonId,
                    "seasonPoints" to nextSeasonPoints,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing == null) {
                    tx.set(entryRef, payload)
                } else {
                    tx.update(
                        entryRef,
                        mapOf(
                            "displayName" to currentDisplayName(),
                            "rating" to clampedRating.toLong(),
                            "gamesPlayed" to nextGames,
                            "wins" to nextWins,
                            "losses" to nextLosses,
                            "draws" to nextDraws,
                            "seasonId" to seasonId,
                            "seasonPoints" to nextSeasonPoints,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
        }.onFailure { err ->
            if (err is CancellationException) throw err
            com.example.diagnostics.ProductionDiagnostics.recordNonFatal(
                "LeaderboardSync",
                "Failed syncing $boardKey for match outcome",
                err
            )
        }
    }

    suspend fun createRoom(
        rules: GameRules,
        isPublic: Boolean,
        hostRating: Int = EloRatingSystem.DEFAULT_RATING
    ): Result<String> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val hostName = currentDisplayName()
            val sideSize = rules.totalPitsPerSide
            val initialPits = List(sideSize) { rules.startingStones.toLong() }

            var generatedCode = ""
            repeat(6) {
                val candidate = generateRoomCode()
                val docRef = db.collection("rooms").document(candidate)
                val isFree = try {
                    !docRef.get().await().exists()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false else throw e
                }
                if (isFree) {
                    generatedCode = candidate
                    return@repeat
                }
            }
            if (generatedCode.isBlank()) {
                return Result.failure(IllegalStateException("Could not allocate a unique room code. Try again."))
            }

            path = "rooms/$generatedCode"
            val payload = mapOf(
                "roomCode" to generatedCode,
                "gameId" to "TSORO_FOUR_ROW",
                "hostId" to uid,
                "hostName" to hostName,
                "hostRating" to hostRating.coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING).toLong(),
                "memberUids" to listOf(uid),
                "status" to "WAITING",
                "publicRoom" to isPublic,
                "hostReady" to true,
                "guestReady" to false,
                "hostLastSeenAt" to FieldValue.serverTimestamp(),
                "hostRematchRequested" to false,
                "guestRematchRequested" to false,
                "pitsPerRow" to rules.pitsPerRow.toLong(),
                "startingStones" to rules.startingStones.toLong(),
                "hostPits" to initialPits,
                "guestPits" to initialPits,
                "hostCaptured" to 0L,
                "guestCaptured" to 0L,
                "currentTurnUid" to uid,
                "moveCount" to 0L,
                "stateVersion" to 0L,
                "lastMoveId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(generatedCode).set(payload).await()
            Result.success(generatedCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically joins a WAITING room using a Firestore transaction so concurrent
     * players cannot overwrite each other's guest seat.
     */
    suspend fun joinRoom(
        rawCode: String,
        guestRating: Int = EloRatingSystem.DEFAULT_RATING
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9]{6}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val guestName = currentDisplayName()
            val ref = db.collection("rooms").document(code)

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw IllegalArgumentException("Room $code was not found.")
                }
                val room = snap.toObject(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Unable to read room data.")
                if (uid in room.memberUids) {
                    return@runTransaction code
                }
                if (room.status != "WAITING" || room.guestId.isNotBlank()) {
                    throw IllegalStateException("Room $code is already full or finished.")
                }
                tx.update(
                    ref,
                    mapOf(
                        "guestId" to uid,
                        "guestName" to guestName,
                        "guestRating" to guestRating.coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING).toLong(),
                        "guestReady" to true,
                        "guestLastSeenAt" to FieldValue.serverTimestamp(),
                        "memberUids" to listOf(room.hostId, uid),
                        "status" to "PLAYING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                code
            }.await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Real matchmaking using `/matchmaking_queue/{userId}` with atomic claiming,
     * fallback to public WAITING rooms, or queuing the player with explicit cancellation.
     */
    suspend fun quickMatch(
        defaultRules: GameRules,
        playerRating: Int = EloRatingSystem.DEFAULT_RATING
    ): Result<QuickMatchResult> {
        val path = "matchmaking_queue"
        return try {
            val uid = requireUserId()
            val safeRating = playerRating.coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING).toLong()

            // 1. Check live matchmaking queue for compatible waiting opponent
            val queueSnap = db.collection("matchmaking_queue")
                .whereEqualTo("status", "SEARCHING")
                .limit(20)
                .get()
                .await()

            val compatibleTicket = queueSnap.toObjects(
                MatchmakingTicket::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter {
                it.userId != uid &&
                    it.userId.isNotBlank() &&
                    it.gameId == "TSORO_FOUR_ROW" &&
                    it.pitsPerRow == defaultRules.pitsPerRow.toLong() &&
                    it.startingStones == defaultRules.startingStones.toLong()
            }.minByOrNull { kotlin.math.abs(it.rating - safeRating) }

            if (compatibleTicket != null) {
                val createdCode = createRoom(defaultRules, isPublic = false, hostRating = playerRating)
                if (createdCode.isSuccess) {
                    val roomCode = createdCode.getOrThrow()
                    val ticketRef = db.collection("matchmaking_queue").document(compatibleTicket.userId)
                    val claimed = runCatching {
                        db.runTransaction { tx ->
                            val tSnap = tx.get(ticketRef)
                            val t = tSnap.toObject(MatchmakingTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            if (t == null || t.status != "SEARCHING") {
                                throw IllegalStateException("Ticket already matched")
                            }
                            tx.update(
                                ticketRef,
                                mapOf(
                                    "status" to "MATCHED",
                                    "matchedRoomCode" to roomCode,
                                    "matchedByUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }.await()
                        true
                    }.getOrDefault(false)

                    if (claimed) {
                        cancelMatchmaking()
                        return Result.success(QuickMatchResult.MatchedRoom(roomCode))
                    } else {
                        // Release orphaned room if someone else claimed the ticket first
                        runCatching {
                            db.collection("rooms").document(roomCode).update(
                                mapOf("status" to "CANCELLED", "updatedAt" to FieldValue.serverTimestamp())
                            ).await()
                        }
                    }
                }
            }

            // 2. Otherwise check open public WAITING rooms
            val waitingSnap = db.collection("rooms")
                .whereEqualTo("status", "WAITING")
                .whereEqualTo("publicRoom", true)
                .limit(15)
                .get()
                .await()

            val openRoom = waitingSnap.toObjects(
                TsoroRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull {
                it.hostId != uid &&
                    it.guestId.isBlank() &&
                    it.roomCode.isNotBlank()
            }

            if (openRoom != null) {
                val joined = joinRoom(openRoom.roomCode, guestRating = playerRating)
                if (joined.isSuccess) {
                    cancelMatchmaking()
                    return Result.success(QuickMatchResult.MatchedRoom(joined.getOrThrow()))
                }
            }

            // 3. No live opponent yet — enqueue searching ticket so the next player matches us!
            val ticketPayload = mapOf(
                "userId" to uid,
                "displayName" to currentDisplayName(),
                "gameId" to "TSORO_FOUR_ROW",
                "pitsPerRow" to defaultRules.pitsPerRow.toLong(),
                "startingStones" to defaultRules.startingStones.toLong(),
                "rating" to safeRating,
                "status" to "SEARCHING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("matchmaking_queue").document(uid).set(ticketPayload).await()
            Result.success(QuickMatchResult.Queued)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun cancelMatchmaking(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val ref = db.collection("matchmaking_queue").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "matchmaking_queue/$uid")
            Result.failure(e)
        }
    }

    /**
     * Submits a move inside a Firestore transaction checking expectedStateVersion,
     * turn ownership, and duplicate moveId protection, while appending an immutable
     * record to `/rooms/{roomCode}/moves/{moveId}`.
     */
    suspend fun submitMove(
        roomCode: String,
        expectedStateVersion: Long,
        hostPits: List<Int>,
        guestPits: List<Int>,
        hostCaptured: Int,
        guestCaptured: Int,
        capturedCount: Int,
        nextTurnUid: String,
        lastMovePitIdx: Int,
        nextMoveCount: Int,
        isFinished: Boolean,
        winnerUid: String?
    ): Result<String> {
        val moveId = "m_${nextMoveCount}_${UUID.randomUUID().toString().take(8)}"
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomCode)
            val moveRef = roomRef.collection("moves").document(moveId)

            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val room = snap.toObject(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room no longer exists.")

                if (room.status != "PLAYING") {
                    throw IllegalStateException("Match is no longer active.")
                }
                if (room.currentTurnUid != uid) {
                    throw IllegalStateException("It is not your turn.")
                }
                if (room.stateVersion != expectedStateVersion) {
                    throw IllegalStateException("Board updated concurrently — resyncing.")
                }
                if (room.lastMoveId == moveId) {
                    return@runTransaction moveId
                }

                val nextVersion = expectedStateVersion + 1L
                val endReason = when {
                    !isFinished -> null
                    winnerUid.isNullOrBlank() -> OnlineEndReason.DRAW
                    else -> OnlineEndReason.NORMAL
                }
                val updates = mutableMapOf<String, Any>(
                    "hostPits" to hostPits.map { it.toLong() },
                    "guestPits" to guestPits.map { it.toLong() },
                    "hostCaptured" to hostCaptured.toLong(),
                    "guestCaptured" to guestCaptured.toLong(),
                    "currentTurnUid" to nextTurnUid,
                    "lastMovePitIdx" to lastMovePitIdx.toLong(),
                    "lastMoveByUid" to uid,
                    "lastMoveId" to moveId,
                    "moveCount" to nextMoveCount.toLong(),
                    "stateVersion" to nextVersion,
                    "status" to if (isFinished) "FINISHED" else "PLAYING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!winnerUid.isNullOrBlank()) {
                    updates["winnerUid"] = winnerUid
                }
                if (endReason != null) {
                    updates["endReason"] = endReason
                }
                tx.update(roomRef, updates)

                val movePayload = mapOf(
                    "moveId" to moveId,
                    "roomCode" to roomCode,
                    "actorUid" to uid,
                    "memberUids" to room.memberUids,
                    "pitIdx" to lastMovePitIdx.toLong(),
                    "expectedStateVersion" to expectedStateVersion,
                    "resultingStateVersion" to nextVersion,
                    "moveNumber" to nextMoveCount.toLong(),
                    "capturedCount" to capturedCount.coerceAtLeast(0).toLong(),
                    "nextTurnUid" to nextTurnUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(moveRef, movePayload)
                moveId
            }.await()
            Result.success(moveId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReady(room: TsoroRoom, ready: Boolean): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val key = if (uid == room.hostId) "hostReady" else "guestReady"
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    key to ready,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendHeartbeat(room: TsoroRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (room.status !in listOf("WAITING", "PLAYING") || uid !in room.memberUids) {
            return Result.success(Unit)
        }
        val key = if (uid == room.hostId) "hostLastSeenAt" else "guestLastSeenAt"
        return try {
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    key to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun claimAbandonmentTimeout(room: TsoroRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "status" to "FINISHED",
                    "winnerUid" to uid,
                    "endReason" to OnlineEndReason.ABANDON_TIMEOUT,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportTamperDetected(room: TsoroRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            requireUserId()
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "status" to "FINISHED",
                    "endReason" to OnlineEndReason.TAMPER_DETECTED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Requests a rematch on a FINISHED room. If the opponent has already requested one
     * (and no rematchRoomCode exists yet), creates the new rematch room and links both players.
     */
    suspend fun requestOrAcceptRematch(room: TsoroRoom, myRating: Int): Result<String?> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (room.rematchRoomCode.isNotBlank()) {
                joinRoom(room.rematchRoomCode, guestRating = myRating).getOrThrow()
                return Result.success(room.rematchRoomCode)
            }

            val amHost = uid == room.hostId
            val opponentRequested = if (amHost) room.guestRematchRequested else room.hostRematchRequested
            val myFlag = if (amHost) "hostRematchRequested" else "guestRematchRequested"

            if (opponentRequested) {
                val rules = GameRules(
                    pitsPerRow = room.pitsPerRow.toInt().let { if (it == 6 || it == 8) it else 8 },
                    startingStones = room.startingStones.toInt().let { if (it == 2 || it == 3) it else 2 }
                )
                val newCode = createRoom(rules, isPublic = false, hostRating = myRating).getOrThrow()
                val roomRef = db.collection("rooms").document(room.roomCode)
                val linkedCode = db.runTransaction { tx ->
                    val snap = tx.get(roomRef)
                    val latest = snap.toObject(TsoroRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@runTransaction newCode
                    if (latest.rematchRoomCode.isNotBlank()) {
                        latest.rematchRoomCode
                    } else {
                        tx.update(
                            roomRef,
                            mapOf(
                                myFlag to true,
                                "rematchRoomCode" to newCode,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        newCode
                    }
                }.await()
                if (linkedCode != newCode) {
                    // Opponent linked a rematch room first — cancel our orphan room and join theirs
                    runCatching {
                        db.collection("rooms").document(newCode).update(
                            mapOf("status" to "CANCELLED", "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                    joinRoom(linkedCode, guestRating = myRating).getOrThrow()
                }
                Result.success(linkedCode)
            } else {
                db.collection("rooms").document(room.roomCode).update(
                    mapOf(
                        myFlag to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun forfeitOrCancelRoom(room: TsoroRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(room.roomCode)
            if (room.status == "WAITING" && room.hostId == uid) {
                ref.update(
                    mapOf(
                        "status" to "CANCELLED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (room.status == "PLAYING" && uid in room.memberUids) {
                val winnerUid = if (uid == room.hostId) room.guestId else room.hostId
                if (winnerUid.isNotBlank()) {
                    ref.update(
                        mapOf(
                            "status" to "FINISHED",
                            "winnerUid" to winnerUid,
                            "endReason" to OnlineEndReason.FORFEIT,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun eloFieldForGame(gameId: String): String = when (gameId) {
        "DRAFT" -> "eloDraft"
        "YEMATATU" -> "eloYematatu"
        "YEMUTWELVE" -> "eloYemutwelve"
        else -> "eloTsoro"
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(alphabet[Random.nextInt(alphabet.length)])
            }
        }
    }
}
