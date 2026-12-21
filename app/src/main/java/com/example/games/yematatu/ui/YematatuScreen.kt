package com.example.games.yematatu.ui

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.components.CarvedNaturalStonePiece
import com.example.core.components.CollectionTopBar
import com.example.core.components.DifficultySelector
import com.example.core.components.GameResultDialog
import com.example.core.components.GameRulesDialog
import com.example.core.components.MoveHistoryPanel
import com.example.core.components.NeumorphicToggleRow
import com.example.core.components.ParticleBurstOverlay
import com.example.core.components.PlayerProfileBanner
import com.example.core.components.SharedGameActionBar
import com.example.core.models.CollectionPlayMode
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yematatu.engine.YematatuPhase
import com.example.games.yematatu.engine.YematatuRules
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.HeritageConfirmDialog
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.roundToInt
import kotlin.math.sin

/** Normalized coordinates for the authentic 7-point Shona triangular board. */
private val yematatuNodeCoords = listOf(
    0.50f to 0.14f, // 0 Apex
    0.30f to 0.50f, // 1 Mid-Left
    0.50f to 0.50f, // 2 Mid-Center
    0.70f to 0.50f, // 3 Mid-Right
    0.11f to 0.86f, // 4 Base-Left
    0.50f to 0.86f, // 5 Base-Center
    0.89f to 0.86f  // 6 Base-Right
)

private data class YematatuGlide(
    val from: Int,
    val to: Int,
    val player: PlayerSide,
    val isJump: Boolean
)

