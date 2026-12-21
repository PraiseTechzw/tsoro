package com.example.core.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeumorphicColors

/**
 * Full-bleed photographic arena backdrop (sunlit rippled Zimbabwean sand or oak plank table)
 * matching the Hub card thumbnails while maintaining crisp legibility in Light & Dark Stone modes.
 */
@Composable
fun ArenaBackdrop(
    @DrawableRes drawableRes: Int,
    modifier: Modifier = Modifier,
    darkScrimAlpha: Float = 0.56f,
    lightScrimAlpha: Float = 0.14f,
    content: @Composable BoxScope.() -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Soft natural vignette + theme-aware contrast veil
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (neu.isDark) {
                            listOf(
                                Color(0xFF140D08).copy(alpha = darkScrimAlpha + 0.12f),
                                Color(0xFF1A110B).copy(alpha = darkScrimAlpha),
                                Color(0xFF120B07).copy(alpha = darkScrimAlpha + 0.16f)
                            )
                        } else {
                            listOf(
                                Color(0xFFF7EBD6).copy(alpha = lightScrimAlpha + 0.08f),
                                Color.Transparent,
                                Color(0xFF3E2614).copy(alpha = lightScrimAlpha + 0.06f)
                            )
                        }
                    )
                )
        )
        content()
    }
}

/**
 * Photographic carved hardwood board slab matching the Hub thumbnails:
 * real wood-grain texture, chamfered outer rim, brass trim/corner pins, and
 * optional hand-carved African geometric chevron/diamond relief border.
 */
@Composable
fun CarvedWoodBoardFrame(
    @DrawableRes woodTextureRes: Int,
    modifier: Modifier = Modifier,
    showAfricanReliefBorder: Boolean = false,
    framePadding: Dp = 14.dp,
    cornerRadius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val innerShape = RoundedCornerShape((cornerRadius - 6.dp).coerceAtLeast(10.dp))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color(0xFF1C0E05),
                spotColor = Color(0xFF1C0E05)
            )
            .clip(shape)
    ) {
        // Real hardwood grain slab background
        Image(
            painter = painterResource(id = woodTextureRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )

        // Subtle beveled top-left warm sunlight & bottom-right edge thickness shading
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFFE6BC).copy(alpha = 0.12f),
                            Color.Transparent,
                            Color(0xFF0E0602).copy(alpha = 0.34f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 1100f)
                    )
                )
        )

        // Carved border relief & antique brass corner pins
        Canvas(modifier = Modifier.matchParentSize()) {
            val outerStroke = 2.dp.toPx()
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFE0A3).copy(alpha = 0.38f),
                        Color(0xFF3A1E0C).copy(alpha = 0.60f)
                    )
                ),
                topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
                size = Size(size.width - outerStroke, size.height - outerStroke),
                cornerRadius = CornerRadius(cornerRadius.toPx()),
                style = Stroke(width = outerStroke)
            )

            if (showAfricanReliefBorder) {
                drawAfricanGeometricBorder(
                    insetPx = 10.dp.toPx(),
                    bandPx = (framePadding - 4.dp).toPx().coerceAtLeast(10.dp.toPx()),
                    cornerPx = cornerRadius.toPx()
                )
            } else {
                val trimInset = 5.dp.toPx()
                drawRoundRect(
                    color = Color(0xFFD9A648).copy(alpha = 0.56f),
                    topLeft = Offset(trimInset, trimInset),
                    size = Size(size.width - trimInset * 2f, size.height - trimInset * 2f),
                    cornerRadius = CornerRadius((cornerRadius - 4.dp).toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Antique brass rivets at corners
            val pinInset = 8.dp.toPx()
            val pinR = 2.5.dp.toPx()
            listOf(
                Offset(pinInset, pinInset),
                Offset(size.width - pinInset, pinInset),
                Offset(pinInset, size.height - pinInset),
                Offset(size.width - pinInset, size.height - pinInset)
            ).forEach { pt ->
                drawCircle(Color.Black.copy(alpha = 0.55f), pinR * 1.25f, pt + Offset(0.8f, 1f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFFE8A6), Color(0xFFB57C19), Color(0xFF5D3A08)),
                        center = pt - Offset(pinR * 0.35f, pinR * 0.35f),
                        radius = pinR * 1.5f
                    ),
                    radius = pinR,
                    center = pt
                )
            }
        }

        // Inner playing surface container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(framePadding)
                .clip(innerShape)
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFF1A0D05).copy(alpha = 0.72f),
                            Color(0xFFE9B44C).copy(alpha = 0.38f)
                        )
                    ),
                    shape = innerShape
                ),
            content = content
        )
    }
}

