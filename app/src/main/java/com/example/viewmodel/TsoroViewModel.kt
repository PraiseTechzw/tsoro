package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TsoroPreferences
import com.example.data.UserPrefsSnapshot
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.engine.GameRules
import com.example.engine.MovePreview
import com.example.engine.Player
import com.example.engine.SowingStep
import com.example.engine.StoneSkin
import com.example.engine.TsoroAi
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.engine.TsoroSavedMatch
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftSavedMatch
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuSavedMatch
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveSavedMatch
import com.example.core.audio.CollectionFeedback
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameId
import com.example.core.models.MatchOutcome
import com.example.core.persistence.CollectionStore
import com.example.feedback.TsoroFeedback
import com.example.progression.CampaignStage
import com.example.progression.MatchRewardSummary
import com.example.progression.ProgressionEngine
import com.example.progression.ProgressionSnapshot
import com.example.progression.ProgressionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    WELCOME,
    ONBOARDING_CAROUSEL,
    ONBOARDING_PLAYABLE,
    ONBOARDING_SETUP,
    COLLECTION_HUB,
    MENU,
    GUIDE,
    ONLINE_HUB,
    ONLINE_MATCH,
    GAME,
    YEMATATU,
    YEMUTWELVE,
    DRAFT,
    PROFILE,
    PROFILE_ONBOARDING,
    AUTH_MODAL
}

sealed interface RewardedPrompt {
    data object UndoMove : RewardedPrompt
    data class UnlockSkin(val skin: StoneSkin) : RewardedPrompt
    data class UnlockDifficulty(val difficulty: AiDifficulty) : RewardedPrompt
    data class UnlockStage(val stageId: String, val stageTitle: String) : RewardedPrompt
    data object UnlockFeastRule : RewardedPrompt
    data object BonusXp : RewardedPrompt
    data object DoubleDailyBonus : RewardedPrompt
    data class DoubleQuestXp(val questId: String, val rewardXp: Int, val title: String) : RewardedPrompt
    data object DoubleMatchXp : RewardedPrompt
}

data class FlyingPebbleArc(
    val id: Long,
    val fromPlayer: Player,
    val fromPitIdx: Int,
    val toPlayer: Player,
    val toPitIdx: Int,
    val durationMs: Int,
    val isCapture: Boolean = false
)

data class AnimationHighlights(
    val activePlayer: Player? = null,
    val activeSourcePitIdx: Int? = null,
    val activeDropPitIdx: Int? = null,
    val capturedFlashPits: Set<Int> = emptySet(),
    val stonesInHand: Int = 0,
    val cascadeLevel: Int = 0,
    val flyingArc: FlyingPebbleArc? = null,
    val captureBurstCount: Int = 0,
    val captureBurstPlayer: Player? = null,
    val captureBurstSeq: Long = 0L
)

data class TsoroUiState(
    val isLoaded: Boolean = false,
    val screen: AppScreen = AppScreen.WELCOME,
    val prefs: UserPrefsSnapshot = UserPrefsSnapshot(),
    val gameMode: GameMode = GameMode.VS_AI,
    val aiDifficulty: AiDifficulty = AiDifficulty.TACTICAL,
    val board: TsoroBoardState = TsoroEngine.createInitialState(),
    val undoStack: List<TsoroBoardState> = emptyList(),
    val isAnimating: Boolean = false,
    val isAiThinking: Boolean = false,
    val highlights: AnimationHighlights = AnimationHighlights(),
    val movePreview: MovePreview? = null,
    val statusBanner: String? = null,
    val tourStep: Int? = null,
    val showCustomRulesModal: Boolean = false,
    val showSkinsModal: Boolean = false,
    val showHowToPlayModal: Boolean = false,
    val showPremiumPaywall: Boolean = false,
    val rewardedPrompt: RewardedPrompt? = null,
    val lastMatchReward: MatchRewardSummary? = null,
    val progressionMessage: String? = null,
    val guideGameFocus: GameId? = null,
    val tourGameFocus: GameId? = null,
    val activeStageId: String? = null,
    val requestedHubTabIndex: Int? = null,
    val requestedHubTabTick: Long = 0L,
    // 4-pit interactive onboarding state
    val tutorialTopStones: List<Int> = listOf(0, 4),
    val tutorialBottomStones: List<Int> = listOf(1, 0),
    val tutorialCaptured: Int = 0,
    val tutorialDone: Boolean = false
)

class TsoroViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = TsoroPreferences(application)
    val feedback = TsoroFeedback(application)
    val collectionStore = CollectionStore(application)
    val collectionFeedback = CollectionFeedback(feedback)
    val progressionStore = ProgressionStore(application)

    private val _collectionState = MutableStateFlow(CollectionPreferencesSnapshot())
    val collectionState: StateFlow<CollectionPreferencesSnapshot> = _collectionState.asStateFlow()

    private val _progressionState = MutableStateFlow(ProgressionSnapshot())
    val progressionState: StateFlow<ProgressionSnapshot> = _progressionState.asStateFlow()

    private val _uiState = MutableStateFlow(TsoroUiState())
    val uiState: StateFlow<TsoroUiState> = _uiState.asStateFlow()

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var animationJob: Job? = null
    private var hasInitializedRoute = false
    private var hasSanitizedSaves = false
    private var arcSequence = 0L
    private var matchStartedAtMs: Long = System.currentTimeMillis()
    private var matchElapsedOffsetSeconds: Long = 0L
    private var lastStableBoard: TsoroBoardState = TsoroEngine.createInitialState()

    init {
        viewModelScope.launch {
            preferences.prefsFlow.collect { snapshot ->
                _uiState.update { current ->
                    val nextScreen = if (!hasInitializedRoute) {
                        hasInitializedRoute = true
                        if (snapshot.onboardingCompleted) AppScreen.COLLECTION_HUB else AppScreen.WELCOME
                    } else {
                        current.screen
                    }
                    current.copy(
                        isLoaded = true,
                        screen = nextScreen,
                        prefs = snapshot
                    )
                }
            }
        }
        viewModelScope.launch {
            collectionStore.snapshotFlow.collect { snap ->
                if (!hasSanitizedSaves) {
                    hasSanitizedSaves = true
                    sanitizeSavedMatches(snap.savedStates)
                }
                _collectionState.value = snap
            }
        }
        viewModelScope.launch {
            progressionStore.snapshotFlow.collect { prog ->
                _progressionState.value = prog
            }
        }
    }

    private fun sanitizeSavedMatches(savedStates: Map<String, String>) {
        viewModelScope.launch {
            savedStates[GameId.TSORO_FOUR_ROW.id]?.let { raw ->
                val parsed = TsoroSavedMatch.fromJson(raw)
                if (parsed == null || parsed.board.isGameOver) {
                    collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, null)
                }
            }
            savedStates[GameId.DRAFT.id]?.let { raw ->
                val parsed = DraftSavedMatch.fromJson(raw)?.state
                if (parsed == null || parsed.phase == DraftPhase.FINISHED) {
                    collectionStore.saveGameStateJson(GameId.DRAFT, null)
                }
            }
            savedStates[GameId.YEMATATU.id]?.let { raw ->
                val parsed = YematatuSavedMatch.fromJson(raw)?.state
                if (parsed == null || parsed.phase == YematatuPhase.FINISHED) {
                    collectionStore.saveGameStateJson(GameId.YEMATATU, null)
                }
            }
            savedStates[GameId.YEMUTWELVE.id]?.let { raw ->
                val parsed = YemutwelveSavedMatch.fromJson(raw)?.state
                if (parsed == null || parsed.phase == YemutwelvePhase.FINISHED) {
                    collectionStore.saveGameStateJson(GameId.YEMUTWELVE, null)
                }
            }
        }
    }

    private fun currentElapsedSeconds(): Long {
        val sessionSeconds = ((System.currentTimeMillis() - matchStartedAtMs) / 1000L).coerceAtLeast(0L)
        return (matchElapsedOffsetSeconds + sessionSeconds).coerceAtLeast(1L)
    }

    /**
     * Persists the latest stable Tsoro 4-Row match state (never a mid-animation frame).
     * Uses an independent IO scope + NonCancellable so writes finish during ON_STOP / onCleared.
     */
    fun persistCurrentMatch(overrideBoard: TsoroBoardState? = null) {
        val state = _uiState.value
        val boardToSave = overrideBoard ?: if (state.isAnimating) lastStableBoard else state.board
        if (boardToSave.isGameOver) {
            persistScope.launch {
                withContext(NonCancellable) {
                    collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, null)
                }
            }
            return
        }
        if (boardToSave.moveCount <= 0) return
        if (overrideBoard == null && state.screen != AppScreen.GAME) return
        val payload = TsoroSavedMatch(
            board = boardToSave,
            gameMode = state.gameMode,
            aiDifficulty = state.aiDifficulty,
            activeStageId = state.activeStageId,
            elapsedSeconds = currentElapsedSeconds(),
            undoStack = state.undoStack.takeLast(12)
        ).toJson()
        persistScope.launch {
            withContext(NonCancellable) {
                collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, payload)
            }
        }
    }

    /**
     * Attempts to restore an unfinished Tsoro 4-Row match from persistent storage.
     * Clears corrupted or finished saves gracefully without crashing.
     */
    fun resumeSavedTsoroMatch(): Boolean {
        val raw = _collectionState.value.savedStates[GameId.TSORO_FOUR_ROW.id]
        if (raw.isNullOrBlank()) {
            openGameFromHub(GameId.TSORO_FOUR_ROW)
            return false
        }
        val saved = TsoroSavedMatch.fromJson(raw)
        if (saved == null || saved.board.isGameOver) {
            viewModelScope.launch { collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, null) }
            _uiState.update {
                it.copy(
                    screen = AppScreen.MENU,
                    progressionMessage = "Previous saved match could not be restored"
                )
            }
            return false
        }

        animationJob?.cancel()
        matchStartedAtMs = System.currentTimeMillis()
        matchElapsedOffsetSeconds = saved.elapsedSeconds
        lastStableBoard = saved.board

        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                gameMode = saved.gameMode,
                aiDifficulty = saved.aiDifficulty,
                board = saved.board,
                undoStack = saved.undoStack,
                activeStageId = saved.activeStageId,
                isAnimating = false,
                isAiThinking = false,
                highlights = AnimationHighlights(),
                movePreview = null,
                statusBanner = "Resumed saved match",
                lastMatchReward = null,
                tourStep = null
            )
        }
        viewModelScope.launch {
            collectionStore.markGameOpened(GameId.TSORO_FOUR_ROW)
            progressionStore.recordGameExplored(GameId.TSORO_FOUR_ROW.id)
        }
        if (saved.gameMode == GameMode.VS_AI && saved.board.currentTurn == Player.TOP) {
            animationJob = viewModelScope.launch {
                triggerAiTurn(saved.board)
            }
        }
        return true
    }

    override fun onCleared() {
        persistCurrentMatch()
        super.onCleared()
        feedback.release()
    }

    // --- Onboarding ---

    fun completeOnboardingTap() {
        val state = _uiState.value
        if (state.tutorialDone) return

        viewModelScope.launch {
            feedback.playPickup(state.prefs.soundEnabled, state.prefs.hapticsEnabled)
            _uiState.update {
                it.copy(tutorialBottomStones = listOf(0, 0))
            }
            delay(170L)
            feedback.playDrop(state.prefs.soundEnabled, state.prefs.hapticsEnabled)
            _uiState.update {
                it.copy(tutorialBottomStones = listOf(0, 1))
            }
            delay(180L)
            feedback.playCapture(state.prefs.soundEnabled, state.prefs.hapticsEnabled)
            _uiState.update {
                it.copy(
                    tutorialTopStones = listOf(0, 0),
                    tutorialCaptured = 4,
                    tutorialDone = true
                )
            }
            preferences.setOnboardingCompleted()
            delay(650L)
            _uiState.update { it.copy(screen = AppScreen.COLLECTION_HUB) }
        }
    }

    // --- Welcome, Onboarding Carousel, Tutorial & Guided Tour ---

    fun openWelcome() {
        feedback.playButtonTap(_uiState.value.prefs.soundEnabled, _uiState.value.prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.WELCOME) }
    }

    fun openOnboardingCarousel() {
        feedback.playButtonTap(_uiState.value.prefs.soundEnabled, _uiState.value.prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.ONBOARDING_CAROUSEL, tourGameFocus = null) }
    }

    fun openTourForGame(gameId: GameId) {
        feedback.playButtonTap(_uiState.value.prefs.soundEnabled, _uiState.value.prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.ONBOARDING_CAROUSEL, tourGameFocus = gameId) }
    }

    fun openOnboardingSetup() {
        feedback.playButtonTap(_uiState.value.prefs.soundEnabled, _uiState.value.prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.ONBOARDING_SETUP) }
    }

    fun completeOnboardingSetup(playerName: String, difficulty: AiDifficulty, launchGame: GameId?) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        val cleanName = playerName.trim()
        viewModelScope.launch {
            if (cleanName.isNotEmpty()) {
                collectionStore.setPlayerName(cleanName)
            }
            preferences.setOnboardingCompleted()
        }
        _uiState.update { it.copy(aiDifficulty = difficulty) }
        if (launchGame != null) {
            openGameFromHub(launchGame)
        } else {
            _uiState.update { it.copy(screen = AppScreen.COLLECTION_HUB) }
        }
    }

    fun completeOnboardingAndOpenGame(gameId: GameId) {
        viewModelScope.launch { preferences.setOnboardingCompleted() }
        openGameFromHub(gameId)
    }

    fun openInteractiveTutorial() {
        feedback.playButtonTap(_uiState.value.prefs.soundEnabled, _uiState.value.prefs.hapticsEnabled)
        _uiState.update {
            it.copy(
                screen = AppScreen.ONBOARDING_PLAYABLE,
                tutorialTopStones = listOf(0, 4),
                tutorialBottomStones = listOf(1, 0),
                tutorialCaptured = 0,
                tutorialDone = false
            )
        }
    }

    fun openCollectionHub(tabIndex: Int? = null) {
        if (_uiState.value.screen == AppScreen.GAME) {
            persistCurrentMatch()
        }
        animationJob?.cancel()
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update {
            it.copy(
                screen = AppScreen.COLLECTION_HUB,
                isAnimating = false,
                isAiThinking = false,
                highlights = AnimationHighlights(),
                movePreview = null,
                tourStep = null,
                requestedHubTabIndex = tabIndex ?: it.requestedHubTabIndex,
                requestedHubTabTick = if (tabIndex != null) it.requestedHubTabTick + 1L else it.requestedHubTabTick
            )
        }
    }

    fun openCollectionHubToQuests() {
        openCollectionHub(tabIndex = 1)
    }

    fun openGameFromHub(gameId: GameId) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        viewModelScope.launch {
            collectionStore.markGameOpened(gameId)
            progressionStore.recordGameExplored(gameId.id)
        }
        val next = when (gameId) {
            GameId.TSORO_FOUR_ROW -> AppScreen.MENU
            GameId.YEMATATU -> AppScreen.YEMATATU
            GameId.YEMUTWELVE -> AppScreen.YEMUTWELVE
            GameId.DRAFT -> AppScreen.DRAFT
        }
        _uiState.update { it.copy(screen = next) }
    }

    fun savePlayerName(name: String) {
        viewModelScope.launch { collectionStore.setPlayerName(name) }
    }

    fun resetGameStats(gameId: GameId) {
        viewModelScope.launch { collectionStore.clearStatsForGame(gameId) }
    }

    fun resetAllStats() {
        viewModelScope.launch { collectionStore.clearAllStats() }
    }

    fun skipOnboardingToMenu() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        viewModelScope.launch {
            preferences.setOnboardingCompleted()
            _uiState.update { it.copy(screen = AppScreen.COLLECTION_HUB) }
        }
    }

    fun openGuide(focusGame: GameId? = null) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.GUIDE, guideGameFocus = focusGame) }
    }

    fun openOnlineHub() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.ONLINE_HUB) }
    }

    fun openOnlineMatch() {
        _uiState.update { it.copy(screen = AppScreen.ONLINE_MATCH) }
    }

    fun openProfileScreen() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.PROFILE) }
    }

    fun openProfileOnboarding() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.PROFILE_ONBOARDING) }
    }

    fun openAuthModal() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(screen = AppScreen.AUTH_MODAL) }
    }

    fun advanceTour() {
        val current = _uiState.value.tourStep ?: return
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        if (current >= 2) {
            _uiState.update { it.copy(tourStep = null) }
            viewModelScope.launch { preferences.setTourCompleted() }
        } else {
            _uiState.update { it.copy(tourStep = current + 1) }
        }
    }

    fun previousTourStep() {
        val current = _uiState.value.tourStep ?: return
        if (current <= 0) return
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(tourStep = current - 1) }
    }

    fun skipTour() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(tourStep = null) }
        viewModelScope.launch { preferences.setTourCompleted() }
    }

    fun launchGuidedMatch() {
        startGame(GameMode.VS_AI, AiDifficulty.CASUAL, forceTour = true)
    }

    fun startGame(
        mode: GameMode,
        difficulty: AiDifficulty = _uiState.value.aiDifficulty,
        forceTour: Boolean = false,
        stageId: String? = null
    ) {
        animationJob?.cancel()
        matchStartedAtMs = System.currentTimeMillis()
        matchElapsedOffsetSeconds = 0L
        val prefs = _uiState.value.prefs
        val freshBoard = TsoroEngine.createInitialState(rules = prefs.rules, startingPlayer = Player.BOTTOM)
        lastStableBoard = freshBoard
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        val shouldShowTour = forceTour || (!prefs.tourCompleted && mode == GameMode.VS_AI && stageId == null)
        viewModelScope.launch { collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, null) }
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                gameMode = mode,
                aiDifficulty = difficulty,
                board = freshBoard,
                undoStack = emptyList(),
                isAnimating = false,
                isAiThinking = false,
                highlights = AnimationHighlights(),
                movePreview = null,
                statusBanner = null,
                lastMatchReward = null,
                activeStageId = stageId,
                tourStep = if (shouldShowTour) 0 else null
            )
        }
    }

    fun startTsoroStage(stageId: String, difficulty: AiDifficulty) {
        startGame(mode = GameMode.VS_AI, difficulty = difficulty, forceTour = false, stageId = stageId)
    }

    fun rematch() {
        startGame(_uiState.value.gameMode, _uiState.value.aiDifficulty, forceTour = false)
    }

    fun returnToMenu() {
        if (_uiState.value.screen == AppScreen.GAME) {
            persistCurrentMatch()
        }
        animationJob?.cancel()
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                isAnimating = false,
                isAiThinking = false,
                highlights = AnimationHighlights(),
                movePreview = null,
                tourStep = null
            )
        }
    }

    // --- Settings & Preferences ---

    fun toggleDarkStoneMode() {
        val prefs = _uiState.value.prefs
        val next = !prefs.darkStoneMode
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        viewModelScope.launch { preferences.setDarkStoneMode(next) }
    }

    fun toggleSound() {
        val prefs = _uiState.value.prefs
        val next = !prefs.soundEnabled
        feedback.playButtonTap(next, prefs.hapticsEnabled)
        viewModelScope.launch { preferences.setSoundEnabled(next) }
    }

    fun toggleHaptics() {
        val prefs = _uiState.value.prefs
        val next = !prefs.hapticsEnabled
        feedback.playButtonTap(prefs.soundEnabled, next)
        viewModelScope.launch { preferences.setHapticsEnabled(next) }
    }

    fun setCustomRulesModalVisible(visible: Boolean) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(showCustomRulesModal = visible) }
    }

    fun applyCustomRules(rules: GameRules) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        viewModelScope.launch {
            preferences.saveCustomRules(rules)
            _uiState.update { it.copy(showCustomRulesModal = false) }
        }
    }

    fun setSkinsModalVisible(visible: Boolean) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(showSkinsModal = visible) }
    }

    fun setHowToPlayVisible(visible: Boolean) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(showHowToPlayModal = visible) }
    }

    fun onSkinSelected(skin: StoneSkin) {
        val prefs = _uiState.value.prefs
        val prog = _progressionState.value
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        val status = ProgressionEngine.skinUnlockStatus(skin, prefs.unlockedSkins, prog)
        if (status.unlocked) {
            viewModelScope.launch { preferences.selectOrUnlockSkin(skin) }
        } else {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.UnlockSkin(skin)) }
        }
    }

    fun requestUnlockDifficulty(difficulty: AiDifficulty) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.UnlockDifficulty(difficulty)) }
    }

    fun requestUnlockStageAd(stage: CampaignStage) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.UnlockStage(stage.id, stage.title)) }
    }

    fun requestUnlockFeastRule() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.UnlockFeastRule) }
    }

    fun requestBonusXpAd() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.BonusXp) }
    }

    fun requestDoubleDailyBonusAd() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        if (_progressionState.value.isPremium) {
            claimDailyBonus(doubled = true)
        } else {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.DoubleDailyBonus) }
        }
    }

    fun requestDoubleQuestXpAd(questId: String, rewardXp: Int, title: String) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        if (_progressionState.value.isPremium) {
            claimDailyQuest(questId, rewardXp, doubled = true)
        } else {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.DoubleQuestXp(questId, rewardXp, title)) }
        }
    }

    fun requestDoubleMatchXpAd() {
        val reward = _uiState.value.lastMatchReward ?: return
        if (reward.doubleXpClaimed) return
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        if (_progressionState.value.isPremium) {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.DoubleMatchXp) }
            confirmRewardedPrompt()
        } else {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.DoubleMatchXp) }
        }
    }

    fun claimDailyBonus(doubled: Boolean = false) {
        val prefs = _uiState.value.prefs
        viewModelScope.launch {
            val xp = progressionStore.claimDailyBonus(doubled = doubled)
            if (xp > 0) {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                _uiState.update { it.copy(progressionMessage = "+$xp XP Daily Streak Bonus!") }
            }
        }
    }

    fun claimDailyQuest(questId: String, rewardXp: Int, doubled: Boolean = false) {
        val prefs = _uiState.value.prefs
        viewModelScope.launch {
            val granted = progressionStore.claimDailyQuest(questId, rewardXp, doubled = doubled)
            if (granted > 0) {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                _uiState.update { it.copy(progressionMessage = "+$granted XP Quest Complete!") }
            }
        }
    }

    fun claimWeeklyChallenge(challengeId: String) {
        val prefs = _uiState.value.prefs
        viewModelScope.launch {
            val granted = progressionStore.claimWeeklyChallenge(challengeId)
            if (granted > 0) {
                feedback.playLevelUp(prefs.soundEnabled, prefs.hapticsEnabled)
                _uiState.update { it.copy(progressionMessage = "+$granted XP Weekly Challenge Complete!") }
            }
        }
    }

    fun claimAchievement(achievementId: String) {
        val prefs = _uiState.value.prefs
        viewModelScope.launch {
            val granted = progressionStore.claimAchievement(achievementId)
            if (granted > 0) {
                feedback.playLevelUp(prefs.soundEnabled, prefs.hapticsEnabled)
                _uiState.update { it.copy(progressionMessage = "+$granted XP Achievement Claimed!") }
            }
        }
    }

    fun toggleAdaptiveAi() {
        val next = !_progressionState.value.adaptiveAiEnabled
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        viewModelScope.launch { progressionStore.setAdaptiveAiEnabled(next) }
    }

    fun solveDailyPuzzle(rewardXp: Int, doubled: Boolean) {
        val prefs = _uiState.value.prefs
        viewModelScope.launch {
            val granted = progressionStore.markDailyPuzzleSolved(rewardXp = rewardXp, doubled = doubled)
            if (granted > 0) {
                feedback.playPuzzleSolved(prefs.soundEnabled, prefs.hapticsEnabled)
                _uiState.update { it.copy(progressionMessage = "+$granted XP Daily Puzzle Solved!") }
            }
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            progressionStore.setReminderEnabled(enabled)
        }
    }

    fun clearProgressionMessage() {
        _uiState.update { it.copy(progressionMessage = null) }
    }

    fun setPremiumPaywallVisible(visible: Boolean) {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(showPremiumPaywall = visible) }
    }

    /**
     * Strictly driven by verified Google Play Billing subscription status.
     */
    fun setPremiumActive(active: Boolean) {
        viewModelScope.launch {
            progressionStore.setPremiumActive(active)
            preferences.setAdsRemoved(active)
            if (active) {
                _uiState.update { it.copy(showPremiumPaywall = false) }
            }
        }
    }

    fun dismissRewardedPrompt() {
        val prefs = _uiState.value.prefs
        feedback.playButtonTap(prefs.soundEnabled, prefs.hapticsEnabled)
        _uiState.update { it.copy(rewardedPrompt = null) }
    }

    fun confirmRewardedPrompt() {
        val prompt = _uiState.value.rewardedPrompt ?: return
        _uiState.update { it.copy(rewardedPrompt = null) }
        val prefs = _uiState.value.prefs
        when (prompt) {
            is RewardedPrompt.UndoMove -> executeUndoInternal()
            is RewardedPrompt.UnlockSkin -> {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    preferences.selectOrUnlockSkin(prompt.skin)
                    progressionStore.grantBonusXpFromAd(20)
                    _uiState.update { it.copy(progressionMessage = "Unlocked ${prompt.skin.displayName}!") }
                }
            }
            is RewardedPrompt.UnlockDifficulty -> {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    progressionStore.unlockDifficultyWithAd(prompt.difficulty)
                    _uiState.update {
                        it.copy(
                            aiDifficulty = prompt.difficulty,
                            progressionMessage = "Unlocked ${prompt.difficulty.label} AI!"
                        )
                    }
                }
            }
            is RewardedPrompt.UnlockStage -> {
                feedback.playPuzzleSolved(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    progressionStore.unlockStageWithAd(prompt.stageId)
                    _uiState.update { it.copy(progressionMessage = "Unlocked ${prompt.stageTitle}!") }
                }
            }
            is RewardedPrompt.UnlockFeastRule -> {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    progressionStore.unlockFeastRuleWithAd()
                    _uiState.update { it.copy(progressionMessage = "Unlocked 3-Stone Feast Mode!") }
                }
            }
            is RewardedPrompt.BonusXp -> {
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    progressionStore.grantBonusXpFromAd(50)
                    _uiState.update { it.copy(progressionMessage = "+50 Bonus XP Earned!") }
                }
            }
            is RewardedPrompt.DoubleDailyBonus -> claimDailyBonus(doubled = true)
            is RewardedPrompt.DoubleQuestXp -> claimDailyQuest(prompt.questId, prompt.rewardXp, doubled = true)
            is RewardedPrompt.DoubleMatchXp -> {
                val reward = _uiState.value.lastMatchReward ?: return
                if (reward.doubleXpClaimed) return
                feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                viewModelScope.launch {
                    progressionStore.grantBonusXpFromAd(reward.earnedXp)
                    _uiState.update {
                        it.copy(
                            lastMatchReward = reward.copy(
                                earnedXp = reward.earnedXp * 2,
                                doubleXpClaimed = true
                            ),
                            progressionMessage = "Match XP Doubled (+${reward.earnedXp} XP)!"
                        )
                    }
                }
            }
        }
    }

    // --- Gameplay, Preview & Undo ---

    fun startMovePreview(player: Player, loopPitIdx: Int) {
        val state = _uiState.value
        if (state.isAnimating || state.isAiThinking || state.board.isGameOver) return
        if (state.board.currentTurn != player) return
        if (state.gameMode == GameMode.VS_AI && player != Player.BOTTOM) return

        val preview = TsoroEngine.previewMove(state.board, loopPitIdx)
        if (preview != null) {
            feedback.playPreviewLock(state.prefs.soundEnabled, state.prefs.hapticsEnabled)
            _uiState.update { it.copy(movePreview = preview) }
        }
    }

    fun cancelMovePreview() {
        if (_uiState.value.movePreview != null) {
            _uiState.update { it.copy(movePreview = null) }
        }
    }

    fun onPitTapped(player: Player, loopPitIdx: Int) {
        val state = _uiState.value
        if (state.isAnimating || state.isAiThinking || state.board.isGameOver) return
        if (state.board.currentTurn != player) return
        if (state.gameMode == GameMode.VS_AI && player != Player.BOTTOM) return
        if (!TsoroEngine.isValidMove(state.board, loopPitIdx, player)) return

        val snapshotBeforeMove = state.board
        _uiState.update {
            it.copy(
                movePreview = null,
                undoStack = (it.undoStack + snapshotBeforeMove).takeLast(12)
            )
        }
        animatePlayerMove(snapshotBeforeMove, loopPitIdx)
    }

    fun requestUndo() {
        val state = _uiState.value
        if (state.isAnimating || state.isAiThinking || state.undoStack.isEmpty()) return
        feedback.playButtonTap(state.prefs.soundEnabled, state.prefs.hapticsEnabled)

        val requiresRewardedUndo = !_progressionState.value.isPremium &&
            state.gameMode == GameMode.VS_AI &&
            state.aiDifficulty != AiDifficulty.CASUAL

        if (requiresRewardedUndo) {
            _uiState.update { it.copy(rewardedPrompt = RewardedPrompt.UndoMove) }
        } else {
            executeUndoInternal()
        }
    }

    private fun executeUndoInternal() {
        val state = _uiState.value
        if (state.undoStack.isEmpty()) return
        val previousBoard = state.undoStack.last()
        lastStableBoard = previousBoard
        feedback.playPickup(state.prefs.soundEnabled, state.prefs.hapticsEnabled)
        _uiState.update {
            it.copy(
                board = previousBoard,
                undoStack = it.undoStack.dropLast(1),
                highlights = AnimationHighlights(),
                movePreview = null,
                statusBanner = "Move rewound"
            )
        }
        persistCurrentMatch(overrideBoard = previousBoard)
    }

    private fun animatePlayerMove(startState: TsoroBoardState, pitIdx: Int) {
        lastStableBoard = startState
        animationJob?.cancel()
        animationJob = viewModelScope.launch {
            val result = TsoroEngine.executeMove(startState, pitIdx)
            val totalDrops = result.steps.count { it is SowingStep.Drop }
            val stepDelayMs = if (totalDrops > 10) 118L else 160L

            _uiState.update {
                it.copy(
                    isAnimating = true,
                    statusBanner = null
                )
            }

            var cascadeLevel = 0
            var lastPitIdx = pitIdx

            for (step in result.steps) {
                val prefs = _uiState.value.prefs
                when (step) {
                    is SowingStep.PickUp -> {
                        if (step.isCascade) cascadeLevel++
                        lastPitIdx = step.pitIdx
                        feedback.playPickup(prefs.soundEnabled, prefs.hapticsEnabled, isCascade = step.isCascade)
                        _uiState.update {
                            it.copy(
                                board = step.board,
                                highlights = AnimationHighlights(
                                    activePlayer = step.player,
                                    activeSourcePitIdx = step.pitIdx,
                                    stonesInHand = step.stonesPicked,
                                    cascadeLevel = cascadeLevel
                                ),
                                statusBanner = if (step.isCascade) {
                                    if (cascadeLevel > 1) "${cascadeLevel}x Cascade!" else "Cascade!"
                                } else null
                            )
                        }
                        delay(if (step.isCascade) 210L else 135L)
                    }

                    is SowingStep.Drop -> {
                        val fromPit = lastPitIdx
                        lastPitIdx = step.pitIdx
                        val arc = FlyingPebbleArc(
                            id = ++arcSequence,
                            fromPlayer = step.player,
                            fromPitIdx = fromPit,
                            toPlayer = step.player,
                            toPitIdx = step.pitIdx,
                            durationMs = (stepDelayMs - 20L).toInt().coerceAtLeast(70)
                        )
                        // Start the stone flight slightly before the landing clack with subtle pebble slide
                        feedback.playPebbleSlide(
                            soundEnabled = prefs.soundEnabled,
                            hapticsEnabled = false,
                            rate = (1.15f + (cascadeLevel.coerceAtMost(4) * 0.05f)),
                            volume = 0.28f,
                            withHaptic = false
                        )
                        _uiState.update {
                            it.copy(
                                highlights = it.highlights.copy(
                                    activePlayer = step.player,
                                    activeDropPitIdx = null,
                                    stonesInHand = step.stonesRemainingInHand + 1,
                                    cascadeLevel = cascadeLevel,
                                    flyingArc = arc
                                )
                            )
                        }
                        delay((stepDelayMs * 0.55f).toLong())
                        feedback.playDrop(prefs.soundEnabled, prefs.hapticsEnabled, cascadeLevel = cascadeLevel)
                        _uiState.update {
                            it.copy(
                                board = step.board,
                                highlights = it.highlights.copy(
                                    activePlayer = step.player,
                                    activeDropPitIdx = step.pitIdx,
                                    stonesInHand = step.stonesRemainingInHand,
                                    cascadeLevel = cascadeLevel
                                )
                            )
                        }
                        delay((stepDelayMs * 0.45f).toLong())
                    }

                    is SowingStep.Capture -> {
                        feedback.playPebbleSlide(
                            soundEnabled = prefs.soundEnabled,
                            hapticsEnabled = false,
                            rate = 0.90f,
                            volume = 0.62f,
                            withHaptic = false
                        )
                        feedback.playCapture(prefs.soundEnabled, prefs.hapticsEnabled)
                        val totalCap = step.capturedInner + step.capturedOuter
                        val opp = step.player.opponent()
                        val captureArc = FlyingPebbleArc(
                            id = ++arcSequence,
                            fromPlayer = opp,
                            fromPitIdx = step.oppInnerIdx,
                            toPlayer = step.player,
                            toPitIdx = step.landingPitIdx,
                            durationMs = 280,
                            isCapture = true
                        )
                        _uiState.update {
                            it.copy(
                                board = step.board,
                                highlights = AnimationHighlights(
                                    activePlayer = opp,
                                    capturedFlashPits = setOf(step.oppInnerIdx, step.oppOuterIdx),
                                    flyingArc = captureArc,
                                    captureBurstCount = totalCap,
                                    captureBurstPlayer = step.player,
                                    captureBurstSeq = ++arcSequence
                                ),
                                statusBanner = "+$totalCap Captured!"
                            )
                        }
                        delay(390L)
                    }
                }
            }

            val finalState = result.finalState
            lastStableBoard = finalState
            _uiState.update {
                it.copy(
                    board = finalState,
                    isAnimating = false,
                    highlights = AnimationHighlights()
                )
            }

            if (finalState.isGameOver) {
                val prefs = _uiState.value.prefs
                val isVsAi = _uiState.value.gameMode == GameMode.VS_AI
                val won = when (_uiState.value.gameMode) {
                    GameMode.VS_AI -> finalState.winner == Player.BOTTOM
                    GameMode.PASS_AND_PLAY -> finalState.winner != null
                }
                val reward = ProgressionEngine.calculateMatchReward(
                    before = _progressionState.value,
                    won = finalState.winner == Player.BOTTOM,
                    difficulty = _uiState.value.aiDifficulty,
                    captured = finalState.bottomCaptured,
                    isVsAi = isVsAi
                )
                _uiState.update { it.copy(lastMatchReward = reward) }
                if (reward.leveledUp) {
                    feedback.playLevelUp(prefs.soundEnabled, prefs.hapticsEnabled)
                } else {
                    feedback.playMatchOutcome(won, prefs.soundEnabled, prefs.hapticsEnabled)
                }
                val elapsedSeconds = currentElapsedSeconds()
                val outcome = when {
                    finalState.winner == Player.BOTTOM -> MatchOutcome.WIN
                    finalState.winner == Player.TOP -> MatchOutcome.LOSS
                    else -> MatchOutcome.DRAW
                }
                val modeLabel = if (isVsAi) "vs AI" else "Pass & Play"
                val difficultyLabel = if (isVsAi) _uiState.value.aiDifficulty.label else "Local"
                val opponentLabel = if (isVsAi) "${_uiState.value.aiDifficulty.label} AI" else "Human (Local)"
                val rulesetLabel = "${prefs.rules.pitsPerRow}-Pit · ${prefs.rules.startingStones}-Stone"
                val summary = "Captured ${finalState.bottomCaptured} vs ${finalState.topCaptured} in ${finalState.moveCount} moves"
                collectionStore.saveGameStateJson(GameId.TSORO_FOUR_ROW, null)
                collectionStore.recordMatch(
                    gameId = GameId.TSORO_FOUR_ROW,
                    modeLabel = modeLabel,
                    difficultyLabel = difficultyLabel,
                    rulesetLabel = rulesetLabel,
                    outcome = outcome,
                    summary = summary,
                    durationSeconds = elapsedSeconds,
                    opponentLabel = opponentLabel
                )
                preferences.recordMatchResult(
                    won = finalState.winner == Player.BOTTOM,
                    capturedByPlayer = finalState.bottomCaptured
                )
                progressionStore.recordMatchCompleted(
                    won = finalState.winner == Player.BOTTOM,
                    difficulty = _uiState.value.aiDifficulty,
                    captured = finalState.bottomCaptured,
                    isVsAi = isVsAi,
                    earnedXp = reward.earnedXp
                )
                val stageId = _uiState.value.activeStageId
                if (stageId != null && finalState.winner == Player.BOTTOM) {
                    val stars = ProgressionEngine.starsForMatch(
                        won = true,
                        captured = finalState.bottomCaptured,
                        moves = finalState.moveCount
                    )
                    progressionStore.recordStageStars(stageId, stars)
                }
            } else {
                persistCurrentMatch(overrideBoard = finalState)
                if (_uiState.value.gameMode == GameMode.VS_AI && finalState.currentTurn == Player.TOP) {
                    triggerAiTurn(finalState)
                }
            }
        }
    }

    private suspend fun triggerAiTurn(boardState: TsoroBoardState) {
        _uiState.update { it.copy(isAiThinking = true, statusBanner = null) }
        delay(360L)

        val difficulty = _uiState.value.aiDifficulty
        val soften = ProgressionEngine.computeAdaptiveInsight(_progressionState.value).softenFactor
        val chosenMove = withContext(Dispatchers.Default) {
            TsoroAi.chooseMove(
                state = boardState,
                difficulty = difficulty,
                adaptiveSoftenFactor = soften
            )
        }

        _uiState.update { it.copy(isAiThinking = false) }
        if (chosenMove != null && !_uiState.value.board.isGameOver) {
            animatePlayerMove(boardState, chosenMove)
        }
    }
}
