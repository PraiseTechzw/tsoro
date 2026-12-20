package com.example.games.yematatu.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.CollectionFeedback
import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPlayMode
import com.example.core.models.GameId
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.core.persistence.CollectionStore
import com.example.games.yematatu.ai.YematatuAi
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuMove
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuRules
import com.example.games.yematatu.engine.YematatuSavedMatch
import com.example.games.yematatu.engine.YematatuState
import com.example.engine.AiDifficulty
import com.example.progression.MatchRewardSummary
import com.example.progression.ProgressionEngine
import com.example.progression.ProgressionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class YematatuUiState(
    val game: YematatuState = YematatuEngine.newGame(),
    val mode: CollectionPlayMode = CollectionPlayMode.VS_AI,
    val difficulty: CollectionDifficulty = CollectionDifficulty.INTERMEDIATE,
    val selectedNode: Int? = null,
    val legalDestinations: List<Int> = emptyList(),
    val undoStack: List<YematatuState> = emptyList(),
    val isAiThinking: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showHistoryDialog: Boolean = false,
    val showTutorial: Boolean = false,
    val statusBanner: String? = null,
    val matchStartMs: Long = System.currentTimeMillis(),
    val lastMatchReward: MatchRewardSummary? = null,
    val activeStageId: String? = null,
    val activeStageTitle: String? = null
)

