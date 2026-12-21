package com.example.games.yemutwelve.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.components.CarvedNaturalStonePiece
import com.example.core.components.CarvedWoodBoardFrame
import com.example.core.components.CollectionTopBar
import com.example.core.components.DifficultySelector
import com.example.core.components.GameResultDialog
import com.example.core.components.GameRulesDialog
import com.example.core.components.MoveHistoryPanel
import com.example.core.components.NeumorphicToggleRow
import com.example.core.components.ParticleBurstOverlay
import com.example.core.components.PlayerProfileBanner
import com.example.core.components.SharedGameActionBar
import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPlayMode
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.games.yemutwelve.engine.YemutwelveEngine
import com.example.games.yemutwelve.engine.YemutwelvePhase
import com.example.games.yemutwelve.engine.YemutwelveRules
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.HeritageConfirmDialog
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.roundToInt
import kotlin.math.sin

private val yemutwelveCoords: List<Pair<Float, Float>> = buildList {
    val rings = listOf(0.08f, 0.22f, 0.36f)
    rings.forEach { m ->
        val hi = 1f - m
        add(m to m)
        add(0.50f to m)
        add(hi to m)
        add(hi to 0.50f)
        add(hi to hi)
        add(0.50f to hi)
        add(m to hi)
        add(m to 0.50f)
    }
}

private data class YemutwelveGlide(
    val from: Int,
    val to: Int,
    val player: PlayerSide,
    val isFlying: Boolean
)

