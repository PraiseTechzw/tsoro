package com.example.features.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.components.NeumorphicToggleRow
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameId
import com.example.core.models.MatchOutcome
import com.example.data.UserPrefsSnapshot
import androidx.compose.material.icons.rounded.LocalFireDepartment
import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.ads.AdMobManager
import com.example.billing.RoyalPremiumBannerCard
import com.example.engine.AiDifficulty
import com.example.engine.StoneSkin
import com.example.notifications.StreakReminderScheduler
import com.example.core.models.GameStatsRecord
import com.example.features.stats.StatsScreen
import com.example.progression.AchievementItem
import com.example.progression.CampaignStage
import com.example.progression.CompactStreakXpStrip
import com.example.progression.DailyPuzzleDialog
import com.example.progression.DailyPuzzleEngine
import com.example.progression.DailyQuest
import com.example.progression.ProgressionHubBody
import com.example.progression.ProgressionSnapshot
import com.example.progression.WeeklyChallenge
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.feedback.TsoroFeedback
import com.example.progression.ProgressionEngine
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.AdMobStatusCard
import com.example.ui.components.HeritagePill
import com.example.ui.components.HeritageSectionHeader
import com.example.ui.components.HeritageSliderRow
import com.example.ui.components.HeritageTooltipIconButton
import com.example.ui.components.HeritageWheelPicker
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.SheetActionItem
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroRadius
import com.example.ui.theme.TsoroSpacing
import kotlinx.coroutines.launch

internal enum class HubTab(val label: String) {
    GAMES("Games"),
    QUESTS("Quests"),
    STATS("Stats"),
    SETTINGS("Settings")
}

private fun drawableForGame(gameId: GameId): Int = when (gameId) {
    GameId.TSORO_FOUR_ROW -> R.drawable.img_game_tsoro_mancala_1797626172983
    GameId.YEMATATU -> R.drawable.img_yematatu_clean_1797626189936
    GameId.YEMUTWELVE -> R.drawable.img_game_yemutwelve_1797626174723
    GameId.DRAFT -> R.drawable.img_game_draft_1797626172684
}

