package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.components.CarvedWoodBoardFrame
import com.example.core.components.GameResultDialog
import com.example.core.components.ParticleBurstOverlay
import com.example.core.models.MatchOutcome
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.engine.Player
import com.example.engine.TsoroBoardState
import com.example.engine.TsoroEngine
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.GamePit
import com.example.ui.components.HeritageActionSheet
import com.example.ui.components.HeritageOverflowMenu
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.SheetActionItem
import com.example.ui.components.StonePebble
import com.example.ui.theme.LocalNeumorphicColors
import com.example.viewmodel.TsoroUiState
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameScreen(
    state: TsoroUiState,
    onPreviewStart: (Player, Int) -> Unit,
    onPreviewCancel: () -> Unit,
    onTapPit: (Player, Int) -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onBackToMenu: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenHowToPlay: () -> Unit,
    onRemoveAds: () -> Unit = {},
    onDoubleMatchXpAd: () -> Unit = {},
    onAdvanceTour: () -> Unit = {},
    onPrevTour: () -> Unit = {},
    onSkipTour: () -> Unit = {},
    isPremium: Boolean = false
) {
    BackHandler { onBackToMenu() }

    val neu = LocalNeumorphicColors.current
    val board = state.board
    val cols = board.rules.pitsPerRow
    val isPassAndPlay = state.gameMode == GameMode.PASS_AND_PLAY
    val preview = state.movePreview
    val highlights = state.highlights
    val density = LocalDensity.current
    val showRestartConfirm = remember { androidx.compose.runtime.mutableStateOf(false) }

    // Registry of pit center coordinates in root space for smooth flying stone arcs
    val pitCenters = remember(cols) { mutableStateMapOf<Pair<Player, Int>, Offset>() }
    val boardOriginInRoot = remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }

    val flyingArc = highlights.flyingArc
    val arcProgress = remember { Animatable(0f) }
    LaunchedEffect(flyingArc?.id) {
        if (flyingArc != null) {
            arcProgress.snapTo(0f)
            arcProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = flyingArc.durationMs,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    // Floating +X Captured burst animation
    val burstProgress = remember { Animatable(1f) }
    LaunchedEffect(highlights.captureBurstSeq) {
        if (highlights.captureBurstSeq > 0L) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
    }

    val topLabel = if (isPassAndPlay) {
        stringResource(R.string.player_two)
    } else {
        "AI (${state.aiDifficulty.label})"
    }

    val bottomLabel = if (isPassAndPlay) {
        stringResource(R.string.player_one)
    } else {
        stringResource(R.string.you_label)
    }

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.62f,
        lightScrimAlpha = 0.10f
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 680.dp
        val isNarrowWidth = maxWidth < 360.dp
        val outerHorizPad = if (isNarrowWidth) 8.dp else 14.dp
        val outerVertPad = if (isCompactHeight) 6.dp else 10.dp
        val actionBtnSize = if (isNarrowWidth || isCompactHeight) 48.dp else 52.dp
        val boardFramePad = if (isNarrowWidth || isCompactHeight) 10.dp else 16.dp
        val pitRowGap = if (isCompactHeight) 5.dp else 7.dp
        val maxBoardWidth = if (isCompactHeight) (maxHeight - 230.dp).coerceAtLeast(280.dp) else 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .then(if (isCompactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = outerHorizPad, vertical = outerVertPad),
            verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
        ) {
            // Top Player Score & Status Card (flipped 180° in Pass & Play for across-table reading)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TsoroPlayerBanner(
                    name = topLabel,
                    statusText = when {
                        state.isAiThinking -> stringResource(R.string.ai_thinking)
                        board.currentTurn == Player.TOP && !board.isGameOver -> "Active Turn"
                        else -> "Waiting"
                    },
                    capturedCount = board.topCaptured,
                    accentColor = neu.terracotta,
                    isActive = board.currentTurn == Player.TOP && !board.isGameOver,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            rotationZ = if (isPassAndPlay) 180f else 0f
                        }
                )

                // Compact overflow menu keeping the board spacious and top bar calm
                HeritageOverflowMenu(
                    contentDescription = "Match options",
                    testTag = "game_overflow_menu",
                    items = listOf(
                        SheetActionItem(
                            label = "How to Play",
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            testTag = "game_help_button",
                            onClick = onOpenHowToPlay
                        ),
                        SheetActionItem(
                            label = if (state.prefs.soundEnabled) "Mute Audio" else "Enable Audio",
                            icon = if (state.prefs.soundEnabled) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            onClick = onToggleSound
                        ),
                        SheetActionItem(
                            label = if (state.prefs.hapticsEnabled) "Disable Haptics" else "Enable Haptics",
                            icon = Icons.Rounded.Vibration,
                            onClick = onToggleHaptics
                        ),
                        SheetActionItem(
                            label = if (state.prefs.darkStoneMode) "Light Stone Theme" else "Dark Stone Theme",
                            icon = if (state.prefs.darkStoneMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            onClick = onToggleTheme
                        ),
                        SheetActionItem(
                            label = "Restart Match",
                            icon = Icons.Rounded.Replay,
                            isDestructive = board.moveCount > 0 && !board.isGameOver,
                            testTag = "game_restart_button",
                            onClick = {
                                if (board.moveCount > 0 && !board.isGameOver) {
                                    showRestartConfirm.value = true
                                } else {
                                    onRematch()
                                }
                            }
                        )
                    )
                )
            }

            // Live Action / Preview Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                val bannerText = when {
                    preview != null && preview.willCapture ->
                        "Preview: Captures +${preview.expectedCaptureCount}!"
                    preview != null && preview.cascadeCount > 0 ->
                        "Preview: ${preview.cascadeCount}x Cascade"
                    preview != null -> "Preview: Release to sow"
                    state.statusBanner != null -> state.statusBanner
                    highlights.stonesInHand > 0 -> "Sowing (${highlights.stonesInHand} in hand)"
                    else -> null
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = bannerText != null,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f, animationSpec = tween(150)),
                    exit = fadeOut(tween(150))
                ) {
                    NeumorphicBox(
                        isInset = true,
                        cornerRadius = 14.dp
                    ) {
                        Text(
                            text = bannerText.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (preview?.willCapture == true) neu.emerald else neu.ink,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Carved 4-Row Tsoro Board inside Hardwood Frame + Flying Pebble Arc Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxBoardWidth)
                    .align(Alignment.CenterHorizontally)
                    .onGloballyPositioned { coords ->
                        boardOriginInRoot.value = coords.positionInRoot()
                    }
            ) {
                CarvedWoodBoardFrame(
                    woodTextureRes = R.drawable.img_tex_mukwa_dark,
                    showAfricanReliefBorder = true,
                    framePadding = boardFramePad,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isNarrowWidth) 4.dp else 6.dp, vertical = pitRowGap),
                        verticalArrangement = Arrangement.spacedBy(pitRowGap)
                    ) {
                        // Opponent Zone (TOP two rows with subtle warm terracotta recess)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            neu.terracotta.copy(alpha = if (neu.isDark) 0.14f else 0.08f),
                                            neu.terracotta.copy(alpha = if (neu.isDark) 0.06f else 0.03f)
                                        )
                                    )
                                )
                                .padding(horizontal = 5.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            // Row 1: TOP OUTER (back row)
                            PitRow(
                                player = Player.TOP,
                                isInnerRow = false,
                                cols = cols,
                                board = board,
                                state = state,
                                flipCounters = isPassAndPlay,
                                onPitPositioned = { p, idx, coords ->
                                    val pos = coords.positionInRoot()
                                    pitCenters[p to idx] = Offset(
                                        pos.x + coords.size.width / 2f,
                                        pos.y + coords.size.height / 2f
                                    )
                                },
                                onPreviewStart = onPreviewStart,
                                onPreviewCancel = onPreviewCancel,
                                onTapPit = onTapPit
                            )

                            // Row 2: TOP INNER (front row)
                            PitRow(
                                player = Player.TOP,
                                isInnerRow = true,
                                cols = cols,
                                board = board,
                                state = state,
                                flipCounters = isPassAndPlay,
                                onPitPositioned = { p, idx, coords ->
                                    val pos = coords.positionInRoot()
                                    pitCenters[p to idx] = Offset(
                                        pos.x + coords.size.width / 2f,
                                        pos.y + coords.size.height / 2f
                                    )
                                },
                                onPreviewStart = onPreviewStart,
                                onPreviewCancel = onPreviewCancel,
                                onTapPit = onTapPit
                            )
                        }

                        // Carved brass-accented center capture seam with counter-clockwise flow emblem
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                Color(0xFFD9A648).copy(alpha = 0.65f)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF1A0E07).copy(alpha = 0.90f),
                                                Color(0xFF2D190C).copy(alpha = 0.94f),
                                                Color(0xFF1A0E07).copy(alpha = 0.90f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 11.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Counter-clockwise sowing direction",
                                    tint = Color(0xFFE9B44C),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "CAPTURE LINE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = Color(0xFFF3D9A4)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFD9A648).copy(alpha = 0.65f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        // Player Zone (BOTTOM two rows with subtle forest emerald recess)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            neu.emerald.copy(alpha = if (neu.isDark) 0.06f else 0.03f),
                                            neu.emerald.copy(alpha = if (neu.isDark) 0.14f else 0.08f)
                                        )
                                    )
                                )
                                .padding(horizontal = 5.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            // Row 3: BOTTOM INNER (front row)
                            PitRow(
                                player = Player.BOTTOM,
                                isInnerRow = true,
                                cols = cols,
                                board = board,
                                state = state,
                                flipCounters = false,
                                onPitPositioned = { p, idx, coords ->
                                    val pos = coords.positionInRoot()
                                    pitCenters[p to idx] = Offset(
                                        pos.x + coords.size.width / 2f,
                                        pos.y + coords.size.height / 2f
                                    )
                                },
                                onPreviewStart = onPreviewStart,
                                onPreviewCancel = onPreviewCancel,
                                onTapPit = onTapPit
                            )

                            // Row 4: BOTTOM OUTER (back row)
                            PitRow(
                                player = Player.BOTTOM,
                                isInnerRow = false,
                                cols = cols,
                                board = board,
                                state = state,
                                flipCounters = false,
                                onPitPositioned = { p, idx, coords ->
                                    val pos = coords.positionInRoot()
                                    pitCenters[p to idx] = Offset(
                                        pos.x + coords.size.width / 2f,
                                        pos.y + coords.size.height / 2f
                                    )
                                },
                                onPreviewStart = onPreviewStart,
                                onPreviewCancel = onPreviewCancel,
                                onTapPit = onTapPit
                            )
                        }
                    }
                }

                // Flying nhodo pebble parabolic arc overlay with ground shadow & trailing glow halo
                if (flyingArc != null && arcProgress.value < 1f) {
                    val startCenter = pitCenters[flyingArc.fromPlayer to flyingArc.fromPitIdx]
                    val endCenter = pitCenters[flyingArc.toPlayer to flyingArc.toPitIdx]
                    if (startCenter != null && endCenter != null) {
                        val t = arcProgress.value
                        val origin = boardOriginInRoot.value
                        val liftNorm = sin(PI * t).toFloat()
                        val arcLift = with(density) { (if (flyingArc.isCapture) 48.dp else 28.dp).toPx() }
                        val groundX = startCenter.x + (endCenter.x - startCenter.x) * t - origin.x
                        val groundY = startCenter.y + (endCenter.y - startCenter.y) * t - origin.y
                        val curY = groundY - liftNorm * arcLift
                        val pebbleSizeDp = if (flyingArc.isCapture) 19.dp else 16.dp
                        val pebbleHalfPx = with(density) { (pebbleSizeDp / 2f).toPx() }
                        val trailColor = if (flyingArc.isCapture) neu.emerald else neu.amberGlow

                        // Trailing motion dots along parabolic arc path
                        Canvas(modifier = Modifier.matchParentSize()) {
                            listOf(0.08f, 0.16f).forEachIndexed { idx, lag ->
                                val pt = (t - lag).coerceAtLeast(0f)
                                val tx = startCenter.x + (endCenter.x - startCenter.x) * pt - origin.x
                                val ty = startCenter.y + (endCenter.y - startCenter.y) * pt -
                                    sin(PI * pt).toFloat() * arcLift - origin.y
                                drawCircle(
                                    color = trailColor.copy(alpha = if (idx == 0) 0.42f else 0.22f),
                                    radius = (if (idx == 0) 5.dp else 3.2.dp).toPx(),
                                    center = Offset(tx, ty)
                                )
                            }
                            // Soft ground contact shadow projected straight beneath the airborne pebble
                            drawOval(
                                color = Color.Black.copy(alpha = (0.28f * (1f - liftNorm * 0.45f)).coerceIn(0.08f, 0.30f)),
                                topLeft = Offset(
                                    groundX - 8.dp.toPx() * (0.85f + liftNorm * 0.25f),
                                    groundY - 4.dp.toPx()
                                ),
                                size = androidx.compose.ui.geometry.Size(
                                    16.dp.toPx() * (0.85f + liftNorm * 0.25f),
                                    8.dp.toPx()
                                )
                            )
                            // Luminous halo surrounding the flying pebble
                            drawCircle(
                                color = trailColor.copy(alpha = 0.28f),
                                radius = (if (flyingArc.isCapture) 15.dp else 11.5.dp).toPx() * (1f + liftNorm * 0.25f),
                                center = Offset(groundX, curY)
                            )
                        }

                        StonePebble(
                            skin = state.prefs.selectedSkin,
                            variantIndex = (flyingArc.id % 3).toInt(),
                            size = pebbleSizeDp,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (groundX - pebbleHalfPx).roundToInt(),
                                        (curY - pebbleHalfPx).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    val arcScale = 1f + liftNorm * 0.36f
                                    scaleX = arcScale
                                    scaleY = arcScale
                                }
                        )
                    }
                }

                // Floating Capture Burst pill with crisp icon
                if (highlights.captureBurstCount > 0 && burstProgress.value < 1f) {
                    val bp = burstProgress.value
                    val riseOffset = with(density) { (-42.dp * bp).toPx().roundToInt() }
                    val burstScale = 0.92f + sin(PI * bp.coerceIn(0f, 1f)).toFloat() * 0.16f
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset { IntOffset(0, riseOffset) }
                            .graphicsLayer {
                                alpha = (1f - bp * 0.85f).coerceIn(0f, 1f)
                                scaleX = burstScale
                                scaleY = burstScale
                            }
                            .clip(CircleShape)
                            .background(neu.emerald)
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "+${highlights.captureBurstCount} Captured!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Celebratory particle burst on captures
                ParticleBurstOverlay(
                    triggerKey = highlights.captureBurstSeq.toInt(),
                    modifier = Modifier.matchParentSize()
                )
            }

            // Bottom 40% Thumb-Zone: Player Score + Ergonomic Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TsoroPlayerBanner(
                    name = bottomLabel,
                    statusText = if (board.currentTurn == Player.BOTTOM && !board.isGameOver) {
                        stringResource(R.string.your_turn)
                    } else {
                        "Hold a pit to preview"
                    },
                    capturedCount = board.bottomCaptured,
                    accentColor = neu.emerald,
                    isActive = board.currentTurn == Player.BOTTOM && !board.isGameOver,
                    modifier = Modifier.fillMaxWidth()
                )

                // Thumb-reachable Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isNarrowWidth) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeumorphicButton(
                        onClick = onBackToMenu,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("game_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.main_menu),
                            tint = neu.ink
                        )
                    }

                    val canUndo = state.undoStack.isNotEmpty() && !state.isAnimating && !state.isAiThinking
                    val showRewardBadge = !isPremium &&
                        state.gameMode == GameMode.VS_AI &&
                        state.aiDifficulty != AiDifficulty.CASUAL

                    NeumorphicButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(actionBtnSize)
                            .testTag("undo_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                tint = neu.ink,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = stringResource(R.string.undo_move),
                                style = MaterialTheme.typography.labelLarge,
                                color = neu.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (showRewardBadge) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = "Optional reward",
                                    tint = neu.amberGlow,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    NeumorphicButton(
                        onClick = onToggleSound,
                        cornerRadius = 16.dp,
                        accentBorderColor = if (state.prefs.soundEnabled) neu.emerald.copy(alpha = 0.55f) else null,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("sound_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (state.prefs.soundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = stringResource(R.string.sound_on),
                            tint = if (state.prefs.soundEnabled) neu.emerald else neu.mutedInk
                        )
                    }

                    NeumorphicButton(
                        onClick = onToggleHaptics,
                        cornerRadius = 16.dp,
                        accentBorderColor = if (state.prefs.hapticsEnabled) neu.emerald.copy(alpha = 0.55f) else null,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("haptics_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = stringResource(R.string.haptics_on),
                            tint = if (state.prefs.hapticsEnabled) neu.emerald else neu.mutedInk
                        )
                    }

                    NeumorphicButton(
                        onClick = onToggleTheme,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("game_theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (state.prefs.darkStoneMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = neu.ink
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(neu.border.copy(alpha = 0.65f))
                )
                // Live Google AdMob banner strip separated from critical game controls
                AdBannerPlaceholder(
                    adsRemoved = isPremium || state.prefs.adsRemoved,
                    onRemoveAds = onRemoveAds,
                    labelText = "Google AdMob"
                )
            }
        }

        if (showRestartConfirm.value) {
            HeritageActionSheet(
                title = "Restart Tsoro match?",
                subtitle = "Your current board state and captured counts will be reset.",
                actions = listOf(
                    SheetActionItem(
                        label = "Restart Match",
                        subtitle = "Start a fresh 4-row board",
                        icon = Icons.Rounded.Replay,
                        isDestructive = true,
                        testTag = "confirm_restart_sheet_action",
                        onClick = onRematch
                    )
                ),
                onDismiss = { showRestartConfirm.value = false }
            )
        }

        // Post-Match Summary Modal with celebratory shimmer, XP unlocks & one-tap Rematch
        if (board.isGameOver) {
            PostMatchSummaryModal(
                state = state,
                isPremium = isPremium,
                onDoubleMatchXpAd = onDoubleMatchXpAd,
                onRematch = onRematch,
                onMainMenu = onBackToMenu
            )
        } else if (state.tourStep != null) {
            GuidedTourOverlay(
                step = state.tourStep,
                onNext = onAdvanceTour,
                onPrev = onPrevTour,
                onSkip = onSkipTour,
                onOpenRules = onOpenHowToPlay,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 78.dp)
            )
        }
    }
    }
}

