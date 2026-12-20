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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroBorder

/**
 * Restrained heritage surface container (clean dark-stone / warm-sand surfaces with crisp
 * hairline borders and minimal directional shadow rather than heavy multi-layer neumorphism).
 * Preserves the existing API signature across all four games and dialogs.
 */
@Composable
fun NeumorphicBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    elevation: Dp = 2.dp,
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
        targetValue = if (!isInset && isPressed) 0.98f else 1f,
        animationSpec = spring(stiffness = 650f, dampingRatio = 0.8f),
        label = "heritage_press_scale"
    )

    val strokeColor = accentBorderColor ?: neu.border.copy(alpha = if (neu.isDark) 0.9f else 0.85f)
    val strokeWidth = if (accentBorderColor != null) TsoroBorder.accent else TsoroBorder.hairline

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
                        val dropY = (elevation.toPx() * 0.45f).coerceAtMost(4.dp.toPx())
                        drawRoundRect(
                            color = Color.Black.copy(alpha = if (neu.isDark) 0.34f else 0.12f),
                            topLeft = Offset(0f, dropY),
                            size = size,
                            cornerRadius = cr
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(baseColor)
            .border(width = strokeWidth, color = strokeColor, shape = shape),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Clickable heritage button enforcing an accessible 48.dp minimum touch target,
 * crisp surface contrast, subtle spring compression, and Material ripple feedback.
 */
@Composable
fun NeumorphicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 14.dp,
    elevation: Dp = 2.dp,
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
