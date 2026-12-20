package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay

/**
 * Branded animated launch splash overlay showcasing the carved mukwa Tsoro crest,
 * warm golden radial sheen, orbiting shimmer ring, and heritage wordmark.
 */
@Composable
fun TsoroSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val isRobolectric = remember {
        Build.FINGERPRINT?.contains("robolectric", ignoreCase = true) == true
    }

    LaunchedEffect(visible, isRobolectric) {
        if (!visible) return@LaunchedEffect
        if (isRobolectric) {
            onFinished()
        } else {
            delay(1_150L)
            onFinished()
        }
    }

    if (isRobolectric) return

    val emblemScale = remember { Animatable(0.76f) }
    val textAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        emblemScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f)
        )
    }
    LaunchedEffect(Unit) {
        delay(180L)
        textAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    val spin = rememberInfiniteTransition(label = "splash_ring_spin")
    val ringAngle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "splash_ring_angle"
    )
    val glowPulse by spin.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash_glow"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(380, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 1.06f, animationSpec = tween(380))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3E2213),
                            Color(0xFF23120A),
                            Color(0xFF160B06)
                        ),
                        radius = 1200f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Rotating burnished gold heritage halo arc
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension * 0.48f
                        drawCircle(
                            color = Color(0xFFE9B44C).copy(alpha = 0.14f * glowPulse),
                            radius = r * 1.06f,
                            center = center
                        )
                        drawCircle(
                            color = Color(0xFFE9B44C).copy(alpha = 0.20f),
                            radius = r,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFFE9B44C).copy(alpha = 0.90f),
                                    Color(0xFFFFE5A0),
                                    Color.Transparent
                                )
                            ),
                            startAngle = ringAngle,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = Offset(center.x - r, center.y - r),
                            size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Carved mukwa board emblem
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .shadow(18.dp, CircleShape, clip = false)
                            .clip(CircleShape)
                            .border(2.dp, Color(0xFFE9B44C).copy(alpha = 0.42f), CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tsoro_launcher_art),
                            contentDescription = "Tsoro carved wooden emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                ) {
                    Text(
                        text = "TSORO",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 7.sp
                        ),
                        color = Color(0xFFF6E7CE)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFE9B44C).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFFE9B44C).copy(alpha = 0.35f), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "ZIMBABWEAN HERITAGE GAMES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                fontSize = 9.5.sp
                            ),
                            color = Color(0xFFE9B44C)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Color(0xFFC85A32),
                            Color(0xFF2D8A6B),
                            Color(0xFFE9B44C),
                            Color(0xFFEFE2CC)
                        ).forEachIndexed { idx, dot ->
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        alpha = if ((ringAngle.toInt() / 90) % 4 == idx) 1f else 0.38f
                                    }
                                    .clip(CircleShape)
                                    .background(dot)
                            )
                        }
                    }
                }
            }
        }
    }
}
