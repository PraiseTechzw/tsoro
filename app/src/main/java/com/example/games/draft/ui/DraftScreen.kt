package com.example.games.draft.ui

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.components.CarvedWoodBoardFrame
import com.example.core.components.CollectionTopBar
import com.example.core.components.DifficultySelector
import com.example.core.components.ParticleBurstOverlay
import com.example.core.components.GameResultDialog
import com.example.core.components.GameRulesDialog
import com.example.core.components.MoveHistoryPanel
import com.example.core.components.NeumorphicToggleRow
import com.example.core.components.PlayerProfileBanner
import com.example.core.components.SharedGameActionBar
import com.example.core.components.TactileDiscPiece
import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPlayMode
import com.example.core.models.MatchOutcome
import com.example.core.models.PlayerSide
import com.example.games.draft.engine.DraftPhase
import com.example.games.draft.engine.DraftPiece
import com.example.games.draft.engine.DraftPreset
import com.example.games.draft.engine.DraftRules
import com.example.games.draft.engine.DraftSquare
import com.example.games.draft.engine.MidJumpCrowning
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.HeritageConfirmDialog
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private data class DraftGlideAnim(
    val from: DraftSquare,
    val to: DraftSquare,
    val piece: DraftPiece,
    val isCapture: Boolean,
    val justCrowned: Boolean
)

