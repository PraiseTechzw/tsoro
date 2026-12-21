package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.models.GameId
import com.example.engine.AiDifficulty
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

private fun setupDrawableForGame(gameId: GameId): Int = when (gameId) {
    GameId.TSORO_FOUR_ROW -> R.drawable.img_game_tsoro_mancala_1797626172983
    GameId.DRAFT -> R.drawable.img_game_draft_1797626172684
    GameId.YEMATATU -> R.drawable.img_yematatu_clean_1797626189936
    GameId.YEMUTWELVE -> R.drawable.img_game_yemutwelve_1797626174723
}

/**
 * First-run personalization step:
 * Lets players pick their display name, starting AI difficulty, sound/haptics/theme
 * preferences (with live theme preview), and favorite starting game or full hub.
 */
@Composable
fun OnboardingSetupScreen(
    initialPlayerName: String,
    initialDifficulty: AiDifficulty,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    darkStoneMode: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    onBack: () -> Unit,
    onStartLiveTutorial: () -> Unit,
    onComplete: (playerName: String, difficulty: AiDifficulty, launchGame: GameId?) -> Unit
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    val focusManager = LocalFocusManager.current

    var playerName by remember { mutableStateOf(initialPlayerName) }
    var selectedDifficulty by remember { mutableStateOf(initialDifficulty) }
    var selectedGame by remember { mutableStateOf<GameId?>(null) }

    val greetingName = playerName.trim().ifBlank { "Player" }

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.64f,
        lightScrimAlpha = 0.14f
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeumorphicButton(
                        onClick = onBack,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("setup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = neu.ink
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF2B170B).copy(alpha = 0.84f))
                            .border(1.dp, Color(0xFFE9B44C).copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "PLAYER SETUP",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF3D9A4)
                        )
                    }

                    TextButton(
                        onClick = { onComplete(playerName.trim(), selectedDifficulty, null) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("setup_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (neu.isDark) Color(0xFFF3E2C7) else Color(0xFF3E2213)
                        )
                    }
                }

                // Scrollable Setup Form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Display Name Card
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Welcome, $greetingName",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = neu.ink
                            )
                            Text(
                                text = "Personalize your profile, AI challenge, and board feel before your first match. Everything works offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = neu.mutedInk
                            )
                            OutlinedTextField(
                                value = playerName,
                                onValueChange = { if (it.length <= 24) playerName = it },
                                label = { Text("Display Name (optional)") },
                                placeholder = { Text("e.g., Tafadzwa") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = neu.terracotta
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = neu.terracotta,
                                    unfocusedBorderColor = neu.border,
                                    focusedLabelColor = neu.terracotta,
                                    cursorColor = neu.terracotta,
                                    focusedTextColor = neu.ink,
                                    unfocusedTextColor = neu.ink
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_name_input")
                            )
                        }
                    }

                    // Experience / Starting AI Difficulty
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = neu.emerald,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Your Experience Level",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = neu.ink
                                )
                            }

                            val levels = listOf(
                                Triple(AiDifficulty.CASUAL, "Newcomer", "Relaxed AI · Learn captures & cascades"),
                                Triple(AiDifficulty.TACTICAL, "Club Player", "Smart AI · Balanced strategy matches"),
                                Triple(AiDifficulty.GRANDMASTER, "Master", "Deep AI · Competitive tactical play")
                            )

                            levels.forEach { (diff, label, subtitle) ->
                                val selected = selectedDifficulty == diff
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) neu.emerald.copy(alpha = 0.14f)
                                            else neu.recessedSurface.copy(alpha = 0.65f)
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) neu.emerald else neu.border,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedDifficulty = diff }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("setup_level_${diff.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) neu.emerald else neu.ink
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = neu.mutedInk
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "$label selected",
                                            tint = neu.emerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Board Feel & Live Preferences
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Board Feel & Appearance",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            SetupToggleRow(
                                icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                label = "Wooden Stone Sounds",
                                description = "Scoop, drop & capture audio",
                                checked = soundEnabled,
                                onToggle = onToggleSound,
                                testTag = "setup_toggle_sound"
                            )
                            SetupToggleRow(
                                icon = Icons.Rounded.Vibration,
                                label = "Tactile Haptics",
                                description = "Subtle feedback on every move",
                                checked = hapticsEnabled,
                                onToggle = onToggleHaptics,
                                testTag = "setup_toggle_haptics"
                            )
                            SetupToggleRow(
                                icon = if (darkStoneMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                label = if (darkStoneMode) "Dark Mukwa Theme" else "Warm Sand Theme",
                                description = "Tap to preview right away",
                                checked = darkStoneMode,
                                onToggle = onToggleTheme,
                                testTag = "setup_toggle_theme"
                            )
                        }
                    }

                    // Starting Destination Picker
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Where would you like to start?",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )

                            // Full Hub option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selectedGame == null) neu.terracotta.copy(alpha = 0.14f)
                                        else neu.recessedSurface.copy(alpha = 0.65f)
                                    )
                                    .border(
                                        width = if (selectedGame == null) 1.5.dp else 1.dp,
                                        color = if (selectedGame == null) neu.terracotta else neu.border,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedGame = null }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("setup_start_hub"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(neu.terracotta.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = neu.terracotta,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Full Games Hub",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = neu.ink
                                    )
                                    Text(
                                        text = "Browse all 4 games, daily quests & stats",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = neu.mutedInk
                                    )
                                }
                                if (selectedGame == null) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Full Games Hub selected",
                                        tint = neu.terracotta,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            // 2x2 Game shortcuts
                            val games = listOf(
                                GameId.TSORO_FOUR_ROW,
                                GameId.DRAFT,
                                GameId.YEMATATU,
                                GameId.YEMUTWELVE
                            )
                            games.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { game ->
                                        val isSelected = selectedGame == game
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(64.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) neu.emerald else neu.border,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable { selectedGame = game }
                                                .testTag("setup_start_${game.id}")
                                        ) {
                                            Image(
                                                painter = painterResource(id = setupDrawableForGame(game)),
                                                contentDescription = game.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = if (isSelected) 0.42f else 0.56f))
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = game.shortTitle,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "${game.title} selected",
                                                        tint = Color(0xFF7BE3B5),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        onClick = onStartLiveTutorial,
                        cornerRadius = 18.dp,
                        surfaceColor = neu.surface,
                        modifier = Modifier
                            .weight(0.95f)
                            .height(54.dp)
                            .testTag("setup_try_tutorial_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = neu.ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Try Tutorial",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val ctaText = selectedGame?.let { "Play ${it.shortTitle}" } ?: "Enter Tsoro"
                    NeumorphicButton(
                        onClick = { onComplete(playerName.trim(), selectedDifficulty, selectedGame) },
                        cornerRadius = 18.dp,
                        surfaceColor = neu.emerald,
                        modifier = Modifier
                            .weight(1.35f)
                            .height(54.dp)
                            .testTag("setup_complete_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedGame != null) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = ctaText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupToggleRow(
    icon: ImageVector,
    label: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (checked) neu.emerald.copy(alpha = 0.16f) else neu.recessedSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) neu.emerald else neu.mutedInk,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = neu.ink
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = neu.mutedInk
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = neu.emerald,
                uncheckedTrackColor = neu.recessedSurface
            )
        )
    }
}