@Composable
fun YematatuScreen(
    state: YematatuUiState,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    darkMode: Boolean,
    onNodeTapped: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onModeChange: (CollectionPlayMode) -> Unit,
    onDifficultyChange: (com.example.core.models.CollectionDifficulty) -> Unit,
    onRulesApply: (YematatuRules) -> Unit,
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

    val pulse = rememberInfiniteTransition(label = "yematatu_pulse")
    val winGlow by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "win_glow"
    )
    val destPulse by pulse.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dest_pulse"
    )

    // Real slide / jump glide animation + placement pop-in
    val glideAnim = remember { Animatable(1f) }
    val placePopAnim = remember { Animatable(1f) }
    var activeGlide by remember { mutableStateOf<YematatuGlide?>(null) }
    var lastPlacedNode by remember { mutableIntStateOf(-1) }
    var prevBoard by remember { mutableStateOf(game.board) }
    var prevMoveCount by remember { mutableIntStateOf(game.moveCount) }
    var lastMoveEdge by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(game.moveCount, game.board) {
        if (game.moveCount > prevMoveCount) {
            val vacated = prevBoard.indices.filter { prevBoard[it] != null && game.board[it] == null }
            val filled = game.board.indices.filter { prevBoard[it] == null && game.board[it] != null }
            if (vacated.size == 1 && filled.size == 1) {
                val from = vacated.first()
                val to = filled.first()
                val mover = game.board[to]!!
                val isJump = to !in YematatuEngine.adjacency[from].orEmpty()
                lastMoveEdge = from to to
                activeGlide = YematatuGlide(from, to, mover, isJump)
                lastPlacedNode = -1
                glideAnim.snapTo(0f)
                glideAnim.animateTo(1f, tween(if (isJump) 320 else 230, easing = FastOutSlowInEasing))
                activeGlide = null
            } else if (filled.size == 1 && vacated.isEmpty()) {
                lastPlacedNode = filled.first()
                lastMoveEdge = null
                placePopAnim.snapTo(0.35f)
                placePopAnim.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            }
        } else if (game.moveCount < prevMoveCount) {
            lastMoveEdge = null
            lastPlacedNode = -1
            activeGlide = null
        }
        prevBoard = game.board
        prevMoveCount = game.moveCount
    }

    var burstKey by remember { mutableIntStateOf(0) }
    var prevWinner by remember { mutableStateOf(game.winner) }
    LaunchedEffect(game.winner) {
        if (game.winner != null && prevWinner == null) {
            burstKey++
        }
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
        val isCompactHeight = maxHeight < 720.dp
        val isNarrowWidth = maxWidth < 360.dp
        val outerHorizPad = if (isNarrowWidth) 8.dp else 14.dp
        val outerVertPad = if (isCompactHeight) 6.dp else 10.dp
        val reservedChrome = if (adsRemoved) 300.dp else 358.dp
        val boardMaxWidth = minOf(
            (maxWidth - outerHorizPad * 2).coerceAtLeast(220.dp),
            ((maxHeight - reservedChrome) * 1.04f).coerceAtLeast(220.dp)
        )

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
                    title = "Tsoro Yematatu",
                    subtitle = if (game.phase == YematatuPhase.PLACEMENT) "Phase 1 · Place pieces" else "Phase 2 · Slide or jump",
                    onBack = onBackToHub,
                    onOpenRules = { onSetRulesVisible(true) },
                    onOpenSettings = { onSetSettingsVisible(true) },
                    onRestart = {
                        if (game.phase != YematatuPhase.FINISHED && game.moveHistory.isNotEmpty()) {
                            showRestartConfirm = true
                        } else {
                            onRestart()
                        }
                    },
                    backTestTag = "yematatu_back_button"
                )

                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "AI (${state.difficulty.label})" else "Player 2",
                    statusText = when {
                        state.isAiThinking -> "Thinking…"
                        game.currentPlayer == PlayerSide.TWO && game.phase != YematatuPhase.FINISHED ->
                            if (game.phase == YematatuPhase.PLACEMENT) "Place a piece" else "Move a piece"
                        else -> "${game.piecesRemainingToPlace(PlayerSide.TWO)} left to place"
                    },
                    scoreText = "${3 - game.piecesRemainingToPlace(PlayerSide.TWO)}/3",
                    scoreLabel = "Placed",
                    accentColor = neu.terracotta,
                    isActive = game.currentPlayer == PlayerSide.TWO && game.phase != YematatuPhase.FINISHED
                )
            }

            // Center 7-Point Carved Triangular Board
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val bannerText = state.statusBanner ?: when {
                    state.isAiThinking -> "AI is planning…"
                    game.phase == YematatuPhase.PLACEMENT -> "Place 3 pieces on the triangle"
                    else -> "Slide along lines or jump straight"
                }
                AnimatedContent(
                    targetState = bannerText,
                    transitionSpec = {
                        (slideInVertically { -it / 2 } + fadeIn(tween(180)))
                            .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(120)))
                    },
                    label = "yematatu_banner"
                ) { text ->
                    NeumorphicBox(isInset = true, cornerRadius = 14.dp) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (game.currentPlayer == PlayerSide.ONE) neu.emerald else neu.terracotta,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }

                // Solid beveled walnut triangular slab resting directly on sunlit rippled sand
                val triangleShape = remember {
                    GenericShape { size, _ ->
                        val p0x = size.width * 0.50f
                        val p0y = size.height * 0.03f
                        val p4x = size.width * 0.02f
                        val p4y = size.height * 0.96f
                        val p6x = size.width * 0.98f
                        val p6y = size.height * 0.96f
                        moveTo(p0x, p0y)
                        lineTo(p4x, p4y)
                        lineTo(p6x, p6y)
                        close()
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = boardMaxWidth)
                        .fillMaxWidth()
                        .aspectRatio(1.04f)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    val wPx = with(density) { maxWidth.toPx() }
                    val hPx = with(density) { maxHeight.toPx() }
                    val minDimDp = maxWidth.coerceAtMost(maxHeight)
                    val socketDp = (minDimDp * 0.145f).coerceIn(36.dp, 46.dp)
                    val stoneDp = (socketDp * 0.82f).coerceIn(28.dp, 38.dp)
                    val touchDp = (socketDp + 12.dp).coerceAtLeast(48.dp)
                    val touchPx = with(density) { touchDp.toPx() }
                    val glide = activeGlide

                    // Soft grounded contact shadow cast by the wooden triangle onto the sand
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sh = Path().apply {
                            moveTo(size.width * 0.50f + 5.dp.toPx(), size.height * 0.05f + 10.dp.toPx())
                            lineTo(size.width * 0.02f + 5.dp.toPx(), size.height * 0.97f + 10.dp.toPx())
                            lineTo(size.width * 0.98f + 5.dp.toPx(), size.height * 0.97f + 10.dp.toPx())
                            close()
                        }
                        drawPath(
                            path = sh,
                            color = Color(0xFF1A0C04).copy(alpha = 0.42f),
                            style = Stroke(width = 12.dp.toPx(), join = StrokeJoin.Round)
                        )
                        drawPath(path = sh, color = Color(0xFF1A0C04).copy(alpha = 0.36f))
                    }

                    // Clipped solid walnut hardwood triangle slab
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(triangleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_tex_walnut_wood),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Natural bevel shading across the wood slab (warm top-left sun, deep lower edge)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFFFE5B8).copy(alpha = 0.14f),
                                            Color.Transparent,
                                            Color(0xFF1E0D04).copy(alpha = 0.38f)
                                        ),
                                        start = Offset(0f, 0f),
                                        end = Offset(wPx, hPx)
                                    )
                                )
                        )
                    }

                    // Chamfered wood rim, deeply routed dark grooves, last-move trail & winning beam
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        fun nodePos(idx: Int): Offset =
                            Offset(size.width * yematatuNodeCoords[idx].first, size.height * yematatuNodeCoords[idx].second)

                        val rimPath = Path().apply {
                            moveTo(size.width * 0.50f, size.height * 0.03f)
                            lineTo(size.width * 0.02f, size.height * 0.96f)
                            lineTo(size.width * 0.98f, size.height * 0.96f)
                            close()
                        }
                        drawPath(
                            path = rimPath,
                            brush = Brush.linearGradient(
                                listOf(Color(0xFFFFDFAA).copy(alpha = 0.45f), Color(0xFF2B1306).copy(alpha = 0.72f))
                            ),
                            style = Stroke(width = 3.5.dp.toPx(), join = StrokeJoin.Round)
                        )

                        YematatuEngine.edges.forEach { (a, b) ->
                            val start = nodePos(a)
                            val end = nodePos(b)
                            // Routed groove dark recess
                            drawLine(
                                color = Color(0xFF241005).copy(alpha = 0.85f),
                                start = start,
                                end = end,
                                strokeWidth = 8.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Warm highlight along lower lip of carved groove
                            drawLine(
                                color = Color(0xFFFFD89E).copy(alpha = 0.22f),
                                start = start + Offset(0f, 2.dp.toPx()),
                                end = end + Offset(0f, 2.dp.toPx()),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color(0xFF120702),
                                start = start,
                                end = end,
                                strokeWidth = 4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        lastMoveEdge?.let { (a, b) ->
                            drawLine(
                                color = neu.amberGlow.copy(alpha = 0.72f),
                                start = nodePos(a),
                                end = nodePos(b),
                                strokeWidth = 3.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        }

                        val winLine = game.winningLine
                        if (winLine != null && winLine.size == 3) {
                            val start = nodePos(winLine[0])
                            val end = nodePos(winLine[2])
                            drawLine(
                                color = neu.amberGlow.copy(alpha = winGlow * 0.50f),
                                start = start,
                                end = end,
                                strokeWidth = 22.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color(0xFFFFE599).copy(alpha = winGlow),
                                start = start,
                                end = end,
                                strokeWidth = 8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // 7 interactive carved concave wood sockets + tumbled natural stone pieces
                    yematatuNodeCoords.forEachIndexed { idx, (fx, fy) ->
                        val occupant = game.board[idx]
                        val hideForGlide = glide != null && glide.to == idx && glideAnim.value < 0.99f
                        val isSelected = state.selectedNode == idx
                        val isDest = idx in state.legalDestinations
                        val isWinNode = game.winningLine?.contains(idx) == true
                        val isPlaceable = game.phase == YematatuPhase.PLACEMENT && occupant == null &&
                            !state.isAiThinking && (state.mode != CollectionPlayMode.VS_AI || game.currentPlayer == PlayerSide.ONE)
                        val popScale = if (idx == lastPlacedNode) placePopAnim.value else 1f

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
                                .testTag("yematatu_node_$idx")
                                .semantics {
                                    contentDescription = "${YematatuEngine.nodeLabels[idx]} point"
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onNodeTapped(idx) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Cupped concave carved walnut node socket
                            Box(
                                modifier = Modifier
                                    .size(socketDp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF472714),
                                                Color(0xFF281408),
                                                Color(0xFF140903)
                                            ),
                                            center = Offset(28f, 30f),
                                            radius = 70f
                                        )
                                    )
                                    .border(
                                        width = when {
                                            isWinNode || isSelected -> 2.4.dp
                                            isDest -> 2.2.dp
                                            isPlaceable -> 1.4.dp
                                            else -> 1.dp
                                        },
                                        color = when {
                                            isWinNode || isSelected -> neu.amberGlow
                                            isDest -> Color(0xFF5DE096)
                                            isPlaceable -> Color(0xFFFFE0A3).copy(alpha = 0.42f)
                                            else -> Color(0xFF160903).copy(alpha = 0.72f)
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    occupant != null && !hideForGlide -> {
                                        CarvedNaturalStonePiece(
                                            isEmerald = occupant == PlayerSide.ONE,
                                            isSelected = isSelected || isWinNode,
                                            elevatedScale = popScale,
                                            size = stoneDp,
                                            seed = idx + 3
                                        )
                                    }
                                    isDest -> {
                                        Box(
                                            modifier = Modifier
                                                .size((socketDp * 0.44f).coerceIn(14.dp, 20.dp))
                                                .graphicsLayer {
                                                    scaleX = destPulse
                                                    scaleY = destPulse
                                                }
                                                .clip(CircleShape)
                                                .background(Color(0xFF3CD17C).copy(alpha = 0.34f))
                                                .border(2.2.dp, Color(0xFF7AF0A8), CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Smooth sliding / parabolic jumping stone overlay
                    if (glide != null && glideAnim.value < 1f) {
                        val t = glideAnim.value
                        val (ax, ay) = yematatuNodeCoords[glide.from]
                        val (bx, by) = yematatuNodeCoords[glide.to]
                        val startX = wPx * ax
                        val startY = hPx * ay
                        val endX = wPx * bx
                        val endY = hPx * by
                        val arcLift = if (glide.isJump) sin(t * Math.PI).toFloat() * 44.dp.value * density.density else 0f
                        val scaleBoost = 1f + sin(t * Math.PI).toFloat() * (if (glide.isJump) 0.24f else 0.12f)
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
                                seed = glide.to + 3
                            )
                        }
                    }
                }
            }

            // Bottom Thumb-Zone Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "You" else "Player 1",
                    statusText = when {
                        game.currentPlayer == PlayerSide.ONE && game.phase != YematatuPhase.FINISHED ->
                            if (game.phase == YematatuPhase.PLACEMENT) "Tap any empty point" else "Tap a piece to move"
                        else -> "Waiting…"
                    },
                    scoreText = "${3 - game.piecesRemainingToPlace(PlayerSide.ONE)}/3",
                    scoreLabel = "Placed",
                    accentColor = neu.emerald,
                    isActive = game.currentPlayer == PlayerSide.ONE && game.phase != YematatuPhase.FINISHED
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
                    undoTestTag = "yematatu_undo_button"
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
                    labelText = "Google AdMob · Yematatu"
                )
            }
        }

        if (showRestartConfirm) {
            HeritageConfirmDialog(
                title = "Restart Yematatu match?",
                message = "Your current Tsoro Yematatu board will be reset.",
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
                title = "Tsoro Yematatu Rules",
                sections = listOf(
                    "7-Point Triangle" to "Pieces sit on 7 exact intersections: apex, 3 middle points, and 3 base points. There are 5 straight lines total.",
                    "Phase 1: Placement" to "Take turns placing your 3 pieces on empty points. Aligning 3 in a straight line wins immediately if Early Win is enabled.",
                    "Phase 2: Movement" to "Slide a piece along a connected line to an empty adjacent point — or jump straight over an adjacent piece into an empty point beyond it (no captures!).",
                    "Winning & Draws" to "First player to align 3 pieces along one of the 5 straight lines wins. Threefold repetition or 40 moves ends in a draw."
                ),
                note = "Traditional Shona abstract strategy game (Zimbabwe). Jumping is enabled by default and configurable in Settings.",
                onDismiss = { onSetRulesVisible(false) }
            )
        }

        if (state.showSettingsDialog) {
            var jumpOn by remember(game.rules) { mutableStateOf(game.rules.allowJumping) }
            var earlyWin by remember(game.rules) { mutableStateOf(game.rules.allowEarlyPlacementWin) }
            Dialog(onDismissRequest = { onSetSettingsVisible(false) }) {
                NeumorphicBox(cornerRadius = 24.dp, elevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Yematatu Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = neu.ink)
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
                        NeumorphicToggleRow(
                            title = "Straight-line jumping",
                            subtitle = "Hop over adjacent piece to empty spot (no capture)",
                            checked = jumpOn,
                            onCheckedChange = { jumpOn = it }
                        )
                        NeumorphicToggleRow(
                            title = "Early placement win",
                            subtitle = "Win immediately if 3 align during Phase 1",
                            checked = earlyWin,
                            onCheckedChange = { earlyWin = it }
                        )
                        NeumorphicButton(
                            onClick = { onRulesApply(YematatuRules(allowJumping = jumpOn, allowEarlyPlacementWin = earlyWin)) },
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
                        Text("Quick Guide · Yematatu", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = neu.terracotta)
                        Text("1. Each player places 3 pebbles on the 7 triangular points.\n2. Then slide along a carved line — or jump straight over an adjacent pebble into an empty spot.\n3. First to form 3 in a straight connected line wins!", style = MaterialTheme.typography.bodySmall, color = neu.ink)
                        NeumorphicButton(
                            onClick = onDismissTutorial,
                            cornerRadius = 16.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("yematatu_tutorial_dismiss")
                        ) {
                            Text("Start Playing", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        if (game.phase == YematatuPhase.FINISHED) {
            val outcome = when {
                game.isDraw -> MatchOutcome.DRAW
                game.winner == PlayerSide.ONE -> MatchOutcome.WIN
                else -> MatchOutcome.LOSS
            }
            val yemaStars = when {
                outcome == MatchOutcome.WIN && game.moveCount <= 10 -> 3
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
                subtitle = game.drawReason ?: "Straight 3-in-a-row alignment achieved.",
                outcome = outcome,
                statsLines = listOf(
                    "Moves" to game.moveCount.toString(),
                    "Phase" to if (game.p1Placed == 3 && game.p2Placed == 3) "Slide" else "Place"
                ),
                matchReward = state.lastMatchReward,
                onDoubleMatchXpAd = onDoubleMatchXpAd,
                masteryStars = yemaStars,
                shareText = "Tsoro Yematatu · ${if (game.isDraw) "Draw" else if (game.winner == PlayerSide.ONE) "Won" else "Finished"} in ${game.moveCount} moves",
                onRematch = onRestart,
                onBackToHub = onBackToHub
            )
        }
    }
    }
}