@Composable
fun DraftScreen(
    state: DraftUiState,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    darkMode: Boolean,
    onSquareTapped: (DraftSquare) -> Unit,
    onApplyBlow: () -> Unit,
    onIgnoreBlow: () -> Unit,
    onRequestHint: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onModeChange: (CollectionPlayMode) -> Unit,
    onDifficultyChange: (CollectionDifficulty) -> Unit,
    onApplyRules: (DraftRules) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    onSetRulesDialogVisible: (Boolean) -> Unit,
    onSetHouseRulesVisible: (Boolean) -> Unit,
    onSetHistoryVisible: (Boolean) -> Unit,
    onDismissTutorial: () -> Unit,
    onBackToHub: () -> Unit,
    onDoubleMatchXpAd: () -> Unit = {},
    adsRemoved: Boolean = false
) {
    BackHandler {
        if (state.showHouseRulesScreen) onSetHouseRulesVisible(false) else onBackToHub()
    }

    if (state.showHouseRulesScreen) {
        DraftHouseRulesScreen(
            currentRules = state.game.rules,
            currentMode = state.mode,
            currentDifficulty = state.difficulty,
            onModeChange = onModeChange,
            onDifficultyChange = onDifficultyChange,
            onApply = onApplyRules,
            onBack = { onSetHouseRulesVisible(false) }
        )
        return
    }

    val neu = LocalNeumorphicColors.current
    val game = state.game
    val density = LocalDensity.current
    var showRestartConfirm by remember { mutableStateOf(false) }

    val lightTop = if (neu.isDark) Color(0xFF7B6349) else Color(0xFFF3DEC0)
    val lightBot = if (neu.isDark) Color(0xFF634E38) else Color(0xFFDCBE91)
    val darkTop = if (neu.isDark) Color(0xFF3A2415) else Color(0xFF5D3A21)
    val darkBot = if (neu.isDark) Color(0xFF28170C) else Color(0xFF3E2413)
    val coordColor = Color(0xFFF5DFB8).copy(alpha = 0.86f)

    val targets = remember(state.legalMovesForSelected) { state.legalMovesForSelected.map { it.to }.toSet() }
    val captureTargets = remember(state.legalMovesForSelected) {
        state.legalMovesForSelected.filter { it.isCapture }.map { it.to }.toSet()
    }

    // Breathing cue animations
    val pulse = rememberInfiniteTransition(label = "draft_cues")
    val targetPulse by pulse.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "target_pulse"
    )
    val blowTilt by pulse.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "blow_tilt"
    )

    // Smooth parabolic glide animation for every move & jump
    val glideProgress = remember { Animatable(1f) }
    val rippleProgress = remember { Animatable(1f) }
    var activeGlide by remember { mutableStateOf<DraftGlideAnim?>(null) }
    var prevMoveCount by remember { mutableIntStateOf(game.moveCount) }
    var prevTotalCaptures by remember { mutableIntStateOf(game.p1Captured + game.p2Captured) }

    LaunchedEffect(game.moveCount, game.lastMoveFrom, game.lastMoveTo) {
        val from = game.lastMoveFrom
        val to = game.lastMoveTo
        val totalCaptures = game.p1Captured + game.p2Captured
        val didCapture = totalCaptures > prevTotalCaptures
        if (game.moveCount > prevMoveCount && from != null && to != null) {
            val movedPiece = game.pieceAt(to)
            if (movedPiece != null) {
                val crownedNow = movedPiece.isKing &&
                    ((movedPiece.owner == PlayerSide.ONE && to.row == 0) ||
                        (movedPiece.owner == PlayerSide.TWO && to.row == 7))
                activeGlide = DraftGlideAnim(
                    from = from,
                    to = to,
                    piece = movedPiece,
                    isCapture = didCapture || abs(to.row - from.row) >= 2,
                    justCrowned = crownedNow
                )
                glideProgress.snapTo(0f)
                rippleProgress.snapTo(0f)
                glideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = if (didCapture) 340 else 250, easing = FastOutSlowInEasing)
                )
                rippleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
                activeGlide = null
            }
        }
        prevMoveCount = game.moveCount
        prevTotalCaptures = totalCaptures
    }

    ArenaBackdrop(
        drawableRes = R.drawable.img_tex_oak_table,
        darkScrimAlpha = 0.54f,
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
        val outerHorizPad = if (isNarrowWidth) 8.dp else 12.dp
        val outerVertPad = if (isCompactHeight) 6.dp else 10.dp
        val reservedChrome = if (adsRemoved) 308.dp else 366.dp
        val boardMaxSide = minOf(
            (maxWidth - outerHorizPad * 2).coerceAtLeast(220.dp),
            (maxHeight - reservedChrome).coerceAtLeast(220.dp)
        )
        val boardFramePad = if (isNarrowWidth || isCompactHeight) 7.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .then(if (isCompactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = outerHorizPad, vertical = outerVertPad),
            verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CollectionTopBar(
                    title = "Draft · Zimbabwe",
                    subtitle = "${state.mode.label} · ${game.rules.summaryLabel}",
                    onBack = onBackToHub,
                    onOpenRules = { onSetRulesDialogVisible(true) },
                    onOpenSettings = { onSetHouseRulesVisible(true) },
                    onRestart = {
                        if (game.phase == DraftPhase.PLAYING && game.moveHistory.isNotEmpty()) {
                            showRestartConfirm = true
                        } else {
                            onRestart()
                        }
                    },
                    backTestTag = "draft_back_button"
                )

                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "AI (${state.difficulty.label})" else "Player 2",
                    statusText = when {
                        state.isAiThinking -> "Thinking through chains…"
                        else -> "${game.countPieces(PlayerSide.TWO)} pieces · ${game.countKings(PlayerSide.TWO)} kings"
                    },
                    scoreText = game.p2Captured.toString(),
                    scoreLabel = "Captured",
                    accentColor = neu.terracotta,
                    isActive = game.currentPlayer == PlayerSide.TWO && game.phase == DraftPhase.PLAYING
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Interactive Kufuridza Banner or Animated Status Pill
                val blow = game.pendingBlow
                if (blow != null && blow.penaltyBy == game.currentPlayer && game.phase == DraftPhase.PLAYING) {
                    NeumorphicBox(
                        isInset = false,
                        cornerRadius = 16.dp,
                        accentBorderColor = neu.amberGlow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WindPower,
                                contentDescription = null,
                                tint = neu.amberGlow,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = blowTilt }
                            )
                            Text(
                                text = "Missed capture at ${blow.offendingSquare.notation}!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            NeumorphicButton(
                                onClick = onApplyBlow,
                                cornerRadius = 12.dp,
                                surfaceColor = neu.terracotta,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("draft_blow_button")
                            ) {
                                Text("Blow", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp))
                            }
                            NeumorphicButton(
                                onClick = onIgnoreBlow,
                                cornerRadius = 12.dp,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Skip", color = neu.mutedInk, maxLines = 1, modifier = Modifier.padding(horizontal = 8.dp))
                            }
                        }
                    }
                } else {
                    val bannerText = state.statusBanner ?: when {
                        state.isAiThinking -> "AI is calculating…"
                        game.currentPlayer == PlayerSide.ONE -> "Your move"
                        else -> "Opponent's move"
                    }
                    AnimatedContent(
                        targetState = bannerText,
                        transitionSpec = {
                            (slideInVertically { -it / 2 } + fadeIn(tween(180)))
                                .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(120)))
                        },
                        label = "draft_status_pill"
                    ) { text ->
                        NeumorphicBox(
                            isInset = true,
                            cornerRadius = 14.dp,
                            accentBorderColor = if (text.contains("required", true) || text.contains("Continue", true)) neu.amberGlow.copy(alpha = 0.6f) else null
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (game.currentPlayer == PlayerSide.ONE) neu.emerald else neu.terracotta,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Carved Heirloom 8×8 Checkerboard with coordinates, glide arc & FX
                CarvedWoodBoardFrame(
                    woodTextureRes = R.drawable.img_tex_walnut_wood,
                    showAfricanReliefBorder = false,
                    framePadding = boardFramePad,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .size(boardMaxSide)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            // Rank numbers 8..1
                            Column(
                                modifier = Modifier
                                    .width(14.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.SpaceAround,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                for (r in 0 until 8) {
                                    Text(
                                        text = "${8 - r}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = coordColor
                                    )
                                }
                            }

                            // 8×8 inlaid hardwood grid + animated 3D glide & FX overlay
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        2.dp,
                                        Brush.linearGradient(
                                            listOf(Color(0xFFE9B44C).copy(alpha = 0.72f), Color(0xFF7A4E2A))
                                        ),
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                val boardW = maxWidth
                                val boardH = maxHeight
                                val sqW = with(density) { (boardW / 8f).toPx() }
                                val sqH = with(density) { (boardH / 8f).toPx() }
                                val pieceSizeDp = (boardW / 8f) * 0.88f
                                val glide = activeGlide

                                Column(modifier = Modifier.fillMaxSize()) {
                                    for (r in 0 until 8) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                        ) {
                                            for (c in 0 until 8) {
                                                val sq = DraftSquare(r, c)
                                                val piece = game.pieceAt(sq)
                                                val hideForGlide = glide != null && glide.to == sq && glideProgress.value < 0.99f
                                                val isSelected = state.selectedSquare == sq
                                                val isTarget = sq in targets
                                                val isCaptureTarget = sq in captureTargets
                                                val isLast = sq == game.lastMoveFrom || sq == game.lastMoveTo
                                                val isMovableOrigin = state.selectedSquare == null &&
                                                    !state.isAiThinking &&
                                                    sq in state.movableOrigins &&
                                                    game.phase == DraftPhase.PLAYING
                                                val isBlowTarget = game.pendingBlow?.offendingSquare == sq &&
                                                    game.pendingBlow.penaltyBy == game.currentPlayer
                                                val isHintTarget = state.hintMove?.to == sq || state.hintMove?.from == sq

                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .background(
                                                            brush = if (isBlowTarget) {
                                                                Brush.radialGradient(listOf(neu.terracotta, neu.terracotta.copy(alpha = 0.72f)))
                                                            } else if (sq.isDark) {
                                                                Brush.linearGradient(listOf(darkTop, darkBot))
                                                            } else {
                                                                Brush.linearGradient(listOf(lightTop, lightBot))
                                                            }
                                                        )
                                                        .then(
                                                            when {
                                                                isHintTarget -> Modifier.border(2.dp, Color(0xFF4CC9F0))
                                                                isLast && !isSelected -> Modifier.background(neu.amberGlow.copy(alpha = 0.16f))
                                                                else -> Modifier
                                                            }
                                                        )
                                                        .testTag("draft_sq_${r}_$c")
                                                        .semantics { contentDescription = "Square ${sq.notation}" }
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null,
                                                            onClick = { onSquareTapped(sq) }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    // Subtle inlaid wood-grain striations & beveled tile sheen
                                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                                        val grainAlpha = if (sq.isDark) 0.08f else 0.06f
                                                        val grainTint = if (sq.isDark) Color(0xFFF3DEC1) else Color(0xFF6B4829)
                                                        for (g in 1..3) {
                                                            val y = size.height * (g * 0.25f) + ((r + c) % 2) * 2f
                                                            drawLine(
                                                                color = grainTint.copy(alpha = grainAlpha),
                                                                start = Offset(0f, y),
                                                                end = Offset(size.width, y + (if ((r + c + g) % 2 == 0) 2f else -2f)),
                                                                strokeWidth = 0.9.dp.toPx()
                                                            )
                                                        }
                                                        // Subtle tile bevel highlight top-left & shadow bottom-right
                                                        drawLine(
                                                            color = Color.White.copy(alpha = if (sq.isDark) 0.07f else 0.28f),
                                                            start = Offset(0f, 0.5f),
                                                            end = Offset(size.width, 0.5f),
                                                            strokeWidth = 0.8.dp.toPx()
                                                        )
                                                        drawLine(
                                                            color = Color.Black.copy(alpha = if (sq.isDark) 0.26f else 0.08f),
                                                            start = Offset(0f, size.height - 0.5f),
                                                            end = Offset(size.width, size.height - 0.5f),
                                                            strokeWidth = 0.8.dp.toPx()
                                                        )
                                                    }
                                                    if (isLast && piece == null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(10.dp)
                                                                .clip(CircleShape)
                                                                .background(neu.amberGlow.copy(alpha = 0.35f))
                                                        )
                                                    }
                                                    if (isMovableOrigin && piece != null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(pieceSizeDp + 4.dp)
                                                                .graphicsLayer {
                                                                    scaleX = 0.96f + (targetPulse - 0.84f) * 0.16f
                                                                    scaleY = 0.96f + (targetPulse - 0.84f) * 0.16f
                                                                }
                                                                .border(
                                                                    width = 1.6.dp,
                                                                    color = if (piece.owner == PlayerSide.ONE) neu.emerald.copy(alpha = 0.55f) else neu.terracotta.copy(alpha = 0.55f),
                                                                    shape = CircleShape
                                                                )
                                                        )
                                                    }
                                                    if (piece != null && !hideForGlide) {
                                                        TactileDiscPiece(
                                                            color = if (piece.owner == PlayerSide.ONE) neu.emerald else neu.terracotta,
                                                            isKing = piece.isKing,
                                                            isSelected = isSelected || isBlowTarget,
                                                            size = pieceSizeDp
                                                        )
                                                    } else if (isTarget) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(if (isCaptureTarget) 24.dp else 16.dp)
                                                                .graphicsLayer {
                                                                    scaleX = targetPulse
                                                                    scaleY = targetPulse
                                                                }
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isCaptureTarget) neu.amberGlow.copy(alpha = 0.32f)
                                                                    else neu.emerald.copy(alpha = 0.28f)
                                                                )
                                                                .border(
                                                                    width = if (isCaptureTarget) 2.2.dp else 1.6.dp,
                                                                    color = if (isCaptureTarget) neu.amberGlow else neu.emerald,
                                                                    shape = CircleShape
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Real subtle walnut grain sheen overlaid across every square
                                Image(
                                    painter = painterResource(id = R.drawable.img_tex_walnut_wood),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .alpha(0.16f)
                                )

                                // Canvas FX layer: Last-move trail, Practice Hint arrow, Capture ripple, Crown burst
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    fun sqCenter(sq: DraftSquare): Offset =
                                        Offset((sq.col + 0.5f) * sqW, (sq.row + 0.5f) * sqH)

                                    val from = game.lastMoveFrom
                                    val to = game.lastMoveTo
                                    if (from != null && to != null) {
                                        drawLine(
                                            color = neu.amberGlow.copy(alpha = 0.42f),
                                            start = sqCenter(from),
                                            end = sqCenter(to),
                                            strokeWidth = 2.6.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                        )
                                    }

                                    state.hintMove?.let { hint ->
                                        drawLine(
                                            color = Color(0xFF4CC9F0).copy(alpha = 0.85f),
                                            start = sqCenter(hint.from),
                                            end = sqCenter(hint.to),
                                            strokeWidth = 3.2.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                                        )
                                    }

                                    if (glide != null && glide.isCapture && glideProgress.value > 0.3f) {
                                        val mid = Offset(
                                            (sqCenter(glide.from).x + sqCenter(glide.to).x) / 2f,
                                            (sqCenter(glide.from).y + sqCenter(glide.to).y) / 2f
                                        )
                                        val rp = rippleProgress.value
                                        drawCircle(
                                            color = neu.terracotta.copy(alpha = (1f - rp) * 0.85f),
                                            radius = sqW * (0.25f + rp * 0.65f),
                                            center = mid,
                                            style = Stroke(width = (3.dp.toPx() * (1f - rp)).coerceAtLeast(1f))
                                        )
                                    }

                                    if (glide != null && glide.justCrowned && glideProgress.value > 0.72f) {
                                        val rp = rippleProgress.value
                                        drawCircle(
                                            color = Color(0xFFFFD166).copy(alpha = (1f - rp) * 0.9f),
                                            radius = sqW * (0.35f + rp * 0.72f),
                                            center = sqCenter(glide.to),
                                            style = Stroke(width = 3.5.dp.toPx() * (1f - rp).coerceAtLeast(0.2f))
                                        )
                                    }
                                }

                                // Smooth parabolic 3D flying/gliding piece overlay with ground shadow
                                if (glide != null && glideProgress.value < 1f) {
                                    val t = glideProgress.value
                                    val startX = (glide.from.col + 0.5f) * sqW
                                    val startY = (glide.from.row + 0.5f) * sqH
                                    val endX = (glide.to.col + 0.5f) * sqW
                                    val endY = (glide.to.row + 0.5f) * sqH
                                    val curX = startX + (endX - startX) * t
                                    val groundY = startY + (endY - startY) * t
                                    val liftNorm = sin(t * Math.PI).toFloat()
                                    val arcLift = liftNorm * (if (glide.isCapture) sqH * 0.58f else sqH * 0.24f)
                                    val scaleBoost = 1f + liftNorm * (if (glide.isCapture) 0.26f else 0.13f)
                                    val piecePx = with(density) { pieceSizeDp.toPx() }

                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawOval(
                                            color = Color.Black.copy(alpha = (0.34f * (1f - liftNorm * 0.42f)).coerceIn(0.10f, 0.36f)),
                                            topLeft = Offset(curX - piecePx * 0.38f, groundY - piecePx * 0.12f),
                                            size = androidx.compose.ui.geometry.Size(piecePx * 0.76f, piecePx * 0.42f)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier.offset {
                                            IntOffset(
                                                (curX - piecePx / 2f).roundToInt(),
                                                (groundY - arcLift - piecePx / 2f).roundToInt()
                                            )
                                        }
                                    ) {
                                        TactileDiscPiece(
                                            color = if (glide.piece.owner == PlayerSide.ONE) neu.emerald else neu.terracotta,
                                            isKing = glide.piece.isKing,
                                            isSelected = false,
                                            elevatedScale = scaleBoost,
                                            size = pieceSizeDp
                                        )
                                    }
                                }

                                ParticleBurstOverlay(
                                    triggerKey = game.p1Captured + game.p2Captured,
                                    particleCount = 20,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                        }

                        // File letters a..h
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("a", "b", "c", "d", "e", "f", "g", "h").forEach { ch ->
                                Text(
                                    text = ch,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = coordColor
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerProfileBanner(
                    name = if (state.mode == CollectionPlayMode.VS_AI) "You" else "Player 1",
                    statusText = "${game.countPieces(PlayerSide.ONE)} pieces · ${game.countKings(PlayerSide.ONE)} kings",
                    scoreText = game.p1Captured.toString(),
                    scoreLabel = "Captured",
                    accentColor = neu.emerald,
                    isActive = game.currentPlayer == PlayerSide.ONE && game.phase == DraftPhase.PLAYING
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.mode == CollectionPlayMode.PRACTICE) {
                        NeumorphicButton(
                            onClick = onRequestHint,
                            cornerRadius = 16.dp,
                            surfaceColor = neu.elevatedSurface,
                            accentBorderColor = neu.amberGlow,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("draft_hint_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = "Hint", tint = neu.amberGlow, modifier = Modifier.size(18.dp))
                                Text("Hint", style = MaterialTheme.typography.labelLarge, color = neu.ink)
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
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
                            undoTestTag = "draft_undo_button"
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
                AdBannerPlaceholder(
                    adsRemoved = adsRemoved,
                    labelText = "Google AdMob · Draft"
                )
            }
        }

        if (showRestartConfirm) {
            HeritageConfirmDialog(
                title = "Restart Draft match?",
                message = "Your current Draft game will be reset to the opening position.",
                confirmLabel = "Restart",
                isDestructive = true,
                onConfirm = {
                    showRestartConfirm = false
                    onRestart()
                },
                onDismiss = { showRestartConfirm = false }
            )
        }

        if (state.showRulesDialog) {
            GameRulesDialog(
                title = "Zimbabwean Draft Rules",
                sections = listOf(
                    "8×8 Setup" to "12 pieces per player on 32 dark squares. Men move diagonally forward; capture diagonally forward (and backward when Backward Captures is ON).",
                    "Short vs Flying Kings" to "Reaching the opponent's back rank promotes a King. Flying Kings slide diagonally across any number of empty squares and jump one opponent piece along a diagonal.",
                    "Multi-Jumps & Max Capture" to "If a jump leads to another capture, the same piece must continue jumping. With Maximum Capture ON, you must play the longest capture chain.",
                    "Kufuridza (Blowing)" to "Optional house rule: if enabled, missing a compulsory capture lets the opponent tap Blow to remove your offending piece before moving! Off by default in standard rules.",
                    "Draw Rules" to "Threefold repetition, no-progress move limit, and endgame move limit prevent infinite loops."
                ),
                onDismiss = { onSetRulesDialogVisible(false) }
            )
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
                        Text("Quick Guide · Draft", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = neu.terracotta)
                        Text("1. Tap any glowing green piece to reveal diagonal moves.\n2. Pulsing amber rings mark compulsory captures — multi-jumps chain automatically!\n3. Customize Flying Kings, Backward Captures, Max Capture, and Kufuridza via the tune icon.", style = MaterialTheme.typography.bodySmall, color = neu.ink)
                        NeumorphicButton(
                            onClick = onDismissTutorial,
                            cornerRadius = 16.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("draft_tutorial_dismiss")
                        ) {
                            Text("Start Playing", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        if (game.phase == DraftPhase.FINISHED) {
            val outcome = when {
                game.isDraw -> MatchOutcome.DRAW
                game.winner == PlayerSide.ONE -> MatchOutcome.WIN
                else -> MatchOutcome.LOSS
            }
            val draftStars = when {
                outcome == MatchOutcome.WIN && game.p1Captured >= 10 -> 3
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
                subtitle = game.drawReason ?: "All opponent pieces captured or immobilized.",
                outcome = outcome,
                statsLines = listOf(
                    "You" to game.p1Captured.toString(),
                    "Opponent" to game.p2Captured.toString(),
                    "Moves" to game.moveCount.toString()
                ),
                matchReward = state.lastMatchReward,
                onDoubleMatchXpAd = onDoubleMatchXpAd,
                masteryStars = draftStars,
                shareText = "Draft 8×8 · ${if (game.isDraw) "Draw" else if (game.winner == PlayerSide.ONE) "Won" else "Finished"} (${game.p1Captured}–${game.p2Captured} captures in ${game.moveCount} moves)",
                onRematch = onRestart,
                onBackToHub = onBackToHub
            )
        }
    }
    }
}

@Composable
private fun DraftHouseRulesScreen(
    currentRules: DraftRules,
    currentMode: CollectionPlayMode,
    currentDifficulty: CollectionDifficulty,
    onModeChange: (CollectionPlayMode) -> Unit,
    onDifficultyChange: (CollectionDifficulty) -> Unit,
    onApply: (DraftRules) -> Unit,
    onBack: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    var rules by remember(currentRules) { mutableStateOf(currentRules) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            CollectionTopBar(
                title = "Draft House Rules",
                subtitle = "Zimbabwean street & tournament options",
                onBack = onBack
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Game Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CollectionPlayMode.entries.forEach { m ->
                        val active = currentMode == m
                        NeumorphicButton(
                            onClick = { onModeChange(m) },
                            cornerRadius = 14.dp,
                            surfaceColor = if (active) neu.elevatedSurface else neu.surface,
                            accentBorderColor = if (active) neu.emerald else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                m.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) neu.emerald else neu.ink
                            )
                        }
                    }
                }

                if (currentMode == CollectionPlayMode.VS_AI) {
                    Text("AI Difficulty", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                    DifficultySelector(selected = currentDifficulty, onSelect = onDifficultyChange)
                }

                Text("Quick Presets", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DraftPreset.entries.forEach { preset ->
                        val active = rules == preset.rules
                        NeumorphicButton(
                            onClick = { rules = preset.rules },
                            cornerRadius = 14.dp,
                            surfaceColor = if (active) neu.terracotta else neu.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = preset.label.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else neu.terracotta
                            )
                        }
                    }
                }

                NeumorphicToggleRow("Mandatory captures", "Players must jump when a capture is available", rules.mandatoryCaptures, {
                    rules = rules.copy(mandatoryCaptures = it)
                })
                NeumorphicToggleRow("Maximum capture", "Must pick a chain capturing the most pieces", rules.maximumCapture, {
                    rules = rules.copy(maximumCapture = it)
                }, testTagName = "draft_toggle_max_capture")
                NeumorphicToggleRow("Backward captures (men)", "Regular pieces can jump backward", rules.backwardCaptureForMen, {
                    rules = rules.copy(backwardCaptureForMen = it)
                })
                NeumorphicToggleRow("Flying Kings", "Kings slide & capture diagonally at range", rules.flyingKings, {
                    rules = rules.copy(flyingKings = it)
                }, testTagName = "draft_toggle_flying_kings")
                NeumorphicToggleRow("Blowing / Kufuridza", "Allow removing a piece that missed a mandatory capture", rules.blowRuleEnabled, {
                    rules = rules.copy(blowRuleEnabled = it)
                }, testTagName = "draft_toggle_blow_rule")
                NeumorphicToggleRow("Touch-move rule", "Selected movable piece must finish moving", rules.touchMoveEnabled, {
                    rules = rules.copy(touchMoveEnabled = it)
                })

                Text("Mid-Jump Crowning", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MidJumpCrowning.entries.forEach { opt ->
                        val active = rules.midJumpCrowning == opt
                        NeumorphicButton(
                            onClick = { rules = rules.copy(midJumpCrowning = opt) },
                            cornerRadius = 14.dp,
                            surfaceColor = if (active) neu.elevatedSurface else neu.surface,
                            accentBorderColor = if (active) neu.amberGlow else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(opt.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (active) neu.amberGlow else neu.ink)
                        }
                    }
                }

                NeumorphicBox(isInset = true, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = neu.mutedInk)
                        Column {
                            Text("Online Draft Rooms · Coming Soon", style = MaterialTheme.typography.labelLarge, color = neu.mutedInk)
                            Text("Offline vs AI, Pass & Play, and Practice Mode are ready today. Live online rooms are currently available for 4-row Tsoro.", style = MaterialTheme.typography.labelSmall, color = neu.mutedInk)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            NeumorphicButton(
                onClick = { onApply(rules) },
                cornerRadius = 18.dp,
                surfaceColor = neu.emerald,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("draft_apply_rules_button")
            ) {
                Text("Apply Rules & Start Match", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