class YematatuViewModel(
    private val store: CollectionStore,
    private val feedback: CollectionFeedback,
    private val progressionStore: ProgressionStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(YematatuUiState())
    val uiState: StateFlow<YematatuUiState> = _uiState.asStateFlow()

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    init {
        viewModelScope.launch {
            val snap = store.snapshotFlow.first()
            val rawSave = snap.savedStates[GameId.YEMATATU.id]
            val savedWrapper = rawSave?.let { YematatuSavedMatch.fromJson(it) }
            val saved = savedWrapper?.state
            val needsTutorial = GameId.YEMATATU.id !in snap.completedTutorials
            if (saved != null && saved.phase != YematatuPhase.FINISHED) {
                _uiState.update {
                    it.copy(
                        game = saved,
                        undoStack = savedWrapper.undoStack.takeLast(12),
                        statusBanner = "Resumed saved match"
                    )
                }
                if (_uiState.value.mode == CollectionPlayMode.VS_AI && saved.currentPlayer == PlayerSide.TWO) {
                    triggerAiTurn()
                }
            } else {
                if (rawSave != null) {
                    store.saveGameStateJson(GameId.YEMATATU, null)
                }
                if (rawSave != null && saved == null) {
                    _uiState.update { it.copy(statusBanner = "Corrupted save cleared — started fresh") }
                } else if (needsTutorial) {
                    _uiState.update { it.copy(showTutorial = true) }
                }
            }
            store.markGameOpened(GameId.YEMATATU)
        }
    }

    fun persistCurrentMatch() {
        val st = _uiState.value
        val game = st.game
        val undo = st.undoStack.takeLast(12)
        persistScope.launch {
            withContext(NonCancellable) {
                if (game.phase != YematatuPhase.FINISHED && game.moveCount > 0) {
                    store.saveGameStateJson(GameId.YEMATATU, YematatuSavedMatch(game, undo).toJson())
                } else if (game.phase == YematatuPhase.FINISHED) {
                    store.saveGameStateJson(GameId.YEMATATU, null)
                }
            }
        }
    }

    override fun onCleared() {
        persistCurrentMatch()
        super.onCleared()
    }

    fun onNodeTapped(node: Int) {
        val st = _uiState.value
        val game = st.game
        if (st.isAiThinking || game.phase == YematatuPhase.FINISHED) return
        if (st.mode == CollectionPlayMode.VS_AI && game.currentPlayer != PlayerSide.ONE) return

        when (game.phase) {
            YematatuPhase.PLACEMENT -> {
                val move = YematatuMove.Place(node)
                if (game.board[node] == null) {
                    applyPlayerMove(move)
                } else {
                    feedback.playInvalidMove(soundEnabled, hapticsEnabled)
                }
            }
            YematatuPhase.MOVEMENT -> {
                val currentlySelected = st.selectedNode
                if (currentlySelected != null && node in st.legalDestinations) {
                    val move = YematatuEngine.legalDestinationsFor(game, currentlySelected)
                        .firstOrNull { it.to == node }
                    if (move != null) {
                        applyPlayerMove(move)
                        return
                    }
                }
                if (game.board[node] == game.currentPlayer) {
                    val dests = YematatuEngine.legalDestinationsFor(game, node).map { it.to }
                    feedback.playSelection(soundEnabled, hapticsEnabled)
                    _uiState.update {
                        it.copy(
                            selectedNode = if (dests.isNotEmpty()) node else null,
                            legalDestinations = dests,
                            statusBanner = if (dests.isEmpty()) "That piece is blocked" else "Choose destination"
                        )
                    }
                } else {
                    _uiState.update { it.copy(selectedNode = null, legalDestinations = emptyList()) }
                }
            }
            YematatuPhase.FINISHED -> Unit
        }
    }

    private fun applyPlayerMove(move: YematatuMove) {
        val st = _uiState.value
        val next = YematatuEngine.applyMove(st.game, move)
        when (move) {
            is YematatuMove.Place -> feedback.playPiecePlace(soundEnabled, hapticsEnabled)
            is YematatuMove.Slide -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
        }
        _uiState.update {
            it.copy(
                game = next,
                selectedNode = null,
                legalDestinations = emptyList(),
                undoStack = (it.undoStack + st.game).takeLast(20),
                statusBanner = if (move is YematatuMove.Slide && move.isJump) "Jump move!" else null
            )
        }
        persistOrRecord(next)
        if (next.phase != YematatuPhase.FINISHED && st.mode == CollectionPlayMode.VS_AI && next.currentPlayer == PlayerSide.TWO) {
            triggerAiTurn()
        }
    }

    private fun triggerAiTurn() {
        _uiState.update { it.copy(isAiThinking = true, statusBanner = "AI thinking…") }
        viewModelScope.launch {
            delay(280L)
            val st = _uiState.value
            val soften = progressionStore?.let { ps ->
                ProgressionEngine.computeAdaptiveInsight(ps.snapshotFlow.first()).softenFactor
            } ?: 0f
            val chosen = withContext(Dispatchers.Default) {
                YematatuAi.chooseMove(st.game, st.difficulty, adaptiveSoftenFactor = soften)
            }
            if (chosen == null || _uiState.value.game.phase == YematatuPhase.FINISHED) {
                _uiState.update { it.copy(isAiThinking = false) }
                return@launch
            }
            val next = YematatuEngine.applyMove(st.game, chosen)
            when (chosen) {
                is YematatuMove.Place -> feedback.playPiecePlace(soundEnabled, hapticsEnabled)
                is YematatuMove.Slide -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
            }
            _uiState.update {
                it.copy(
                    game = next,
                    isAiThinking = false,
                    statusBanner = null
                )
            }
            persistOrRecord(next)
        }
    }

    private fun persistOrRecord(state: YematatuState) {
        viewModelScope.launch {
            if (state.phase == YematatuPhase.FINISHED) {
                val st = _uiState.value
                val outcome = when {
                    state.isDraw -> MatchOutcome.DRAW
                    state.winner == PlayerSide.ONE -> MatchOutcome.WIN
                    else -> MatchOutcome.LOSS
                }
                feedback.playOutcome(outcome == MatchOutcome.WIN, soundEnabled, hapticsEnabled)
                val duration = ((System.currentTimeMillis() - st.matchStartMs) / 1000L).coerceAtLeast(1L)
                store.saveGameStateJson(GameId.YEMATATU, null)
                store.recordMatch(
                    gameId = GameId.YEMATATU,
                    modeLabel = st.mode.label,
                    difficultyLabel = if (st.mode == CollectionPlayMode.VS_AI) st.difficulty.label else "Local",
                    rulesetLabel = if (state.rules.allowJumping) "Jumping ON" else "Slide Only",
                    outcome = outcome,
                    summary = "${state.moveCount} moves · ${state.drawReason ?: (if (state.winner == PlayerSide.ONE) "3-in-a-row" else "Opponent line")}",
                    durationSeconds = duration
                )
                progressionStore?.let { ps ->
                    val before = ps.snapshotFlow.first()
                    val aiDiff = when (st.difficulty) {
                        CollectionDifficulty.BEGINNER -> AiDifficulty.CASUAL
                        CollectionDifficulty.INTERMEDIATE -> AiDifficulty.TACTICAL
                        CollectionDifficulty.EXPERT -> AiDifficulty.GRANDMASTER
                    }
                    val reward = ProgressionEngine.calculateMatchReward(
                        before = before,
                        won = outcome == MatchOutcome.WIN,
                        difficulty = aiDiff,
                        captured = if (outcome == MatchOutcome.WIN) 3 else 0,
                        isVsAi = st.mode == CollectionPlayMode.VS_AI
                    )
                    ps.recordMatchCompleted(
                        won = outcome == MatchOutcome.WIN,
                        difficulty = aiDiff,
                        captured = if (outcome == MatchOutcome.WIN) 3 else 0,
                        isVsAi = st.mode == CollectionPlayMode.VS_AI,
                        earnedXp = reward.earnedXp
                    )
                    ps.recordGameExplored(GameId.YEMATATU.id)
                    st.activeStageId?.let { stageId ->
                        val stars = ProgressionEngine.starsForMatch(
                            won = outcome == MatchOutcome.WIN,
                            captured = 0,
                            moves = state.moveCount
                        )
                        ps.recordStageStars(stageId, stars)
                    }
                    _uiState.update { it.copy(lastMatchReward = reward) }
                }
            } else {
                val undo = _uiState.value.undoStack.takeLast(12)
                persistScope.launch {
                    withContext(NonCancellable) {
                        store.saveGameStateJson(GameId.YEMATATU, YematatuSavedMatch(state, undo).toJson())
                    }
                }
            }
        }
    }

    fun undo() {
        val st = _uiState.value
        if (st.undoStack.isEmpty() || st.isAiThinking) return
        val prev = st.undoStack.last()
        val remainingUndo = st.undoStack.dropLast(1)
        feedback.playButtonTap(soundEnabled, hapticsEnabled)
        _uiState.update {
            it.copy(
                game = prev,
                undoStack = remainingUndo,
                selectedNode = null,
                legalDestinations = emptyList(),
                statusBanner = "Move undone"
            )
        }
        persistScope.launch {
            withContext(NonCancellable) {
                store.saveGameStateJson(GameId.YEMATATU, YematatuSavedMatch(prev, remainingUndo.takeLast(12)).toJson())
            }
        }
    }

    fun restart(rules: YematatuRules = _uiState.value.game.rules) {
        feedback.playButtonTap(soundEnabled, hapticsEnabled)
        val fresh = YematatuEngine.newGame(rules)
        _uiState.update {
            it.copy(
                game = fresh,
                selectedNode = null,
                legalDestinations = emptyList(),
                undoStack = emptyList(),
                isAiThinking = false,
                statusBanner = null,
                lastMatchReward = null,
                matchStartMs = System.currentTimeMillis()
            )
        }
        viewModelScope.launch { store.saveGameStateJson(GameId.YEMATATU, null) }
    }

    fun startStage(stageId: String, difficulty: CollectionDifficulty, stageTitle: String? = null) {
        val resolvedTitle = stageTitle ?: ProgressionEngine.stageById(stageId)?.title
        _uiState.update {
            it.copy(
                mode = CollectionPlayMode.VS_AI,
                difficulty = difficulty,
                activeStageId = stageId,
                activeStageTitle = resolvedTitle
            )
        }
        restart()
    }

    fun claimDoubleMatchXp() {
        val reward = _uiState.value.lastMatchReward ?: return
        if (reward.doubleXpClaimed) return
        _uiState.update { it.copy(lastMatchReward = reward.copy(doubleXpClaimed = true)) }
        viewModelScope.launch {
            progressionStore?.grantBonusXpFromAd(reward.earnedXp)
        }
    }

    fun setMode(mode: CollectionPlayMode) {
        if (mode == _uiState.value.mode) return
        _uiState.update { it.copy(mode = mode) }
        restart()
    }

    fun setDifficulty(difficulty: CollectionDifficulty) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun updateRules(rules: YematatuRules) {
        _uiState.update { it.copy(showSettingsDialog = false) }
        restart(rules)
    }

    fun dismissTutorial() {
        _uiState.update { it.copy(showTutorial = false) }
        viewModelScope.launch { store.markTutorialCompleted(GameId.YEMATATU) }
    }

    fun setRulesVisible(visible: Boolean) = _uiState.update { it.copy(showRulesDialog = visible) }
    fun setSettingsVisible(visible: Boolean) = _uiState.update { it.copy(showSettingsDialog = visible) }
    fun setHistoryVisible(visible: Boolean) = _uiState.update { it.copy(showHistoryDialog = visible) }
    fun showTutorial() = _uiState.update { it.copy(showTutorial = true) }
}
