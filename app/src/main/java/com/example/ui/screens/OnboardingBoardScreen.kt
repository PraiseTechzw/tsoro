package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.StoneSkin
import com.example.ui.components.GamePit
import com.example.ui.components.NeumorphicBox
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import com.example.core.components.ArenaBackdrop
import com.example.core.components.CarvedWoodBoardFrame
import com.example.ui.theme.LocalNeumorphicColors

/**
 * Zero-Text 5-Second Onboarding:
 * Opens directly onto a playable 4-pit interactive board with an animated pulsing hand
 * pointing to the winning pit. After one tap-and-capture, transitions smoothly to the Main Menu.
 */
@Composable
fun OnboardingBoardScreen(
    topStones: List<Int>,
    bottomStones: List<Int>,
    capturedCount: Int,
    tutorialDone: Boolean,
    skin: StoneSkin,
    onTapWinningPit: () -> Unit,
    onSkip: (() -> Unit)? = null
) {
    if (onSkip != null) {
        BackHandler { onSkip() }
    }
    val neu = LocalNeumorphicColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "onboarding_hand")

    val handBob by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hand_bob"
    )

    val handScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hand_scale"
    )

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.62f,
        lightScrimAlpha = 0.10f
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Minimalist carved brand header (no text wall)
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = neu.ink
            )

            Spacer(modifier = Modifier.height(10.dp))

            NeumorphicBox(
                isInset = true,
                cornerRadius = 16.dp,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (tutorialDone) neu.emerald else neu.terracotta)
                    )
                    Text(
                        text = if (tutorialDone) "+$capturedCount Captured! Opening Tsoro…" else stringResource(R.string.tutorial_tap_pit),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (tutorialDone) FontWeight.Bold else FontWeight.Medium),
                        color = if (tutorialDone) neu.emerald else neu.ink
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 4-pit carved dark mukwa tutorial board matching the live Tsoro 4-Row game
            CarvedWoodBoardFrame(
                woodTextureRes = R.drawable.img_tex_mukwa_dark,
                showAfricanReliefBorder = true,
                framePadding = 16.dp,
                cornerRadius = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Opponent top row (2 pits)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        GamePit(
                            stoneCount = topStones[0],
                            skin = skin,
                            isInteractive = false,
                            pitSeed = 10,
                            testTagName = "tutorial_top_0",
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                        GamePit(
                            stoneCount = topStones[1],
                            skin = skin,
                            isInteractive = false,
                            isCapturedFlash = tutorialDone,
                            pitSeed = 11,
                            testTagName = "tutorial_top_1",
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    }

                    // Center divider seam
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(neu.darkShadow.copy(alpha = 0.45f))
                    )

                    // Player bottom row (2 pits)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            GamePit(
                                stoneCount = bottomStones[0],
                                skin = skin,
                                isInteractive = !tutorialDone,
                                isActiveSource = !tutorialDone,
                                pitSeed = 20,
                                testTagName = "tutorial_winning_pit",
                                onTapMove = onTapWinningPit,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (!tutorialDone) {
                                // Animated pulsing hand pointing directly at the winning pit
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 6.dp, y = (handBob + 16f).dp)
                                        .graphicsLayer {
                                            scaleX = handScale
                                            scaleY = handScale
                                        }
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(neu.terracotta),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = "Tap pit",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        GamePit(
                            stoneCount = bottomStones[1],
                            skin = skin,
                            isInteractive = false,
                            isPreviewTarget = !tutorialDone,
                            isPreviewCapture = !tutorialDone,
                            isAnimatingDrop = tutorialDone,
                            pitSeed = 21,
                            testTagName = "tutorial_target_pit",
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Captured counter pill
            NeumorphicBox(
                cornerRadius = 18.dp,
                elevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.captured_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = capturedCount.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (capturedCount > 0) neu.emerald else neu.ink
                    )
                }
            }

            if (onSkip != null && !tutorialDone) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tutorial_skip_button")
                ) {
                    Text(
                        text = "Skip to Menu",
                        style = MaterialTheme.typography.labelLarge,
                        color = neu.mutedInk
                    )
                }
            }
        }
    }
    }
}