@Composable
private fun GuidedTourOverlay(
    step: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    onPrev: () -> Unit = {},
    onOpenRules: () -> Unit = {}
) {
    val neu = LocalNeumorphicColors.current
    val clampedStep = step.coerceIn(0, 2)
    val (title, body, icon) = when (clampedStep) {
        0 -> Triple(
            "Hold to Preview",
            "Press and hold any pit on your rows before releasing to preview your landing ring, cascades, and captures.",
            Icons.Rounded.TouchApp
        )
        1 -> Triple(
            "Capture Column",
            "Land in an empty pit on your front (inner) row to capture both opposite opponent pits at once.",
            Icons.Rounded.GridView
        )
        else -> Triple(
            "Quick Controls",
            "Use Undo, Sound, Haptics, and Dark Stone toggles anytime — or open the full rules guide for edge cases.",
            Icons.Rounded.Tune
        )
    }
    val accent = when (clampedStep) {
        0 -> neu.terracotta
        1 -> neu.emerald
        else -> neu.amberGlow
    }

    NeumorphicBox(
        cornerRadius = 22.dp,
        elevation = 12.dp,
        accentBorderColor = accent,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("guided_tour_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tip ${clampedStep + 1} of 3",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = accent
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = neu.ink
                    )
                }
                // Progress pills
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) { idx ->
                        val active = idx == clampedStep
                        val done = idx < clampedStep
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 20.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active -> accent
                                        done -> neu.emerald.copy(alpha = 0.65f)
                                        else -> neu.mutedInk.copy(alpha = 0.25f)
                                    }
                                )
                        )
                    }
                }
            }

            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = neu.ink
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (clampedStep > 0) {
                    NeumorphicButton(
                        onClick = onPrev,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tour_prev_button")
                    ) {
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.labelLarge,
                            color = neu.ink,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                } else {
                    NeumorphicButton(
                        onClick = onSkip,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tour_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = neu.mutedInk,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                if (clampedStep == 2) {
                    NeumorphicButton(
                        onClick = {
                            onSkip()
                            onOpenRules()
                        },
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tour_rules_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "Open full rules",
                                tint = neu.ink,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Rules",
                                style = MaterialTheme.typography.labelLarge,
                                color = neu.ink
                            )
                        }
                    }
                } else if (clampedStep > 0) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onSkip)
                            .testTag("tour_skip_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Skip Tour",
                            style = MaterialTheme.typography.labelMedium,
                            color = neu.mutedInk
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                NeumorphicButton(
                    onClick = onNext,
                    cornerRadius = 14.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("tour_next_button")
                ) {
                    Text(
                        text = if (clampedStep >= 2) "Got It!" else "Next Tip",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TsoroPlayerBanner(
    name: String,
    statusText: String,
    capturedCount: Int,
    accentColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val pulse = rememberInfiniteTransition(label = "tsoro_turn_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tsoro_turn_dot_scale"
    )
    val activeScale by animateFloatAsState(
        targetValue = if (isActive) 1.018f else 0.99f,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.72f),
        label = "tsoro_banner_active_scale"
    )
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    NeumorphicBox(
        isInset = !isActive,
        cornerRadius = 18.dp,
        elevation = if (isActive) 6.dp else 1.dp,
        accentBorderColor = if (isActive) accentColor.copy(alpha = 0.92f) else null,
        modifier = modifier.graphicsLayer {
            scaleX = activeScale
            scaleY = activeScale
            alpha = if (isActive) 1f else 0.86f
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .graphicsLayer {
                                    scaleX = dotScale * 0.96f
                                    scaleY = dotScale * 0.96f
                                }
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.18f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accentColor.copy(alpha = if (isActive) 1f else 0.72f),
                                        accentColor.copy(alpha = if (isActive) 0.82f else 0.48f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) accentColor else neu.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.captured_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
                AnimatedCapturedCounter(
                    count = capturedCount,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun AnimatedCapturedCounter(
    count: Int,
    color: Color
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            (slideInVertically { -it / 2 } + fadeIn(tween(180)))
                .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(140)))
        },
        label = "captured_counter_anim"
    ) { value ->
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = color
        )
    }
}

@Composable
private fun PitRow(
    player: Player,
    isInnerRow: Boolean,
    cols: Int,
    board: TsoroBoardState,
    state: TsoroUiState,
    flipCounters: Boolean,
    onPitPositioned: (Player, Int, LayoutCoordinates) -> Unit,
    onPreviewStart: (Player, Int) -> Unit,
    onPreviewCancel: () -> Unit,
    onTapPit: (Player, Int) -> Unit
) {
    val pits = board.pitsFor(player)
    val highlights = state.highlights
    val preview = state.movePreview
    val isPlayersTurn = board.currentTurn == player && !board.isGameOver && !state.isAnimating && !state.isAiThinking
    val canInteract = isPlayersTurn && (state.gameMode == GameMode.PASS_AND_PLAY || player == Player.BOTTOM)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (cols == 8) 5.dp else 8.dp)
    ) {
        for (visualCol in 0 until cols) {
            val loopIdx = TsoroEngine.toLoopIndex(player, isInnerRow, visualCol, cols)
            val stoneCount = pits[loopIdx]
            val isActivePlayer = highlights.activePlayer == player
            val isPreviewPlayer = board.currentTurn == player && preview != null

            GamePit(
                stoneCount = stoneCount,
                skin = state.prefs.selectedSkin,
                isInteractive = canInteract,
                isActiveSource = isActivePlayer && highlights.activeSourcePitIdx == loopIdx,
                isAnimatingDrop = isActivePlayer && highlights.activeDropPitIdx == loopIdx,
                isPreviewTarget = isPreviewPlayer && preview.finalLandingPitIdx == loopIdx,
                isPreviewCapture = isPreviewPlayer && preview.willCapture,
                isPreviewPath = isPreviewPlayer && preview.visitedPits.contains(loopIdx),
                isCapturedFlash = isActivePlayer && highlights.capturedFlashPits.contains(loopIdx),
                flipCounterForTopPlayer = flipCounters,
                pitSeed = (if (player == Player.BOTTOM) 100 else 200) + loopIdx,
                testTagName = "pit_${player.name.lowercase()}_$loopIdx",
                onPreviewStart = { onPreviewStart(player, loopIdx) },
                onPreviewCancel = onPreviewCancel,
                onTapMove = { onTapPit(player, loopIdx) },
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .onGloballyPositioned { coords ->
                        onPitPositioned(player, loopIdx, coords)
                    }
            )
        }
    }
}

