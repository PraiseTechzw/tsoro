package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.StoneSkin

private data class PebblePalette(
    val highlight: Color,
    val body: Color,
    val shadowEdge: Color
)

private fun paletteForStone(skin: StoneSkin, variantIndex: Int): PebblePalette {
    return when (skin) {
        StoneSkin.SOAPSTONE -> when (variantIndex % 4) {
            0 -> PebblePalette(
                highlight = Color(0xFFF7EEDB),
                body = Color(0xFFD6C0A0),
                shadowEdge = Color(0xFF7D6344)
            )
            1 -> PebblePalette(
                highlight = Color(0xFFEF9268),
                body = Color(0xFFC45228),
                shadowEdge = Color(0xFF6B240C)
            )
            2 -> PebblePalette(
                highlight = Color(0xFF69C58D),
                body = Color(0xFF1F7A4D),
                shadowEdge = Color(0xFF0A3A23)
            )
            else -> PebblePalette(
                highlight = Color(0xFFBDB3A1),
                body = Color(0xFF6E6557),
                shadowEdge = Color(0xFF2D2820)
            )
        }
        StoneSkin.TIGERS_EYE -> when (variantIndex % 2) {
            0 -> PebblePalette(
                highlight = Color(0xFFF5C969),
                body = Color(0xFFC87A1E),
                shadowEdge = Color(0xFF5D3107)
            )
            else -> PebblePalette(
                highlight = Color(0xFFE0A458),
                body = Color(0xFF8C4A1C),
                shadowEdge = Color(0xFF3E1C06)
            )
        }
        StoneSkin.RIVER_JADE -> when (variantIndex % 2) {
            0 -> PebblePalette(
                highlight = Color(0xFF9BE7C4),
                body = Color(0xFF2F8E67),
                shadowEdge = Color(0xFF114732)
            )
            else -> PebblePalette(
                highlight = Color(0xFF7CD3C2),
                body = Color(0xFF1E6F68),
                shadowEdge = Color(0xFF0C3B38)
            )
        }
        StoneSkin.OBSIDIAN -> when (variantIndex % 2) {
            0 -> PebblePalette(
                highlight = Color(0xFF808896),
                body = Color(0xFF2E323A),
                shadowEdge = Color(0xFF0E1014)
            )
            else -> PebblePalette(
                highlight = Color(0xFFB58A6C),
                body = Color(0xFF423632),
                shadowEdge = Color(0xFF171210)
            )
        }
    }
}

/**
 * Tactile 3D-shaded river pebble (nhodo) with drop shadow and glossy specular highlight.
 */
@Composable
fun StonePebble(
    skin: StoneSkin,
    variantIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    tiltDegrees: Float = ((variantIndex * 37) % 50) - 25f
) {
    val palette = paletteForStone(skin, variantIndex)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val rx = minOf(w, h) * 0.47f
        val ry = minOf(w, h) * 0.39f
        val center = Offset(w * 0.5f, h * 0.5f)

        rotate(degrees = tiltDegrees, pivot = center) {
            // Layered soft contact drop shadows for grounded bowl depth
            drawOval(
                color = Color.Black.copy(alpha = 0.24f),
                topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.56f),
                size = androidx.compose.ui.geometry.Size(rx * 2.04f, ry * 1.98f)
            )
            drawOval(
                color = Color.Black.copy(alpha = 0.34f),
                topLeft = Offset(center.x - rx * 0.84f, center.y - ry * 0.66f),
                size = androidx.compose.ui.geometry.Size(rx * 1.84f, ry * 1.78f)
            )

            // 3D mineral body with off-center studio dome lighting
            val lightCenter = Offset(center.x - rx * 0.34f, center.y - ry * 0.38f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.highlight,
                        palette.body,
                        palette.shadowEdge
                    ),
                    center = lightCenter,
                    radius = rx * 1.62f
                ),
                topLeft = Offset(center.x - rx, center.y - ry),
                size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
            )

            // Subtle natural mineral band across stone belly
            drawArc(
                color = palette.highlight.copy(alpha = 0.22f),
                startAngle = 195f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(center.x - rx * 0.78f, center.y - ry * 0.22f),
                size = androidx.compose.ui.geometry.Size(rx * 1.56f, ry * 0.76f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = ry * 0.14f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )

            // Warm lower-right bounce catchlight separating pebble from deep carved bowl
            drawArc(
                color = palette.highlight.copy(alpha = 0.42f),
                startAngle = 18f,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(center.x - rx * 0.86f, center.y - ry * 0.84f),
                size = androidx.compose.ui.geometry.Size(rx * 1.72f, ry * 1.68f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = ry * 0.14f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )

            // Fine natural granite / mineral speckles for authentic tumbled riverstone look
            drawCircle(
                color = palette.shadowEdge.copy(alpha = 0.44f),
                radius = ry * 0.09f,
                center = Offset(center.x + rx * 0.28f, center.y + ry * 0.16f)
            )
            drawCircle(
                color = palette.highlight.copy(alpha = 0.28f),
                radius = ry * 0.075f,
                center = Offset(center.x - rx * 0.16f, center.y + ry * 0.28f)
            )

            // Dual wet-riverstone specular highlights
            drawOval(
                color = Color.White.copy(alpha = 0.62f),
                topLeft = Offset(center.x - rx * 0.56f, center.y - ry * 0.64f),
                size = androidx.compose.ui.geometry.Size(rx * 0.58f, ry * 0.34f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.86f),
                radius = ry * 0.12f,
                center = Offset(center.x - rx * 0.32f, center.y - ry * 0.46f)
            )
        }
    }
}

