package com.example.core.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.models.GameId
import com.example.ui.theme.LocalNeumorphicColors

enum class StickerKind {
    TSORO_PIT,
    DRAFT_CROWN,
    YEMATATU_TRIANGLE,
    YEMUTWELVE_MILL,
    VICTORY_TROPHY,
    STREAK_FLAME,
    SHIELD_RETRY,
    DRAW_BALANCE,
    MULTIPLAYER_GLOBE;

    companion object {
        fun forGame(gameId: GameId): StickerKind = when (gameId) {
            GameId.TSORO_FOUR_ROW -> TSORO_PIT
            GameId.DRAFT -> DRAFT_CROWN
            GameId.YEMATATU -> YEMATATU_TRIANGLE
            GameId.YEMUTWELVE -> YEMUTWELVE_MILL
        }
    }
}

/**
 * Official 4-color Google "G" vector logo for Sign in with Google buttons.
 */
@Composable
fun GoogleGLogo(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Google" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.21f
        val pad = stroke * 0.54f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)
        val tl = Offset(pad, pad)

        // Blue arc (right & bottom-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -14f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 134f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 224f,
            sweepAngle = 94f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar
        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(w * 0.50f, h * 0.50f - stroke * 0.48f),
            size = Size(w * 0.45f, stroke * 0.96f)
        )
    }
}

/**
 * Handcrafted Tsoro brand crest medallion:
 * Smoked mukwa wood disc, antique gold bevel ring, Great Zimbabwe chevron motif,
 * and 4 carved soapstone pebbles.
 */