private fun DrawScope.drawAfricanGeometricBorder(
    insetPx: Float,
    bandPx: Float,
    cornerPx: Float
) {
    val carveDark = Color(0xFF160903).copy(alpha = 0.62f)
    val carveHi = Color(0xFFFFDC9E).copy(alpha = 0.20f)
    val halfBand = bandPx * 0.44f

    // Framing carved channel lines
    val outer = insetPx - halfBand * 0.45f
    drawRoundRect(
        color = carveDark,
        topLeft = Offset(outer, outer),
        size = Size(size.width - outer * 2f, size.height - outer * 2f),
        cornerRadius = CornerRadius((cornerPx - outer * 0.5f).coerceAtLeast(6f)),
        style = Stroke(width = 1.4.dp.toPx())
    )
    drawRoundRect(
        color = carveHi,
        topLeft = Offset(outer + 1.dp.toPx(), outer + 1.dp.toPx()),
        size = Size(size.width - (outer + 1.dp.toPx()) * 2f, size.height - (outer + 1.dp.toPx()) * 2f),
        cornerRadius = CornerRadius((cornerPx - outer * 0.5f).coerceAtLeast(6f)),
        style = Stroke(width = 0.8.dp.toPx())
    )

    val step = 14.dp.toPx()
    val margin = 22.dp.toPx()

    // Top & Bottom repeating chevron diamonds
    val hCount = ((size.width - margin * 2f) / step).toInt().coerceAtLeast(4)
    val hStep = (size.width - margin * 2f) / hCount
    for (i in 0 until hCount) {
        val cx = margin + (i + 0.5f) * hStep
        listOf(insetPx, size.height - insetPx).forEach { cy ->
            val diamond = Path().apply {
                moveTo(cx, cy - halfBand * 0.62f)
                lineTo(cx + hStep * 0.36f, cy)
                lineTo(cx, cy + halfBand * 0.62f)
                lineTo(cx - hStep * 0.36f, cy)
                close()
            }
            drawPath(diamond, carveDark, style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))
            drawCircle(carveHi, 1.3.dp.toPx(), Offset(cx, cy))
        }
    }

    // Left & Right repeating chevron diamonds
    val vCount = ((size.height - margin * 2f) / step).toInt().coerceAtLeast(4)
    val vStep = (size.height - margin * 2f) / vCount
    for (i in 0 until vCount) {
        val cy = margin + (i + 0.5f) * vStep
        listOf(insetPx, size.width - insetPx).forEach { cx ->
            val diamond = Path().apply {
                moveTo(cx - halfBand * 0.62f, cy)
                lineTo(cx, cy - vStep * 0.36f)
                lineTo(cx + halfBand * 0.62f, cy)
                lineTo(cx, cy + vStep * 0.36f)
                close()
            }
            drawPath(diamond, carveDark, style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))
            drawCircle(carveHi, 1.3.dp.toPx(), Offset(cx, cy))
        }
    }
}

/**
 * Tumbled natural gemstone game piece matching the Yematatu & Yemutwelve thumbnails:
 * banded emerald malachite jade (Player 1) vs warm terracotta agate clay (Player 2).
 */
