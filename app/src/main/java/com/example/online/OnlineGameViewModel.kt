package com.example.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.GameRules
import com.example.engine.MovePreview
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.feedback.TsoroFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class LeaderboardScope(val label: String) {
    ALL_TIME("All Time"),
    SEASON("This Season")
}

data class OnlineUiState(
    val profile: UserProfile? = null,
    val matches: List<MatchRecord> = emptyList(),
    val publicRooms: List<TsoroRoom> = emptyList(),
    val activeUserRooms: List<TsoroRoom> = emptyList(),
    val matchmakingTicket: MatchmakingTicket? = null,
    val leaderboardScope: LeaderboardScope = LeaderboardScope.ALL_TIME,
    val leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    val isLoadingLeaderboard: Boolean = false,
    val activeRoomCode: String? = null,
    val activeRoom: TsoroRoom? = null,
    val opponentPresence: OpponentConnectionStatus = OpponentConnectionStatus.UNKNOWN,
    val opponentOfflineSeconds: Long = 0L,
    val lastEloUpdate: EloUpdate? = null,
    val tamperWarning: String? = null,
    val isLoadingLobby: Boolean = true,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val movePreview: MovePreview? = null,
    val lastSeenMoveCount: Long = -1L,
    val isOnlineSoundEnabled: Boolean = true,
    val isOnlineHapticsEnabled: Boolean = true
)

