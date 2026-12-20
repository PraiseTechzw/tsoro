package com.example.progression

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.components.GameBoardContainer
import com.example.core.components.ParticleBurstOverlay
import com.example.engine.Player
import com.example.engine.TsoroEngine
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

/**
 * Interactive Daily Tactical Puzzle dialog built on a real 6x4 TsoroEngine position.
 */
@Composable
fun DailyPuzzleDialog(
    puzzle: DailyTsoroPuzzle,
    alreadySolved: Boolean,
    onSolved: (doubled: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    var showHint by remember { mutableStateOf(false) }
    var solvedNow by remember { mutableStateOf(alreadySolved) }
    var feedbackText by remember {
        mutableStateOf(
            if (alreadySolved) "Today's puzzle is solved! Come back tomorrow for a fresh board."
            else "Tap any of YOUR green-side pits to play the best capturing move."
        )
    }
    var lastChosenPit by remember { mutableIntStateOf(-1) }
    var burstKey by remember { mutableIntStateOf(0) }
    val cols = puzzle.board.rules.pitsPerRow

    Dialog(onDismissRequest = onDismiss) {
        Box(modifier = Modifier.fillMaxWidth()) {
            NeumorphicBox(
                cornerRadius = 26.dp,
                elevation = 12.dp,
                accentBorderColor = if (solvedNow) neu.emerald else neu.amberGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_puzzle_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAILY PUZZLE · +${puzzle.rewardXp} XP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = if (solvedNow) neu.emerald else neu.terracotta
                            )
                            Text(
                                text = puzzle.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close puzzle", tint = neu.mutedInk)
                        }
                    }

                    Text(
                        text = puzzle.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = neu.mutedInk
                    )

                    // Mini 6x4 interactive wood-grain board
                    GameBoardContainer(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Rival Pits",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = neu.terracotta,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                            PuzzlePitRow(
                                pits = (0 until cols).map { col ->
                                    val idx = TsoroEngine.toLoopIndex(Player.TOP, false, col, cols)
                                    idx to puzzle.board.topPits[idx]
                                },
                                isPlayerRow = false,
                                isInnerRow = false,
                                accentColor = neu.terracotta,
                                selectedPit = -1,
                                onPitClick = {}
                            )
                            PuzzlePitRow(
                                pits = (0 until cols).map { col ->
                                    val idx = TsoroEngine.toLoopIndex(Player.TOP, true, col, cols)
                                    idx to puzzle.board.topPits[idx]
                                },
                                isPlayerRow = false,
                                isInnerRow = true,
                                accentColor = neu.terracotta,
                                selectedPit = -1,
                                onPitClick = {}
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(neu.amberGlow.copy(alpha = 0.45f))
                            )

                            PuzzlePitRow(
                                pits = (0 until cols).map { col ->
                                    val idx = TsoroEngine.toLoopIndex(Player.BOTTOM, true, col, cols)
                                    idx to puzzle.board.bottomPits[idx]
                                },
                                isPlayerRow = !solvedNow,
                                isInnerRow = true,
                                accentColor = neu.emerald,
                                selectedPit = if (solvedNow) puzzle.bestPitLoopIdx else lastChosenPit,
                                onPitClick = { idx ->
                                    lastChosenPit = idx
                                    val (ok, captured) = DailyPuzzleEngine.evaluateAttempt(puzzle, idx)
                                    if (ok) {
                                        solvedNow = true
                                        burstKey++
                                        feedbackText = "Brilliant! You captured $captured pebbles for maximum gain!"
                                        onSolved(false)
                                    } else {
                                        feedbackText = "Captures $captured pebbles — you can beat that! Target ${puzzle.bestCaptureCount}+."
                                    }
                                }
                            )
                            PuzzlePitRow(
                                pits = (0 until cols).map { col ->
                                    val idx = TsoroEngine.toLoopIndex(Player.BOTTOM, false, col, cols)
                                    idx to puzzle.board.bottomPits[idx]
                                },
                                isPlayerRow = !solvedNow,
                                isInnerRow = false,
                                accentColor = neu.emerald,
                                selectedPit = if (solvedNow) puzzle.bestPitLoopIdx else lastChosenPit,
                                onPitClick = { idx ->
                                    lastChosenPit = idx
                                    val (ok, captured) = DailyPuzzleEngine.evaluateAttempt(puzzle, idx)
                                    if (ok) {
                                        solvedNow = true
                                        burstKey++
                                        feedbackText = "Brilliant! You captured $captured pebbles for maximum gain!"
                                        onSolved(false)
                                    } else {
                                        feedbackText = "Captures $captured pebbles — you can beat that! Target ${puzzle.bestCaptureCount}+."
                                    }
                                }
                            )
                            Text(
                                text = "Your Pits (tap to sow counter-clockwise)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = neu.emerald,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                        }
                    }

                    NeumorphicBox(isInset = true, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (solvedNow) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (solvedNow) neu.emerald else neu.amberGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = feedbackText,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = neu.ink
                            )
                        }
                    }

                    if (showHint && !solvedNow) {
                        Text(
                            text = "Hint: ${puzzle.hint}",
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.terracotta,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    if (solvedNow && !alreadySolved) {
                        NeumorphicButton(
                            onClick = { onSolved(true) },
                            cornerRadius = 14.dp,
                            surfaceColor = neu.amberGlow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("puzzle_double_xp_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF2B1B05),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Watch Ad · Claim +${puzzle.rewardXp} Extra XP",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF2B1B05)
                                )
                            }
                        }
                    } else if (!solvedNow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeumorphicButton(
                                onClick = { showHint = true },
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("puzzle_hint_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = neu.amberGlow, modifier = Modifier.size(17.dp))
                                    Text("Show Hint", color = neu.ink, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            NeumorphicButton(
                                onClick = onDismiss,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(48.dp)
                            ) {
                                Text("Later", color = neu.mutedInk, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(2.dp))
                        NeumorphicButton(
                            onClick = onDismiss,
                            cornerRadius = 14.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Done", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            if (burstKey > 0) {
                ParticleBurstOverlay(
                    triggerKey = burstKey,
                    originYFraction = 0.42f,
                    particleCount = 30,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }
}

@Composable
private fun PuzzlePitRow(
    pits: List<Pair<Int, Int>>,
    isPlayerRow: Boolean,
    isInnerRow: Boolean,
    accentColor: Color,
    selectedPit: Int,
    onPitClick: (Int) -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        pits.forEach { (loopIdx, count) ->
            val enabled = isPlayerRow && count > 0
            val isSelected = loopIdx == selectedPit
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            isSelected -> accentColor.copy(alpha = 0.30f)
                            count == 0 -> neu.darkShadow.copy(alpha = if (neu.isDark) 0.35f else 0.14f)
                            isInnerRow -> accentColor.copy(alpha = 0.14f)
                            else -> neu.elevatedSurface
                        }
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = when {
                            isSelected -> neu.amberGlow
                            enabled -> accentColor.copy(alpha = 0.55f)
                            else -> neu.darkShadow.copy(alpha = 0.25f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("puzzle_pit_${if (isPlayerRow) "p" else "r"}_$loopIdx")
                    .clickable(enabled = enabled) { onPitClick(loopIdx) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (count > 0) accentColor.copy(alpha = 0.85f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (count > 0) Color.White else neu.mutedInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
