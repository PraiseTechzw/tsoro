package com.example.games.draft.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.CollectionFeedback
import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPlayMode
import com.example.core.models.GameId
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.core.persistence.CollectionStore
import com.example.games.draft.ai.DraftAi
import com.example.games.draft.engine.DraftEngine
import com.example.games.draft.engine.DraftMove
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftRules
import com.example.games.draft.engine.DraftSavedMatch
import com.example.games.draft.engine.DraftSquare
import com.example.games.draft.engine.DraftState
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

data class DraftUiState(
    val game: DraftState = DraftEngine.newGame(),
    val mode: CollectionPlayMode = CollectionPlayMode.VS_AI,
    val difficulty: CollectionDifficulty = CollectionDifficulty.INTERMEDIATE,
    val selectedSquare: DraftSquare? = null,
    val legalMovesForSelected: List<DraftMove> = emptyList(),
    val movableOrigins: Set<DraftSquare> = emptySet(),
    val hintMove: DraftMove? = null,
    val undoStack: List<DraftState> = emptyList(),
    val isAiThinking: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showHouseRulesScreen: Boolean = false,
    val showHistoryDialog: Boolean = false,
    val showTutorial: Boolean = false,
    val statusBanner: String? = null,
    val matchStartMs: Long = System.currentTimeMillis(),
    val lastMatchReward: MatchRewardSummary? = null,
    val activeStageId: String? = null,
    val activeStageTitle: String? = null
)

