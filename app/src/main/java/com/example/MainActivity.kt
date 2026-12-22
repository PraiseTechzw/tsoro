package com.example

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.AdMobManager
import com.example.billing.PlayBillingManager
import com.example.billing.PremiumPaywallDialog
import com.example.core.models.CollectionDifficulty
import com.example.core.models.GameId
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.features.home.CollectionHubScreen
import com.example.progression.CampaignStage
import com.example.games.draft.ui.DraftScreen
import com.example.games.draft.ui.DraftViewModel
import com.example.games.yematatu.ui.YematatuScreen
import com.example.games.yematatu.ui.YematatuViewModel
import com.example.games.yemutwelve.ui.YemutwelveScreen
import com.example.games.yemutwelve.ui.YemutwelveViewModel
import com.example.online.OnlineGameViewModel
import com.example.online.OnlineTsoroRepository
import com.example.online.authStateFlow
import com.example.ui.screens.CustomRulesModal
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HowToPlayModal
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.OnboardingBoardScreen
import com.example.ui.screens.OnboardingCarouselScreen
import com.example.ui.screens.OnboardingSetupScreen
import com.example.ui.screens.OnlineAuthGateScreen
import com.example.ui.screens.OnlineHubScreen
import com.example.ui.screens.OnlineMatchScreen
import com.example.ui.screens.RewardedHookDialog
import com.example.ui.screens.StoneSkinsModal
import com.example.ui.screens.WelcomeScreen
import com.example.ui.components.TsoroSplashOverlay
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroTheme
import com.example.auth.RemaAuthViewModel
import com.example.ui.screens.RemaProfileOnboardingScreen
import com.example.ui.screens.RemaProfileScreen
import com.example.viewmodel.AppScreen
import com.example.viewmodel.TsoroViewModel
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

import com.example.diagnostics.ProductionDiagnostics

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProductionDiagnostics.installUncaughtExceptionHook()
        enableEdgeToEdge()
        setContent {
            TsoroAppRoot()
        }
    }
}

