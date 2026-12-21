package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroBorder

/**
 * Tactile sculpted heritage neumorphic container tuned for both Dark Mukwa and Warm Sand themes:
 * - Raised state: dual-direction soft shadows (warm upper-left rim light + lower-right ambient depth),
 *   gentle top-lit vertical surface gradient, and crisp specular bevel border.
 * - Inset/pressed state: recessed well shading with inner top-left shadow & lower-right catch light.
 */
@Composable
fun NeumorphicBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    elevation: Dp = 4.dp,
    isInset: Boolean = false,
    isPressed: Boolean = false,
    surfaceColor: Color? = null,
    accentBorderColor: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val baseColor = surfaceColor ?: if (isInset) neu.recessedSurface else neu.elevatedSurface
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveInset = isInset || isPressed

    val pressScale by animateFloatAsState(
        targetValue = if (!isInset && isPressed) 0.972f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.78f),
        label = "heritage_press_scale"
    )

    val topHighlightColor = if (surfaceColor != null) {
        Color.White.copy(alpha = if (neu.isDark) 0.16f else 0.24f)
    } else if (neu.isDark) {
        neu.lightShadow.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.82f)
    }
    val bottomShadeColor = if (surfaceColor != null) {
        Color.Black.copy(alpha = 0.16f)
    } else if (neu.isDark) {
        Color.Black.copy(alpha = 0.30f)
    } else {
        neu.darkShadow.copy(alpha = 0.24f)
    }

    val surfaceBrush = remember(baseColor, effectiveInset, topHighlightColor, bottomShadeColor, neu.isDark) {
        if (effectiveInset) {
            Brush.verticalGradient(
                listOf(
                    Color.Black.copy(alpha = if (neu.isDark) 0.22f else 0.08f).compositeOverSafe(baseColor),
                    baseColor,
                    Color.White.copy(alpha = if (neu.isDark) 0.04f else 0.18f).compositeOverSafe(baseColor)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    topHighlightColor.copy(alpha = if (surfaceColor != null) 0.12f else 0.14f).compositeOverSafe(baseColor),
                    baseColor,
                    bottomShadeColor.copy(alpha = if (surfaceColor != null) 0.14f else 0.10f).compositeOverSafe(baseColor)
                )
            )
        }
    }

    val rimBrush = remember(accentBorderColor, effectiveInset, neu.border, neu.isDark) {
        if (accentBorderColor != null) {
            Brush.linearGradient(
                listOf(
                    accentBorderColor.copy(alpha = 0.95f),
                    accentBorderColor.copy(alpha = 0.58f)
                )
            )
        } else if (effectiveInset) {
            Brush.linearGradient(
                listOf(
                    Color.Black.copy(alpha = if (neu.isDark) 0.45f else 0.18f),
                    neu.border.copy(alpha = 0.35f),
                    Color.White.copy(alpha = if (neu.isDark) 0.09f else 0.55f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (neu.isDark) 0.16f else 0.78f),
                    neu.border.copy(alpha = if (neu.isDark) 0.70f else 0.52f),
                    Color.Black.copy(alpha = if (neu.isDark) 0.38f else 0.14f)
                )
            )
        }
    }

    val strokeWidth = if (accentBorderColor != null) TsoroBorder.accent else 1.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (!effectiveInset && elevation > 0.dp) {
                    Modifier.drawBehind {
                        val rPx = cornerRadius.toPx()
                        val cr = CornerRadius(rPx, rPx)
                        val elevPx = elevation.toPx()
                        val offsetLight = (elevPx * 0.28f).coerceAtMost(3.5.dp.toPx())
                        val offsetDark = (elevPx * 0.52f).coerceAtMost(6.dp.toPx())
                        // Soft ambient lower-right shadow
                        drawRoundRect(
                            color = Color.Black.copy(alpha = if (neu.isDark) 0.40f else 0.14f),
                            topLeft = Offset(offsetDark * 0.42f, offsetDark),
                            size = size,
                            cornerRadius = cr
                        )
                        // Subtle warm upper-left soft-UI lift
                        drawRoundRect(
                            color = if (neu.isDark) {
                                neu.lightShadow.copy(alpha = 0.34f)
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            },
                            topLeft = Offset(-offsetLight * 0.65f, -offsetLight),
                            size = size,
                            cornerRadius = cr
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(surfaceBrush)
            .then(
                if (effectiveInset) {
                    Modifier.drawWithContent {
                        drawContent()
                        // Subtle inner carved groove highlight at bottom, shadow at top
                        val rPx = cornerRadius.toPx()
                        val cr = CornerRadius(rPx, rPx)
                        drawRoundRect(
                            color = Color.Black.copy(alpha = if (neu.isDark) 0.26f else 0.08f),
                            topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                            size = size.copy(
                                width = (size.width - 1.dp.toPx()).coerceAtLeast(0f),
                                height = (size.height - 1.dp.toPx()).coerceAtLeast(0f)
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                } else {
                    Modifier
                }
            )
            .border(width = strokeWidth, brush = rimBrush, shape = shape),
        contentAlignment = contentAlignment,
        content = content
    )
}

private fun Color.compositeOverSafe(dst: Color): Color {
    val a = this.alpha
    val inv = 1f - a
    return Color(
        red = (red * a + dst.red * inv).coerceIn(0f, 1f),
        green = (green * a + dst.green * inv).coerceIn(0f, 1f),
        blue = (blue * a + dst.blue * inv).coerceIn(0f, 1f),
        alpha = dst.alpha
    )
}

/**
 * Clickable sculpted heritage button enforcing an accessible 48.dp minimum touch target,
 * crisp surface contrast, spring compression, and Material ripple feedback.
 */
@Composable
fun NeumorphicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 14.dp,
    elevation: Dp = 3.dp,
    surfaceColor: Color? = null,
    accentBorderColor: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    NeumorphicBox(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f },
        cornerRadius = cornerRadius,
        elevation = elevation,
        isInset = false,
        isPressed = isPressed && enabled,
        surfaceColor = surfaceColor,
        accentBorderColor = accentBorderColor,
        contentAlignment = contentAlignment,
        content = content
    )
}