class DraftViewModel(
    private val store: CollectionStore,
    private val feedback: CollectionFeedback,
    private val progressionStore: ProgressionStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(DraftUiState())
    val uiState: StateFlow<DraftUiState> = _uiState.asStateFlow()

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    init {
        viewModelScope.launch {
            val snap = store.snapshotFlow.first()
            val rawSave = snap.savedStates[GameId.DRAFT.id]
            val savedWrapper = rawSave?.let { DraftSavedMatch.fromJson(it) }
            val saved = savedWrapper?.state
            if (saved != null && saved.phase == DraftPhase.PLAYING) {
                _uiState.update { it.copy(undoStack = savedWrapper.undoStack.takeLast(12)) }
                refreshSelectionHints(saved, banner = "Resumed saved match")
                if (_uiState.value.mode == CollectionPlayMode.VS_AI && saved.currentPlayer == PlayerSide.TWO) {
                    runAiChain()
                }
            } else {
                if (rawSave != null) {
                    store.saveGameStateJson(GameId.DRAFT, null)
                }
                refreshSelectionHints(
                    DraftEngine.newGame(),
                    banner = if (rawSave != null && saved == null) "Corrupted save cleared — started fresh" else null
                )
                if (GameId.DRAFT.id !in snap.completedTutorials) {
                    _uiState.update { it.copy(showTutorial = true) }
                }
            }
            store.markGameOpened(GameId.DRAFT)
        }
    }

    fun persistCurrentMatch() {
        val st = _uiState.value
        val game = st.game
        val undo = st.undoStack.takeLast(12)
        persistScope.launch {
            withContext(NonCancellable) {
                if (game.phase == DraftPhase.PLAYING && game.moveCount > 0) {
                    store.saveGameStateJson(GameId.DRAFT, DraftSavedMatch(game, undo).toJson())
                } else if (game.phase == DraftPhase.FINISHED) {
                    store.saveGameStateJson(GameId.DRAFT, null)
                }
            }
        }
    }

    override fun onCleared() {
        persistCurrentMatch()
        super.onCleared()
    }

    private fun refreshSelectionHints(game: DraftState, banner: String? = null) {
        val legal = DraftEngine.getLegalMoves(game)
        val origins = legal.map { it.from }.toSet()
        val locked = game.lockedJumpSquare
        _uiState.update {
            it.copy(
                game = game,
                movableOrigins = origins,
                selectedSquare = locked,
                legalMovesForSelected = if (locked != null) legal.filter { m -> m.from == locked } else emptyList(),
                hintMove = null,
                statusBanner = banner ?: when {
                    game.pendingBlow != null && game.pendingBlow.penaltyBy == game.currentPlayer ->
                        "Kufuridza! Blow ${game.pendingBlow.offendingSquare.notation}?"
                    locked != null -> "Continue jumping!"
                    legal.any { m -> m.isCapture } && game.rules.mandatoryCaptures && !game.rules.blowRuleEnabled ->
                        "Capture required!"
                    else -> null
                }
            )
        }
    }

    fun onSquareTapped(square: DraftSquare) {
        val st = _uiState.value
        val game = st.game
        if (st.isAiThinking || game.phase == DraftPhase.FINISHED) return
        if (st.mode == CollectionPlayMode.VS_AI && game.currentPlayer != PlayerSide.ONE) return

        // Interactive Kufuridza: tapping the offending piece removes it immediately!
        val blow = game.pendingBlow
        if (blow != null && blow.penaltyBy == game.currentPlayer && square == blow.offendingSquare) {
            applyBlowPenalty()
            return
        }

        val currentSel = st.selectedSquare
        if (currentSel != null) {
            val chosen = st.legalMovesForSelected.firstOrNull { it.to == square }
            if (chosen != null) {
                executeMove(chosen)
                return
            }
        }

        // Touch-move enforcement: if enabled and a movable piece is already selected, lock selection
        if (game.rules.touchMoveEnabled && st.selectedSquare != null && st.legalMovesForSelected.isNotEmpty()) {
            feedback.playInvalidMove(soundEnabled, hapticsEnabled)
            _uiState.update { it.copy(statusBanner = "Touch-move ON: finish moving selected piece") }
            return
        }

        val piece = game.pieceAt(square)
        if (piece != null && piece.owner == game.currentPlayer) {
            if (game.lockedJumpSquare != null && square != game.lockedJumpSquare) {
                feedback.playInvalidMove(soundEnabled, hapticsEnabled)
                return
            }
            val moves = DraftEngine.legalMovesFrom(game, square)
            if (moves.isNotEmpty()) {
                feedback.playSelection(soundEnabled, hapticsEnabled)
                _uiState.update {
                    it.copy(
                        selectedSquare = square,
                        legalMovesForSelected = moves
                    )
                }
            } else {
                feedback.playInvalidMove(soundEnabled, hapticsEnabled)
                _uiState.update {
                    it.copy(
                        statusBanner = if (game.rules.mandatoryCaptures && !game.rules.blowRuleEnabled) {
                            "A capture move is required elsewhere"
                        } else {
                            "No legal moves for that piece"
                        }
                    )
                }
            }
        } else {
            if (!game.rules.touchMoveEnabled && game.lockedJumpSquare == null) {
                _uiState.update { it.copy(selectedSquare = null, legalMovesForSelected = emptyList()) }
            }
        }
    }

    fun applyBlowPenalty() {
        val st = _uiState.value
        val next = DraftEngine.applyBlowPenalty(st.game)
        feedback.playCapture(soundEnabled, hapticsEnabled)
        _uiState.update { it.copy(undoStack = (it.undoStack + st.game).takeLast(24)) }
        refreshSelectionHints(next, banner = "Piece blown (Kufuridza)!")
        persistOrRecord(next)
    }

    fun ignoreBlowPenalty() {
        val next = DraftEngine.dismissBlowPenalty(_uiState.value.game)
        refreshSelectionHints(next)
    }

    fun requestPracticeHint() {
        val st = _uiState.value
        if (st.game.phase == DraftPhase.FINISHED || st.isAiThinking) return
        viewModelScope.launch {
            val hint = withContext(Dispatchers.Default) {
                DraftAi.chooseMove(st.game, CollectionDifficulty.EXPERT)
            }
            if (hint != null) {
                _uiState.update {
                    it.copy(
                        hintMove = hint,
                        selectedSquare = hint.from,
                        legalMovesForSelected = DraftEngine.legalMovesFrom(it.game, hint.from),
                        statusBanner = "Hint: ${hint.from.notation} → ${hint.to.notation}"
                    )
                }
            }
        }
    }

    private fun executeMove(move: DraftMove) {
        val st = _uiState.value
        val next = DraftEngine.applyMove(st.game, move)
        when {
            move.promotes -> feedback.playKingPromotion(soundEnabled, hapticsEnabled)
            move.isCapture -> feedback.playCapture(soundEnabled, hapticsEnabled)
            else -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
        }
        _uiState.update { it.copy(undoStack = (it.undoStack + st.game).takeLast(30)) }
        val banner = when {
            move.promotes && next.lockedJumpSquare != null -> "Crowned & continuing jump!"
            move.promotes -> "Promoted to King!"
            next.lockedJumpSquare != null -> "Double jump available!"
            else -> null
        }
        refreshSelectionHints(next, banner = banner)
        persistOrRecord(next)

        if (next.phase == DraftPhase.PLAYING &&
            st.mode == CollectionPlayMode.VS_AI &&
            next.currentPlayer == PlayerSide.TWO
        ) {
            runAiChain()
        }
    }

    private fun runAiChain() {
        _uiState.update { it.copy(isAiThinking = true, statusBanner = "AI thinking…") }
        viewModelScope.launch {
            // If player triggered Kufuridza penalty, AI claims it automatically!
            if (_uiState.value.game.pendingBlow?.penaltyBy == PlayerSide.TWO) {
                delay(320L)
                val blown = DraftEngine.applyBlowPenalty(_uiState.value.game)
                feedback.playCapture(soundEnabled, hapticsEnabled)
                refreshSelectionHints(blown, banner = "AI blew your missed capture piece!")
                persistOrRecord(blown)
            }

            while (
                _uiState.value.game.phase == DraftPhase.PLAYING &&
                _uiState.value.game.currentPlayer == PlayerSide.TWO
            ) {
                delay(320L)
                val current = _uiState.value.game
                val diff = _uiState.value.difficulty
                val soften = progressionStore?.let { ps ->
                    ProgressionEngine.computeAdaptiveInsight(ps.snapshotFlow.first()).softenFactor
                } ?: 0f
                val move = withContext(Dispatchers.Default) {
                    DraftAi.chooseMove(current, diff, adaptiveSoftenFactor = soften)
                }
                if (move == null) break
                val next = DraftEngine.applyMove(current, move)
                when {
                    move.promotes -> feedback.playKingPromotion(soundEnabled, hapticsEnabled)
                    move.isCapture -> feedback.playCapture(soundEnabled, hapticsEnabled)
                    else -> feedback.playPieceSlide(soundEnabled, hapticsEnabled)
                }
                refreshSelectionHints(next)
                persistOrRecord(next)
            }
            _uiState.update { it.copy(isAiThinking = false) }
        }
    }

    private fun persistOrRecord(state: DraftState) {
        viewModelScope.launch {
            if (state.phase == DraftPhase.FINISHED) {
                val st = _uiState.value
                val outcome = when {
                    state.isDraw -> MatchOutcome.DRAW
                    state.winner == PlayerSide.ONE -> MatchOutcome.WIN
                    else -> MatchOutcome.LOSS
                }
                feedback.playOutcome(outcome == MatchOutcome.WIN, soundEnabled, hapticsEnabled)
                val duration = ((System.currentTimeMillis() - st.matchStartMs) / 1000L).coerceAtLeast(1L)
                store.saveGameStateJson(GameId.DRAFT, null)
                store.recordMatch(
                    gameId = GameId.DRAFT,
                    modeLabel = st.mode.label,
                    difficultyLabel = if (st.mode == CollectionPlayMode.VS_AI) st.difficulty.label else "Local",
                    rulesetLabel = state.rules.summaryLabel,
                    outcome = outcome,
                    summary = "Captured ${state.p1Captured}–${state.p2Captured} · ${state.moveCount} moves",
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
                    ps.recordGameExplored(GameId.DRAFT.id)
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
                        store.saveGameStateJson(GameId.DRAFT, DraftSavedMatch(state, undo).toJson())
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
        _uiState.update { it.copy(undoStack = remainingUndo) }
        refreshSelectionHints(prev, banner = "Move undone")
        persistScope.launch {
            withContext(NonCancellable) {
                store.saveGameStateJson(GameId.DRAFT, DraftSavedMatch(prev, remainingUndo.takeLast(12)).toJson())
            }
        }
    }

    fun restart(rules: DraftRules = _uiState.value.game.rules) {
        feedback.playButtonTap(soundEnabled, hapticsEnabled)
        val fresh = DraftEngine.newGame(rules)
        _uiState.update {
            it.copy(
                undoStack = emptyList(),
                isAiThinking = false,
                showHouseRulesScreen = false,
                lastMatchReward = null,
                matchStartMs = System.currentTimeMillis()
            )
        }
        refreshSelectionHints(fresh)
        viewModelScope.launch { store.saveGameStateJson(GameId.DRAFT, null) }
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
    fun setRulesDialogVisible(v: Boolean) = _uiState.update { it.copy(showRulesDialog = v) }
    fun setHouseRulesScreenVisible(v: Boolean) = _uiState.update { it.copy(showHouseRulesScreen = v) }
    fun setHistoryVisible(v: Boolean) = _uiState.update { it.copy(showHistoryDialog = v) }
    fun dismissTutorial() {
        _uiState.update { it.copy(showTutorial = false) }
        viewModelScope.launch { store.markTutorialCompleted(GameId.DRAFT) }
    }
}
