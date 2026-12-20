package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized TSORO spacing scale (4.dp base rhythm).
 */
object TsoroSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
}

/**
 * Centralized corner radii tokens for cards, controls, dialogs, and boards.
 */
object TsoroRadius {
    val chip: Dp = 10.dp
    val button: Dp = 14.dp
    val input: Dp = 14.dp
    val cardSmall: Dp = 16.dp
    val card: Dp = 18.dp
    val dialog: Dp = 22.dp
    val sheet: Dp = 24.dp
    val board: Dp = 24.dp

    val chipShape = RoundedCornerShape(chip)
    val buttonShape = RoundedCornerShape(button)
    val cardShape = RoundedCornerShape(card)
    val dialogShape = RoundedCornerShape(dialog)
    val boardShape = RoundedCornerShape(board)
}

/**
 * Restrained elevation & border thickness tokens (replacing heavy multi-layer neumorphism).
 */
object TsoroElevation {
    val none: Dp = 0.dp
    val subtle: Dp = 1.dp
    val card: Dp = 2.dp
    val raised: Dp = 4.dp
    val board: Dp = 8.dp
    val modal: Dp = 12.dp
}

object TsoroBorder {
    val hairline: Dp = 1.dp
    val accent: Dp = 1.5.dp
    val active: Dp = 2.dp
}

@Immutable
data class TsoroTouchTargets(
    val minInteractive: Dp = 48.dp,
    val primaryButtonHeight: Dp = 50.dp,
    val compactButtonHeight: Dp = 48.dp
)

val TsoroTouch = TsoroTouchTargets()