@Composable
fun TsoroAppRoot(
    viewModel: TsoroViewModel = viewModel(),
    authViewModel: RemaAuthViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val collectionState by viewModel.collectionState.collectAsStateWithLifecycle()
    val progressionState by viewModel.progressionState.collectAsStateWithLifecycle()
    val accountState by authViewModel.uiState.collectAsStateWithLifecycle()
    val adState by AdMobManager.state.collectAsStateWithLifecycle()
    val billingState by PlayBillingManager.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingStage by remember { mutableStateOf<CampaignStage?>(null) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(state.isLoaded, showSplash) {
        if (state.isLoaded && !showSplash) {
            withFrameNanos { }
            PlayBillingManager.initialize(
                context = context,
                persistedPremium = progressionState.isPremium
            ) { verifiedActive ->
                viewModel.setPremiumActive(verifiedActive)
            }
            if (activity != null) {
                AdMobManager.initialize(activity)
            } else {
                AdMobManager.initialize(context)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> PlayBillingManager.refreshPurchases()
                Lifecycle.Event.ON_STOP -> viewModel.persistCurrentMatch()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(billingState.userMessage) {
        val msg = billingState.userMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        PlayBillingManager.clearMessage()
    }

    LaunchedEffect(state.progressionMessage) {
        val msg = state.progressionMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.clearProgressionMessage()
    }

    TsoroTheme(darkStoneMode = state.prefs.darkStoneMode) {
        val neu = LocalNeumorphicColors.current

        Box(modifier = Modifier.fillMaxSize()) {
            if (!state.isLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(neu.surface)
                )
            } else {
        Crossfade(
            targetState = state.screen,
            animationSpec = tween(durationMillis = 300),
            label = "screen_crossfade"
        ) { screen ->
            when (screen) {
                AppScreen.WELCOME -> {
                    WelcomeScreen(
                        skin = state.prefs.selectedSkin,
                        onStartTour = viewModel::openOnboardingCarousel,
                        onPlayNow = viewModel::skipOnboardingToMenu,
                        onOpenGuide = { viewModel.openGuide(null) },
                        onOpenGameTour = viewModel::openTourForGame,
                        onPersonalize = viewModel::openOnboardingSetup,
                        onTryTutorial = viewModel::openInteractiveTutorial
                    )
                }

                AppScreen.ONBOARDING_CAROUSEL -> {
                    OnboardingCarouselScreen(
                        skin = state.prefs.selectedSkin,
                        onTryLiveTutorial = viewModel::openInteractiveTutorial,
                        onSkipToMenu = viewModel::skipOnboardingToMenu,
                        onBack = viewModel::openWelcome,
                        initialFocusGame = state.tourGameFocus,
                        onLaunchGame = viewModel::completeOnboardingAndOpenGame,
                        onOpenGuide = viewModel::openGuide,
                        onOpenSetup = viewModel::openOnboardingSetup
                    )
                }

                AppScreen.ONBOARDING_SETUP -> {
                    OnboardingSetupScreen(
                        initialPlayerName = collectionState.selectedPlayerName,
                        initialDifficulty = state.aiDifficulty,
                        soundEnabled = state.prefs.soundEnabled,
                        hapticsEnabled = state.prefs.hapticsEnabled,
                        darkStoneMode = state.prefs.darkStoneMode,
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onBack = viewModel::openWelcome,
                        onStartLiveTutorial = viewModel::openInteractiveTutorial,
                        onComplete = viewModel::completeOnboardingSetup
                    )
                }

                AppScreen.ONBOARDING_PLAYABLE -> {
                    OnboardingBoardScreen(
                        topStones = state.tutorialTopStones,
                        bottomStones = state.tutorialBottomStones,
                        capturedCount = state.tutorialCaptured,
                        tutorialDone = state.tutorialDone,
                        skin = state.prefs.selectedSkin,
                        onTapWinningPit = viewModel::completeOnboardingTap,
                        onSkip = viewModel::skipOnboardingToMenu
                    )
                }

                AppScreen.COLLECTION_HUB -> {
                    CollectionHubScreen(
                        prefs = state.prefs,
                        collection = collectionState,
                        onOpenGame = viewModel::openGameFromHub,
                        onResumeGame = { gameId ->
                            if (gameId == GameId.TSORO_FOUR_ROW) {
                                viewModel.resumeSavedTsoroMatch()
                            } else {
                                viewModel.openGameFromHub(gameId)
                            }
                        },
                        onOpenGlobalGuide = { game -> viewModel.openGuide(game) },
                        onStartTour = viewModel::openOnboardingCarousel,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onSavePlayerName = viewModel::savePlayerName,
                        onOpenStoneSkins = { viewModel.setSkinsModalVisible(true) },
                        onResetGameStats = viewModel::resetGameStats,
                        onResetAllStats = viewModel::resetAllStats,
                        onRemoveAds = viewModel::openCollectionHubToQuests,
                        onOpenRemaProfile = viewModel::openProfileScreen,
                        onOpenRemaOnboarding = viewModel::openProfileOnboarding,
                        progression = progressionState,
                        isAdReady = adState.isRewardedReady,
                        onClaimDailyBonus = { viewModel.claimDailyBonus(doubled = false) },
                        onDoubleDailyBonusAd = viewModel::requestDoubleDailyBonusAd,
                        onClaimQuest = { quest -> viewModel.claimDailyQuest(quest.id, quest.rewardXp, doubled = false) },
                        onDoubleQuestAd = { quest -> viewModel.requestDoubleQuestXpAd(quest.id, quest.rewardXp, quest.title) },
                        onClaimWeeklyChallenge = { challenge -> viewModel.claimWeeklyChallenge(challenge.id) },
                        onClaimAchievement = { ach -> viewModel.claimAchievement(ach.id) },
                        onUnlockDifficultyAd = viewModel::requestUnlockDifficulty,
                        onUnlockFeastRuleAd = viewModel::requestUnlockFeastRule,
                        onUnlockSkinAd = viewModel::onSkinSelected,
                        onWatchBonusXpAd = viewModel::requestBonusXpAd,
                        onToggleAdaptiveAi = viewModel::toggleAdaptiveAi,
                        requestedTabIndex = state.requestedHubTabIndex,
                        requestedTabTick = state.requestedHubTabTick,
                        onSolveDailyPuzzle = { rewardXp, doubled ->
                            if (doubled && !progressionState.isPremium) {
                                AdMobManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { viewModel.solveDailyPuzzle(rewardXp, doubled = true) },
                                    onUnavailable = {
                                        Toast.makeText(
                                            context,
                                            "Rewarded video unavailable right now — please try again when online.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            } else {
                                viewModel.solveDailyPuzzle(rewardXp, doubled = doubled)
                            }
                        },
                        onPlayStage = { stage ->
                            when (stage.gameId) {
                                GameId.TSORO_FOUR_ROW.id -> {
                                    val diff = AiDifficulty.entries.firstOrNull { it.name == stage.difficultyName }
                                        ?: AiDifficulty.CASUAL
                                    viewModel.startTsoroStage(stage.id, diff)
                                }
                                GameId.DRAFT.id -> {
                                    pendingStage = stage
                                    viewModel.openGameFromHub(GameId.DRAFT)
                                }
                                GameId.YEMATATU.id -> {
                                    pendingStage = stage
                                    viewModel.openGameFromHub(GameId.YEMATATU)
                                }
                                GameId.YEMUTWELVE.id -> {
                                    pendingStage = stage
                                    viewModel.openGameFromHub(GameId.YEMUTWELVE)
                                }
                            }
                        },
                        onUnlockStageAd = viewModel::requestUnlockStageAd,
                        onToggleReminder = viewModel::setReminderEnabled,
                        formattedPremiumPrice = billingState.formattedPrice,
                        onOpenPremiumPaywall = { viewModel.setPremiumPaywallVisible(true) }
                    )
                }

                AppScreen.MENU -> {
                    MainMenuScreen(
                        prefs = state.prefs,
                        initialDifficulty = state.aiDifficulty,
                        onPlayVsAi = { diff -> viewModel.startGame(GameMode.VS_AI, diff) },
                        onPlayPassAndPlay = { viewModel.startGame(GameMode.PASS_AND_PLAY) },
                        onPlayOnline = viewModel::openOnlineHub,
                        onOpenCustomRules = { viewModel.setCustomRulesModalVisible(true) },
                        onOpenStoneSkins = { viewModel.setSkinsModalVisible(true) },
                        onOpenGuide = { viewModel.openGuide(GameId.TSORO_FOUR_ROW) },
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onRemoveAds = viewModel::openCollectionHubToQuests,
                        onBackToHub = viewModel::openCollectionHub,
                        progression = progressionState,
                        isAdReady = adState.isRewardedReady,
                        onRequestUnlockDifficulty = viewModel::requestUnlockDifficulty,
                        onWatchBonusXpAd = viewModel::requestBonusXpAd,
                        onClaimDailyBonus = { viewModel.claimDailyBonus(doubled = false) },
                        hasSavedMatch = collectionState.savedStates.containsKey(GameId.TSORO_FOUR_ROW.id),
                        onResumeMatch = { viewModel.resumeSavedTsoroMatch() }
                    )
                }

                AppScreen.GUIDE -> {
                    GuideScreen(
                        initialGame = state.guideGameFocus,
                        onBack = {
                            if (state.prefs.onboardingCompleted) {
                                viewModel.openCollectionHub()
                            } else {
                                viewModel.openWelcome()
                            }
                        },
                        onReplayCarousel = viewModel::openOnboardingCarousel,
                        onReplayInteractiveTutorial = viewModel::openInteractiveTutorial,
                        onLaunchGuidedMatch = viewModel::launchGuidedMatch,
                        onLaunchGame = viewModel::openGameFromHub
                    )
                }

                AppScreen.ONLINE_HUB, AppScreen.ONLINE_MATCH -> {
                    OnlineFlowHost(
                        screen = screen,
                        mainViewModel = viewModel,
                        authViewModel = authViewModel
                    )
                }

                AppScreen.AUTH_MODAL -> {
                    OnlineAuthGateScreen(
                        onBack = viewModel::openProfileScreen,
                        onSignedIn = viewModel::openProfileScreen,
                        accountState = accountState,
                        onAuthModeChange = authViewModel::setAuthMode,
                        onEmailSignIn = { email, password ->
                            authViewModel.signInWithEmail(email, password) { needsVerification ->
                                if (!needsVerification) viewModel.openProfileScreen()
                            }
                        },
                        onEmailRegister = { email, password, displayName ->
                            authViewModel.registerWithEmail(email, password, displayName) { needsVerification ->
                                if (!needsVerification) viewModel.openProfileScreen()
                            }
                        },
                        onSendPasswordReset = authViewModel::sendPasswordReset,
                        onResendVerification = authViewModel::resendVerificationEmail,
                        onRefreshVerification = {
                            authViewModel.refreshEmailVerification { viewModel.openProfileScreen() }
                        }
                    )
                }

                AppScreen.PROFILE -> {
                    val credentialManager = remember(context) { CredentialManager.create(context) }
                    RemaProfileScreen(
                        state = accountState,
                        onCheckUsername = authViewModel::checkUsername,
                        onSaveProfile = { draft ->
                            authViewModel.saveProfile(draft) {
                                if (draft.displayName.isNotBlank()) {
                                    viewModel.savePlayerName(draft.displayName)
                                }
                            }
                        },
                        onOpenSignIn = viewModel::openAuthModal,
                        onSignOut = {
                            authViewModel.signOut(credentialManager)
                        },
                        onResendVerification = authViewModel::resendVerificationEmail,
                        onRefreshVerification = { authViewModel.refreshEmailVerification() },
                        onOpenProfileOnboarding = {
                            authViewModel.setOnboardingStep(0)
                            viewModel.openProfileOnboarding()
                        },
                        onBack = viewModel::openCollectionHub
                    )
                }

                AppScreen.PROFILE_ONBOARDING -> {
                    RemaProfileOnboardingScreen(
                        state = accountState,
                        onStepChange = authViewModel::setOnboardingStep,
                        onCheckUsername = authViewModel::checkUsername,
                        onFinish = { draft ->
                            authViewModel.saveProfile(draft, markOnboardingComplete = true) {
                                if (draft.displayName.isNotBlank()) {
                                    viewModel.savePlayerName(draft.displayName)
                                }
                                viewModel.openCollectionHub()
                            }
                        },
                        onSkipAll = viewModel::openCollectionHub
                    )
                }

                AppScreen.GAME -> {
                    GameScreen(
                        state = state,
                        onPreviewStart = viewModel::startMovePreview,
                        onPreviewCancel = viewModel::cancelMovePreview,
                        onTapPit = viewModel::onPitTapped,
                        onUndo = viewModel::requestUndo,
                        onRematch = {
                            if (state.board.isGameOver) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            viewModel.rematch()
                        },
                        onBackToMenu = {
                            if (state.board.isGameOver) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            viewModel.returnToMenu()
                        },
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onOpenHowToPlay = { viewModel.setHowToPlayVisible(true) },
                        onRemoveAds = { viewModel.setPremiumPaywallVisible(true) },
                        onDoubleMatchXpAd = viewModel::requestDoubleMatchXpAd,
                        onAdvanceTour = viewModel::advanceTour,
                        onPrevTour = viewModel::previousTourStep,
                        onSkipTour = viewModel::skipTour,
                        isPremium = progressionState.isPremium
                    )
                }

                AppScreen.YEMATATU -> {
                    val ymVm: YematatuViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                YematatuViewModel(
                                    store = viewModel.collectionStore,
                                    feedback = viewModel.collectionFeedback,
                                    progressionStore = viewModel.progressionStore
                                )
                            }
                        }
                    )
                    val ymState by ymVm.uiState.collectAsStateWithLifecycle()
                    DisposableEffect(lifecycleOwner, ymVm) {
                        val obs = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP) ymVm.persistCurrentMatch()
                        }
                        lifecycleOwner.lifecycle.addObserver(obs)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(obs)
                            ymVm.persistCurrentMatch()
                        }
                    }
                    LaunchedEffect(state.prefs.soundEnabled, state.prefs.hapticsEnabled) {
                        ymVm.soundEnabled = state.prefs.soundEnabled
                        ymVm.hapticsEnabled = state.prefs.hapticsEnabled
                    }
                    LaunchedEffect(pendingStage?.id) {
                        val st = pendingStage
                        if (st != null && st.gameId == GameId.YEMATATU.id) {
                            val diff = CollectionDifficulty.entries.firstOrNull { it.name == st.difficultyName }
                                ?: CollectionDifficulty.BEGINNER
                            ymVm.startStage(st.id, diff)
                            pendingStage = null
                        }
                    }
                    YematatuScreen(
                        state = ymState,
                        soundEnabled = state.prefs.soundEnabled,
                        hapticsEnabled = state.prefs.hapticsEnabled,
                        darkMode = state.prefs.darkStoneMode,
                        onNodeTapped = ymVm::onNodeTapped,
                        onUndo = ymVm::undo,
                        onRestart = {
                            if (ymState.game.winner != null || ymState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            ymVm.restart()
                        },
                        onModeChange = ymVm::setMode,
                        onDifficultyChange = ymVm::setDifficulty,
                        onRulesApply = ymVm::updateRules,
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onSetRulesVisible = ymVm::setRulesVisible,
                        onSetSettingsVisible = ymVm::setSettingsVisible,
                        onSetHistoryVisible = ymVm::setHistoryVisible,
                        onDismissTutorial = ymVm::dismissTutorial,
                        onBackToHub = {
                            if (ymState.game.winner != null || ymState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            viewModel.openCollectionHub()
                        },
                        onDoubleMatchXpAd = {
                            if (progressionState.isPremium) {
                                ymVm.claimDoubleMatchXp()
                            } else {
                                AdMobManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { ymVm.claimDoubleMatchXp() },
                                    onUnavailable = {
                                        Toast.makeText(
                                            context,
                                            "Rewarded video unavailable right now — please try again when online.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                        },
                        adsRemoved = progressionState.isPremium
                    )
                }

                AppScreen.YEMUTWELVE -> {
                    val ytVm: YemutwelveViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                YemutwelveViewModel(
                                    store = viewModel.collectionStore,
                                    feedback = viewModel.collectionFeedback,
                                    progressionStore = viewModel.progressionStore
                                )
                            }
                        }
                    )
                    val ytState by ytVm.uiState.collectAsStateWithLifecycle()
                    DisposableEffect(lifecycleOwner, ytVm) {
                        val obs = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP) ytVm.persistCurrentMatch()
                        }
                        lifecycleOwner.lifecycle.addObserver(obs)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(obs)
                            ytVm.persistCurrentMatch()
                        }
                    }
                    LaunchedEffect(state.prefs.soundEnabled, state.prefs.hapticsEnabled) {
                        ytVm.soundEnabled = state.prefs.soundEnabled
                        ytVm.hapticsEnabled = state.prefs.hapticsEnabled
                    }
                    LaunchedEffect(pendingStage?.id) {
                        val st = pendingStage
                        if (st != null && st.gameId == GameId.YEMUTWELVE.id) {
                            val diff = CollectionDifficulty.entries.firstOrNull { it.name == st.difficultyName }
                                ?: CollectionDifficulty.INTERMEDIATE
                            ytVm.startStage(st.id, diff)
                            pendingStage = null
                        }
                    }
                    YemutwelveScreen(
                        state = ytState,
                        soundEnabled = state.prefs.soundEnabled,
                        hapticsEnabled = state.prefs.hapticsEnabled,
                        darkMode = state.prefs.darkStoneMode,
                        onNodeTapped = ytVm::onNodeTapped,
                        onUndo = ytVm::undo,
                        onRestart = {
                            if (ytState.game.winner != null || ytState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            ytVm.restart()
                        },
                        onModeChange = ytVm::setMode,
                        onDifficultyChange = ytVm::setDifficulty,
                        onRulesApply = ytVm::applyRules,
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onSetRulesVisible = ytVm::setRulesVisible,
                        onSetSettingsVisible = ytVm::setSettingsVisible,
                        onSetHistoryVisible = ytVm::setHistoryVisible,
                        onDismissTutorial = ytVm::dismissTutorial,
                        onBackToHub = {
                            if (ytState.game.winner != null || ytState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            viewModel.openCollectionHub()
                        },
                        onDoubleMatchXpAd = {
                            if (progressionState.isPremium) {
                                ytVm.claimDoubleMatchXp()
                            } else {
                                AdMobManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { ytVm.claimDoubleMatchXp() },
                                    onUnavailable = {
                                        Toast.makeText(
                                            context,
                                            "Rewarded video unavailable right now — please try again when online.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                        },
                        adsRemoved = progressionState.isPremium
                    )
                }

                AppScreen.DRAFT -> {
                    val draftVm: DraftViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                DraftViewModel(
                                    store = viewModel.collectionStore,
                                    feedback = viewModel.collectionFeedback,
                                    progressionStore = viewModel.progressionStore
                                )
                            }
                        }
                    )
                    val draftState by draftVm.uiState.collectAsStateWithLifecycle()
                    DisposableEffect(lifecycleOwner, draftVm) {
                        val obs = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP) draftVm.persistCurrentMatch()
                        }
                        lifecycleOwner.lifecycle.addObserver(obs)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(obs)
                            draftVm.persistCurrentMatch()
                        }
                    }
                    LaunchedEffect(state.prefs.soundEnabled, state.prefs.hapticsEnabled) {
                        draftVm.soundEnabled = state.prefs.soundEnabled
                        draftVm.hapticsEnabled = state.prefs.hapticsEnabled
                    }
                    LaunchedEffect(pendingStage?.id) {
                        val st = pendingStage
                        if (st != null && st.gameId == GameId.DRAFT.id) {
                            val diff = CollectionDifficulty.entries.firstOrNull { it.name == st.difficultyName }
                                ?: CollectionDifficulty.BEGINNER
                            draftVm.startStage(st.id, diff)
                            pendingStage = null
                        }
                    }
                    DraftScreen(
                        state = draftState,
                        soundEnabled = state.prefs.soundEnabled,
                        hapticsEnabled = state.prefs.hapticsEnabled,
                        darkMode = state.prefs.darkStoneMode,
                        onSquareTapped = draftVm::onSquareTapped,
                        onApplyBlow = draftVm::applyBlowPenalty,
                        onIgnoreBlow = draftVm::ignoreBlowPenalty,
                        onRequestHint = draftVm::requestPracticeHint,
                        onUndo = draftVm::undo,
                        onRestart = {
                            if (draftState.game.winner != null || draftState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            draftVm.restart()
                        },
                        onModeChange = draftVm::setMode,
                        onDifficultyChange = draftVm::setDifficulty,
                        onApplyRules = { draftVm.restart(it) },
                        onToggleSound = viewModel::toggleSound,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onToggleTheme = viewModel::toggleDarkStoneMode,
                        onSetRulesDialogVisible = draftVm::setRulesDialogVisible,
                        onSetHouseRulesVisible = draftVm::setHouseRulesScreenVisible,
                        onSetHistoryVisible = draftVm::setHistoryVisible,
                        onDismissTutorial = draftVm::dismissTutorial,
                        onBackToHub = {
                            if (draftState.game.winner != null || draftState.game.isDraw) {
                                AdMobManager.maybeShowInterstitialAfterMatch(activity, progressionState.isPremium)
                            }
                            viewModel.openCollectionHub()
                        },
                        onDoubleMatchXpAd = {
                            if (progressionState.isPremium) {
                                draftVm.claimDoubleMatchXp()
                            } else {
                                AdMobManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { draftVm.claimDoubleMatchXp() },
                                    onUnavailable = {
                                        Toast.makeText(
                                            context,
                                            "Rewarded video unavailable right now — please try again when online.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                        },
                        adsRemoved = progressionState.isPremium
                    )
                }
            }
        }

        if (state.showCustomRulesModal) {
            CustomRulesModal(
                currentRules = state.prefs.rules,
                progression = progressionState,
                onRequestUnlockFeast = viewModel::requestUnlockFeastRule,
                onDismiss = { viewModel.setCustomRulesModalVisible(false) },
                onApply = viewModel::applyCustomRules
            )
        }

        if (state.showSkinsModal) {
            StoneSkinsModal(
                selectedSkin = state.prefs.selectedSkin,
                unlockedSkins = state.prefs.unlockedSkins,
                adsRemoved = progressionState.isPremium,
                progression = progressionState,
                onSelectSkin = viewModel::onSkinSelected,
                onDismiss = { viewModel.setSkinsModalVisible(false) }
            )
        }

        if (state.showHowToPlayModal) {
            HowToPlayModal(
                onDismiss = { viewModel.setHowToPlayVisible(false) }
            )
        }

        if (state.showPremiumPaywall) {
            PremiumPaywallDialog(
                isPremium = progressionState.isPremium,
                billingState = billingState,
                onSubscribe = {
                    val hostActivity = activity
                    if (hostActivity != null) {
                        PlayBillingManager.launchMonthlySubscription(hostActivity)
                    } else {
                        Toast.makeText(context, "Open in Google Play on an Android device to subscribe.", Toast.LENGTH_SHORT).show()
                    }
                },
                onRestore = { PlayBillingManager.restorePurchases() },
                onManageSubscription = { PlayBillingManager.openManageSubscriptions(context) },
                onDismiss = { viewModel.setPremiumPaywallVisible(false) }
            )
        }

        state.rewardedPrompt?.let { prompt ->
            RewardedHookDialog(
                prompt = prompt,
                isAdReady = adState.isRewardedReady,
                onWatchReward = {
                    AdMobManager.showRewardedAd(
                        activity = activity,
                        onRewardEarned = { viewModel.confirmRewardedPrompt() },
                        onUnavailable = {
                            Toast.makeText(
                                context,
                                "Rewarded video unavailable right now — please try again when online.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                },
                onRemoveAds = {
                    viewModel.dismissRewardedPrompt()
                    viewModel.setPremiumPaywallVisible(true)
                },
                onDismiss = viewModel::dismissRewardedPrompt
            )
        }
            }

            TsoroSplashOverlay(
                visible = showSplash || !state.isLoaded,
                onFinished = { showSplash = false }
            )
        }
    }
}

@Composable
private fun OnlineFlowHost(
    screen: AppScreen,
    mainViewModel: TsoroViewModel,
    authViewModel: RemaAuthViewModel
) {
    val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val accountState by authViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        OnlineAuthGateScreen(
            onBack = mainViewModel::returnToMenu,
            onSignedIn = mainViewModel::openOnlineHub,
            accountState = accountState,
            onAuthModeChange = authViewModel::setAuthMode,
            onEmailSignIn = { email, password ->
                authViewModel.signInWithEmail(email, password) { needsVerification ->
                    if (!needsVerification) mainViewModel.openOnlineHub()
                }
            },
            onEmailRegister = { email, password, displayName ->
                authViewModel.registerWithEmail(email, password, displayName) { needsVerification ->
                    if (!needsVerification) mainViewModel.openOnlineHub()
                }
            },
            onSendPasswordReset = authViewModel::sendPasswordReset,
            onResendVerification = authViewModel::resendVerificationEmail,
            onRefreshVerification = {
                authViewModel.refreshEmailVerification { mainViewModel.openOnlineHub() }
            }
        )
        return
    }

    val user = currentUser!!
    key(user.uid) {
        val repository = remember(context) { OnlineTsoroRepository(context.applicationContext) }
        val onlineViewModel: OnlineGameViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    OnlineGameViewModel(
                        repository = repository,
                        currentUserId = user.uid,
                        feedback = mainViewModel.feedback
                    )
                }
            }
        )
        val onlineState by onlineViewModel.uiState.collectAsStateWithLifecycle()
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner, onlineViewModel) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> onlineViewModel.setForegroundActive(true)
                    Lifecycle.Event.ON_STOP -> onlineViewModel.setForegroundActive(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                onlineViewModel.setForegroundActive(false)
            }
        }

        LaunchedEffect(mainState.prefs.soundEnabled, mainState.prefs.hapticsEnabled) {
            onlineViewModel.updateFeedbackSettings(
                soundEnabled = mainState.prefs.soundEnabled,
                hapticsEnabled = mainState.prefs.hapticsEnabled
            )
        }

        if (screen == AppScreen.ONLINE_MATCH) {
            OnlineMatchScreen(
                viewModel = onlineViewModel,
                state = onlineState,
                skin = mainState.prefs.selectedSkin,
                onBackToLobby = mainViewModel::openOnlineHub
            )
        } else {
            OnlineHubScreen(
                user = user,
                state = onlineState,
                defaultRules = mainState.prefs.rules,
                onCreateRoom = { rules, isPublic ->
                    onlineViewModel.createRoom(rules, isPublic) {
                        mainViewModel.openOnlineMatch()
                    }
                },
                onJoinRoom = { code ->
                    onlineViewModel.joinRoom(code) {
                        mainViewModel.openOnlineMatch()
                    }
                },
                onQuickMatch = { rules ->
                    onlineViewModel.quickMatch(rules) {
                        mainViewModel.openOnlineMatch()
                    }
                },
                onCancelMatchmaking = onlineViewModel::cancelMatchmaking,
                onResumeRoom = { code ->
                    onlineViewModel.resumeActiveRoom(code) {
                        mainViewModel.openOnlineMatch()
                    }
                },
                onSelectLeaderboardScope = onlineViewModel::loadLeaderboard,
                onClearError = onlineViewModel::clearError,
                onBack = mainViewModel::returnToMenu
            )
        }
    }
}
