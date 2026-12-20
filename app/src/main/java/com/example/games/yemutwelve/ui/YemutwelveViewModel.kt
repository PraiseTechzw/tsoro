package com.example.games.yemutwelve.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.CollectionFeedback
import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPlayMode
import com.example.core.models.GameId
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.core.persistence.CollectionStore
import com.example.games.yemutwelve.ai.YemutwelveAi
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelveMove
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveRules
import com.example.games.yemutwelve.engine.YemutwelveSavedMatch
import com.example.games.yemutwelve.engine.YemutwelveState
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

data class YemutwelveUiState(
    val game: YemutwelveState = YemutwelveEngine.newGame(),
    val mode: CollectionPlayMode = CollectionPlayMode.VS_AI,
    val difficulty: CollectionDifficulty = CollectionDifficulty.INTERMEDIATE,
    val selectedNode: Int? = null,
    val legalDestinations: List<Int> = emptyList(),
    val capturableNodes: List<Int> = emptyList(),
    val undoStack: List<YemutwelveState> = emptyList(),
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

class YemutwelveViewModel(
    private val store: CollectionStore,
    private val feedback: CollectionFeedback,
    private val progressionStore: ProgressionStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(YemutwelveUiState())
    val uiState: StateFlow<YemutwelveUiState> = _uiState.asStateFlow()

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    init {
        viewModelScope.launch {
            val snap = store.snapshotFlow.first()
            val rawSave = snap.savedStates[GameId.YEMUTWELVE.id]
            val savedWrapper = rawSave?.let { YemutwelveSavedMatch.fromJson(it) }
            val saved = savedWrapper?.state
            if (saved != null && saved.phase != YemutwelvePhase.FINISHED) {
                val caps = if (saved.pendingCapture) YemutwelveEngine.getCapturableNodes(saved) else emptyList()
                _uiState.update {
                    it.copy(
                        game = saved,
                        undoStack = savedWrapper.undoStack.takeLast(12),
                        capturableNodes = caps,
                        statusBanner = "Resumed saved match"
                    )
                }
                if (_uiState.value.mode == CollectionPlayMode.VS_AI && saved.currentPlayer == PlayerSide.TWO) {
                    runAiChain()
                }
            } else {
                if (rawSave != null) {
                    store.saveGameStateJson(GameId.YEMUTWELVE, null)
                }
                if (rawSave != null && saved == null) {
                    _uiState.update { it.copy(statusBanner = "Corrupted save cleared — started fresh") }
                } else if (GameId.YEMUTWELVE.id !in snap.completedTutorials) {
                    _uiState.update { it.copy(showTutorial = true) }
                }
            }
            store.markGameOpened(GameId.YEMUTWELVE)
        }
    }

    fun persistCurrentMatch() {
        val st = _uiState.value
        val game = st.game
        val undo = st.undoStack.takeLast(12)
        persistScope.launch {
            withContext(NonCancellable) {
                if (game.phase != YemutwelvePhase.FINISHED && game.moveCount > 0) {
                    store.saveGameStateJson(GameId.YEMUTWELVE, YemutwelveSavedMatch(game, undo).toJson())
                } else if (game.phase == YemutwelvePhase.FINISHED) {
                    store.saveGameStateJson(GameId.YEMUTWELVE, null)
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
        if (st.isAiThinking || game.phase == YemutwelvePhase.FINISHED) return
        if (st.mode == CollectionPlayMode.VS_AI && game.currentPlayer != PlayerSide.ONE) return

        if (game.pendingCapture) {
            if (node in st.capturableNodes) {
                applyMoveAndAdvance(YemutwelveMove.Capture(node))
            } else {
                feedback.playInvalidMove(soundEnabled, hapticsEnabled)
                _uiState.update { it.copy(statusBanner = "Tap a highlighted enemy stone to capture") }
            }
            return
        }

        when (game.phase) {
            YemutwelvePhase.PLACEMENT -> {
                if (game.board[node] == null) {
                    applyMoveAndAdvance(YemutwelveMove.Place(node))
                } else {
                    feedback.playInvalidMove(soundEnabled, hapticsEnabled)
                }
            }
            YemutwelvePhase.MOVEMENT -> {
                val sel = st.selectedNode
                if (sel != null && node in st.legalDestinations) {
                    val move = YemutwelveEngine.legalDestinationsFor(game, sel).firstOrNull { it.to == node }
                    if (move != null) {
                        applyMoveAndAdvance(move)
                        return
                    }
                }
                if (game.board[node] == game.currentPlayer) {
                    val dests = YemutwelveEngine.legalDestinationsFor(game, node).map { it.to }
                    feedback.playSelection(soundEnabled, hapticsEnabled)
                    _uiState.update {
                        it.copy(
                            selectedNode = if (dests.isNotEmpty()) node else null,
                            legalDestinations = dests,
                            statusBanner = if (dests.isEmpty()) "Piece has no open moves" else "Tap an open destination"
                        )
                    }
                } else {
                    _uiState.update { it.copy(selectedNode = null, legalDestinations = emptyList()) }
                }
            }
            YemutwelvePhase.FINISHED -> Unit
        }
    }

    private fun applyMoveAndAdvance(move: YemutwelveMove) {
        val st = _uiState.value
        val next = YemutwelveEngine.applyMove(st.game, move)
        when {
            move is YemutwelveMove.Capture -> feedback.playCapture(soundEnabled, hapticsEnabled)
            next.pendingCapture -> feedback.playMillFormed(soundEnabled, hapticsEnabled)
            move is YemutwelveMove.Place -> feedback.playPiecePlace(soundEnabled, hapticsEnabled)
            else -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
        }
        val caps = if (next.pendingCapture) YemutwelveEngine.getCapturableNodes(next) else emptyList()
        _uiState.update {
            it.copy(
                game = next,
                selectedNode = null,
                legalDestinations = emptyList(),
                capturableNodes = caps,
                undoStack = (it.undoStack + st.game).takeLast(24),
                statusBanner = if (next.pendingCapture) "Mill formed! Remove an enemy stone" else null
            )
        }
        persistOrRecord(next)
        if (next.phase != YemutwelvePhase.FINISHED && st.mode == CollectionPlayMode.VS_AI && next.currentPlayer == PlayerSide.TWO) {
            runAiChain()
        }
    }

    private fun runAiChain() {
        _uiState.update { it.copy(isAiThinking = true, statusBanner = "AI thinking…") }
        viewModelScope.launch {
            while (
                _uiState.value.game.phase != YemutwelvePhase.FINISHED &&
                _uiState.value.game.currentPlayer == PlayerSide.TWO
            ) {
                delay(280L)
                val current = _uiState.value.game
                val diff = _uiState.value.difficulty
                val soften = progressionStore?.let { ps ->
                    ProgressionEngine.computeAdaptiveInsight(ps.snapshotFlow.first()).softenFactor
                } ?: 0f
                val move = withContext(Dispatchers.Default) {
                    YemutwelveAi.chooseMove(current, diff, adaptiveSoftenFactor = soften)
                }
                if (move == null) break
                val next = YemutwelveEngine.applyMove(current, move)
                when {
                    move is YemutwelveMove.Capture -> feedback.playCapture(soundEnabled, hapticsEnabled)
                    next.pendingCapture -> feedback.playMillFormed(soundEnabled, hapticsEnabled)
                    move is YemutwelveMove.Place -> feedback.playPiecePlace(soundEnabled, hapticsEnabled)
                    else -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
                }
                _uiState.update {
                    it.copy(
                        game = next,
                        capturableNodes = if (next.pendingCapture) YemutwelveEngine.getCapturableNodes(next) else emptyList(),
                        statusBanner = if (next.pendingCapture) "AI formed a mill!" else null
                    )
                }
                persistOrRecord(next)
            }
            _uiState.update { it.copy(isAiThinking = false) }
        }
    }

    private fun persistOrRecord(state: YemutwelveState) {
        viewModelScope.launch {
            if (state.phase == YemutwelvePhase.FINISHED) {
                val st = _uiState.value
                val outcome = when {
                    state.isDraw -> MatchOutcome.DRAW
                    state.winner == PlayerSide.ONE -> MatchOutcome.WIN
                    else -> MatchOutcome.LOSS
                }
                feedback.playOutcome(outcome == MatchOutcome.WIN, soundEnabled, hapticsEnabled)
                val duration = ((System.currentTimeMillis() - st.matchStartMs) / 1000L).coerceAtLeast(1L)
                store.saveGameStateJson(GameId.YEMUTWELVE, null)
                store.recordMatch(
                    gameId = GameId.YEMUTWELVE,
                    modeLabel = st.mode.label,
                    difficultyLabel = if (st.mode == CollectionPlayMode.VS_AI) st.difficulty.label else "Local",
                    rulesetLabel = state.rules.label,
                    outcome = outcome,
                    summary = "Captured ${state.p1Captured}–${state.p2Captured} · ${state.moveCount} plies",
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
                        captured = state.p1Captured,
                        isVsAi = st.mode == CollectionPlayMode.VS_AI
                    )
                    ps.recordMatchCompleted(
                        won = outcome == MatchOutcome.WIN,
                        difficulty = aiDiff,
                        captured = state.p1Captured,
                        isVsAi = st.mode == CollectionPlayMode.VS_AI,
                        earnedXp = reward.earnedXp
                    )
                    ps.recordGameExplored(GameId.YEMUTWELVE.id)
                    st.activeStageId?.let { stageId ->
                        val stars = ProgressionEngine.starsForMatch(
                            won = outcome == MatchOutcome.WIN,
                            captured = state.p1Captured,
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
                        store.saveGameStateJson(GameId.YEMUTWELVE, YemutwelveSavedMatch(state, undo).toJson())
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
        val caps = if (prev.pendingCapture) YemutwelveEngine.getCapturableNodes(prev) else emptyList()
        feedback.playButtonTap(soundEnabled, hapticsEnabled)
        _uiState.update {
            it.copy(
                game = prev,
                undoStack = remainingUndo,
                selectedNode = null,
                legalDestinations = emptyList(),
                capturableNodes = caps,
                statusBanner = "Move undone"
            )
        }
        persistScope.launch {
            withContext(NonCancellable) {
                store.saveGameStateJson(GameId.YEMUTWELVE, YemutwelveSavedMatch(prev, remainingUndo.takeLast(12)).toJson())
            }
        }
    }

    fun restart(rules: YemutwelveRules = _uiState.value.game.rules) {
        feedback.playButtonTap(soundEnabled, hapticsEnabled)
        _uiState.update {
            it.copy(
                game = YemutwelveEngine.newGame(rules),
                selectedNode = null,
                legalDestinations = emptyList(),
                capturableNodes = emptyList(),
                undoStack = emptyList(),
                isAiThinking = false,
                statusBanner = null,
                lastMatchReward = null,
                matchStartMs = System.currentTimeMillis()
            )
        }
        viewModelScope.launch { store.saveGameStateJson(GameId.YEMUTWELVE, null) }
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

    fun setDifficulty(difficulty: CollectionDifficulty) = _uiState.update { it.copy(difficulty = difficulty) }
    fun applyRules(rules: YemutwelveRules) {
        _uiState.update { it.copy(showSettingsDialog = false) }
        restart(rules)
    }
    fun dismissTutorial() {
        _uiState.update { it.copy(showTutorial = false) }
        viewModelScope.launch { store.markTutorialCompleted(GameId.YEMUTWELVE) }
    }
    fun setRulesVisible(v: Boolean) = _uiState.update { it.copy(showRulesDialog = v) }
    fun setSettingsVisible(v: Boolean) = _uiState.update { it.copy(showSettingsDialog = v) }
    fun setHistoryVisible(v: Boolean) = _uiState.update { it.copy(showHistoryDialog = v) }
}
