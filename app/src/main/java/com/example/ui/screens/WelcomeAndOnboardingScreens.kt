package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.components.AnimatedGameBoardPreview
import com.example.core.models.GameId
import com.example.engine.StoneSkin
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    skin: StoneSkin,
    onStartTour: () -> Unit,
    onPlayNow: () -> Unit,
    onOpenGuide: () -> Unit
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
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
                        .background(neu.terracotta.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "4 CLASSIC GAMES · OFFLINE-FIRST",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = neu.terracotta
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

            // Hero 2x2 Mosaic of all 4 Zimbabwean games
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NeumorphicBox(
                    cornerRadius = 28.dp,
                    elevation = 10.dp,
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
                                modifier = Modifier.weight(1f)
                            )
                            WelcomeGameTile(
                                drawableRes = R.drawable.img_game_draft_1797626172684,
                                title = "Draft 8×8",
                                tag = "Draughts",
                                accent = neu.emerald,
                                modifier = Modifier.weight(1f)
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
                                modifier = Modifier.weight(1f)
                            )
                            WelcomeGameTile(
                                drawableRes = R.drawable.img_game_yemutwelve_1797626174723,
                                title = "Yemutwelve",
                                tag = "Mills",
                                accent = neu.amberGlow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Zimbabwean Board Games",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.ink,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Explore Tsoro 4-Row, Tsoro Yematatu, Tsoro Yemutwelve, and Draft — each with animated guides, smart AI, and Pass & Play.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            // Bottom Thumb-Zone Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NeumorphicButton(
                    onClick = onPlayNow,
                    cornerRadius = 20.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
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
                        .height(54.dp)
                        .testTag("welcome_start_tour_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Start Animated Tour",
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

@Composable
private fun WelcomeGameTile(
    drawableRes: Int,
    title: String,
    tag: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1.32f)
            .clip(RoundedCornerShape(18.dp))
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.72f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.92f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (accent.luminanceSafeDark()) Color.Black else Color.White
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

private fun Color.luminanceSafeDark(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.65f

@Composable
fun OnboardingCarouselScreen(
    skin: StoneSkin,
    onTryLiveTutorial: () -> Unit,
    onSkipToMenu: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header row: Back, Step label & Skip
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

                Text(
                    text = "TOUR · ${pagerState.currentPage + 1} / 4",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = neu.terracotta
                )

                TextButton(
                    onClick = onSkipToMenu,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("carousel_skip_button")
                ) {
                    Text(
                        text = "Open Hub",
                        style = MaterialTheme.typography.labelLarge,
                        color = neu.mutedInk
                    )
                }
            }

            // 4-Slide Animated Collection Tour
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (page) {
                        0 -> SlideCollectionOverview()
                        1 -> SlideSingleGameTour(
                            gameId = GameId.TSORO_FOUR_ROW,
                            heading = "Tsoro · 4-Row Mancala",
                            layoutSummary = "2 rows per player (6 or 8 pits each). Never sow onto the opponent's half.",
                            movementSummary = "Pick up all pebbles from any pit on your side and drop counter-clockwise. Landing in an occupied pit chains a Cascade; landing in an empty front pit captures both opposite enemy pits."
                        )
                        2 -> SlideDualTraditionalGames()
                        else -> SlideDraftAndModes()
                    }
                }
            }

            // Animated Indicator Dots + Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            targetValue = if (active) neu.terracotta else neu.darkShadow.copy(alpha = 0.5f),
                            label = "dot_color"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(color)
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
                                .height(54.dp)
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
                            .height(54.dp)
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

@Composable
private fun SlideCollectionOverview() {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 26.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "One Hub, Four Heritage Games",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Switch effortlessly from the Games Hub. Tap any card's info icon to inspect its animated board layout, rules, and modes before you play.",
                style = MaterialTheme.typography.bodySmall,
                color = neu.mutedInk,
                textAlign = TextAlign.Center
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TourGameRow(GameId.TSORO_FOUR_ROW, "2×6 or 2×8 carved pit rows · Cascade & capture", neu.terracotta)
                TourGameRow(GameId.YEMATATU, "7-point triangle · Slide, jump & align 3", neu.emerald)
                TourGameRow(GameId.YEMUTWELVE, "3 concentric squares · Mills & flying stones", neu.amberGlow)
                TourGameRow(GameId.DRAFT, "8×8 board · Multi-jumps, Flying Kings & Blowing", neu.terracotta)
            }
        }
    }
}

@Composable
private fun TourGameRow(game: GameId, summary: String, accent: Color) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(isInset = true, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
            }
            Text(
                text = game.estimatedMinutes,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun SlideSingleGameTour(
    gameId: GameId,
    heading: String,
    layoutSummary: String,
    movementSummary: String
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 26.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            AnimatedGameBoardPreview(gameId = gameId, showCaption = true)
            TourInfoBlock("Board Layout", layoutSummary)
            TourInfoBlock("Movement & Goal", movementSummary)
        }
    }
}

@Composable
private fun SlideDualTraditionalGames() {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 26.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Yematatu & Yemutwelve",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedGameBoardPreview(gameId = GameId.YEMATATU, showCaption = false, compact = true)
                    Text("Yematatu", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                    Text("7 points · 3 pieces\nSlide or jump straight", style = MaterialTheme.typography.labelSmall, color = neu.mutedInk, textAlign = TextAlign.Center)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedGameBoardPreview(gameId = GameId.YEMUTWELVE, showCaption = false, compact = true)
                    Text("Yemutwelve", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                    Text("24 nodes · 12 stones\nMills & flying endgame", style = MaterialTheme.typography.labelSmall, color = neu.mutedInk, textAlign = TextAlign.Center)
                }
            }
            TourInfoBlock(
                title = "Independent Engines & Rules",
                body = "Both games include Beginner, Intermediate, and Expert AI, move history, undo, mid-match auto-save, and toggleable Yemutwelve house rules."
            )
        }
    }
}

@Composable
private fun SlideDraftAndModes() {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(cornerRadius = 26.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Draft (8×8) & Ways to Play",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            AnimatedGameBoardPreview(gameId = GameId.DRAFT, showCaption = true, compact = true)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeMiniPill(Icons.Rounded.Psychology, "vs AI", neu.terracotta, Modifier.weight(1f))
                ModeMiniPill(Icons.Rounded.Group, "Local 2P", neu.emerald, Modifier.weight(1f))
                ModeMiniPill(Icons.Rounded.Public, "Tsoro Online", neu.amberGlow, Modifier.weight(1f))
            }

            TourInfoBlock(
                title = "House Rules & Controls",
                body = "Draft supports Short & Flying Kings, backward captures, mandatory multi-jumps, interactive Kufuridza (Blowing), and Practice Mode hints."
            )
        }
    }
}

@Composable
private fun TourInfoBlock(title: String, body: String) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(isInset = true, cornerRadius = 15.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = neu.terracotta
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