@Composable
fun YemutwelveScreen(
    state: YemutwelveUiState,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    darkMode: Boolean,
    onNodeTapped: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onModeChange: (CollectionPlayMode) -> Unit,
    onDifficultyChange: (CollectionDifficulty) -> Unit,
    onRulesApply: (YemutwelveRules) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    onSetRulesVisible: (Boolean) -> Unit,
    onSetSettingsVisible: (Boolean) -> Unit,
    onSetHistoryVisible: (Boolean) -> Unit,
    onDismissTutorial: () -> Unit,
    onBackToHub: () -> Unit,
    onDoubleMatchXpAd: () -> Unit = {},
    adsRemoved: Boolean = false
) {
    BackHandler { onBackToHub() }
    val neu = LocalNeumorphicColors.current
    val game = state.game
    val density = LocalDensity.current
    var showRestartConfirm by remember { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "yemutwelve_pulse")
    val millGlow by pulse.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mill_glow"
    )
    val cuePulse by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cue_pulse"
    )

    // Smooth slide / flying arc animation + placement pop-in + capture burst
    val glideAnim = remember { Animatable(1f) }
    val popAnim = remember { Animatable(1f) }
    val captureBurst = remember { Animatable(1f) }
    var activeGlide by remember { mutableStateOf<YemutwelveGlide?>(null) }
    var placedNode by remember { mutableIntStateOf(-1) }
    var capturedNode by remember { mutableIntStateOf(-1) }
    var prevBoard by remember { mutableStateOf(game.board) }
    var prevMoveCount by remember { mutableIntStateOf(game.moveCount) }

    LaunchedEffect(game.moveCount, game.board) {
        if (game.moveCount > prevMoveCount) {
            val vacated = prevBoard.indices.filter { prevBoard[it] != null && game.board[it] == null }
            val filled = game.board.indices.filter { prevBoard[it] == null && game.board[it] != null }
            if (vacated.size == 1 && filled.size == 1) {
                val from = vacated.first()
                val to = filled.first()
                val mover = game.board[to]!!
                val isFlying = YemutwelveEngine.edges(game.rules).none { (a, b) ->
                    (a == from && b == to) || (a == to && b == from)
                }
                activeGlide = YemutwelveGlide(from, to, mover, isFlying)
                placedNode = -1
                glideAnim.snapTo(0f)
                glideAnim.animateTo(1f, tween(if (isFlying) 360 else 220, easing = FastOutSlowInEasing))
                activeGlide = null
            } else if (filled.size == 1 && vacated.isEmpty()) {
                placedNode = filled.first()
                popAnim.snapTo(0.35f)
                popAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            } else if (vacated.size == 1 && filled.isEmpty()) {
                capturedNode = vacated.first()
                captureBurst.snapTo(0f)
                captureBurst.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
                capturedNode = -1
            }
        }
        prevBoard = game.board
        prevMoveCount = game.moveCount
    }

    var burstKey by remember { mutableIntStateOf(0) }
    var prevTotalCaptured by remember { mutableIntStateOf(game.p1Captured + game.p2Captured) }
    var prevWinner by remember { mutableStateOf(game.winner) }
    LaunchedEffect(game.p1Captured, game.p2Captured, game.winner) {
        val totalCap = game.p1Captured + game.p2Captured
        if (totalCap > prevTotalCaptured || (game.winner != null && prevWinner == null)) {
            burstKey++
        }
        prevTotalCaptured = totalCap
        prevWinner = game.winner
    }

    val slabColor = if (neu.isDark) Color(0xFF28231E) else Color(0xFFE7DAC6)
    val grooveColor = if (neu.isDark) Color(0xFF171411) else Color(0xFFBBA88C)

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.62f,
        lightScrimAlpha = 0.08f
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 740.dp
        val isNarrowWidth = maxWidth < 360.dp
        val outerHorizPad = if (isNarrowWidth) 8.dp else 14.dp
        val outerVertPad = if (isCompactHeight) 6.dp else 10.dp
        val reserveExtra = if (game.phase == YemutwelvePhase.PLACEMENT) 28.dp else 0.dp
        val reservedChrome = (if (adsRemoved) 304.dp else 362.dp) + reserveExtra
        val boardMaxSide = minOf(
            (maxWidth - outerHorizPad * 2).coerceAtLeast(230.dp),
            (maxHeight - reservedChrome).coerceAtLeast(230.dp)
        )
        val boardFramePad = if (isNarrowWidth || isCompactHeight) 11.dp else 15.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .then(if (isCompactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = outerHorizPad, vertical = outerVertPad),
            verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CollectionTopBar(
                    title = "Tsoro Yemutwelve",
                    subtitle = if (game.phase == YemutwelvePhase.PLACEMENT) "Phase 1 · Place (${game.rules.piecesPerPlayer}/side)" else "Phase 2 · Move & form mills",
                    onBack = onBackToHub,
                    onOpenRules = { onSetRulesVisible(true) },
                    onOpenSettings = { onSetSettingsVisible(true) },
                    onRestart = {
                        if (game.phase != YemutwelvePhase.FINISHED && game.moveHistory.isNotEmpty()) {
                            showRestartConfirm = true
                        } else {
                            onRestart()
                        }
                    },
                    backTestTag = "yemutwelve_back_button"
                )

                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "AI (${state.difficulty.label})" else "Player 2",
                    statusText = when {
                        state.isAiThinking -> "Thinking…"
                        game.pendingCapture && game.currentPlayer == PlayerSide.TWO -> "Capturing…"
                        else -> "${game.unplacedCount(PlayerSide.TWO)} in hand · ${game.onBoardCount(PlayerSide.TWO)} on board"
                    },
                    scoreText = game.p2Captured.toString(),
                    scoreLabel = "Captured",
                    accentColor = neu.terracotta,
                    isActive = game.currentPlayer == PlayerSide.TWO && game.phase != YemutwelvePhase.FINISHED
                )

                if (game.phase == YemutwelvePhase.PLACEMENT) {
                    StoneReserveDots(
                        remaining = game.unplacedCount(PlayerSide.TWO),
                        total = game.rules.piecesPerPlayer,
                        color = neu.terracotta
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val bannerText = state.statusBanner ?: when {
                    game.pendingCapture -> "Mill formed! Tap an enemy stone"
                    state.isAiThinking -> "AI is studying the board…"
                    game.phase == YemutwelvePhase.PLACEMENT -> "Place a stone on any node"
                    else -> "Slide to form 3-in-a-row mills"
                }
                AnimatedContent(
                    targetState = bannerText,
                    transitionSpec = {
                        (slideInVertically { -it / 2 } + fadeIn(tween(180)))
                            .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(120)))
                    },
                    label = "yemutwelve_status_pill"
                ) { text ->
                    NeumorphicBox(
                        isInset = true,
                        cornerRadius = 14.dp,
                        accentBorderColor = if (game.pendingCapture) neu.amberGlow else null
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (game.pendingCapture) neu.amberGlow else if (game.currentPlayer == PlayerSide.ONE) neu.emerald else neu.terracotta,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }

                CarvedWoodBoardFrame(
                    woodTextureRes = R.drawable.img_tex_walnut_wood,
                    showAfricanReliefBorder = true,
                    framePadding = boardFramePad,
                    cornerRadius = 18.dp,
                    modifier = Modifier.size(boardMaxSide)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF281205).copy(alpha = 0.14f))
                            .padding(6.dp)
                    ) {
                        val wPx = with(density) { maxWidth.toPx() }
                        val hPx = with(density) { maxHeight.toPx() }
                        val innerMinDp = maxWidth.coerceAtMost(maxHeight)
                        val touchDp = (innerMinDp * 0.135f).coerceIn(34.dp, 46.dp)
                        val stoneDp = (innerMinDp * 0.095f).coerceIn(20.dp, 28.dp)
                        val ringDp = (stoneDp + 6.dp).coerceIn(26.dp, 34.dp)
                        val touchPx = with(density) { touchDp.toPx() }
                        val glide = activeGlide

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val brassHi = Color(0xFFE7CA7A)
                            val brassMid = Color(0xFFB58C38)
                            val brassShadow = Color(0xFF210E04).copy(alpha = 0.72f)

                            // Recessed antique brass channels for the 3 concentric squares
                            listOf(0.08f, 0.22f, 0.36f).forEach { m ->
                                val tl = Offset(size.width * m, size.height * m)
                                val sz = Size(size.width * (1f - 2f * m), size.height * (1f - 2f * m))
                                drawRect(
                                    color = brassShadow,
                                    topLeft = tl + Offset(1.dp.toPx(), 1.5.dp.toPx()),
                                    size = sz,
                                    style = Stroke(width = 7.dp.toPx())
                                )
                                drawRect(
                                    brush = Brush.linearGradient(listOf(brassHi, brassMid, Color(0xFF8C661D))),
                                    topLeft = tl,
                                    size = sz,
                                    style = Stroke(width = 4.6.dp.toPx())
                                )
                            }

                            YemutwelveEngine.edges(game.rules).forEach { (a, b) ->
                                val (ax, ay) = yemutwelveCoords[a]
                                val (bx, by) = yemutwelveCoords[b]
                                val start = Offset(size.width * ax, size.height * ay)
                                val end = Offset(size.width * bx, size.height * by)
                                drawLine(
                                    color = brassShadow,
                                    start = start + Offset(0.8.dp.toPx(), 1.4.dp.toPx()),
                                    end = end + Offset(0.8.dp.toPx(), 1.4.dp.toPx()),
                                    strokeWidth = 6.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    brush = Brush.linearGradient(listOf(brassHi, brassMid)),
                                    start = start,
                                    end = end,
                                    strokeWidth = 4.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }

                            val mill = game.lastMillLine
                            if (mill != null && mill.size == 3) {
                                val (ax, ay) = yemutwelveCoords[mill[0]]
                                val (cx, cy) = yemutwelveCoords[mill[2]]
                                val start = Offset(size.width * ax, size.height * ay)
                                val end = Offset(size.width * cx, size.height * cy)
                                drawLine(
                                    color = neu.amberGlow.copy(alpha = millGlow * 0.45f),
                                    start = start,
                                    end = end,
                                    strokeWidth = 16.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFFFFE599).copy(alpha = millGlow),
                                    start = start,
                                    end = end,
                                    strokeWidth = 6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }

                            if (capturedNode >= 0 && captureBurst.value < 1f) {
                                val (cx, cy) = yemutwelveCoords[capturedNode]
                                val p = captureBurst.value
                                drawCircle(
                                    color = neu.terracotta.copy(alpha = (1f - p) * 0.85f),
                                    radius = 12.dp.toPx() + p * 26.dp.toPx(),
                                    center = Offset(size.width * cx, size.height * cy),
                                    style = Stroke(width = (3.dp.toPx() * (1f - p)).coerceAtLeast(1f))
                                )
                            }
                        }

                        yemutwelveCoords.forEachIndexed { idx, (fx, fy) ->
                            val occupant = game.board[idx]
                            val hideForGlide = glide != null && glide.to == idx && glideAnim.value < 0.99f
                            val isSelected = state.selectedNode == idx
                            val isDest = idx in state.legalDestinations
                            val isCapturable = idx in state.capturableNodes
                            val popScale = if (idx == placedNode) popAnim.value else 1f

                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (wPx * fx - touchPx / 2f).roundToInt(),
                                            (hPx * fy - touchPx / 2f).roundToInt()
                                        )
                                    }
                                    .size(touchDp)
                                    .clip(CircleShape)
                                    .testTag("yemutwelve_node_$idx")
                                    .semantics { contentDescription = "Intersection ${idx + 1}" }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onNodeTapped(idx) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    occupant != null && !hideForGlide -> {
                                        Box(
                                            modifier = Modifier.size(ringDp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isCapturable) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(ringDp)
                                                        .graphicsLayer {
                                                            scaleX = cuePulse
                                                            scaleY = cuePulse
                                                        }
                                                        .clip(CircleShape)
                                                        .background(neu.amberGlow.copy(alpha = 0.30f))
                                                        .border(2.dp, neu.amberGlow, CircleShape)
                                                )
                                            }
                                            CarvedNaturalStonePiece(
                                                isEmerald = occupant == PlayerSide.ONE,
                                                isSelected = isSelected || isCapturable,
                                                elevatedScale = popScale,
                                                size = stoneDp,
                                                seed = idx + 1
                                            )
                                        }
                                    }
                                    isDest -> {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .graphicsLayer {
                                                    scaleX = cuePulse
                                                    scaleY = cuePulse
                                                }
                                                .clip(CircleShape)
                                                .background(Color(0xFF3CD17C).copy(alpha = 0.36f))
                                                .border(2.dp, Color(0xFF7AF0A8), CircleShape)
                                        )
                                    }
                                    else -> {
                                        // Circular inlaid brushed antique brass node disc
                                        Box(
                                            modifier = Modifier
                                                .size(13.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.radialGradient(
                                                        listOf(Color(0xFFF0D589), Color(0xFFB58C38), Color(0xFF6B4C13))
                                                    )
                                                )
                                                .border(1.dp, Color(0xFF2B1406).copy(alpha = 0.65f), CircleShape)
                                        )
                                    }
                                }
                            }
                        }

                        // Smooth slide / high-arc flying stone overlay
                        if (glide != null && glideAnim.value < 1f) {
                            val t = glideAnim.value
                            val (ax, ay) = yemutwelveCoords[glide.from]
                            val (bx, by) = yemutwelveCoords[glide.to]
                            val startX = wPx * ax
                            val startY = hPx * ay
                            val endX = wPx * bx
                            val endY = hPx * by
                            val arcLift = if (glide.isFlying) sin(t * Math.PI).toFloat() * 48.dp.value * density.density else 0f
                            val scaleBoost = 1f + sin(t * Math.PI).toFloat() * (if (glide.isFlying) 0.32f else 0.14f)
                            val discPx = with(density) { stoneDp.toPx() }

                            Box(
                                modifier = Modifier.offset {
                                    IntOffset(
                                        (startX + (endX - startX) * t - discPx / 2f).roundToInt(),
                                        (startY + (endY - startY) * t - arcLift - discPx / 2f).roundToInt()
                                    )
                                }
                            ) {
                                CarvedNaturalStonePiece(
                                    isEmerald = glide.player == PlayerSide.ONE,
                                    elevatedScale = scaleBoost,
                                    size = stoneDp,
                                    seed = glide.to + 1
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (game.phase == YemutwelvePhase.PLACEMENT) {
                    StoneReserveDots(
                        remaining = game.unplacedCount(PlayerSide.ONE),
                        total = game.rules.piecesPerPlayer,
                        color = neu.emerald
                    )
                }

                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "You" else "Player 1",
                    statusText = when {
                        game.pendingCapture && game.currentPlayer == PlayerSide.ONE -> "Tap glowing enemy stone!"
                        game.currentPlayer == PlayerSide.ONE && game.unplacedCount(PlayerSide.ONE) > 0 ->
                            "${game.unplacedCount(PlayerSide.ONE)} left to place"
                        game.rules.allowFlyingAtThree && game.phase == YemutwelvePhase.MOVEMENT && game.onBoardCount(PlayerSide.ONE) == 3 ->
                            "Flying active (3 pieces)!"
                        else -> "${game.onBoardCount(PlayerSide.ONE)} pieces on board"
                    },
                    scoreText = game.p1Captured.toString(),
                    scoreLabel = "Captured",
                    accentColor = neu.emerald,
                    isActive = game.currentPlayer == PlayerSide.ONE && game.phase != YemutwelvePhase.FINISHED
                )

                SharedGameActionBar(
                    canUndo = state.undoStack.isNotEmpty() && !state.isAiThinking,
                    onUndo = onUndo,
                    onToggleHistory = { onSetHistoryVisible(true) },
                    soundEnabled = soundEnabled,
                    hapticsEnabled = hapticsEnabled,
                    darkMode = darkMode,
                    onToggleSound = onToggleSound,
                    onToggleHaptics = onToggleHaptics,
                    onToggleTheme = onToggleTheme,
                    undoTestTag = "yemutwelve_undo_button"
                )

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(neu.border.copy(alpha = 0.65f))
                )
                AdBannerPlaceholder(
                    adsRemoved = adsRemoved,
                    labelText = "Google AdMob · Yemutwelve"
                )
            }
        }

        if (showRestartConfirm) {
            HeritageConfirmDialog(
                title = "Restart Yemutwelve match?",
                message = "Your current Tsoro Yemutwelve board will be reset.",
                confirmLabel = "Restart",
                isDestructive = true,
                onConfirm = {
                    showRestartConfirm = false
                    onRestart()
                },
                onDismiss = { showRestartConfirm = false }
            )
        }

        ParticleBurstOverlay(
            triggerKey = burstKey,
            modifier = Modifier.fillMaxSize()
        )

        if (state.showRulesDialog) {
            GameRulesDialog(
                title = "Tsoro Yemutwelve Rules",
                sections = listOf(
                    "Documented Core Topology" to "Three concentric squares linked at midpoints and corners (24 intersections, 12 stones per player). Related to Twelve Men's Morris and Morabaraba.",
                    "Mill Formation & Capture" to "Align 3 of your stones along any straight connected line to form a mill, then remove 1 opponent stone.",
                    "Movement & 3-Piece Flying" to "Slide stones to adjacent empty points. Once reduced to 3 pieces (after placement), you can fly to any empty intersection!",
                    "Configurable Interpretations" to "Diagonals ON/OFF, Protected Mills ON/OFF (cannot capture a stone inside an opponent mill unless all are in mills), 9 vs 12 stones, and full-board standoff draw handling."
                ),
                note = "Source transparency: The 24-node concentric-square variant is documented in southern African Morabaraba / Twelve Men's Morris references; house options (diagonals, mill protection, standoff draw) are explicitly configurable.",
                onDismiss = { onSetRulesVisible(false) }
            )
        }

        if (state.showSettingsDialog) {
            var diag by remember(game.rules) { mutableStateOf(game.rules.includeDiagonals) }
            var protect by remember(game.rules) { mutableStateOf(game.rules.protectMills) }
            var fly by remember(game.rules) { mutableStateOf(game.rules.allowFlyingAtThree) }
            var count by remember(game.rules) { mutableStateOf(game.rules.piecesPerPlayer) }
            Dialog(onDismissRequest = { onSetSettingsVisible(false) }) {
                NeumorphicBox(cornerRadius = 24.dp, elevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Yemutwelve Rules", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(CollectionPlayMode.VS_AI, CollectionPlayMode.PASS_AND_PLAY).forEach { m ->
                                val active = state.mode == m
                                NeumorphicButton(
                                    onClick = { onModeChange(m) },
                                    cornerRadius = 14.dp,
                                    surfaceColor = if (active) neu.elevatedSurface else neu.surface,
                                    accentBorderColor = if (active) neu.emerald else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(m.label, color = if (active) neu.emerald else neu.ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium))
                                }
                            }
                        }
                        if (state.mode == CollectionPlayMode.VS_AI) {
                            DifficultySelector(selected = state.difficulty, onSelect = onDifficultyChange)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(12, 9).forEach { n ->
                                val active = count == n
                                NeumorphicButton(
                                    onClick = { count = n },
                                    cornerRadius = 14.dp,
                                    surfaceColor = if (active) neu.elevatedSurface else neu.surface,
                                    accentBorderColor = if (active) neu.terracotta else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("$n stones/side", color = if (active) neu.terracotta else neu.ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium))
                                }
                            }
                        }
                        NeumorphicToggleRow("Corner diagonals", "12 Men's Morris / Morabaraba lines", diag, { diag = it })
                        NeumorphicToggleRow("Protect active mills", "Block removing pieces in a mill when others exist", protect, { protect = it })
                        NeumorphicToggleRow("Flying at 3 pieces", "Jump to any empty node when down to 3 stones", fly, { fly = it })
                        NeumorphicButton(
                            onClick = {
                                onRulesApply(
                                    YemutwelveRules(
                                        piecesPerPlayer = count,
                                        includeDiagonals = diag,
                                        protectMills = protect,
                                        allowFlyingAtThree = fly
                                    )
                                )
                            },
                            cornerRadius = 16.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Apply & New Match", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        if (state.showHistoryDialog) {
            MoveHistoryPanel(moves = game.moveHistory, onDismiss = { onSetHistoryVisible(false) })
        }

        if (state.showTutorial) {
            Dialog(onDismissRequest = onDismissTutorial) {
                NeumorphicBox(cornerRadius = 24.dp, elevation = 12.dp, accentBorderColor = neu.amberGlow, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Quick Guide · Yemutwelve", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = neu.terracotta)
                        Text("1. Place your 12 stones on empty intersections.\n2. Form any 3-in-a-row mill to capture 1 opponent stone.\n3. Slide along lines — down to 3 stones unlocks Flying!\n4. Reduce your opponent to 2 stones to win.", style = MaterialTheme.typography.bodySmall, color = neu.ink)
                        NeumorphicButton(
                            onClick = onDismissTutorial,
                            cornerRadius = 16.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Start Playing", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        if (game.phase == YemutwelvePhase.FINISHED) {
            val outcome = when {
                game.isDraw -> MatchOutcome.DRAW
                game.winner == PlayerSide.ONE -> MatchOutcome.WIN
                else -> MatchOutcome.LOSS
            }
            val yemuStars = when {
                outcome == MatchOutcome.WIN && game.p1Captured >= 8 -> 3
                outcome == MatchOutcome.WIN -> 2
                outcome == MatchOutcome.DRAW -> 2
                else -> 1
            }
            GameResultDialog(
                title = when {
                    game.isDraw -> "Draw"
                    game.winner == PlayerSide.ONE -> if (state.mode == CollectionPlayMode.VS_AI) "Victory!" else "Player 1 Wins!"
                    else -> if (state.mode == CollectionPlayMode.VS_AI) "AI Prevails" else "Player 2 Wins!"
                },
                subtitle = game.drawReason ?: "Opponent reduced below 3 pieces or immobilized.",
                outcome = outcome,
                statsLines = listOf(
                    "You" to game.p1Captured.toString(),
                    "Opponent" to game.p2Captured.toString(),
                    "Plies" to game.moveCount.toString()
                ),
                matchReward = state.lastMatchReward,
                onDoubleMatchXpAd = onDoubleMatchXpAd,
                masteryStars = yemuStars,
                shareText = "Tsoro Yemutwelve · ${if (game.isDraw) "Draw" else if (game.winner == PlayerSide.ONE) "Won" else "Finished"} (${game.p1Captured}–${game.p2Captured} captures in ${game.moveCount} plies)",
                onRematch = onRestart,
                onBackToHub = onBackToHub
            )
        }
    }
    }
}

@Composable
private fun StoneReserveDots(
    remaining: Int,
    total: Int,
    color: Color
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { idx ->
            val filled = idx < remaining
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (filled) color else neu.darkShadow.copy(alpha = 0.25f))
            )
        }
    }
}
