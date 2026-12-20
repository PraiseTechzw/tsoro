package com.example.features.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.components.AnimatedGameBoardPreview
import com.example.core.models.GameId
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

data class GameGuideDetail(
    val layout: String,
    val movement: String,
    val objective: String,
    val controls: String
)

fun guideDetailForGame(gameId: GameId): GameGuideDetail = when (gameId) {
    GameId.TSORO_FOUR_ROW -> GameGuideDetail(
        layout = "Four carved rows total (2 rows per player, 6 or 8 pits per row) filled with 2 or 3 nhodo pebbles per pit.",
        movement = "Tap any non-empty pit on your side to sow counter-clockwise strictly around your own two rows. Occupied landings trigger Cascades; empty front-row landings capture both opposite enemy pits.",
        objective = "Capture more nhodo pebbles before either player runs out of valid moves.",
        controls = "Tap to move immediately, or press & hold a pit to preview the exact landing ring, cascades, and captures."
    )
    GameId.YEMATATU -> GameGuideDetail(
        layout = "Authentic 7-point Shona triangular board: Apex, 3 mid-row points, and 3 base points forming 5 straight winning lines.",
        movement = "Players first place 3 pieces each in turns. Afterward, slide along connected lines or jump straight over an adjacent piece into an empty point (no capture).",
        objective = "First player to align all 3 pieces on one straight connected line wins.",
        controls = "Tap a node to place or select your piece; glowing dots highlight every legal destination."
    )
    GameId.YEMUTWELVE -> GameGuideDetail(
        layout = "Three concentric squares joined by orthogonal spokes and optional corner diagonals (24 intersections, 12 or 9 stones per side).",
        movement = "Place stones first, then slide to adjacent intersections. Forming 3 in a straight line (a mill) lets you remove 1 enemy stone. Down to 3 stones unlocks flying anywhere.",
        objective = "Reduce your opponent to 2 stones or block all of their legal moves.",
        controls = "Configurable house rules for diagonals, protected mills, piece count, and standoff draws."
    )
    GameId.DRAFT -> GameGuideDetail(
        layout = "Standard 8×8 checkerboard with 32 playable dark squares, 12 pieces per player, and 2 empty central rows.",
        movement = "Move diagonally forward 1 square. Mandatory & maximum capture chains jump multiple enemy discs. Reaching the back rank crowns a King (Short or Flying per rules).",
        objective = "Capture all enemy pieces or leave your opponent with zero legal moves.",
        controls = "Tap a piece to see legal moves. Optional Kufuridza (Blowing), Practice hints, and House Rules presets included."
    )
}

@Composable
fun GamePreviewModal(
    game: GameId,
    drawableRes: Int,
    hasSavedMatch: Boolean,
    onPlay: () -> Unit,
    onOpenFullGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val detail = guideDetailForGame(game)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 18.dp)
                .testTag("game_preview_modal")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header artwork + close button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                    ) {
                        Image(
                            painter = painterResource(id = drawableRes),
                            contentDescription = game.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.80f))
                                    )
                                )
                        )
                        NeumorphicButton(
                            onClick = onDismiss,
                            cornerRadius = 14.dp,
                            surfaceColor = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(48.dp)
                                .testTag("preview_modal_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = game.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Text(
                                text = "${game.playerCountLabel} · ${game.estimatedMinutes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Live Animated Board Layout & Movement Demo
                        AnimatedGameBoardPreview(
                            gameId = game,
                            showCaption = true,
                            compact = true
                        )

                        // Mode tags
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            game.modes.forEach { mode ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(neu.recessedSurface)
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(mode, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = neu.ink)
                                }
                            }
                        }

                        PreviewDetailCard("Board Layout", detail.layout)
                        PreviewDetailCard("Movement & Rules", detail.movement)
                        PreviewDetailCard("How to Win", detail.objective)
                        PreviewDetailCard("Controls & AI", "${detail.controls}\nTiers: ${game.difficultyLabel}")
                    }
                }

                // Pinned Bottom Action Bar (always visible & thumb-reachable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(neu.surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        onClick = onOpenFullGuide,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("preview_modal_guide_${game.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = neu.ink, modifier = Modifier.size(18.dp))
                            Text("Full Guide", color = neu.ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    NeumorphicButton(
                        onClick = onPlay,
                        cornerRadius = 16.dp,
                        surfaceColor = neu.terracotta,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(52.dp)
                            .testTag("preview_modal_play_${game.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (hasSavedMatch) "Resume" else "Play Now",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewDetailCard(title: String, body: String) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(isInset = true, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.terracotta
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = neu.mutedInk
            )
        }
    }
}