@Composable
fun TsoroCrestLogo(
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Tsoro emblem" }
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f

        // Soft ambient drop shadow
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = r * 0.96f,
            center = Offset(c.x, c.y + r * 0.06f)
        )
        // Outer antique gold rim
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFFF3D48E), Color(0xFFB38228), Color(0xFF7B5416)),
                start = Offset(c.x - r, c.y - r),
                end = Offset(c.x + r, c.y + r)
            ),
            radius = r * 0.95f,
            center = c
        )
        // Inner carved mukwa disc
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF5A3720), Color(0xFF2D190C), Color(0xFF1A0E07)),
                center = Offset(c.x - r * 0.18f, c.y - r * 0.22f),
                radius = r * 1.1f
            ),
            radius = r * 0.82f,
            center = c
        )
        // Subtle Great Zimbabwe chevron ring
        val chevY = c.y + r * 0.34f
        val chevron = Path().apply {
            moveTo(c.x - r * 0.56f, chevY)
            lineTo(c.x - r * 0.37f, chevY - r * 0.14f)
            lineTo(c.x - r * 0.18f, chevY)
            lineTo(c.x, chevY - r * 0.14f)
            lineTo(c.x + r * 0.18f, chevY)
            lineTo(c.x + r * 0.37f, chevY - r * 0.14f)
            lineTo(c.x + r * 0.56f, chevY)
        }
        drawPath(
            path = chevron,
            color = Color(0xFFE9B44C).copy(alpha = 0.78f),
            style = Stroke(width = r * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Carved bowl recess
        drawCircle(
            color = Color(0xFF140B06),
            radius = r * 0.44f,
            center = Offset(c.x, c.y - r * 0.08f)
        )
        drawCircle(
            color = Color(0xFFD4A64A).copy(alpha = 0.32f),
            radius = r * 0.44f,
            center = Offset(c.x, c.y - r * 0.08f),
            style = Stroke(width = r * 0.03f)
        )
        // 4 gleaming river stones inside bowl
        val stonePositions = listOf(
            Offset(c.x - r * 0.16f, c.y - r * 0.20f) to Color(0xFFD96B3A),
            Offset(c.x + r * 0.16f, c.y - r * 0.20f) to Color(0xFF4CA973),
            Offset(c.x - r * 0.16f, c.y + r * 0.06f) to Color(0xFFE9B44C),
            Offset(c.x + r * 0.16f, c.y + r * 0.06f) to Color(0xFFE6DCCB)
        )
        stonePositions.forEach { (pos, col) ->
            drawCircle(color = Color.Black.copy(alpha = 0.4f), radius = r * 0.14f, center = Offset(pos.x, pos.y + r * 0.03f))
            drawCircle(color = col, radius = r * 0.14f, center = pos)
            drawCircle(
                color = Color.White.copy(alpha = 0.52f),
                radius = r * 0.048f,
                center = Offset(pos.x - r * 0.045f, pos.y - r * 0.045f)
            )
        }
        // Subtle specular top sheen
        drawArc(
            color = Color.White.copy(alpha = 0.24f),
            startAngle = 208f,
            sweepAngle = 124f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.80f, c.y - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(width = r * 0.04f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Die-cut handcrafted heritage sticker badge with physical rim, drop shadow,
 * glossy sheen, and bespoke vector artwork.
 */
@Composable
fun TsoroStickerBadge(
    kind: StickerKind,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tiltDegrees: Float = 0f,
    accentOverride: Color? = null
) {
    val neu = LocalNeumorphicColors.current
    val stickerRim = if (neu.isDark) Color(0xFFF3E9D8) else Color(0xFFFFFCF5)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = tiltDegrees }
    ) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2f, h / 2f)
        val r = this.size.minDimension / 2f

        // Contact drop shadow
        drawCircle(
            color = Color.Black.copy(alpha = if (neu.isDark) 0.42f else 0.22f),
            radius = r * 0.94f,
            center = Offset(c.x, c.y + r * 0.07f)
        )
        // Die-cut outer sticker border
        drawCircle(color = stickerRim, radius = r * 0.94f, center = c)

        val bgTop = accentOverride ?: when (kind) {
            StickerKind.TSORO_PIT -> Color(0xFF6B3C22)
            StickerKind.DRAFT_CROWN -> Color(0xFF285F3F)
            StickerKind.YEMATATU_TRIANGLE -> Color(0xFF2C5B44)
            StickerKind.YEMUTWELVE_MILL -> Color(0xFF8C6220)
            StickerKind.VICTORY_TROPHY -> Color(0xFFD4A64A)
            StickerKind.STREAK_FLAME -> Color(0xFFD96B3A)
            StickerKind.SHIELD_RETRY -> Color(0xFF8F3D24)
            StickerKind.DRAW_BALANCE -> Color(0xFF9C7222)
            StickerKind.MULTIPLAYER_GLOBE -> Color(0xFF2E6B52)
        }
        val bgBot = bgTop.copy(red = (bgTop.red * 0.62f), green = (bgTop.green * 0.62f), blue = (bgTop.blue * 0.62f))

        drawCircle(
            brush = Brush.verticalGradient(listOf(bgTop, bgBot)),
            radius = r * 0.80f,
            center = c
        )

        when (kind) {
            StickerKind.TSORO_PIT -> drawTsoroPitArt(c, r)
            StickerKind.DRAFT_CROWN -> drawDraftCrownArt(c, r)
            StickerKind.YEMATATU_TRIANGLE -> drawYematatuArt(c, r)
            StickerKind.YEMUTWELVE_MILL -> drawYemutwelveArt(c, r)
            StickerKind.VICTORY_TROPHY -> drawTrophyArt(c, r)
            StickerKind.STREAK_FLAME -> drawFlameArt(c, r)
            StickerKind.SHIELD_RETRY -> drawShieldArt(c, r)
            StickerKind.DRAW_BALANCE -> drawBalanceArt(c, r)
            StickerKind.MULTIPLAYER_GLOBE -> drawGlobeArt(c, r)
        }

        // Die-cut glossy sticker highlight arc
        drawArc(
            color = Color.White.copy(alpha = 0.28f),
            startAngle = 212f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.72f, c.y - r * 0.72f),
            size = Size(r * 1.44f, r * 1.44f),
            style = Stroke(width = r * 0.08f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawTsoroPitArt(c: Offset, r: Float) {
    drawCircle(color = Color(0xFF261309), radius = r * 0.46f, center = c)
    listOf(
        Offset(-0.17f, -0.15f) to Color(0xFFE9B44C),
        Offset(0.17f, -0.15f) to Color(0xFFEFE6D6),
        Offset(-0.17f, 0.16f) to Color(0xFFD96B3A),
        Offset(0.17f, 0.16f) to Color(0xFF4FB076)
    ).forEach { (off, col) ->
        drawCircle(color = col, radius = r * 0.15f, center = Offset(c.x + off.x * r, c.y + off.y * r))
        drawCircle(color = Color.White.copy(alpha = 0.45f), radius = r * 0.05f, center = Offset(c.x + (off.x - 0.05f) * r, c.y + (off.y - 0.05f) * r))
    }
}

private fun DrawScope.drawDraftCrownArt(c: Offset, r: Float) {
    val crown = Path().apply {
        moveTo(c.x - r * 0.40f, c.y + r * 0.24f)
        lineTo(c.x - r * 0.44f, c.y - r * 0.18f)
        lineTo(c.x - r * 0.16f, c.y + r * 0.02f)
        lineTo(c.x, c.y - r * 0.34f)
        lineTo(c.x + r * 0.16f, c.y + r * 0.02f)
        lineTo(c.x + r * 0.44f, c.y - r * 0.18f)
        lineTo(c.x + r * 0.40f, c.y + r * 0.24f)
        close()
    }
    drawPath(crown, color = Color(0xFFF6D67E))
    drawPath(crown, color = Color(0xFF7D5815), style = Stroke(width = r * 0.04f, join = StrokeJoin.Round))
    drawRoundRect(
        color = Color(0xFFE9B44C),
        topLeft = Offset(c.x - r * 0.40f, c.y + r * 0.24f),
        size = Size(r * 0.80f, r * 0.11f),
        cornerRadius = CornerRadius(r * 0.05f, r * 0.05f)
    )
}

private fun DrawScope.drawYematatuArt(c: Offset, r: Float) {
    val top = Offset(c.x, c.y - r * 0.40f)
    val bl = Offset(c.x - r * 0.42f, c.y + r * 0.28f)
    val br = Offset(c.x + r * 0.42f, c.y + r * 0.28f)
    val tri = Path().apply {
        moveTo(top.x, top.y); lineTo(bl.x, bl.y); lineTo(br.x, br.y); close()
    }
    drawPath(tri, color = Color(0xFFE9C98E), style = Stroke(width = r * 0.08f, join = StrokeJoin.Round))
    drawLine(Color(0xFFE9C98E), top, Offset(c.x, br.y), strokeWidth = r * 0.05f)
    listOf(
        top to Color(0xFFE67D4F),
        bl to Color(0xFF75D69C),
        br to Color(0xFFE67D4F),
        Offset(c.x, c.y + r * 0.04f) to Color(0xFF75D69C)
    ).forEach { (pt, col) ->
        drawCircle(col, radius = r * 0.11f, center = pt)
    }
}

private fun DrawScope.drawYemutwelveArt(c: Offset, r: Float) {
    val gold = Color(0xFFF3D48E)
    drawRect(gold, Offset(c.x - r * 0.40f, c.y - r * 0.40f), Size(r * 0.80f, r * 0.80f), style = Stroke(r * 0.06f))
    drawRect(gold.copy(alpha = 0.88f), Offset(c.x - r * 0.22f, c.y - r * 0.22f), Size(r * 0.44f, r * 0.44f), style = Stroke(r * 0.05f))
    drawLine(gold, Offset(c.x, c.y - r * 0.40f), Offset(c.x, c.y - r * 0.22f), strokeWidth = r * 0.05f)
    drawLine(gold, Offset(c.x, c.y + r * 0.22f), Offset(c.x, c.y + r * 0.40f), strokeWidth = r * 0.05f)
    drawLine(gold, Offset(c.x - r * 0.40f, c.y), Offset(c.x - r * 0.22f, c.y), strokeWidth = r * 0.05f)
    drawLine(gold, Offset(c.x + r * 0.22f, c.y), Offset(c.x + r * 0.40f, c.y), strokeWidth = r * 0.05f)
    drawCircle(Color(0xFF4FB076), radius = r * 0.09f, center = Offset(c.x - r * 0.40f, c.y - r * 0.40f))
    drawCircle(Color(0xFFE67D4F), radius = r * 0.09f, center = Offset(c.x + r * 0.40f, c.y + r * 0.40f))
}

private fun DrawScope.drawTrophyArt(c: Offset, r: Float) {
    val cream = Color(0xFFFFF8E7)
    val cup = Path().apply {
        moveTo(c.x - r * 0.34f, c.y - r * 0.34f)
        lineTo(c.x + r * 0.34f, c.y - r * 0.34f)
        quadraticTo(c.x + r * 0.30f, c.y + r * 0.14f, c.x, c.y + r * 0.14f)
        quadraticTo(c.x - r * 0.30f, c.y + r * 0.14f, c.x - r * 0.34f, c.y - r * 0.34f)
        close()
    }
    drawPath(cup, color = cream)
    drawRect(cream, Offset(c.x - r * 0.07f, c.y + r * 0.12f), Size(r * 0.14f, r * 0.20f))
    drawRoundRect(
        cream,
        Offset(c.x - r * 0.26f, c.y + r * 0.28f),
        Size(r * 0.52f, r * 0.12f),
        CornerRadius(r * 0.06f, r * 0.06f)
    )
    drawArc(cream, 90f, 180f, false, Offset(c.x - r * 0.50f, c.y - r * 0.26f), Size(r * 0.28f, r * 0.28f), style = Stroke(r * 0.07f))
    drawArc(cream, -90f, 180f, false, Offset(c.x + r * 0.22f, c.y - r * 0.26f), Size(r * 0.28f, r * 0.28f), style = Stroke(r * 0.07f))
}

private fun DrawScope.drawFlameArt(c: Offset, r: Float) {
    val outer = Path().apply {
        moveTo(c.x, c.y - r * 0.46f)
        quadraticTo(c.x + r * 0.42f, c.y - r * 0.04f, c.x + r * 0.28f, c.y + r * 0.28f)
        quadraticTo(c.x, c.y + r * 0.50f, c.x - r * 0.28f, c.y + r * 0.28f)
        quadraticTo(c.x - r * 0.42f, c.y - r * 0.04f, c.x, c.y - r * 0.46f)
        close()
    }
    drawPath(outer, color = Color(0xFFFFD464))
    val inner = Path().apply {
        moveTo(c.x, c.y - r * 0.14f)
        quadraticTo(c.x + r * 0.20f, c.y + r * 0.08f, c.x + r * 0.13f, c.y + r * 0.28f)
        quadraticTo(c.x, c.y + r * 0.40f, c.x - r * 0.13f, c.y + r * 0.28f)
        quadraticTo(c.x - r * 0.20f, c.y + r * 0.08f, c.x, c.y - r * 0.14f)
        close()
    }
    drawPath(inner, color = Color(0xFFFFF6DC))
}

private fun DrawScope.drawShieldArt(c: Offset, r: Float) {
    val shield = Path().apply {
        moveTo(c.x, c.y - r * 0.42f)
        lineTo(c.x + r * 0.36f, c.y - r * 0.26f)
        quadraticTo(c.x + r * 0.36f, c.y + r * 0.22f, c.x, c.y + r * 0.44f)
        quadraticTo(c.x - r * 0.36f, c.y + r * 0.22f, c.x - r * 0.36f, c.y - r * 0.26f)
        close()
    }
    drawPath(shield, color = Color(0xFFFFF3E0))
    drawLine(Color(0xFFB84E24), Offset(c.x - r * 0.18f, c.y), Offset(c.x + r * 0.18f, c.y), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
    drawLine(Color(0xFFB84E24), Offset(c.x, c.y - r * 0.18f), Offset(c.x, c.y + r * 0.18f), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBalanceArt(c: Offset, r: Float) {
    val cream = Color(0xFFFFF7E1)
    drawLine(cream, Offset(c.x, c.y - r * 0.34f), Offset(c.x, c.y + r * 0.30f), strokeWidth = r * 0.08f, cap = StrokeCap.Round)
    drawLine(cream, Offset(c.x - r * 0.38f, c.y - r * 0.14f), Offset(c.x + r * 0.38f, c.y - r * 0.14f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
    drawLine(cream, Offset(c.x - r * 0.22f, c.y + r * 0.32f), Offset(c.x + r * 0.22f, c.y + r * 0.32f), strokeWidth = r * 0.08f, cap = StrokeCap.Round)
    drawCircle(cream, radius = r * 0.12f, center = Offset(c.x - r * 0.36f, c.y + r * 0.06f))
    drawCircle(cream, radius = r * 0.12f, center = Offset(c.x + r * 0.36f, c.y + r * 0.06f))
}

private fun DrawScope.drawGlobeArt(c: Offset, r: Float) {
    val cream = Color(0xFFF6F2E9)
    drawCircle(cream, radius = r * 0.40f, center = c, style = Stroke(width = r * 0.07f))
    drawOval(cream, topLeft = Offset(c.x - r * 0.18f, c.y - r * 0.40f), size = Size(r * 0.36f, r * 0.80f), style = Stroke(width = r * 0.05f))
    drawLine(cream, Offset(c.x - r * 0.38f, c.y), Offset(c.x + r * 0.38f, c.y), strokeWidth = r * 0.05f)
}

/**
 * Animated circular donut gauge showing exact Win/Draw/Loss proportions for Stats.
 */
@Composable
fun WinRateDonutGauge(
    won: Int,
    lost: Int,
    drawn: Int,
    winRateLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 94.dp
) {
    val neu = LocalNeumorphicColors.current
    val total = (won + lost + drawn).coerceAtLeast(0)
    val winFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else won.toFloat() / total,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "donut_win"
    )
    val drawFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else drawn.toFloat() / total,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "donut_draw"
    )
    val lossFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else lost.toFloat() / total,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "donut_loss"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.14f
            val pad = stroke * 0.6f
            val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val tl = Offset(pad, pad)

            // Recessed track
            drawArc(
                color = neu.recessedSurface,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = tl,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (total > 0) {
                var start = -90f
                val gap = if (listOf(won, drawn, lost).count { it > 0 } > 1) 5f else 0f
                if (winFrac > 0f) {
                    val sweep = (winFrac * 360f - gap).coerceAtLeast(2f)
                    drawArc(neu.emerald, start, sweep, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    start += winFrac * 360f
                }
                if (drawFrac > 0f) {
                    val sweep = (drawFrac * 360f - gap).coerceAtLeast(2f)
                    drawArc(neu.amberGlow, start, sweep, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    start += drawFrac * 360f
                }
                if (lossFrac > 0f) {
                    val sweep = (lossFrac * 360f - gap).coerceAtLeast(2f)
                    drawArc(neu.terracotta, start, sweep, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = winRateLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (total == 0) neu.mutedInk else neu.ink
            )
            Text(
                text = "WIN",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = neu.mutedInk
            )
        }
    }
}

/**
 * Animated segmented horizontal bar visualizing Win / Draw / Loss share.
 */
@Composable
fun OutcomeProportionalBar(
    won: Int,
    drawn: Int,
    lost: Int,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val neu = LocalNeumorphicColors.current
    val total = (won + drawn + lost)
    if (total <= 0) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .backgroundColor(neu.recessedSurface)
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .backgroundColor(neu.recessedSurface),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (won > 0) {
            Box(
                modifier = Modifier
                    .weight(won.toFloat())
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .backgroundColor(neu.emerald)
            )
        }
        if (drawn > 0) {
            Box(
                modifier = Modifier
                    .weight(drawn.toFloat())
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .backgroundColor(neu.amberGlow)
            )
        }
        if (lost > 0) {
            Box(
                modifier = Modifier
                    .weight(lost.toFloat())
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .backgroundColor(neu.terracotta)
            )
        }
    }
}

private fun Modifier.backgroundColor(color: Color): Modifier = this.background(color)

/**
 * Subtle Zimbabwean chevron divider accent line.
 */
@Composable
fun HeritageChevronDivider(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val midY = size.height / 2f
        val step = 12.dp.toPx()
        val amp = 3.dp.toPx()
        val p = Path().apply {
            var x = 0f
            var up = true
            moveTo(0f, midY)
            while (x < size.width) {
                x = (x + step).coerceAtMost(size.width)
                lineTo(x, if (up) midY - amp else midY + amp)
                up = !up
            }
        }
        drawPath(
            path = p,
            color = color,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
