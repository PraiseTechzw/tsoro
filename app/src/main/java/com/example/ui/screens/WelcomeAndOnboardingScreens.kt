package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.components.AnimatedGameBoardPreview
import com.example.core.components.ArenaBackdrop
import com.example.core.models.GameId
import com.example.engine.StoneSkin
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import kotlinx.coroutines.launch

private fun drawableForTourGame(gameId: GameId): Int = when (gameId) {
    GameId.TSORO_FOUR_ROW -> R.drawable.img_game_tsoro_mancala_1797626172983
    GameId.YEMATATU -> R.drawable.img_yematatu_clean_1797626189936
    GameId.YEMUTWELVE -> R.drawable.img_game_yemutwelve_1797626174723
    GameId.DRAFT -> R.drawable.img_game_draft_1797626172684
}

private fun tourPageForGame(gameId: GameId): Int = when (gameId) {
    GameId.TSORO_FOUR_ROW -> 1
    GameId.YEMATATU, GameId.YEMUTWELVE -> 2
    GameId.DRAFT -> 3
}

@Composable
fun WelcomeScreen(
    skin: StoneSkin,
    onStartTour: () -> Unit,
    onPlayNow: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenGameTour: (GameId) -> Unit = { onStartTour() },
    onPersonalize: () -> Unit = onPlayNow,
    onTryTutorial: () -> Unit = onStartTour
) {
    val neu = LocalNeumorphicColors.current
    val pulse = rememberInfiniteTransition(label = "welcome_mosaic")
    val floatY by pulse.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mosaic_float"
    )

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.62f,
        lightScrimAlpha = 0.14f
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            val isCompact = maxHeight < 700.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (maxWidth < 360.dp) 14.dp else 20.dp, vertical = if (isCompact) 10.dp else 14.dp),
                verticalArrangement = if (isCompact) Arrangement.spacedBy(12.dp) else Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar: Collection badge + Guide shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF2B170B).copy(alpha = 0.82f))
                            .border(1.dp, Color(0xFFE9B44C).copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "4 CLASSIC GAMES · OFFLINE-FIRST",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF3D9A4)
                        )
                    }

                    NeumorphicButton(
                        onClick = onOpenGuide,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("welcome_guide_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = "Open Collection Guide",
                                tint = neu.ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Guide",
                                style = MaterialTheme.typography.labelLarge,
                                color = neu.ink
                            )
                        }
                    }
                }

                // Hero 2x2 Selectable Mosaic of all 4 Zimbabwean games
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NeumorphicBox(
                        cornerRadius = 26.dp,
                        elevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = floatY }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WelcomeGameTile(
                                    drawableRes = R.drawable.img_game_tsoro_mancala_1797626172983,
                                    title = "Tsoro 4-Row",
                                    tag = "Mancala",
                                    accent = neu.terracotta,
                                    onClick = { onOpenGameTour(GameId.TSORO_FOUR_ROW) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("welcome_tile_tsoro_four_row")
                                )
                                WelcomeGameTile(
                                    drawableRes = R.drawable.img_game_draft_1797626172684,
                                    title = "Draft 8×8",
                                    tag = "Draughts",
                                    accent = neu.emerald,
                                    onClick = { onOpenGameTour(GameId.DRAFT) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("welcome_tile_draft")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WelcomeGameTile(
                                    drawableRes = R.drawable.img_yematatu_clean_1797626189936,
                                    title = "Yematatu",
                                    tag = "Triangle",
                                    accent = neu.emerald,
                                    onClick = { onOpenGameTour(GameId.YEMATATU) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("welcome_tile_yematatu")
                                )
                                WelcomeGameTile(
                                    drawableRes = R.drawable.img_game_yemutwelve_1797626174723,
                                    title = "Yemutwelve",
                                    tag = "Mills",
                                    accent = neu.amberGlow,
                                    onClick = { onOpenGameTour(GameId.YEMUTWELVE) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("welcome_tile_yemutwelve")
                                )
                            }
                        }
                    }

                    // Title + subtle tap hint inside a crisp readable veil
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(neu.surface.copy(alpha = if (neu.isDark) 0.78f else 0.84f))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Zimbabwean Board Games",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = neu.ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap any game above to tour its rules, personalize your setup, or jump straight into the hub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = neu.mutedInk,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OnboardingStepChip(
                                number = "1",
                                label = "Tour Games",
                                accent = neu.terracotta,
                                onClick = onStartTour,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("welcome_step_tour")
                            )
                            OnboardingStepChip(
                                number = "2",
                                label = "Live Capture",
                                accent = neu.emerald,
                                onClick = onTryTutorial,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("welcome_step_tutorial")
                            )
                            OnboardingStepChip(
                                number = "3",
                                label = "Personalize",
                                accent = neu.amberGlow,
                                onClick = onPersonalize,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("welcome_setup_button")
                            )
                        }
                    }
                }

                // Bottom Thumb-Zone Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        onClick = onPlayNow,
                        cornerRadius = 20.dp,
                        surfaceColor = neu.emerald,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("welcome_play_now_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Explore Games Hub",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    NeumorphicButton(
                        onClick = onStartTour,
                        cornerRadius = 20.dp,
                        surfaceColor = neu.terracotta,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("welcome_start_tour_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Start Interactive Tour",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeGameTile(
    drawableRes: Int,
    title: String,
    tag: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1.30f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "Tour $title",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.74f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.94f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (accent.luminanceSafeDark()) Color.Black else Color.White
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = Color(0xFFFFE5A0).copy(alpha = 0.9f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun Color.luminanceSafeDark(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.65f

@Composable
fun OnboardingCarouselScreen(
    skin: StoneSkin,
    initialFocusGame: GameId? = null,
    onTryLiveTutorial: () -> Unit,
    onSkipToMenu: () -> Unit,
    onBack: () -> Unit,
    onLaunchGame: (GameId) -> Unit = { onSkipToMenu() },
    onOpenGuide: (GameId?) -> Unit = {},
    onOpenSetup: (() -> Unit)? = null
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    val initialPage = initialFocusGame?.let(::tourPageForGame) ?: 0
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var selectedDualGame by remember(initialFocusGame) {
        mutableStateOf(
            if (initialFocusGame == GameId.YEMUTWELVE) GameId.YEMUTWELVE else GameId.YEMATATU
        )
    }

    LaunchedEffect(initialFocusGame) {
        if (initialFocusGame != null) {
            val target = tourPageForGame(initialFocusGame)
            if (initialFocusGame == GameId.YEMATATU || initialFocusGame == GameId.YEMUTWELVE) {
                selectedDualGame = initialFocusGame
            }
            pagerState.animateScrollToPage(target)
        }
    }

    val sectionLabels = listOf("Pick a Game", "Tsoro 4-Row", "Yematatu & 12", "Draft 8×8")

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.64f,
        lightScrimAlpha = 0.14f
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header row: Back, Step label & Skip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeumorphicButton(
                            onClick = onBack,
                            cornerRadius = 15.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("carousel_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = neu.ink
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF2B170B).copy(alpha = 0.84f))
                                .border(1.dp, Color(0xFFE9B44C).copy(alpha = 0.45f), CircleShape)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "TOUR · ${pagerState.currentPage + 1} / 4",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFF3D9A4)
                            )
                        }

                        TextButton(
                            onClick = onSkipToMenu,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("carousel_skip_button")
                        ) {
                            Text(
                                text = "Open Hub",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (neu.isDark) Color(0xFFF3E2C7) else Color(0xFF3E2213)
                            )
                        }
                    }

                    // Selectable tour chip bar so users can jump straight to any game tour
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sectionLabels.forEachIndexed { idx, label ->
                            val selected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) neu.terracotta else neu.surface.copy(alpha = if (neu.isDark) 0.86f else 0.90f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) Color(0xFFFFD89E).copy(alpha = 0.6f) else neu.border,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                                    .padding(horizontal = 14.dp)
                                    .testTag("tour_chip_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) Color.White else neu.ink,
                                    maxLines = 1
                                )
                            }
                        }
                        if (onOpenSetup != null) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(neu.emerald.copy(alpha = 0.16f))
                                    .border(1.dp, neu.emerald.copy(alpha = 0.6f), CircleShape)
                                    .clickable(onClick = onOpenSetup)
                                    .padding(horizontal = 14.dp)
                                    .testTag("tour_chip_setup"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Personalize",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = neu.emerald,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 4-Slide Selectable Animated Heritage Tour
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp)
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (page) {
                            0 -> SlideCollectionOverview(
                                onSelectGameTour = { game ->
                                    if (game == GameId.YEMATATU || game == GameId.YEMUTWELVE) {
                                        selectedDualGame = game
                                    }
                                    scope.launch { pagerState.animateScrollToPage(tourPageForGame(game)) }
                                },
                                onTryLiveTutorial = onTryLiveTutorial
                            )

                            1 -> SlideDedicatedGameTour(
                                gameId = GameId.TSORO_FOUR_ROW,
                                heading = "Tsoro · 4-Row Mancala",
                                badge = "FLAGSHIP · 2×6 OR 2×8",
                                accent = neu.terracotta,
                                ruleBlocks = listOf(
                                    "Goal" to "Capture all stones in your opponent's front row or leave them with no legal moves.",
                                    "Sowing & Cascade" to "Scoop any pit on your side and sow counter-clockwise. Landing on an occupied pit triggers a Cascade.",
                                    "Capture Column" to "Finish inside an EMPTY pit on your front (inner) row to sweep both opposite enemy pits."
                                ),
                                onPlayNow = { onLaunchGame(GameId.TSORO_FOUR_ROW) },
                                onOpenFullRules = { onOpenGuide(GameId.TSORO_FOUR_ROW) }
                            )

                            2 -> SlideDualTraditionalGames(
                                selectedGame = selectedDualGame,
                                onSelectGame = { selectedDualGame = it },
                                onPlayNow = onLaunchGame,
                                onOpenFullRules = onOpenGuide
                            )

                            else -> SlideDraftAndModes(
                                onPlayNow = { onLaunchGame(GameId.DRAFT) },
                                onOpenFullRules = { onOpenGuide(GameId.DRAFT) }
                            )
                        }
                    }
                }

                // Tappable Indicator Dots + Bottom Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) { idx ->
                            val active = pagerState.currentPage == idx
                            val width by animateDpAsState(
                                targetValue = if (active) 28.dp else 8.dp,
                                animationSpec = spring(),
                                label = "dot_width"
                            )
                            val color by animateColorAsState(
                                targetValue = if (active) neu.terracotta else Color(0xFF4E3422).copy(alpha = 0.55f),
                                label = "dot_color"
                            )
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(width)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                            )
                        }
                    }

                    val isLastPage = pagerState.currentPage == 3
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLastPage) {
                            NeumorphicButton(
                                onClick = onSkipToMenu,
                                cornerRadius = 18.dp,
                                surfaceColor = neu.surface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("carousel_open_hub_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = neu.ink, modifier = Modifier.size(18.dp))
                                    Text("Open Hub", color = neu.ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }

                        NeumorphicButton(
                            onClick = {
                                if (isLastPage) {
                                    onTryLiveTutorial()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                            },
                            cornerRadius = 18.dp,
                            surfaceColor = if (isLastPage) neu.emerald else neu.terracotta,
                            modifier = Modifier
                                .weight(if (isLastPage) 1.35f else 1f)
                                .height(52.dp)
                                .testTag("carousel_next_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isLastPage) "Try Live Tutorial" else "Next",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Icon(
                                    imageVector = if (isLastPage) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideCollectionOverview(
    onSelectGameTour: (GameId) -> Unit,
    onTryLiveTutorial: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 24.dp, elevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Choose Your Tour",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tap any game below to jump straight to its animated walkthrough, rules breakdown, and quick-play launch.",
                style = MaterialTheme.typography.bodySmall,
                color = neu.mutedInk,
                textAlign = TextAlign.Center
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TourGameRow(GameId.TSORO_FOUR_ROW, "2×6 or 2×8 carved bowls · Cascade & capture", neu.terracotta) {
                    onSelectGameTour(GameId.TSORO_FOUR_ROW)
                }
                TourGameRow(GameId.YEMATATU, "7-point walnut triangle · Slide, jump & align 3", neu.emerald) {
                    onSelectGameTour(GameId.YEMATATU)
                }
                TourGameRow(GameId.YEMUTWELVE, "3 brass squares · Form mills & flying stones", neu.amberGlow) {
                    onSelectGameTour(GameId.YEMUTWELVE)
                }
                TourGameRow(GameId.DRAFT, "8×8 board · Multi-jumps, Flying Kings & Blowing", neu.terracotta) {
                    onSelectGameTour(GameId.DRAFT)
                }
            }

            NeumorphicButton(
                onClick = onTryLiveTutorial,
                cornerRadius = 15.dp,
                surfaceColor = neu.emerald,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tour_overview_try_live")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Jump to 5-Second Live Capture Tutorial",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TourGameRow(
    game: GameId,
    summary: String,
    accent: Color,
    onClick: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tour_select_${game.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Image(
                    painter = painterResource(id = drawableForTourGame(game)),
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk,
                    maxLines = 2
                )
                Text(
                    text = game.estimatedMinutes,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open ${game.title} tour",
                tint = neu.mutedInk,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SlideDedicatedGameTour(
    gameId: GameId,
    heading: String,
    badge: String,
    accent: Color,
    ruleBlocks: List<Pair<String, String>>,
    onPlayNow: () -> Unit,
    onOpenFullRules: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 24.dp, elevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TourPhotoHeader(gameId = gameId, heading = heading, badge = badge, accent = accent)
            AnimatedGameBoardPreview(gameId = gameId, showCaption = true, compact = true)
            ruleBlocks.forEach { (title, body) ->
                TourInfoBlock(title, body, accent)
            }
            TourQuickActionsRow(
                gameId = gameId,
                playLabel = "Play ${gameId.shortTitle}",
                accent = neu.emerald,
                onPlayNow = onPlayNow,
                onOpenFullRules = onOpenFullRules
            )
        }
    }
}

@Composable
private fun SlideDualTraditionalGames(
    selectedGame: GameId,
    onSelectGame: (GameId) -> Unit,
    onPlayNow: (GameId) -> Unit,
    onOpenFullRules: (GameId) -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 24.dp, elevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Proper selectable toggle so users focus on ONE rich walkthrough at a time
            NeumorphicBox(isInset = true, cornerRadius = 15.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        GameId.YEMATATU to "Yematatu (7)",
                        GameId.YEMUTWELVE to "Yemutwelve (24)"
                    ).forEach { (game, label) ->
                        val active = selectedGame == game
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) neu.terracotta else Color.Transparent)
                                .clickable { onSelectGame(game) }
                                .testTag("tour_dual_tab_${game.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (active) Color.White else neu.mutedInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = selectedGame,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "dual_tour_switch"
            ) { activeGame ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (activeGame == GameId.YEMATATU) {
                        TourPhotoHeader(
                            gameId = GameId.YEMATATU,
                            heading = "Tsoro Yematatu",
                            badge = "7-POINT TRIANGLE · 3 STONES",
                            accent = neu.emerald
                        )
                        AnimatedGameBoardPreview(gameId = GameId.YEMATATU, showCaption = true, compact = true)
                        TourInfoBlock("Phase 1 · Place", "Take turns placing 3 emerald jade vs 3 terracotta agate stones on any empty socket.", neu.emerald)
                        TourInfoBlock("Phase 2 · Slide or Jump", "Slide along carved grooves or jump straight to complete 3-in-a-row along any line through the triangle.", neu.emerald)
                    } else {
                        TourPhotoHeader(
                            gameId = GameId.YEMUTWELVE,
                            heading = "Tsoro Yemutwelve",
                            badge = "24 NODES · 12 STONES & MILLS",
                            accent = neu.amberGlow
                        )
                        AnimatedGameBoardPreview(gameId = GameId.YEMUTWELVE, showCaption = true, compact = true)
                        TourInfoBlock("Form Mills", "Line up 3 stones along any brass square, crossbar, or diagonal to immediately remove an enemy stone.", neu.amberGlow)
                        TourInfoBlock("Flying Endgame", "Drop down to 3 stones and unlock flying to any empty brass intersection — customizable in house rules.", neu.amberGlow)
                    }

                    TourQuickActionsRow(
                        gameId = activeGame,
                        playLabel = "Play ${activeGame.shortTitle}",
                        accent = neu.emerald,
                        onPlayNow = { onPlayNow(activeGame) },
                        onOpenFullRules = { onOpenFullRules(activeGame) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideDraftAndModes(
    onPlayNow: () -> Unit,
    onOpenFullRules: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 24.dp, elevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TourPhotoHeader(
                gameId = GameId.DRAFT,
                heading = "Draft (8×8) & Modes",
                badge = "FLYING KINGS · KUFURIDZA",
                accent = neu.terracotta
            )
            AnimatedGameBoardPreview(gameId = GameId.DRAFT, showCaption = true, compact = true)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeMiniPill(Icons.Rounded.Psychology, "vs AI", neu.terracotta, Modifier.weight(1f))
                ModeMiniPill(Icons.Rounded.Group, "Local 2P", neu.emerald, Modifier.weight(1f))
                ModeMiniPill(Icons.Rounded.Public, "Online", neu.amberGlow, Modifier.weight(1f))
            }

            TourInfoBlock(
                title = "House Rules & Controls",
                body = "Choose Short or Flying Kings, backward captures, mandatory multi-jumps, interactive Kufuridza (Blowing), and Practice Mode hints.",
                accent = neu.terracotta
            )

            TourQuickActionsRow(
                gameId = GameId.DRAFT,
                playLabel = "Play Draft 8×8",
                accent = neu.emerald,
                onPlayNow = onPlayNow,
                onOpenFullRules = onOpenFullRules
            )
        }
    }
}

@Composable
private fun TourPhotoHeader(
    gameId: GameId,
    heading: String,
    badge: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Image(
            painter = painterResource(id = drawableForTourGame(gameId)),
            contentDescription = heading,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.18f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.92f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (accent.luminanceSafeDark()) Color(0xFF281904) else Color.White
                )
            }
            Text(
                text = heading,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
        }
    }
}

@Composable
private fun TourQuickActionsRow(
    gameId: GameId,
    playLabel: String,
    accent: Color,
    onPlayNow: () -> Unit,
    onOpenFullRules: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NeumorphicButton(
            onClick = onOpenFullRules,
            cornerRadius = 14.dp,
            modifier = Modifier
                .weight(0.95f)
                .height(48.dp)
                .testTag("tour_rules_${gameId.id}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = neu.ink, modifier = Modifier.size(16.dp))
                Text("Full Rules", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = neu.ink)
            }
        }
        NeumorphicButton(
            onClick = onPlayNow,
            cornerRadius = 14.dp,
            surfaceColor = accent,
            modifier = Modifier
                .weight(1.15f)
                .height(48.dp)
                .testTag("tour_play_${gameId.id}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(playLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
            }
        }
    }
}

@Composable
private fun TourInfoBlock(title: String, body: String, accent: Color) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(isInset = true, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = neu.mutedInk
            )
        }
    }
}

@Composable
private fun ModeMiniPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(isInset = true, cornerRadius = 14.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
        }
    }
}

@Composable
private fun OnboardingStepChip(
    number: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                color = if (accent.luminanceSafeDark()) Color(0xFF281904) else Color.White
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = neu.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