@Composable
fun CarvedNaturalStonePiece(
    isEmerald: Boolean,
    isSelected: Boolean = false,
    elevatedScale: Float = 1f,
    size: Dp = 34.dp,
    seed: Int = 0,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val animScale by animateFloatAsState(
        targetValue = (if (isSelected) 1.15f else 1f) * elevatedScale,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
        label = "stone_piece_scale"
    )

    val highlight = if (isEmerald) Color(0xFF69C58D) else Color(0xFFF0966B)
    val mid = if (isEmerald) Color(0xFF1F7A4D) else Color(0xFFC55429)
    val deep = if (isEmerald) Color(0xFF0A3A23) else Color(0xFF68230D)
    val bandColor = if (isEmerald) Color(0xFF9DF0C1) else Color(0xFFFFD1A8)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
                rotationZ = ((seed * 29) % 24 - 12).toFloat()
            }
    ) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        if (isSelected) {
            drawCircle(
                color = neu.amberGlow.copy(alpha = 0.38f),
                radius = r * 1.16f,
                center = center
            )
            drawCircle(
                color = neu.amberGlow,
                radius = r * 1.01f,
                center = center,
                style = Stroke(width = r * 0.14f)
            )
        }

        val bodyRx = r * 0.90f
        val bodyRy = r * 0.84f
        val lift = if (isSelected || elevatedScale > 1.04f) r * 0.22f else r * 0.11f

        // Grounded two-layer contact shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.30f),
            topLeft = Offset(center.x - bodyRx * 0.94f + lift * 0.36f, center.y - bodyRy * 0.68f + lift * 1.1f),
            size = Size(bodyRx * 1.94f, bodyRy * 1.72f)
        )
        drawOval(
            color = Color.Black.copy(alpha = 0.42f),
            topLeft = Offset(center.x - bodyRx * 0.88f + lift * 0.18f, center.y - bodyRy * 0.78f + lift * 0.56f),
            size = Size(bodyRx * 1.78f, bodyRy * 1.56f)
        )

        // Domed tumbled stone body
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(highlight, mid, deep),
                center = Offset(center.x - bodyRx * 0.30f, center.y - bodyRy * 0.34f),
                radius = bodyRx * 1.62f
            ),
            topLeft = Offset(center.x - bodyRx, center.y - bodyRy),
            size = Size(bodyRx * 2f, bodyRy * 2f)
        )

        // Malachite mineral banding / clay striation
        drawArc(
            color = bandColor.copy(alpha = if (isEmerald) 0.26f else 0.18f),
            startAngle = 190f,
            sweepAngle = 155f,
            useCenter = false,
            topLeft = Offset(center.x - bodyRx * 0.76f, center.y - bodyRy * 0.18f),
            size = Size(bodyRx * 1.52f, bodyRy * 0.70f),
            style = Stroke(width = bodyRy * 0.16f, cap = StrokeCap.Round)
        )
        if (isEmerald) {
            // Subtle natural dark jade flecks
            drawCircle(Color(0xFF062516).copy(alpha = 0.45f), r * 0.08f, center + Offset(r * 0.26f, r * 0.18f))
            drawCircle(Color(0xFF062516).copy(alpha = 0.36f), r * 0.055f, center + Offset(-r * 0.10f, r * 0.34f))
        } else {
            // Warm hand-shaped terracotta flecks
            drawCircle(Color(0xFFFFE0BE).copy(alpha = 0.32f), r * 0.07f, center + Offset(r * 0.24f, r * 0.20f))
            drawCircle(Color(0xFF4D1808).copy(alpha = 0.30f), r * 0.06f, center + Offset(-r * 0.12f, r * 0.32f))
        }

        // Bottom-right rim bounce light
        drawArc(
            color = highlight.copy(alpha = 0.44f),
            startAngle = 18f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(center.x - bodyRx * 0.86f, center.y - bodyRy * 0.82f),
            size = Size(bodyRx * 1.72f, bodyRy * 1.64f),
            style = Stroke(width = bodyRy * 0.11f, cap = StrokeCap.Round)
        )

        // Wet-riverstone glossy specular highlight
        drawOval(
            color = Color.White.copy(alpha = 0.56f),
            topLeft = Offset(center.x - bodyRx * 0.56f, center.y - bodyRy * 0.62f),
            size = Size(bodyRx * 0.56f, bodyRy * 0.30f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.86f),
            radius = r * 0.095f,
            center = Offset(center.x - bodyRx * 0.32f, center.y - bodyRy * 0.46f)
        )
    }
}
