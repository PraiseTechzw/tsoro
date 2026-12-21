package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.StoneSkin
import com.example.ui.theme.LocalNeumorphicColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Concave (inset) Neumorphic carved game pit holding tactile nhodo pebbles
 * with deep bowl shading, animated landing ripples, spring count transitions,
 * high-contrast pill count badges, and press-and-hold move preview.
 */
@Composable
fun GamePit(
    stoneCount: Int,
    skin: StoneSkin,
    isInteractive: Boolean,
    isActiveSource: Boolean = false,
    isAnimatingDrop: Boolean = false,
    isPreviewTarget: Boolean = false,
    isPreviewCapture: Boolean = false,
    isPreviewPath: Boolean = false,
    isCapturedFlash: Boolean = false,
    flipCounterForTopPlayer: Boolean = false,
    pitSeed: Int = 0,
    testTagName: String = "game_pit",
    onPreviewStart: () -> Unit = {},
    onPreviewCancel: () -> Unit = {},
    onTapMove: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    var isHolding by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "pit_glow")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(640, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    // Expanding shockwave ripple when a stone drops or pit is captured
    val rippleProgress = remember { Animatable(0f) }
    LaunchedEffect(isAnimatingDrop, isCapturedFlash) {
        if (isAnimatingDrop || isCapturedFlash) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
            )
        }
    }

    // Tactile settle bounce for pebble cluster when stone count changes
    val pebbleBounce = remember { Animatable(1f) }
    LaunchedEffect(stoneCount) {
        if (stoneCount > 0) {
            pebbleBounce.snapTo(0.86f)
            pebbleBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = 460f, dampingRatio = 0.52f)
            )
        }
    }

    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isAnimatingDrop -> 1.09f
            isCapturedFlash -> 1.07f
            isHolding && isInteractive -> 0.93f
            else -> 1f
        },
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.60f),
        label = "pit_scale"
    )

    val ringColor by animateColorAsState(
        targetValue = when {
            isCapturedFlash -> neu.terracotta
            isPreviewTarget && isPreviewCapture -> neu.emerald
            isPreviewTarget -> neu.amberGlow
            isActiveSource -> neu.terracotta
            isAnimatingDrop -> neu.amberGlow
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "pit_ring_color"
    )

    val isPlayableNow = isInteractive && stoneCount > 0

    val interactionModifier = if (isPlayableNow) {
        Modifier.pointerInput(isInteractive, stoneCount, pitSeed) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isHolding = true
                onPreviewStart()

                var canceled = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) {
                        break
                    }
                    val pos = change.position
                    val outside = pos.x < -14f || pos.y < -14f ||
                        pos.x > size.width + 14f || pos.y > size.height + 14f
                    if (outside) {
                        canceled = true
                        break
                    }
                }
                isHolding = false
                if (canceled) {
                    onPreviewCancel()
                } else {
                    onPreviewCancel()
                    onTapMove()
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = "Pit with $stoneCount stones"
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .then(interactionModifier),
        contentAlignment = Alignment.Center
    ) {
        // Deeply turned circular mukwa hardwood bowl matching the carved Tsoro board thumbnail
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(1.5.dp)
                .drawBehind {
                    // Subtle carved outer lip highlight & top-left shadow
                    drawCircle(
                        color = Color(0xFFFFDEAA).copy(alpha = 0.16f),
                        radius = size.minDimension * 0.495f,
                        center = Offset(size.width * 0.5f + 0.8.dp.toPx(), size.height * 0.5f + 0.9.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFF0A0401).copy(alpha = 0.72f),
                        radius = size.minDimension * 0.495f,
                        center = Offset(size.width * 0.5f - 0.6.dp.toPx(), size.height * 0.5f - 0.6.dp.toPx())
                    )
                }
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2B1C12),
                            Color(0xFF1A100A),
                            Color(0xFF0D0704)
                        ),
                        center = Offset(0.62f * 100f, 0.62f * 100f),
                        radius = 120f
                    )
                )
                .drawWithContent {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.5f)
                    val cr = CornerRadius(size.minDimension * 0.5f, size.minDimension * 0.5f)
                    val r = size.minDimension * 0.49f

                    // Deep concave turned wood bowl shading with warm inner bounce wall
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF472F1E).copy(alpha = 0.55f),
                                Color(0xFF22140B).copy(alpha = 0.86f),
                                Color(0xFF0B0502).copy(alpha = 0.96f)
                            ),
                            center = Offset(w * 0.58f, h * 0.60f),
                            radius = r * 1.15f
                        ),
                        radius = r,
                        center = center
                    )
                    // Subtle lathe tool groove rings inside the bowl
                    drawCircle(
                        color = Color(0xFFFFD89E).copy(alpha = 0.08f),
                        radius = r * 0.82f,
                        center = center,
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.36f),
                        radius = r * 0.62f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Soft radial wash on active/preview/capture wells
                    when {
                        isCapturedFlash -> drawRoundRect(
                            color = neu.terracotta.copy(alpha = 0.22f),
                            cornerRadius = cr
                        )
                        isPreviewTarget && isPreviewCapture -> drawRoundRect(
                            color = neu.emerald.copy(alpha = 0.20f * glowPulse),
                            cornerRadius = cr
                        )
                        isPreviewTarget -> drawRoundRect(
                            color = neu.amberGlow.copy(alpha = 0.18f * glowPulse),
                            cornerRadius = cr
                        )
                        isAnimatingDrop -> drawRoundRect(
                            color = neu.amberGlow.copy(alpha = 0.20f),
                            cornerRadius = cr
                        )
                        isPreviewPath -> drawRoundRect(
                            color = (if (isPreviewCapture) neu.emerald else neu.amberGlow).copy(alpha = 0.08f),
                            cornerRadius = cr
                        )
                    }

                    drawContent()

                    val bevelStroke = 2.6.dp.toPx()

                    // Deep concave top-left inner shadow + bottom-right warm catchlight lip
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF060201).copy(alpha = 0.94f),
                                Color.Transparent,
                                Color(0xFFFFD89E).copy(alpha = 0.34f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        ),
                        radius = r - bevelStroke * 0.5f,
                        center = center,
                        style = Stroke(width = bevelStroke)
                    )

                    // Subtle rim indicator for playable pits on your turn
                    if (isPlayableNow && ringColor == Color.Transparent) {
                        drawCircle(
                            color = (if (flipCounterForTopPlayer) neu.terracotta else Color(0xFF53C282))
                                .copy(alpha = 0.42f),
                            radius = r - 1.2.dp.toPx(),
                            center = center,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    // Breadcrumb dot showing path of previewed sowing sequence
                    if (isPreviewPath && !isPreviewTarget) {
                        drawCircle(
                            color = (if (isPreviewCapture) neu.emerald else neu.amberGlow).copy(alpha = 0.62f),
                            radius = size.minDimension * 0.11f,
                            center = center
                        )
                    }

                    // Expanding shockwave ring on stone landing or capture
                    val rip = rippleProgress.value
                    if (rip > 0f && rip < 1f) {
                        val rippleColor = if (isCapturedFlash) neu.terracotta else neu.amberGlow
                        drawCircle(
                            color = rippleColor.copy(alpha = (1f - rip) * 0.72f),
                            radius = size.minDimension * (0.16f + 0.40f * rip),
                            center = center,
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                    }

                    if (ringColor != Color.Transparent) {
                        val alpha = if (isPreviewTarget) glowPulse else 0.94f
                        drawCircle(
                            color = ringColor.copy(alpha = alpha),
                            radius = r - 1.6.dp.toPx(),
                            center = center,
                            style = Stroke(width = 2.8.dp.toPx())
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val visibleStones = stoneCount.coerceAtMost(9)
            val radiusPx = constraints.maxWidth.coerceAtMost(constraints.maxHeight) * 0.255f
            val pebbleDp = (constraints.maxWidth.coerceAtMost(constraints.maxHeight) * 0.12f)
                .coerceIn(7.5f, 13.5f).dp

            if (visibleStones > 0) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        val s = pebbleBounce.value
                        scaleX = s
                        scaleY = s
                    },
                    contentAlignment = Alignment.Center
                ) {
                    for (i in 0 until visibleStones) {
                        val angle = ((i * 137.5f + pitSeed * 29f) % 360f) * (Math.PI / 180.0)
                        val dist = if (visibleStones == 1) 0f else {
                            radiusPx * (0.38f + ((i % 3) * 0.24f))
                        }
                        val dx = (cos(angle) * dist).roundToInt()
                        val dy = (sin(angle) * dist).roundToInt()

                        StonePebble(
                            skin = skin,
                            variantIndex = pitSeed * 7 + i,
                            size = pebbleDp,
                            modifier = Modifier.offset { IntOffset(dx, dy) }
                        )
                    }
                }
            }
        }

        // High-contrast raised pill numeric count badge (widens cleanly for 2-digit counts)
        val badgeBg = when {
            isPreviewTarget && isPreviewCapture -> neu.emerald
            isPreviewTarget -> neu.amberGlow
            isActiveSource || isAnimatingDrop -> neu.terracotta
            stoneCount > 0 -> if (neu.isDark) Color(0xFF343941) else Color(0xFFFBF8F3)
            else -> neu.surface.copy(alpha = 0.72f)
        }
        val badgeBorder = when {
            (isPreviewTarget && isPreviewCapture) || isPreviewTarget || isActiveSource || isAnimatingDrop ->
                Color.White.copy(alpha = 0.65f)
            stoneCount > 0 -> if (neu.isDark) Color(0xFF565D68) else Color(0xFFB5A996)
            else -> neu.darkShadow.copy(alpha = 0.25f)
        }
        val badgeTextColor = when {
            isPreviewTarget && !isPreviewCapture -> Color(0xFF2B1B05)
            (isPreviewTarget && isPreviewCapture) || isActiveSource || isAnimatingDrop -> Color.White
            stoneCount > 0 -> if (neu.isDark) Color(0xFFF5EFE6) else Color(0xFF2C221A)
            else -> neu.mutedInk.copy(alpha = 0.58f)
        }
        val badgeShape = RoundedCornerShape(10.dp)

        Box(
            modifier = Modifier
                .align(if (flipCounterForTopPlayer) Alignment.TopStart else Alignment.BottomEnd)
                .offset(
                    x = if (flipCounterForTopPlayer) (-1).dp else 1.dp,
                    y = if (flipCounterForTopPlayer) (-1).dp else 2.dp
                )
                .then(
                    if (stoneCount > 0) Modifier.shadow(2.dp, badgeShape, clip = false) else Modifier
                )
                .defaultMinSize(minWidth = 22.dp, minHeight = 19.dp)
                .clip(badgeShape)
                .background(badgeBg)
                .border(width = 1.dp, color = badgeBorder, shape = badgeShape)
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .graphicsLayer {
                    rotationZ = if (flipCounterForTopPlayer) 180f else 0f
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = stoneCount,
                transitionSpec = {
                    (scaleIn(initialScale = 0.65f, animationSpec = tween(130)) + fadeIn(tween(110)))
                        .togetherWith(scaleOut(targetScale = 1.18f, animationSpec = tween(90)) + fadeOut(tween(90)))
                },
                label = "pit_count_anim"
            ) { count ->
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = badgeTextColor,
                    maxLines = 1
                )
            }
        }
    }
}