@Composable
private fun PostMatchSummaryModal(
    state: TsoroUiState,
    isPremium: Boolean,
    onDoubleMatchXpAd: () -> Unit,
    onRematch: () -> Unit,
    onMainMenu: () -> Unit
) {
    val board = state.board
    val isPassAndPlay = state.gameMode == GameMode.PASS_AND_PLAY
    val outcome = when (board.winner) {
        Player.BOTTOM -> MatchOutcome.WIN
        Player.TOP -> MatchOutcome.LOSS
        null -> MatchOutcome.DRAW
    }
    val headline = when (board.winner) {
        Player.BOTTOM -> if (isPassAndPlay) stringResource(R.string.p1_wins) else stringResource(R.string.victory_title)
        Player.TOP -> if (isPassAndPlay) stringResource(R.string.p2_wins) else stringResource(R.string.defeat_title)
        null -> stringResource(R.string.draw_title)
    }
    val margin = board.bottomCaptured - board.topCaptured
    val stars = when {
        outcome == MatchOutcome.WIN && (state.aiDifficulty == AiDifficulty.GRANDMASTER || margin >= 8) -> 3
        outcome == MatchOutcome.WIN -> 2
        outcome == MatchOutcome.DRAW -> 2
        else -> 1
    }
    val opponentLabel = if (isPassAndPlay) "Player 2" else state.aiDifficulty.label
    val shareSummary = buildString {
        append("Tsoro 4-Row · ")
        append(headline)
        append(" (${board.bottomCaptured}–${board.topCaptured} vs $opponentLabel in ${board.moveCount} moves)")
    }

    GameResultDialog(
        title = headline,
        subtitle = "${board.moveCount} moves played · ${board.rules.pitsPerRow * 4}-pit carved board",
        outcome = outcome,
        statsLines = listOf(
            (if (isPassAndPlay) "P1" else "You") to board.bottomCaptured.toString(),
            opponentLabel to board.topCaptured.toString(),
            "Moves" to board.moveCount.toString()
        ),
        onRematch = onRematch,
        onBackToHub = onMainMenu,
        matchReward = state.lastMatchReward,
        onDoubleMatchXpAd = onDoubleMatchXpAd,
        masteryStars = stars,
        shareText = shareSummary,
        isPremium = isPremium,
        rematchLabel = stringResource(R.string.new_match),
        backLabel = stringResource(R.string.main_menu)
    )
}
