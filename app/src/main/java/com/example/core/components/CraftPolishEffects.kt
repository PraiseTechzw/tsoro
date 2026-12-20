package com.example.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Subtle procedural baobab/mukwa carved wood grain layered inside GameBoardContainer.
 * Zero bitmap overhead, adapts gracefully to Warm Sand and Dark Stone themes.
 */
@Composable
fun WoodGrainOverlay(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val neu = LocalNeumorphicColors.current
    val grainColor = if (neu.isDark) {
        Color(0xFFCBBBA4).copy(alpha = 0.045f * intensity)
    } else {
        Color(0xFF6E4B2F).copy(alpha = 0.065f * intensity)
    }
    val highlightColor = if (neu.isDark) {
        Color(0xFFFFFFFF).copy(alpha = 0.022f * intensity)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.09f * intensity)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineCount = 18
        val strokePx = 1.15.dp.toPx()

        for (i in 0 until lineCount) {
            val yBase = (i + 0.5f) / lineCount * h
            val phase = i * 0.72f
            val amp = h * (0.008f + (i % 4) * 0.0035f)
            val path = Path().apply {
                moveTo(0f, yBase)
                val segments = 5
                for (s in 1..segments) {
                    val x0 = (s - 0.5f) / segments * w
                    val x1 = s.toFloat() / segments * w
                    val cy = yBase + sin(phase + s * 1.15f) * amp * (if (s % 2 == 0) 1f else -1f)
                    val ey = yBase + cos(phase + s * 0.85f) * amp * 0.45f
                    quadraticBezierTo(x0, cy, x1, ey)
                }
            }
            drawPath(
                path = path,
                color = if (i % 3 == 0) highlightColor else grainColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // Subtle organic wood knot ring off-center for heirloom warmth
        val knotCenter = Offset(w * 0.78f, h * 0.24f)
        for (ring in 1..3) {
            drawOval(
                color = grainColor.copy(alpha = grainColor.alpha * (0.85f - ring * 0.2f)),
                topLeft = Offset(knotCenter.x - w * 0.045f * ring, knotCenter.y - h * 0.016f * ring),
                size = androidx.compose.ui.geometry.Size(w * 0.09f * ring, h * 0.032f * ring),
                style = Stroke(width = strokePx * 0.8f)
            )
        }
    }
}

private data class SparkParticle(
    val angleRad: Float,
    val speedFraction: Float,
    val radiusDp: Float,
    val colorIndex: Int,
    val driftY: Float,
    val isDiamond: Boolean
)

/**
 * Celebratory emerald/gold/terracotta particle burst triggered whenever [triggerKey] increments.
 */
@Composable
fun ParticleBurstOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier,
    originXFraction: Float = 0.5f,
    originYFraction: Float = 0.5f,
    particleCount: Int = 28,
    palette: List<Color> = listOf(
        Color(0xFFFFD166),
        Color(0xFF2D8A6B),
        Color(0xFFC85A32),
        Color(0xFFFFF1C1)
    )
) {
    if (triggerKey <= 0) return

    val progress = remember(triggerKey) { Animatable(0f) }
    val sparks = remember(triggerKey, particleCount) {
        val rng = Random(triggerKey * 31 + 17)
        List(particleCount) { idx ->
            val spread = (idx.toFloat() / particleCount) * (2f * PI.toFloat())
            SparkParticle(
                angleRad = spread + (rng.nextFloat() - 0.5f) * 0.28f,
                speedFraction = 0.20f + rng.nextFloat() * 0.34f,
                radiusDp = 3.2f + rng.nextFloat() * 3.8f,
                colorIndex = idx % palette.size,
                driftY = 18f + rng.nextFloat() * 32f,
                isDiamond = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (p >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val ox = size.width * originXFraction
        val oy = size.height * originYFraction
        val maxDist = size.minDimension * 0.72f
        val alpha = ((1f - p) * 1.15f).coerceIn(0f, 1f)

        sparks.forEach { sp ->
            val dist = maxDist * sp.speedFraction * (1f - (1f - p) * (1f - p))
            val x = ox + cos(sp.angleRad) * dist
            val y = oy + sin(sp.angleRad) * dist + sp.driftY.dp.toPx() * p * p
            val radiusPx = sp.radiusDp.dp.toPx() * (1f - p * 0.48f)
            val color = palette[sp.colorIndex].copy(alpha = alpha)

            if (sp.isDiamond) {
                val path = Path().apply {
                    moveTo(x, y - radiusPx * 1.25f)
                    lineTo(x + radiusPx * 0.85f, y)
                    lineTo(x, y + radiusPx * 1.25f)
                    lineTo(x - radiusPx * 0.85f, y)
                    close()
                }
                drawPath(path = path, color = color)
            } else {
                drawCircle(
                    color = color,
                    radius = radiusPx,
                    center = Offset(x, y)
                )
            }
        }
    }
}
