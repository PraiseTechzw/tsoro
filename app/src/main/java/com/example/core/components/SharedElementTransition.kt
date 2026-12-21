package com.example.core.components

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * A shared-element transition controller for hero-style animations between screens
 * (e.g. a game tile expanding into the full game board).
 *
 * Usage:
 * ```kotlin
 * var sharedElement by remember { mutableStateOf<SharedElementState?>(null) }
 *
 * // Trigger when user taps a game tile:
 * sharedElement = SharedElementState(
 *     key = "tsoro_tile",
 *     bounds = rememberedTileBounds,
 *     onComplete = { sharedElement = null }
 * )
 *
 * SharedElementTransition(sharedElement = sharedElement) {
 *     // Content shown during the transition (expanding tile → board)
 *     GameScreen(...)
 * }
 * ```
 */
data class SharedElementState(
    val key: String,
    /** Bounds of the source element in root-space pixels. */
    val bounds: Rect?,
    /** Called when the transition completes. */
    val onComplete: () -> Unit
)

/**
 * Runs a shared-element scale + fade transition when [state] changes.
 *
 * When [state] is non-null, the child content scales from the source bounds up to
 * full screen with a fade. When null, content is shown normally.
 */
@Composable
fun SharedElementTransition(
    state: SharedElementState?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress by remember {
        animateFloatAsState(
            targetValue = if (state != null) 1f else 0f,
            animationSpec = tween(
                durationMillis = 450,
                easing = FastOutSlowInEasing
            ),
            label = "shared_element_progress"
        )
    }

    // If no state, just show content with a quick fade-in
    if (state == null) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(tween(200)),
            modifier = modifier
        ) {
            content()
        }
        return
    }

    val sourceBounds = state.bounds
    val scaleStart = sourceBounds?.let {
        max(1f, (it.width / 400f).coerceIn(0.4f, 2f))
    } ?: 1f

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        // The shared element itself: starts small at source bounds, scales to fill
        sourceBounds?.let { bounds ->
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val lerpScale = 1f + (scaleStart - 1f) * (1f - progress.value)
                        scaleX = lerpScale
                        scaleY = lerpScale
                        translationX = (bounds.center.x - 200f) * (1f - progress.value)
                        translationY = (bounds.center.y - 400f) * (1f - progress.value)
                        alpha = progress.value.coerceIn(0f, 1f)
                    }
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        } ?: run {
            content()
        }
    }
}

/**
 * Standard screen enter/exit transitions used across all Tsoro screens.
 *
 * Use these inside `AnimatedContent(enter = ..., exit = ...)`:
 * ```kotlin
 * AnimatedContent(
 *     targetState = screen,
 *     enter = ScreenTransitions.enter(),
 *     exit = ScreenTransitions.exit()
 * ) { screen -> ... }
 * ```
 */
object ScreenTransitions {
    /** Slide up from bottom + fade in (used for modals and bottom sheets). */
    fun <T> enter(): EnterTransition<T> =
        (slideInVertically { it / 2 } + fadeIn(tween(220)))
            .togetherWith(scaleIn(initialScale = 0.94f, animationSpec = tween(220)))

    /** Slide down to bottom + fade out (used for modals and bottom sheets). */
    fun <T> exit(): ExitTransition<T> =
        (slideOutVertically { it / 2 } + fadeOut(tween(180)))
            .togetherWith(scaleOut(targetScale = 0.94f, animationSpec = tween(180)))

    /** Horizontal slide between sibling screens (hub → game, etc.). */
    fun <T> slideHorizontal(): EnterTransition<T> =
        (slideInVertically { 0f } + fadeIn(tween(280)))
            .togetherWith(scaleIn(initialScale = 0.96f, animationSpec = tween(280)))
}

/**
 * Quick-match ease curve used for snappy UI feedback (buttons, toggles, chips).
 */
val QuickEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Gentle ease curve used for background and ambient motion.
 */
val GentleEase = LinearOutSlowInEasing