class OnlineGameViewModel(
    private val repository: OnlineTsoroRepository,
    val currentUserId: String,
    private val feedback: TsoroFeedback,
    private val moveArbiter: AuthoritativeMoveArbiter = LocalDeterministicMoveVerifier
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnlineUiState())
    val uiState: StateFlow<OnlineUiState> = _uiState.asStateFlow()

    private var roomListenerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var presenceTickerJob: Job? = null
    private var leaderboardJob: Job? = null
    private var lastVerifiedRoom: TsoroRoom? = null
    private val recordedFinishedRoomCodes = mutableSetOf<String>()
    private var autoEnterCallback: ((String) -> Unit)? = null
    private var isForegroundActive: Boolean = true

    fun setForegroundActive(active: Boolean) {
        if (isForegroundActive == active) return
        isForegroundActive = active
        if (!active) {
            heartbeatJob?.cancel()
            presenceTickerJob?.cancel()
            heartbeatJob = null
            presenceTickerJob = null
        } else if (_uiState.value.activeRoomCode != null) {
            startPresenceJobs()
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
        observeUserAndLobby()
        loadLeaderboard(LeaderboardScope.ALL_TIME)
    }

    fun updateFeedbackSettings(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        _uiState.update {
            it.copy(
                isOnlineSoundEnabled = soundEnabled,
                isOnlineHapticsEnabled = hapticsEnabled
            )
        }
    }

    private fun currentTsoroRating(): Int =
        (_uiState.value.profile?.eloTsoro ?: EloRatingSystem.DEFAULT_RATING.toLong()).toInt()

    private fun observeUserAndLobby() {
        viewModelScope.launch {
            repository.observeProfile(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                    _uiState.update { it.copy(errorMessage = "Could not load online profile.") }
                }
                .collect { profile ->
                    _uiState.update { it.copy(profile = profile) }
                }
        }

        viewModelScope.launch {
            repository.observeMatches(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                }
                .collect { matches ->
                    _uiState.update { it.copy(matches = matches) }
                }
        }

        viewModelScope.launch {
            repository.observePublicWaitingRooms(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                    _uiState.update {
                        it.copy(
                            isLoadingLobby = false,
                            errorMessage = "Unable to sync open rooms. Check your connection."
                        )
                    }
                }
                .collect { rooms ->
                    _uiState.update {
                        it.copy(
                            publicRooms = rooms.filter { r -> r.hostId != currentUserId || r.status == "WAITING" },
                            isLoadingLobby = false
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeActiveRoomsForUser(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                }
                .collect { activeRooms ->
                    _uiState.update { it.copy(activeUserRooms = activeRooms) }
                }
        }

        viewModelScope.launch {
            repository.observeMatchmakingTicket(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                }
                .collect { ticket ->
                    _uiState.update { it.copy(matchmakingTicket = ticket) }
                    if (ticket != null && ticket.status == "MATCHED" && ticket.matchedRoomCode.isNotBlank()) {
                        val code = ticket.matchedRoomCode
                        val cb = autoEnterCallback
                        autoEnterCallback = null
                        repository.cancelMatchmaking()
                        joinRoom(code) { joined ->
                            cb?.invoke(joined)
                        }
                    }
                }
        }
    }

    fun loadLeaderboard(scope: LeaderboardScope) {
        leaderboardJob?.cancel()
        val boardKey = when (scope) {
            LeaderboardScope.ALL_TIME -> EloRatingSystem.allTimeBoardKey("TSORO_FOUR_ROW")
            LeaderboardScope.SEASON -> EloRatingSystem.seasonalBoardKey("TSORO_FOUR_ROW")
        }
        _uiState.update {
            it.copy(leaderboardScope = scope, isLoadingLeaderboard = true)
        }
        leaderboardJob = viewModelScope.launch {
            repository.observeLeaderboard(boardKey, currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                    _uiState.update { it.copy(isLoadingLeaderboard = false) }
                }
                .collect { entries ->
                    _uiState.update {
                        it.copy(
                            leaderboardEntries = entries,
                            isLoadingLeaderboard = false
                        )
                    }
                }
        }
    }

    fun createRoom(rules: GameRules, isPublic: Boolean, onRoomCreated: (String) -> Unit) {
        if (_uiState.value.isBusy) return
        val s = _uiState.value
        feedback.playButtonTap(s.isOnlineSoundEnabled, s.isOnlineHapticsEnabled)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null, lastEloUpdate = null) }

        viewModelScope.launch {
            repository.createRoom(rules, isPublic, hostRating = currentTsoroRating())
                .onSuccess { code ->
                    attachRoomListener(code)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeRoomCode = code,
                            statusMessage = "Room $code created"
                        )
                    }
                    onRoomCreated(code)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = error.localizedMessage ?: "Failed to create room."
                        )
                    }
                }
        }
    }

    fun joinRoom(rawCode: String, onRoomJoined: (String) -> Unit) {
        if (_uiState.value.isBusy) return
        val s = _uiState.value
        feedback.playButtonTap(s.isOnlineSoundEnabled, s.isOnlineHapticsEnabled)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null, lastEloUpdate = null) }

        viewModelScope.launch {
            repository.joinRoom(rawCode, guestRating = currentTsoroRating())
                .onSuccess { code ->
                    attachRoomListener(code)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeRoomCode = code,
                            statusMessage = null
                        )
                    }
                    onRoomJoined(code)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = error.localizedMessage ?: "Could not join room."
                        )
                    }
                }
        }
    }

    fun resumeActiveRoom(roomCode: String, onEntered: (String) -> Unit) {
        attachRoomListener(roomCode)
        onEntered(roomCode)
    }

    fun quickMatch(defaultRules: GameRules, onEntered: (String) -> Unit) {
        if (_uiState.value.isBusy) return
        val s = _uiState.value
        feedback.playButtonTap(s.isOnlineSoundEnabled, s.isOnlineHapticsEnabled)
        autoEnterCallback = onEntered
        _uiState.update {
            it.copy(
                isBusy = true,
                errorMessage = null,
                statusMessage = "Searching for a live opponent..."
            )
        }

        viewModelScope.launch {
            repository.quickMatch(defaultRules, playerRating = currentTsoroRating())
                .onSuccess { result ->
                    when (result) {
                        is QuickMatchResult.MatchedRoom -> {
                            autoEnterCallback = null
                            attachRoomListener(result.roomCode)
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    activeRoomCode = result.roomCode,
                                    statusMessage = "Matched into room ${result.roomCode}"
                                )
                            }
                            onEntered(result.roomCode)
                        }
                        QuickMatchResult.Queued -> {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    statusMessage = "In matchmaking queue — waiting for an opponent"
                                )
                            }
                        }
                    }
                }
                .onFailure { error ->
                    autoEnterCallback = null
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = null,
                            errorMessage = error.localizedMessage ?: "Quick match unavailable right now."
                        )
                    }
                }
        }
    }

    fun cancelMatchmaking() {
        autoEnterCallback = null
        val s = _uiState.value
        feedback.playButtonTap(s.isOnlineSoundEnabled, s.isOnlineHapticsEnabled)
        viewModelScope.launch {
            repository.cancelMatchmaking()
            _uiState.update {
                it.copy(statusMessage = "Matchmaking cancelled", matchmakingTicket = null)
            }
        }
    }

    fun toggleReady() {
        val room = _uiState.value.activeRoom ?: return
        val amHost = room.hostId == currentUserId
        val nextReady = !(if (amHost) room.hostReady else room.guestReady)
        viewModelScope.launch {
            repository.toggleReady(room, nextReady)
        }
    }

    fun claimAbandonmentTimeout() {
        val room = _uiState.value.activeRoom ?: return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repository.claimAbandonmentTimeout(room)
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            errorMessage = err.localizedMessage ?: "Opponent has not timed out yet."
                        )
                    }
                }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun requestRematch(onEnterRoom: (String) -> Unit) {
        val room = _uiState.value.activeRoom ?: return
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            repository.requestOrAcceptRematch(room, myRating = currentTsoroRating())
                .onSuccess { newCode ->
                    _uiState.update { it.copy(isBusy = false) }
                    if (newCode != null) {
                        attachRoomListener(newCode)
                        onEnterRoom(newCode)
                    } else {
                        _uiState.update { it.copy(statusMessage = "Rematch requested — waiting for opponent") }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.localizedMessage ?: "Could not request rematch."
                        )
                    }
                }
        }
    }

    private fun attachRoomListener(roomCode: String) {
        roomListenerJob?.cancel()
        heartbeatJob?.cancel()
        presenceTickerJob?.cancel()
        lastVerifiedRoom = null

        _uiState.update {
            it.copy(
                activeRoomCode = roomCode,
                movePreview = null,
                lastSeenMoveCount = -1L,
                tamperWarning = null,
                lastEloUpdate = null
            )
        }

        roomListenerJob = viewModelScope.launch {
            repository.observeRoom(roomCode, currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) return@catch
                    _uiState.update {
                        it.copy(errorMessage = "Room connection lost. Reconnecting…")
                    }
                }
                .collect { room ->
                    if (room == null) {
                        _uiState.update {
                            it.copy(
                                activeRoom = null,
                                errorMessage = "This room is no longer available."
                            )
                        }
                        return@collect
                    }

                    val previousRoom = lastVerifiedRoom
                    val prefsSound = _uiState.value.isOnlineSoundEnabled
                    val prefsHaptics = _uiState.value.isOnlineHapticsEnabled

                    // Deterministic replay verification on opponent moves
                    if (previousRoom != null &&
                        previousRoom.status == "PLAYING" &&
                        room.moveCount > previousRoom.moveCount &&
                        room.lastMoveByUid.isNotBlank() &&
                        room.lastMoveByUid != currentUserId &&
                        room.lastMovePitIdx >= 0L
                    ) {
                        val verification = moveArbiter.verifyTransition(
                            previousRoom = previousRoom,
                            nextRoom = room,
                            actorUid = room.lastMoveByUid,
                            pitIdx = room.lastMovePitIdx.toInt()
                        )
                        if (verification is MoveVerificationResult.Invalid) {
                            _uiState.update {
                                it.copy(tamperWarning = "Move verification alert: ${verification.reason}")
                            }
                            viewModelScope.launch {
                                repository.reportTamperDetected(room)
                            }
                            return@collect
                        }
                    }
                    lastVerifiedRoom = room

                    // Play tactile feedback when the opponent finishes a move
                    val previousMoveCount = _uiState.value.lastSeenMoveCount
                    if (previousMoveCount >= 0L &&
                        room.moveCount > previousMoveCount &&
                        room.lastMoveByUid != currentUserId
                    ) {
                        feedback.playPebbleSlide(prefsSound, hapticsEnabled = false, rate = 1.08f, volume = 0.45f, withHaptic = false)
                        feedback.playDrop(prefsSound, prefsHaptics)
                    }

                    // Auto-join rematch room when opponent created it after our request
                    if (room.status == "FINISHED" && room.rematchRoomCode.isNotBlank()) {
                        val amHost = room.hostId == currentUserId
                        val iRequested = if (amHost) room.hostRematchRequested else room.guestRematchRequested
                        if (iRequested && room.rematchRoomCode != room.roomCode) {
                            _uiState.update {
                                it.copy(statusMessage = "Rematch ready: ${room.rematchRoomCode}")
                            }
                        }
                    }

                    // Record outcome once when the match finishes (skip tampered disputed matches)
                    if (room.status == "FINISHED" &&
                        room.endReason != OnlineEndReason.TAMPER_DETECTED &&
                        room.roomCode !in recordedFinishedRoomCodes
                    ) {
                        recordedFinishedRoomCodes.add(room.roomCode)
                        val amHost = room.hostId == currentUserId
                        val myCaptured = (if (amHost) room.hostCaptured else room.guestCaptured).toInt()
                        val oppCaptured = (if (amHost) room.guestCaptured else room.hostCaptured).toInt()
                        val oppName = if (amHost) room.guestName.ifBlank { "Opponent" } else room.hostName
                        val oppRating = (if (amHost) room.guestRating else room.hostRating).toInt()
                            .coerceIn(EloRatingSystem.MIN_RATING, EloRatingSystem.MAX_RATING)
                        val outcome = when {
                            room.winnerUid.isBlank() -> "DRAW"
                            room.winnerUid == currentUserId -> "WIN"
                            else -> "LOSS"
                        }
                        feedback.playMatchOutcome(outcome == "WIN", prefsSound, prefsHaptics)
                        viewModelScope.launch {
                            repository.recordMatchOutcome(
                                mode = "ONLINE",
                                opponentName = oppName,
                                playerCaptured = myCaptured,
                                opponentCaptured = oppCaptured,
                                outcome = outcome,
                                gameId = room.gameId.ifBlank { "TSORO_FOUR_ROW" },
                                roomCode = room.roomCode,
                                opponentRating = oppRating,
                                endedReason = room.endReason.ifBlank { OnlineEndReason.NORMAL },
                                updateLeaderboard = true
                            ).onSuccess { elo ->
                                _uiState.update { it.copy(lastEloUpdate = elo) }
                            }
                        }
                    }

                    val (presence, offlineSecs) = computeOpponentPresence(room)
                    _uiState.update {
                        it.copy(
                            activeRoom = room,
                            lastSeenMoveCount = room.moveCount,
                            opponentPresence = presence,
                            opponentOfflineSeconds = offlineSecs,
                            movePreview = if (room.currentTurnUid != currentUserId) null else it.movePreview
                        )
                    }
                }
        }

        if (isForegroundActive) {
            startPresenceJobs()
        }
    }

    private fun startPresenceJobs() {
        heartbeatJob?.cancel()
        presenceTickerJob?.cancel()

        // Send periodic presence heartbeat only while foregrounded in an active room
        heartbeatJob = viewModelScope.launch {
            while (isActive && isForegroundActive) {
                val r = _uiState.value.activeRoom
                if (r != null && (r.status == "WAITING" || r.status == "PLAYING")) {
                    repository.sendHeartbeat(r)
                }
                delay(10_000L)
            }
        }

        // Recompute opponent disconnect / timeout status every 5 seconds while foregrounded
        presenceTickerJob = viewModelScope.launch {
            while (isActive && isForegroundActive) {
                val r = _uiState.value.activeRoom
                if (r != null && r.status == "PLAYING") {
                    val (presence, offlineSecs) = computeOpponentPresence(r)
                    _uiState.update {
                        it.copy(opponentPresence = presence, opponentOfflineSeconds = offlineSecs)
                    }
                }
                delay(5_000L)
            }
        }
    }

    private fun computeOpponentPresence(room: TsoroRoom): Pair<OpponentConnectionStatus, Long> {
        if (room.status != "PLAYING") return OpponentConnectionStatus.UNKNOWN to 0L
        val amHost = room.hostId == currentUserId
        val oppLastSeen = if (amHost) room.guestLastSeenAt else room.hostLastSeenAt
        if (oppLastSeen == null) return OpponentConnectionStatus.UNKNOWN to 0L
        val elapsedSec = ((System.currentTimeMillis() - oppLastSeen.toDate().time) / 1000L).coerceAtLeast(0L)
        val status = when {
            elapsedSec >= 90L -> OpponentConnectionStatus.ABANDONABLE
            elapsedSec >= 60L -> OpponentConnectionStatus.DISCONNECTED
            elapsedSec >= 25L -> OpponentConnectionStatus.LAGGING
            else -> OpponentConnectionStatus.ONLINE
        }
        return status to elapsedSec
    }

    /**
     * Converts a Firestore room into a local TsoroBoardState where the signed-in
     * user is ALWAYS oriented as Player.BOTTOM so they play naturally from the bottom.
     */
    fun toLocalBoardState(room: TsoroRoom): TsoroBoardState {
        val amHost = room.hostId == currentUserId
        val rules = GameRules(
            pitsPerRow = room.pitsPerRow.toInt().let { if (it == 6 || it == 8) it else 8 },
            startingStones = room.startingStones.toInt().let { if (it == 2 || it == 3) it else 2 }
        )
        val sideSize = rules.totalPitsPerSide
        val hostPits = room.hostPits.map { it.toInt() }.let {
            if (it.size == sideSize) it else List(sideSize) { rules.startingStones }
        }
        val guestPits = room.guestPits.map { it.toInt() }.let {
            if (it.size == sideSize) it else List(sideSize) { rules.startingStones }
        }
        val bottomPits = if (amHost) hostPits else guestPits
        val topPits = if (amHost) guestPits else hostPits
        val bottomCap = (if (amHost) room.hostCaptured else room.guestCaptured).toInt()
        val topCap = (if (amHost) room.guestCaptured else room.hostCaptured).toInt()
        val currentTurn = if (room.currentTurnUid == currentUserId) Player.BOTTOM else Player.TOP
        val isOver = room.status == "FINISHED"
        val winner = if (!isOver || room.winnerUid.isBlank()) {
            null
        } else if (room.winnerUid == currentUserId) {
            Player.BOTTOM
        } else {
            Player.TOP
        }

        return TsoroBoardState(
            rules = rules,
            bottomPits = bottomPits,
            topPits = topPits,
            bottomCaptured = bottomCap,
            topCaptured = topCap,
            currentTurn = currentTurn,
            moveCount = room.moveCount.toInt(),
            isGameOver = isOver,
            winner = winner
        )
    }

    fun startPreview(localPitIdx: Int) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (room.status != "PLAYING" || room.currentTurnUid != currentUserId || state.isBusy) return
        val localBoard = toLocalBoardState(room)
        val preview = TsoroEngine.previewMove(localBoard, localPitIdx)
        if (preview != null) {
            feedback.playPreviewLock(state.isOnlineSoundEnabled, state.isOnlineHapticsEnabled)
            _uiState.update { it.copy(movePreview = preview) }
        }
    }

    fun cancelPreview() {
        if (_uiState.value.movePreview != null) {
            _uiState.update { it.copy(movePreview = null) }
        }
    }

    fun submitLocalMove(localPitIdx: Int) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (room.status != "PLAYING" || room.currentTurnUid != currentUserId || state.isBusy) return

        val localBoard = toLocalBoardState(room)
        if (!TsoroEngine.isValidMove(localBoard, localPitIdx, Player.BOTTOM)) return

        val result = TsoroEngine.executeMove(localBoard, localPitIdx)
        val finalBoard = result.finalState
        val amHost = room.hostId == currentUserId
        val nextHostPits = if (amHost) finalBoard.bottomPits else finalBoard.topPits
        val nextGuestPits = if (amHost) finalBoard.topPits else finalBoard.bottomPits
        val nextHostCap = if (amHost) finalBoard.bottomCaptured else finalBoard.topCaptured
        val nextGuestCap = if (amHost) finalBoard.topCaptured else finalBoard.bottomCaptured
        val opponentUid = if (amHost) room.guestId else room.hostId
        val nextTurnUid = if (finalBoard.isGameOver) currentUserId else opponentUid
        val winnerUid = when (finalBoard.winner) {
            Player.BOTTOM -> currentUserId
            Player.TOP -> opponentUid
            null -> null
        }

        if (result.totalCaptured > 0) {
            feedback.playCapture(state.isOnlineSoundEnabled, state.isOnlineHapticsEnabled)
        } else {
            feedback.playDrop(state.isOnlineSoundEnabled, state.isOnlineHapticsEnabled)
        }

        _uiState.update {
            it.copy(
                isBusy = true,
                movePreview = null,
                errorMessage = null,
                statusMessage = if (result.totalCaptured > 0) "+${result.totalCaptured} Captured!" else null
            )
        }

        viewModelScope.launch {
            repository.submitMove(
                roomCode = room.roomCode,
                expectedStateVersion = room.stateVersion,
                hostPits = nextHostPits,
                guestPits = nextGuestPits,
                hostCaptured = nextHostCap,
                guestCaptured = nextGuestCap,
                capturedCount = result.totalCaptured,
                nextTurnUid = nextTurnUid,
                lastMovePitIdx = localPitIdx,
                nextMoveCount = finalBoard.moveCount,
                isFinished = finalBoard.isGameOver,
                winnerUid = winnerUid
            ).onSuccess {
                _uiState.update { it.copy(isBusy = false) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = error.localizedMessage ?: "Failed to sync move."
                    )
                }
            }
        }
    }

    fun leaveOrForfeitRoom(onDone: () -> Unit) {
        val room = _uiState.value.activeRoom
        val s = _uiState.value
        feedback.playButtonTap(s.isOnlineSoundEnabled, s.isOnlineHapticsEnabled)
        if (room == null || room.status == "FINISHED" || room.status == "CANCELLED") {
            detachRoom()
            onDone()
            return
        }

        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repository.forfeitOrCancelRoom(room)
            detachRoom()
            onDone()
        }
    }

    fun detachRoom() {
        roomListenerJob?.cancel()
        heartbeatJob?.cancel()
        presenceTickerJob?.cancel()
        roomListenerJob = null
        heartbeatJob = null
        presenceTickerJob = null
        lastVerifiedRoom = null
        _uiState.update {
            it.copy(
                activeRoomCode = null,
                activeRoom = null,
                opponentPresence = OpponentConnectionStatus.UNKNOWN,
                opponentOfflineSeconds = 0L,
                isBusy = false,
                movePreview = null,
                tamperWarning = null,
                statusMessage = null
            )
        }
    }

    fun recordOfflineOutcomeToCloud(
        mode: String,
        opponentName: String,
        playerCaptured: Int,
        opponentCaptured: Int,
        outcome: String
    ) {
        viewModelScope.launch {
            repository.recordMatchOutcome(
                mode = mode,
                opponentName = opponentName,
                playerCaptured = playerCaptured,
                opponentCaptured = opponentCaptured,
                outcome = outcome,
                updateLeaderboard = false
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        roomListenerJob?.cancel()
        heartbeatJob?.cancel()
        presenceTickerJob?.cancel()
        leaderboardJob?.cancel()
        super.onCleared()
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        return error is CancellationException &&
            generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                .none()
    }
}