@Composable
fun CollectionHubScreen(
    prefs: UserPrefsSnapshot,
    collection: CollectionPreferencesSnapshot,
    onOpenGame: (GameId) -> Unit,
    onResumeGame: (GameId) -> Unit = onOpenGame,
    onOpenGlobalGuide: (GameId?) -> Unit,
    onStartTour: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onSavePlayerName: (String) -> Unit,
    onOpenStoneSkins: () -> Unit,
    onResetGameStats: (GameId) -> Unit,
    onResetAllStats: () -> Unit = {},
    onRemoveAds: () -> Unit = {},
    onOpenRemaProfile: () -> Unit = {},
    onOpenRemaOnboarding: () -> Unit = {},
    progression: ProgressionSnapshot = ProgressionSnapshot(),
    isAdReady: Boolean = false,
    onClaimDailyBonus: () -> Unit = {},
    onDoubleDailyBonusAd: () -> Unit = {},
    onClaimQuest: (DailyQuest) -> Unit = {},
    onDoubleQuestAd: (DailyQuest) -> Unit = {},
    onClaimWeeklyChallenge: (WeeklyChallenge) -> Unit = {},
    onClaimAchievement: (AchievementItem) -> Unit = {},
    onUnlockDifficultyAd: (AiDifficulty) -> Unit = {},
    onUnlockFeastRuleAd: () -> Unit = {},
    onUnlockSkinAd: (StoneSkin) -> Unit = {},
    onWatchBonusXpAd: () -> Unit = {},
    onToggleAdaptiveAi: () -> Unit = {},
    requestedTabIndex: Int? = null,
    requestedTabTick: Long = 0L,
    onSolveDailyPuzzle: (rewardXp: Int, doubled: Boolean) -> Unit = { _, _ -> },
    onPlayStage: (CampaignStage) -> Unit = {},
    onUnlockStageAd: (CampaignStage) -> Unit = {},
    onToggleReminder: (Boolean) -> Unit = {},
    formattedPremiumPrice: String? = null,
    onOpenPremiumPaywall: () -> Unit = {}
) {
    val neu = LocalNeumorphicColors.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { HubTab.entries.size })
    val activeTab by remember { derivedStateOf { HubTab.entries[pagerState.currentPage] } }

    // Per-tab persistent scroll states so tabs remember their exact position
    val gamesListState = rememberLazyListState()
    val statsListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    var questsScrollToTopTick by remember { mutableIntStateOf(0) }

    var rulesPreviewGame by remember { mutableStateOf<GameId?>(null) }
    var showDailyPuzzle by remember { mutableStateOf(false) }
    var isFabExpanded by remember { mutableStateOf(false) }
    var showQuickSearch by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }

    // Scroll-driven compact tab bar + collapsing header title
    var barCompact by remember { mutableStateOf(false) }
    var scrollAccumulator by remember { mutableFloatStateOf(0f) }
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -10f) {
                    scrollAccumulator = (scrollAccumulator + (-dy)).coerceAtMost(140f)
                    if (scrollAccumulator > 36f) barCompact = true
                } else if (dy > 10f) {
                    scrollAccumulator = (scrollAccumulator - dy * 1.4f).coerceAtLeast(0f)
                    if (scrollAccumulator < 18f) barCompact = false
                }
                return Offset.Zero
            }
        }
    }

    val activeScrollCollapse by remember {
        derivedStateOf {
            when (activeTab) {
                HubTab.GAMES -> (gamesListState.firstVisibleItemIndex > 0 || gamesListState.firstVisibleItemScrollOffset > 48)
                HubTab.STATS -> (statsListState.firstVisibleItemIndex > 0 || statsListState.firstVisibleItemScrollOffset > 48)
                HubTab.SETTINGS -> (settingsListState.firstVisibleItemIndex > 0 || settingsListState.firstVisibleItemScrollOffset > 48)
                HubTab.QUESTS -> barCompact
            }
        }
    }
    val headerCollapseFraction by animateFloatAsState(
        targetValue = if (activeScrollCollapse || barCompact) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "header_collapse_fraction"
    )

    // Saved game resolution for FAB Resume & Games badge
    val savedGame = remember(collection.savedStates, collection.recentlyPlayedIds) {
        val preferredOrder = collection.recentlyPlayedIds + GameId.entries.map { it.id }
        preferredOrder
            .distinct()
            .firstOrNull { collection.savedStates.containsKey(it) }
            ?.let { id -> GameId.entries.firstOrNull { it.id == id } }
    }

    // Real, clear-once-seen badges
    val claimableQuestsCount = remember(progression) {
        var count = 0
        if (progression.canClaimDailyBonus) count++
        if (progression.canSolveDailyPuzzle) count++
        count += ProgressionEngine.buildDailyQuests(progression).count { it.canClaim }
        count += ProgressionEngine.buildWeeklyChallenges(progression).count { it.canClaim }
        count += ProgressionEngine.buildAchievements(progression).count { it.canClaim }
        count
    }
    var seenHistoryCount by remember { mutableIntStateOf(collection.recentHistory.size) }
    var seenSavedMatchId by remember { mutableStateOf(savedGame?.id) }
    LaunchedEffect(activeTab, collection.recentHistory.size, savedGame?.id) {
        if (activeTab == HubTab.STATS) {
            seenHistoryCount = collection.recentHistory.size
        }
        if (activeTab == HubTab.GAMES) {
            seenSavedMatchId = savedGame?.id
        }
    }
    val hasUnseenStats = collection.recentHistory.size > seenHistoryCount
    val hasUnseenSave = savedGame != null && savedGame.id != seenSavedMatchId

    val badges = remember(claimableQuestsCount, hasUnseenStats, hasUnseenSave) {
        mapOf(
            HubTab.GAMES to HubTabBadge(showDot = hasUnseenSave),
            HubTab.QUESTS to HubTabBadge(count = claimableQuestsCount),
            HubTab.STATS to HubTabBadge(showDot = hasUnseenStats),
            HubTab.SETTINGS to HubTabBadge()
        )
    }

    // Light haptic pulse when user settles on a new tab via swipe
    var previousSettledPage by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != previousSettledPage) {
            previousSettledPage = pagerState.settledPage
            barCompact = false
            scrollAccumulator = 0f
            isFabExpanded = false
            if (prefs.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(requestedTabTick) {
        if (requestedTabTick > 0L && requestedTabIndex != null) {
            val targetIdx = requestedTabIndex.coerceIn(0, HubTab.entries.lastIndex)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    // Back stack priority inside Hub: Drawer -> Quick Play -> Search -> non-Games tab -> system back
    BackHandler(enabled = isDrawerOpen || isFabExpanded || showQuickSearch || activeTab != HubTab.GAMES) {
        when {
            isDrawerOpen -> isDrawerOpen = false
            isFabExpanded -> isFabExpanded = false
            showQuickSearch -> showQuickSearch = false
            activeTab != HubTab.GAMES -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    // Push-over drawer animation values
    val drawerShiftPx by animateFloatAsState(
        targetValue = if (isDrawerOpen) with(density) { 268.dp.toPx() } else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "push_drawer_shift"
    )
    val contentScale by animateFloatAsState(
        targetValue = if (isDrawerOpen) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "push_drawer_scale"
    )
    val contentCorner by animateDpAsState(
        targetValue = if (isDrawerOpen) 28.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "push_drawer_corner"
    )

    val selectOrScrollToTop: (HubTab) -> Unit = { tab ->
        isFabExpanded = false
        if (tab == activeTab) {
            barCompact = false
            scrollAccumulator = 0f
            scope.launch {
                when (tab) {
                    HubTab.GAMES -> gamesListState.animateScrollToItem(0)
                    HubTab.QUESTS -> questsScrollToTopTick++
                    HubTab.STATS -> statsListState.animateScrollToItem(0)
                    HubTab.SETTINGS -> settingsListState.animateScrollToItem(0)
                }
            }
        } else {
            barCompact = false
            scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
        }
    }

    val shortcutsForTab: (HubTab) -> List<SheetActionItem> = { tab ->
        when (tab) {
            HubTab.GAMES -> buildList {
                savedGame?.let { sg ->
                    add(SheetActionItem("Resume ${sg.shortTitle}", icon = Icons.Rounded.PlayArrow) { onResumeGame(sg) })
                }
                add(SheetActionItem("Random Game", icon = Icons.Rounded.Shuffle) { onOpenGame(GameId.entries.random()) })
                add(SheetActionItem("Rules Guide", icon = Icons.AutoMirrored.Rounded.MenuBook) { onOpenGlobalGuide(null) })
            }
            HubTab.QUESTS -> buildList {
                if (progression.canClaimDailyBonus) {
                    add(SheetActionItem("Claim Daily Bonus", icon = Icons.Rounded.LocalFireDepartment) { onClaimDailyBonus() })
                }
                add(SheetActionItem("Open Daily Puzzle", icon = Icons.Rounded.Extension) { showDailyPuzzle = true })
            }
            HubTab.STATS -> listOf(
                SheetActionItem("Scroll to Top", icon = Icons.Rounded.BarChart) {
                    scope.launch {
                        pagerState.animateScrollToPage(HubTab.STATS.ordinal)
                        statsListState.animateScrollToItem(0)
                    }
                },
                SheetActionItem("Open History Tab", icon = Icons.Rounded.History) {
                    scope.launch { pagerState.animateScrollToPage(HubTab.STATS.ordinal) }
                }
            )
            HubTab.SETTINGS -> listOf(
                SheetActionItem(if (prefs.darkStoneMode) "Light Stone Theme" else "Dark Stone Theme", icon = if (prefs.darkStoneMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode) { onToggleTheme() },
                SheetActionItem(if (prefs.soundEnabled) "Mute Sound Effects" else "Enable Sound Effects", icon = Icons.AutoMirrored.Rounded.VolumeUp) { onToggleSound() },
                SheetActionItem("Stone Skins", icon = Icons.Rounded.Palette) { onOpenStoneSkins() }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.recessedSurface)
    ) {
        // Real Push-Over Side Drawer behind the main Hub canvas
        if (drawerShiftPx > 1f) {
            HubPushOverDrawer(
                playerName = collection.selectedPlayerName,
                level = progression.effectiveLevel,
                rankTitle = progression.effectiveRank.title,
                isDark = prefs.darkStoneMode,
                isPremium = progression.isPremium,
                onOpenGame = onOpenGame,
                onOpenStoneSkins = onOpenStoneSkins,
                onOpenGuide = { onOpenGlobalGuide(null) },
                onOpenDailyPuzzle = { showDailyPuzzle = true },
                onOpenPremium = onOpenPremiumPaywall,
                onToggleTheme = onToggleTheme,
                onClose = { isDrawerOpen = false },
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }

        // Main Hub Surface (pushed right & softly scaled when drawer opens)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = drawerShiftPx
                    scaleX = contentScale
                    scaleY = contentScale
                    shape = RoundedCornerShape(contentCorner)
                    clip = contentCorner > 0.dp
                    shadowElevation = if (isDrawerOpen) 26f else 0f
                }
                .background(neu.surface)
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .nestedScroll(nestedScrollConnection)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Collapsing Brand Header (large title collapses smoothly on scroll)
                    val titleSizeSp = (28f - 8f * headerCollapseFraction).sp
                    val headerVertPad = (12f - 5f * headerCollapseFraction).dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = headerVertPad),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (prefs.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    isDrawerOpen = !isDrawerOpen
                                }
                                .testTag("hub_drawer_trigger"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((40f - 6f * headerCollapseFraction).dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.tsoro_launcher_art),
                                    contentDescription = "Open Tsoro quick menu",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "TSORO",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = titleSizeSp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = neu.ink,
                                        maxLines = 1
                                    )
                                    if (progression.isPremium) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFD99A2B).copy(alpha = 0.22f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WorkspacePremium,
                                                    contentDescription = "Royal Monthly",
                                                    tint = Color(0xFFD99A2B),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "ROYAL",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    ),
                                                    color = Color(0xFFB37812)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (headerCollapseFraction < 0.7f) {
                                    Text(
                                        text = "Zimbabwean Board Games",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = neu.terracotta,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer { alpha = (1f - headerCollapseFraction * 1.4f).coerceIn(0f, 1f) }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            HeritageTooltipIconButton(
                                tooltip = "Rules Guide",
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = "Guide",
                                onClick = { onOpenGlobalGuide(null) },
                                testTag = "hub_guide_button"
                            )
                            HeritageTooltipIconButton(
                                tooltip = if (prefs.darkStoneMode) "Light Stone" else "Dark Stone",
                                icon = if (prefs.darkStoneMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme",
                                onClick = onToggleTheme,
                                testTag = "hub_theme_toggle"
                            )
                        }
                    }

                    // Swipeable HorizontalPager preserving each tab's state & scroll offset
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        when (HubTab.entries[page]) {
                            HubTab.GAMES -> GamesLibraryBody(
                                prefs = prefs,
                                collection = collection,
                                progression = progression,
                                listState = gamesListState,
                                onClaimDaily = onClaimDailyBonus,
                                onOpenQuests = { scope.launch { pagerState.animateScrollToPage(HubTab.QUESTS.ordinal) } },
                                onOpenGame = onOpenGame,
                                onResumeGame = onResumeGame,
                                onShowRules = { rulesPreviewGame = it }
                            )
                            HubTab.QUESTS -> ProgressionHubBody(
                                progression = progression,
                                unlockedSkins = prefs.unlockedSkins,
                                isAdReady = isAdReady,
                                onClaimDaily = onClaimDailyBonus,
                                onDoubleDailyAd = onDoubleDailyBonusAd,
                                onClaimQuest = onClaimQuest,
                                onDoubleQuestAd = onDoubleQuestAd,
                                onClaimWeeklyChallenge = onClaimWeeklyChallenge,
                                onClaimAchievement = onClaimAchievement,
                                onUnlockDifficultyAd = onUnlockDifficultyAd,
                                onUnlockFeastRuleAd = onUnlockFeastRuleAd,
                                onUnlockSkinAd = onUnlockSkinAd,
                                onWatchBonusXpAd = onWatchBonusXpAd,
                                onOpenDailyPuzzle = { showDailyPuzzle = true },
                                onPlayStage = onPlayStage,
                                onUnlockStageAd = onUnlockStageAd,
                                formattedPremiumPrice = formattedPremiumPrice,
                                onOpenPremiumPaywall = onOpenPremiumPaywall,
                                scrollToTopTick = questsScrollToTopTick
                            )
                            HubTab.STATS -> StatsScreen(
                                prefs = prefs,
                                collection = collection,
                                onResetGameStats = onResetGameStats,
                                onResetAllStats = onResetAllStats,
                                listState = statsListState
                            )
                            HubTab.SETTINGS -> CollectionSettingsBody(
                                prefs = prefs,
                                playerName = collection.selectedPlayerName,
                                adaptiveAiEnabled = progression.adaptiveAiEnabled,
                                reminderEnabled = progression.reminderEnabled,
                                isPremium = progression.isPremium,
                                formattedPremiumPrice = formattedPremiumPrice,
                                onOpenPremiumPaywall = onOpenPremiumPaywall,
                                onToggleAdaptiveAi = onToggleAdaptiveAi,
                                onToggleReminder = onToggleReminder,
                                onSavePlayerName = onSavePlayerName,
                                onOpenRemaProfile = onOpenRemaProfile,
                                onOpenRemaOnboarding = onOpenRemaOnboarding,
                                onToggleTheme = onToggleTheme,
                                onToggleSound = onToggleSound,
                                onToggleHaptics = onToggleHaptics,
                                onOpenStoneSkins = onOpenStoneSkins,
                                onOpenGuide = { onOpenGlobalGuide(null) },
                                onStartTour = onStartTour,
                                onWatchBonusXpAd = onWatchBonusXpAd,
                                listState = settingsListState
                            )
                        }
                    }

                    // Compact AdMob strip separated from floating navigation dock
                    AdBannerPlaceholder(
                        adsRemoved = progression.isPremium || prefs.adsRemoved,
                        onRemoveAds = onOpenPremiumPaywall,
                        labelText = "Google AdMob",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                // Scrim tap closes push-over drawer or quick launch menu cleanly
                if (isDrawerOpen || isFabExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (isDrawerOpen) 0.08f else 0.18f))
                            .clickable {
                                isDrawerOpen = false
                                isFabExpanded = false
                            }
                    )
                }

                // Floating Pill Tab Bar + Morphing Quick-Play FAB anchored cleanly in thumb zone
                val bottomLift by animateDpAsState(
                    targetValue = if (progression.isPremium || prefs.adsRemoved) 14.dp else 56.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "pill_bottom_lift"
                )
                QuickPlayMorphMenu(
                    expanded = isFabExpanded,
                    savedGame = savedGame,
                    onDismiss = { isFabExpanded = false },
                    onResumeGame = onResumeGame,
                    onOpenGame = onOpenGame,
                    onOpenGuide = { onOpenGlobalGuide(null) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = bottomLift + 66.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = bottomLift),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FloatingPillTabBar(
                        activeTab = activeTab,
                        isCompact = barCompact,
                        hapticsEnabled = prefs.hapticsEnabled,
                        badges = badges,
                        shortcutsForTab = shortcutsForTab,
                        onSelectTab = selectOrScrollToTop,
                        onOpenSearch = {
                            isFabExpanded = false
                            showQuickSearch = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QuickPlayFabButton(
                        expanded = isFabExpanded,
                        hapticsEnabled = prefs.hapticsEnabled,
                        onToggle = { isFabExpanded = !isFabExpanded }
                    )
                }
            }
        }

        if (showQuickSearch) {
            HubQuickSearchSheet(
                collection = collection,
                onOpenGame = onOpenGame,
                onOpenGuide = onOpenGlobalGuide,
                onJumpToStats = { scope.launch { pagerState.animateScrollToPage(HubTab.STATS.ordinal) } },
                onDismiss = { showQuickSearch = false }
            )
        }

        rulesPreviewGame?.let { game ->
            GamePreviewModal(
                game = game,
                drawableRes = drawableForGame(game),
                hasSavedMatch = collection.savedStates.containsKey(game.id),
                onPlay = {
                    rulesPreviewGame = null
                    onOpenGame(game)
                },
                onOpenFullGuide = {
                    rulesPreviewGame = null
                    onOpenGlobalGuide(game)
                },
                onDismiss = { rulesPreviewGame = null }
            )
        }

        if (showDailyPuzzle) {
            val puzzle = remember(progression.lastPuzzleSolvedEpochDay) {
                DailyPuzzleEngine.puzzleForDay()
            }
            DailyPuzzleDialog(
                puzzle = puzzle,
                alreadySolved = !progression.canSolveDailyPuzzle,
                onSolved = { doubled ->
                    onSolveDailyPuzzle(puzzle.rewardXp, doubled)
                },
                onDismiss = { showDailyPuzzle = false }
            )
        }
    }
}

@Composable
private fun GamesLibraryBody(
    prefs: UserPrefsSnapshot,
    collection: CollectionPreferencesSnapshot,
    progression: ProgressionSnapshot,
    listState: LazyListState = rememberLazyListState(),
    onClaimDaily: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenGame: (GameId) -> Unit,
    onResumeGame: (GameId) -> Unit = onOpenGame,
    onShowRules: (GameId) -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val savedGame = remember(collection.savedStates, collection.recentlyPlayedIds) {
        val preferredOrder = collection.recentlyPlayedIds + GameId.entries.map { it.id }
        preferredOrder
            .distinct()
            .firstOrNull { collection.savedStates.containsKey(it) }
            ?.let { id -> GameId.entries.firstOrNull { it.id == id } }
    }

    // Reconcile lifetime counts without double-counting Tsoro 4-Row
    val totalPlayed = remember(collection.statsByGame, prefs.gamesPlayed) {
        GameId.entries.sumOf { game ->
            collection.statsByGame[game.id]?.gamesPlayed
                ?: if (game == GameId.TSORO_FOUR_ROW) prefs.gamesPlayed else 0
        }
    }
    val totalWon = remember(collection.statsByGame, prefs.gamesWon) {
        GameId.entries.sumOf { game ->
            collection.statsByGame[game.id]?.gamesWon
                ?: if (game == GameId.TSORO_FOUR_ROW) prefs.gamesWon else 0
        }
    }
    val winRateLabel = if (totalPlayed == 0) "N/A" else "${((totalWon * 100f) / totalPlayed).toInt()}%"

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = TsoroSpacing.lg, end = TsoroSpacing.lg, top = TsoroSpacing.xs, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(TsoroSpacing.md)
    ) {
        // 1. Player Progression Strip
        item {
            CompactStreakXpStrip(
                progression = progression,
                onClaimDaily = onClaimDaily,
                onOpenQuests = onOpenQuests
            )
        }

        // 2. Conditional Continue Playing Card — ONLY shown when an unfinished match actually exists
        if (savedGame != null) {
            item {
                NeumorphicBox(
                    cornerRadius = TsoroRadius.card,
                    elevation = 3.dp,
                    accentBorderColor = neu.amberGlow.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("continue_playing_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clickable { onResumeGame(savedGame) }
                    ) {
                        Image(
                            painter = painterResource(id = drawableForGame(savedGame)),
                            contentDescription = savedGame.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.86f),
                                            Color.Black.copy(alpha = 0.48f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = TsoroSpacing.lg, vertical = TsoroSpacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                HeritagePill(text = "CONTINUE PLAYING · SAVED", accentColor = neu.amberGlow)
                                Text(
                                    text = savedGame.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Unfinished match ready to resume",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            NeumorphicButton(
                                onClick = { onResumeGame(savedGame) },
                                cornerRadius = TsoroRadius.button,
                                surfaceColor = neu.emerald,
                                elevation = 0.dp,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("continue_playing_resume_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Resume", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Single Consistent Heritage Collection 2x2 Discovery Grid (No Duplicate Shortcuts)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(TsoroSpacing.sm)) {
                HeritageSectionHeader(
                    title = "Traditional Games",
                    subtitle = "Choose a game to view rules or start a match"
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TsoroSpacing.sm + 2.dp)) {
                    QuickGameTile(
                        game = GameId.TSORO_FOUR_ROW,
                        accent = neu.terracotta,
                        hasSave = collection.savedStates.containsKey(GameId.TSORO_FOUR_ROW.id),
                        onClick = { onShowRules(GameId.TSORO_FOUR_ROW) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickGameTile(
                        game = GameId.DRAFT,
                        accent = neu.emerald,
                        hasSave = collection.savedStates.containsKey(GameId.DRAFT.id),
                        onClick = { onShowRules(GameId.DRAFT) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TsoroSpacing.sm + 2.dp)) {
                    QuickGameTile(
                        game = GameId.YEMATATU,
                        accent = neu.emerald,
                        hasSave = collection.savedStates.containsKey(GameId.YEMATATU.id),
                        onClick = { onShowRules(GameId.YEMATATU) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickGameTile(
                        game = GameId.YEMUTWELVE,
                        accent = neu.amberGlow,
                        hasSave = collection.savedStates.containsKey(GameId.YEMUTWELVE.id),
                        onClick = { onShowRules(GameId.YEMUTWELVE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Compact Honest Snapshot Bar (shows N/A when no matches completed)
        item {
            NeumorphicBox(
                isInset = true,
                cornerRadius = TsoroRadius.cardSmall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = TsoroSpacing.md, horizontal = TsoroSpacing.md),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStat("Played", totalPlayed.toString(), neu.ink)
                    MiniStat("Win Rate", winRateLabel, if (totalPlayed == 0) neu.mutedInk else neu.emerald)
                    MiniStat("Best Streak", collection.bestStreakAcrossGames.toString(), neu.terracotta)
                    MiniStat("Saved", collection.unfinishedMatchCount.toString(), neu.amberGlow)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(TsoroSpacing.xs)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionSettingsBody(
    prefs: UserPrefsSnapshot,
    playerName: String,
    adaptiveAiEnabled: Boolean,
    reminderEnabled: Boolean,
    isPremium: Boolean,
    formattedPremiumPrice: String?,
    onOpenPremiumPaywall: () -> Unit,
    onToggleAdaptiveAi: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onSavePlayerName: (String) -> Unit,
    onOpenRemaProfile: () -> Unit = {},
    onOpenRemaOnboarding: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenStoneSkins: () -> Unit,
    onOpenGuide: () -> Unit,
    onStartTour: () -> Unit,
    onWatchBonusXpAd: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val adState by AdMobManager.state.collectAsStateWithLifecycle()
    var draftName by remember(playerName) { mutableStateOf(playerName) }
    var effectsVolume by remember { mutableFloatStateOf(TsoroFeedback.getSavedVolume(context)) }
    var reminderHour by remember { mutableIntStateOf(StreakReminderScheduler.getSavedReminderHour(context)) }
    var showReminderWheel by remember { mutableStateOf(false) }
    val reminderHours = remember { (6..22).toList() }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            StreakReminderScheduler.scheduleDailyReminder(context, reminderHour)
            onToggleReminder(true)
            Toast.makeText(
                context,
                "Daily streak reminder enabled (${StreakReminderScheduler.formatHourLabel(reminderHour)})",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            onToggleReminder(false)
            Toast.makeText(context, "Notification permission denied — reminders stay off", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Player Profile", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it.take(28) },
                            singleLine = true,
                            label = { Text("Display Name") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        NeumorphicButton(
                            onClick = { onSavePlayerName(draftName) },
                            cornerRadius = 14.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("Save", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeumorphicButton(
                            onClick = onOpenRemaProfile,
                            cornerRadius = 14.dp,
                            surfaceColor = neu.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_open_rema_profile_button")
                        ) {
                            Text(
                                text = "Account & Profile",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.emerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        NeumorphicButton(
                            onClick = onOpenRemaOnboarding,
                            cornerRadius = 14.dp,
                            surfaceColor = neu.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_open_rema_onboarding_button")
                        ) {
                            Text(
                                text = "Profile Wizard",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.terracotta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            NeumorphicToggleRow("Dark Stone Theme", "Carved charcoal Neumorphic surface", prefs.darkStoneMode, { onToggleTheme() })
        }
        item {
            NeumorphicToggleRow("Sound Effects", "SoundPool wood clicks, pebble slides & stone acoustics", prefs.soundEnabled, { onToggleSound() })
        }
        if (prefs.soundEnabled) {
            item {
                HeritageSliderRow(
                    title = "Effects Volume",
                    valueLabel = "${(effectsVolume * 100).toInt()}%",
                    value = effectsVolume,
                    onValueChange = { next ->
                        effectsVolume = next
                        TsoroFeedback.setSavedVolume(context, next)
                    },
                    testTag = "settings_volume_slider"
                )
            }
        }
        item {
            NeumorphicToggleRow("Haptic Feedback", "Tactile vibration ticks & capture pulses", prefs.hapticsEnabled, { onToggleHaptics() })
        }
        item {
            NeumorphicToggleRow(
                title = "Adaptive Smart AI",
                subtitle = "Learns from your form so matches stay fun & fair",
                checked = adaptiveAiEnabled,
                onCheckedChange = { onToggleAdaptiveAi() },
                testTagName = "settings_adaptive_ai_toggle"
            )
        }
        item {
            NeumorphicToggleRow(
                title = "Daily Streak Reminders",
                subtitle = "Evening nudge around ${StreakReminderScheduler.formatHourLabel(reminderHour)} to keep your XP streak alive",
                checked = reminderEnabled,
                onCheckedChange = { enable ->
                    if (enable) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            StreakReminderScheduler.scheduleDailyReminder(context, reminderHour)
                            onToggleReminder(true)
                        }
                    } else {
                        StreakReminderScheduler.cancelDailyReminder(context)
                        onToggleReminder(false)
                    }
                },
                testTagName = "settings_reminder_toggle"
            )
        }
        if (reminderEnabled) {
            item {
                NeumorphicButton(
                    onClick = { showReminderWheel = true },
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_reminder_time_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = neu.terracotta, modifier = Modifier.size(18.dp))
                            Text("Reminder Time", style = MaterialTheme.typography.labelLarge, color = neu.ink)
                        }
                        Text(
                            text = StreakReminderScheduler.formatHourLabel(reminderHour),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = neu.terracotta
                        )
                    }
                }
            }
        }
        item {
            RoyalPremiumBannerCard(
                isPremium = isPremium,
                formattedPrice = formattedPremiumPrice,
                onOpenPaywall = onOpenPremiumPaywall
            )
        }
        item {
            AdMobStatusCard(
                isPremium = isPremium,
                onOpenPremiumPaywall = onOpenPremiumPaywall,
                onWatchBonusXpAd = onWatchBonusXpAd
            )
        }
        if (adState.isPrivacyOptionsRequired) {
            item {
                NeumorphicButton(
                    onClick = {
                        val hostActivity = context as? Activity ?: return@NeumorphicButton
                        AdMobManager.showPrivacyOptionsForm(hostActivity) { errorMsg ->
                            if (!errorMsg.isNullOrBlank()) {
                                Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_privacy_options_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.ad_privacy_choices),
                            color = neu.ink,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        item {
            NeumorphicButton(
                onClick = onOpenStoneSkins,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = neu.amberGlow, modifier = Modifier.size(18.dp))
                    Text("Tsoro Pebble Skins (${prefs.selectedSkin.displayName})", color = neu.ink, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item {
            NeumorphicButton(
                onClick = onOpenGuide,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = neu.terracotta, modifier = Modifier.size(18.dp))
                    Text("Rules Handbook & Animated Guides", color = neu.ink, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item {
            NeumorphicButton(
                onClick = onStartTour,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(18.dp))
                    Text("Replay 4-Slide Animated Tour", color = neu.ink, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showReminderWheel) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftIdx by remember(reminderHour) {
            mutableIntStateOf(reminderHours.indexOf(reminderHour).coerceAtLeast(0))
        }
        ModalBottomSheet(
            onDismissRequest = { showReminderWheel = false },
            sheetState = sheetState,
            containerColor = neu.surface,
            contentColor = neu.ink,
            dragHandle = { BottomSheetDefaults.DragHandle(color = neu.mutedInk.copy(alpha = 0.45f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Daily Reminder Time",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = "Spin to choose your preferred hour for streak reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = neu.mutedInk
                )
                HeritageWheelPicker(
                    options = reminderHours.map { StreakReminderScheduler.formatHourLabel(it) },
                    selectedIndex = draftIdx,
                    onSelectedIndexChanged = { draftIdx = it }
                )
                NeumorphicButton(
                    onClick = {
                        val chosen = reminderHours.getOrElse(draftIdx) { StreakReminderScheduler.DEFAULT_REMINDER_HOUR }
                        reminderHour = chosen
                        StreakReminderScheduler.scheduleDailyReminder(context, chosen)
                        showReminderWheel = false
                        Toast.makeText(
                            context,
                            "Reminder set for ${StreakReminderScheduler.formatHourLabel(chosen)}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    cornerRadius = 16.dp,
                    surfaceColor = neu.terracotta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_reminder_time_save")
                ) {
                    Text("Save Reminder Time", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun QuickGameTile(
    game: GameId,
    accent: Color,
    hasSave: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NeumorphicBox(
        cornerRadius = 20.dp,
        elevation = 7.dp,
        modifier = modifier
            .height(132.dp)
            .clickable { onClick() }
            .testTag("quick_grid_${game.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = drawableForGame(game)),
                contentDescription = "Preview ${game.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.22f),
                                Color.Black.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = game.estimatedMinutes,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
                if (hasSave) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFE9B44C))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SAVED",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF281904)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = game.shortTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = game.difficultyLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFFE9B44C),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    val neu = LocalNeumorphicColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = neu.mutedInk)
    }
}
