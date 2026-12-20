package com.example.core.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.models.GameId
import com.example.ui.components.NeumorphicBox
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.min

/**
 * Interactive-style live Canvas demonstration showing both board layout
 * and real piece movement/capture mechanics for any game in the collection.
 */
@Composable
fun AnimatedGameBoardPreview(
    gameId: GameId,
    modifier: Modifier = Modifier,
    showCaption: Boolean = true,
    compact: Boolean = false
) {
    val neu = LocalNeumorphicColors.current
    val transition = rememberInfiniteTransition(label = "board_preview_${gameId.id}")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (gameId) {
                    GameId.TSORO_FOUR_ROW -> 5200
                    GameId.YEMATATU -> 5600
                    GameId.YEMUTWELVE -> 6000
                    GameId.DRAFT -> 5800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "preview_progress"
    )

    val caption = when (gameId) {
        GameId.TSORO_FOUR_ROW -> when {
            progress < 0.25f -> "1. Scoop pebbles from a pit on your two rows"
            progress < 0.65f -> "2. Sow counter-clockwise along your own loop"
            else -> "3. Empty front pit captures both opposite enemy pits"
        }
        GameId.YEMATATU -> when {
            progress < 0.35f -> "1. Place 3 pieces each on the 7 triangle points"
            progress < 0.70f -> "2. Slide along connected lines or jump straight over"
            else -> "3. Align 3 straight pieces to win the round"
        }
        GameId.YEMUTWELVE -> when {
            progress < 0.38f -> "1. Place stones across 3 concentric squares (24 nodes)"
            progress < 0.72f -> "2. Align 3 in a line to form a mill & capture"
            else -> "3. At 3 stones left, fly to any empty point"
        }
        GameId.DRAFT -> when {
            progress < 0.32f -> "1. Move diagonally across the 32 dark squares"
            progress < 0.68f -> "2. Mandatory jump chains capture enemy discs"
            else -> "3. Reach the back rank to crown a Flying King"
        }
    }

    val aspect = if (compact) 1.35f else 1.25f

    NeumorphicBox(
        isInset = true,
        cornerRadius = if (compact) 16.dp else 22.dp,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Animated board layout and movement guide for ${gameId.title}"
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect),
                contentAlignment = Alignment.Center
            ) {
                when (gameId) {
                    GameId.TSORO_FOUR_ROW -> TsoroFourRowPreviewCanvas(
                        progress = progress,
                        surface = neu.recessedSurface,
                        ink = neu.ink,
                        terracotta = neu.terracotta,
                        emerald = neu.emerald,
                        amber = neu.amberGlow
                    )
                    GameId.YEMATATU -> YematatuPreviewCanvas(
                        progress = progress,
                        lineColor = neu.darkShadow,
                        nodeFill = neu.surface,
                        terracotta = neu.terracotta,
                        emerald = neu.emerald,
                        amber = neu.amberGlow
                    )
                    GameId.YEMUTWELVE -> YemutwelvePreviewCanvas(
                        progress = progress,
                        lineColor = neu.darkShadow,
                        nodeFill = neu.surface,
                        terracotta = neu.terracotta,
                        emerald = neu.emerald,
                        amber = neu.amberGlow
                    )
                    GameId.DRAFT -> DraftPreviewCanvas(
                        progress = progress,
                        lightSquare = if (neu.isDark) Color(0xFF4B463F) else Color(0xFFEBE1D1),
                        darkSquare = if (neu.isDark) Color(0xFF24211D) else Color(0xFF6B4C35),
                        terracotta = neu.terracotta,
                        emerald = neu.emerald,
                        amber = neu.amberGlow
                    )
                }
            }

            if (showCaption) {
                AnimatedContent(
                    targetState = caption,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "preview_caption"
                ) { text ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(neu.surface.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when (gameId) {
                                        GameId.TSORO_FOUR_ROW -> neu.terracotta
                                        GameId.YEMATATU -> neu.emerald
                                        GameId.YEMUTWELVE -> neu.amberGlow
                                        GameId.DRAFT -> neu.terracotta
                                    }
                                )
                        )
                        Text(
                            text = "  $text",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.ink,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TsoroFourRowPreviewCanvas(
    progress: Float,
    surface: Color,
    ink: Color,
    terracotta: Color,
    emerald: Color,
    amber: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cols = 6
        val rows = 4
        val padX = size.width * 0.08f
        val padY = size.height * 0.11f
        val cellW = (size.width - padX * 2f) / cols
        val cellH = (size.height - padY * 2f) / rows
        val radius = min(cellW, cellH) * 0.34f

        fun pitCenter(r: Int, c: Int): Offset =
            Offset(padX + c * cellW + cellW / 2f, padY + r * cellH + cellH / 2f)

        // Subtle wooden board slab
        drawRoundRect(
            color = surface.copy(alpha = 0.55f),
            topLeft = Offset(padX * 0.45f, padY * 0.45f),
            size = Size(size.width - padX * 0.9f, size.height - padY * 0.9f),
            cornerRadius = CornerRadius(18.dp.toPx())
        )

        // Mid divider between players
        val midY = padY + 2f * cellH
        drawLine(
            color = ink.copy(alpha = 0.18f),
            start = Offset(padX, midY),
            end = Offset(size.width - padX, midY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Counter-clockwise sowing loop across player's 2 rows (rows 2 & 3)
        val loop = listOf(
            3 to 1, 3 to 2, 3 to 3, 3 to 4, 2 to 4, 2 to 3
        )
        val sowT = ((progress - 0.1f) / 0.52f).coerceIn(0f, 1f)
        val activeSeg = (sowT * (loop.size - 1))
        val activeIdx = activeSeg.toInt().coerceIn(0, loop.size - 1)

        // Capture phase beam (row 2 col 3 grabs enemy row 1 col 3 & row 0 col 3)
        val capturePhase = ((progress - 0.66f) / 0.28f).coerceIn(0f, 1f)

        // Draw pits & default pebbles
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val center = pitCenter(r, c)
                val isEnemy = r < 2
                val baseRing = if (isEnemy) terracotta.copy(alpha = 0.28f) else emerald.copy(alpha = 0.30f)
                val isTargetEmpty = r == 2 && c == 3
                val isCapturedEnemy = (r == 0 || r == 1) && c == 3 && capturePhase > 0.05f

                drawCircle(
                    color = if (isCapturedEnemy) terracotta.copy(alpha = 0.22f + 0.35f * (1f - capturePhase))
                    else ink.copy(alpha = 0.08f),
                    radius = radius,
                    center = center
                )
                drawCircle(
                    color = if (isTargetEmpty && progress >= 0.58f) amber else baseRing,
                    radius = radius,
                    center = center,
                    style = Stroke(width = if (isTargetEmpty && progress >= 0.58f) 2.5.dp.toPx() else 1.4.dp.toPx())
                )

                // Draw static pebble dots unless empty landing pit or captured
                val hidePebbles = (isTargetEmpty && progress < 0.62f) || (isCapturedEnemy && capturePhase > 0.6f)
                if (!hidePebbles) {
                    val stoneColor = if (isEnemy) terracotta else emerald
                    drawCircle(stoneColor, radius * 0.24f, center + Offset(-radius * 0.26f, 0f))
                    drawCircle(stoneColor.copy(alpha = 0.85f), radius * 0.24f, center + Offset(radius * 0.26f, 0f))
                }
            }
        }

        // Draw path arrow for counter-clockwise sowing
        val path = Path().apply {
            val first = pitCenter(loop.first().first, loop.first().second)
            moveTo(first.x, first.y)
            for (i in 1..activeIdx) {
                val pt = pitCenter(loop[i].first, loop[i].second)
                lineTo(pt.x, pt.y)
            }
        }
        if (progress in 0.1f..0.7f) {
            drawPath(
                path = path,
                color = amber.copy(alpha = 0.8f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            // Moving pebble in flight
            val fromIdx = activeSeg.toInt().coerceIn(0, loop.size - 2)
            val frac = (activeSeg - fromIdx).coerceIn(0f, 1f)
            val a = pitCenter(loop[fromIdx].first, loop[fromIdx].second)
            val b = pitCenter(loop[fromIdx + 1].first, loop[fromIdx + 1].second)
            val arcLift = kotlin.math.sin(frac * Math.PI).toFloat() * cellH * 0.42f
            val pebblePos = Offset(
                a.x + (b.x - a.x) * frac,
                a.y + (b.y - a.y) * frac - arcLift
            )
            drawCircle(color = amber, radius = radius * 0.42f, center = pebblePos)
            drawCircle(color = Color.White.copy(alpha = 0.55f), radius = radius * 0.16f, center = pebblePos + Offset(-radius * 0.12f, -radius * 0.12f))
        }

        // Capture beam animation
        if (capturePhase > 0f) {
            val landing = pitCenter(2, 3)
            val oppOuter = pitCenter(0, 3)
            val oppInner = pitCenter(1, 3)
            val pulseAlpha = (1f - kotlin.math.abs(capturePhase - 0.4f)).coerceIn(0.25f, 1f)
            drawLine(
                color = emerald.copy(alpha = pulseAlpha),
                start = oppOuter,
                end = landing,
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            val flyingY = oppInner.y + (landing.y - oppInner.y) * capturePhase
            drawCircle(color = terracotta, radius = radius * 0.34f, center = Offset(oppInner.x, flyingY))
            drawCircle(color = emerald, radius = radius * 0.46f, center = landing, style = Stroke(width = 2.6.dp.toPx()))
        }
    }
}

@Composable
private fun YematatuPreviewCanvas(
    progress: Float,
    lineColor: Color,
    nodeFill: Color,
    terracotta: Color,
    emerald: Color,
    amber: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val pts = listOf(
            Offset(size.width * 0.50f, size.height * 0.14f), // 0 Apex
            Offset(size.width * 0.30f, size.height * 0.50f), // 1 Mid-Left
            Offset(size.width * 0.50f, size.height * 0.50f), // 2 Mid-Center
            Offset(size.width * 0.70f, size.height * 0.50f), // 3 Mid-Right
            Offset(size.width * 0.12f, size.height * 0.86f), // 4 Base-Left
            Offset(size.width * 0.50f, size.height * 0.86f), // 5 Base-Center
            Offset(size.width * 0.88f, size.height * 0.86f)  // 6 Base-Right
        )
        val edges = listOf(
            0 to 1, 1 to 4, 0 to 2, 2 to 5, 0 to 3, 3 to 6, 1 to 2, 2 to 3, 4 to 5, 5 to 6
        )
        edges.forEach { (a, b) ->
            drawLine(
                color = lineColor.copy(alpha = 0.7f),
                start = pts[a],
                end = pts[b],
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val r = min(size.width, size.height) * 0.085f
        // Animated pieces: Emerald forms winning line [1,2,3] via jump/slide
        val slideT = ((progress - 0.36f) / 0.34f).coerceIn(0f, 1f)
        val easedSlide = FastOutSlowInEasing.transform(slideT)

        val e1Alpha = (progress / 0.12f).coerceIn(0f, 1f)
        val e2Alpha = ((progress - 0.10f) / 0.12f).coerceIn(0f, 1f)
        val e3Alpha = ((progress - 0.20f) / 0.12f).coerceIn(0f, 1f)
        val t1Alpha = ((progress - 0.06f) / 0.12f).coerceIn(0f, 1f)
        val t2Alpha = ((progress - 0.16f) / 0.12f).coerceIn(0f, 1f)

        // Winning line highlight [1, 2, 3]
        if (progress > 0.70f) {
            val winAlpha = ((progress - 0.70f) / 0.15f).coerceIn(0f, 1f)
            drawLine(
                color = amber.copy(alpha = winAlpha),
                start = pts[1],
                end = pts[3],
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        pts.forEach { p ->
            drawCircle(color = nodeFill, radius = r * 0.92f, center = p)
            drawCircle(color = lineColor.copy(alpha = 0.6f), radius = r * 0.92f, center = p, style = Stroke(2.dp.toPx()))
        }

        // Player TWO (terracotta) pieces on 0 and 5
        if (t1Alpha > 0f) drawDisc(pts[0], r * 0.85f * t1Alpha, terracotta)
        if (t2Alpha > 0f) drawDisc(pts[5], r * 0.85f * t2Alpha, terracotta)

        // Player ONE (emerald): placed at 1, 2, and 6 -> slides from 6 to 3!
        if (e1Alpha > 0f) drawDisc(pts[1], r * 0.85f * e1Alpha, emerald)
        if (e2Alpha > 0f) drawDisc(pts[2], r * 0.85f * e2Alpha, emerald)
        if (e3Alpha > 0f) {
            val movingPos = Offset(
                pts[6].x + (pts[3].x - pts[6].x) * easedSlide,
                pts[6].y + (pts[3].y - pts[6].y) * easedSlide
            )
            if (slideT in 0.01f..0.99f) {
                drawCircle(color = emerald.copy(alpha = 0.25f), radius = r * 1.25f, center = movingPos)
            }
            drawDisc(movingPos, r * 0.85f * e3Alpha, emerald)
        }
    }
}

@Composable
private fun YemutwelvePreviewCanvas(
    progress: Float,
    lineColor: Color,
    nodeFill: Color,
    terracotta: Color,
    emerald: Color,
    amber: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val side = min(size.width, size.height) * 0.84f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val scales = listOf(0f, 0.16f, 0.32f)

        // 3 concentric squares
        scales.forEach { s ->
            val l = left + side * s
            val t = top + side * s
            val w = side * (1f - 2f * s)
            drawRect(
                color = lineColor.copy(alpha = 0.72f),
                topLeft = Offset(l, t),
                size = Size(w, w),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // Spokes (orthogonal + corner diagonals)
        val midX = left + side / 2f
        val midY = top + side / 2f
        val inner = side * 0.32f
        val spokes = listOf(
            Offset(midX, top) to Offset(midX, top + inner),
            Offset(midX, top + side - inner) to Offset(midX, top + side),
            Offset(left, midY) to Offset(left + inner, midY),
            Offset(left + side - inner, midY) to Offset(left + side, midY),
            // Diagonals
            Offset(left, top) to Offset(left + inner, top + inner),
            Offset(left + side, top) to Offset(left + side - inner, top + inner),
            Offset(left, top + side) to Offset(left + inner, top + side - inner),
            Offset(left + side, top + side) to Offset(left + side - inner, top + side - inner)
        )
        spokes.forEach { (a, b) ->
            drawLine(color = lineColor.copy(alpha = 0.55f), start = a, end = b, strokeWidth = 1.6.dp.toPx())
        }

        val r = side * 0.048f
        // Key demo nodes: outer top mill (0, 1, 2) + flying move
        val m0 = Offset(left, top)
        val m1 = Offset(midX, top)
        val m2 = Offset(left + side, top)
        val oppNode = Offset(left + side, top + side)
        val flyFrom = Offset(left + inner, top + inner)
        val flyTo = Offset(left + side - inner, top + side - inner)

        // Mill highlight line
        val millAlpha = ((progress - 0.36f) / 0.14f).coerceIn(0f, 1f)
        if (millAlpha > 0f && progress < 0.72f) {
            drawLine(
                color = amber.copy(alpha = millAlpha),
                start = m0,
                end = m2,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Draw 24 tiny nodes
        scales.forEach { s ->
            val l = left + side * s
            val t = top + side * s
            val w = side * (1f - 2f * s)
            val pts = listOf(
                Offset(l, t), Offset(l + w / 2f, t), Offset(l + w, t),
                Offset(l + w, t + w / 2f), Offset(l + w, t + w),
                Offset(l + w / 2f, t + w), Offset(l, t + w), Offset(l, t + w / 2f)
            )
            pts.forEach { p ->
                drawCircle(nodeFill, r * 0.8f, p)
                drawCircle(lineColor.copy(alpha = 0.65f), r * 0.8f, p, style = Stroke(1.3.dp.toPx()))
            }
        }

        // Demo stones
        drawDisc(m0, r * 1.1f, emerald)
        drawDisc(m1, r * 1.1f, emerald)
        val thirdAlpha = ((progress - 0.14f) / 0.16f).coerceIn(0f, 1f)
        if (thirdAlpha > 0f) drawDisc(m2, r * 1.1f * thirdAlpha, emerald)

        // Enemy stone gets captured after mill forms
        val capFade = (1f - ((progress - 0.50f) / 0.18f).coerceIn(0f, 1f))
        if (capFade > 0.05f) {
            drawDisc(oppNode, r * 1.1f * capFade, terracotta)
            if (progress in 0.42f..0.68f) {
                drawCircle(terracotta, r * 1.55f, oppNode, style = Stroke(2.dp.toPx()))
            }
        }

        // Flying animation at 3 stones
        val flyT = ((progress - 0.72f) / 0.24f).coerceIn(0f, 1f)
        if (flyT > 0f) {
            val eased = FastOutSlowInEasing.transform(flyT)
            val lift = kotlin.math.sin(eased * Math.PI).toFloat() * side * 0.16f
            val pos = Offset(
                flyFrom.x + (flyTo.x - flyFrom.x) * eased,
                flyFrom.y + (flyTo.y - flyFrom.y) * eased - lift
            )
            drawLine(
                color = emerald.copy(alpha = 0.45f),
                start = flyFrom,
                end = flyTo,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawDisc(pos, r * 1.25f, emerald)
        } else {
            drawDisc(flyFrom, r * 1.0f, emerald.copy(alpha = 0.75f))
        }
        drawDisc(Offset(left, top + side), r * 1.0f, terracotta)
    }
}

@Composable
private fun DraftPreviewCanvas(
    progress: Float,
    lightSquare: Color,
    darkSquare: Color,
    terracotta: Color,
    emerald: Color,
    amber: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cols = 6
        val rows = 5
        val sq = min(size.width / cols, size.height / rows) * 0.92f
        val startX = (size.width - sq * cols) / 2f
        val startY = (size.height - sq * rows) / 2f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val isDark = (r + c) % 2 == 1
                drawRect(
                    color = if (isDark) darkSquare else lightSquare,
                    topLeft = Offset(startX + c * sq, startY + r * sq),
                    size = Size(sq, sq)
                )
            }
        }
        drawRect(
            color = darkSquare.copy(alpha = 0.85f),
            topLeft = Offset(startX, startY),
            size = Size(sq * cols, sq * rows),
            style = Stroke(width = 2.dp.toPx())
        )

        fun center(r: Int, c: Int) = Offset(startX + (c + 0.5f) * sq, startY + (r + 0.5f) * sq)
        val discR = sq * 0.34f

        // Enemy pieces waiting to be jumped
        val enemy1 = center(3, 2)
        val enemy2 = center(1, 4)
        val jumped1 = progress > 0.44f
        val jumped2 = progress > 0.62f

        if (!jumped1) drawDisc(enemy1, discR, terracotta)
        if (!jumped2) drawDisc(enemy2, discR, terracotta)
        drawDisc(center(1, 0), discR, terracotta)

        // Hero emerald piece path: (4,1) -> jump (3,2) to (2,3) -> jump (1,4) to (0,5) and crown!
        val p0 = center(4, 1)
        val p1 = center(2, 3)
        val p2 = center(0, 5)
        val t1 = ((progress - 0.14f) / 0.28f).coerceIn(0f, 1f)
        val t2 = ((progress - 0.46f) / 0.24f).coerceIn(0f, 1f)

        val heroPos = when {
            progress < 0.44f -> {
                val e = FastOutSlowInEasing.transform(t1)
                Offset(p0.x + (p1.x - p0.x) * e, p0.y + (p1.y - p0.y) * e)
            }
            else -> {
                val e = FastOutSlowInEasing.transform(t2)
                Offset(p1.x + (p2.x - p1.x) * e, p1.y + (p2.y - p1.y) * e)
            }
        }

        // Subtle landing highlight rings
        if (progress in 0.10f..0.44f) drawCircle(amber.copy(alpha = 0.7f), discR * 1.15f, p1, style = Stroke(2.dp.toPx()))
        if (progress in 0.44f..0.72f) drawCircle(amber.copy(alpha = 0.7f), discR * 1.15f, p2, style = Stroke(2.dp.toPx()))

        drawDisc(heroPos, discR * 1.05f, emerald)

        // Crown ring when reaching back rank (row 0)
        if (progress >= 0.68f) {
            drawCircle(color = amber, radius = discR * 0.68f, center = heroPos, style = Stroke(2.6.dp.toPx()))
            drawCircle(color = amber, radius = discR * 0.24f, center = heroPos)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDisc(
    center: Offset,
    radius: Float,
    color: Color
) {
    drawCircle(color = Color.Black.copy(alpha = 0.22f), radius = radius, center = center + Offset(0f, 2.dp.toPx()))
    drawCircle(color = color, radius = radius, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.28f), radius = radius * 0.42f, center = center + Offset(-radius * 0.22f, -radius * 0.22f))
}
