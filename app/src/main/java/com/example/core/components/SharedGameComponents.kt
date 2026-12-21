package com.example.core.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import android.content.Intent
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.example.core.models.CollectionDifficulty
import com.example.core.models.MatchOutcome
import com.example.progression.MatchRewardSummary
import com.example.ui.components.HeritageRatingStars
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

@Composable
fun NeumorphicCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 7.dp,
    isInset: Boolean = false,
    accentBorderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    NeumorphicBox(
        modifier = modifier,
        cornerRadius = cornerRadius,
        elevation = elevation,
        isInset = isInset,
        accentBorderColor = accentBorderColor,
        content = content
    )
}

@Composable
fun NeumorphicToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String? = null
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = neu.ink
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = neu.emerald,
                    uncheckedThumbColor = neu.ink,
                    uncheckedTrackColor = neu.darkShadow.copy(alpha = 0.45f)
                )
            )
        }
    }
}

@Composable
fun GameBoardContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val frameTop = if (neu.isDark) Color(0xFF4F4035) else Color(0xFFB98451)
    val frameMid = if (neu.isDark) Color(0xFF332820) else Color(0xFF7A4E2A)
    val frameBot = if (neu.isDark) Color(0xFF1F1813) else Color(0xFF4E2F17)
    val brassInlay = Color(0xFFD9A648).copy(alpha = if (neu.isDark) 0.55f else 0.72f)

    NeumorphicBox(
        cornerRadius = 26.dp,
        elevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(frameTop, frameMid, frameBot),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 1100f)
                    )
                )
                .padding(7.dp)
        ) {
            // Carved hardwood frame wood-grain edge sheen + brass corner pins
            Canvas(modifier = Modifier.matchParentSize()) {
                val inset = 2.dp.toPx()
                drawRoundRect(
                    color = brassInlay,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(23.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
                val pinInset = 8.dp.toPx()
                val pinRadius = 2.4.dp.toPx()
                val corners = listOf(
                    Offset(pinInset, pinInset),
                    Offset(size.width - pinInset, pinInset),
                    Offset(pinInset, size.height - pinInset),
                    Offset(size.width - pinInset, size.height - pinInset)
                )
                corners.forEach { pt ->
                    drawCircle(Color.Black.copy(alpha = 0.42f), pinRadius * 1.15f, pt + Offset(0.7f, 0.9f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFE599), Color(0xFFB37812)),
                            center = pt - Offset(pinRadius * 0.35f, pinRadius * 0.35f),
                            radius = pinRadius * 1.4f
                        ),
                        radius = pinRadius,
                        center = pt
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(21.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (neu.isDark) {
                                listOf(Color(0xFF2B2520), Color(0xFF221D19))
                            } else {
                                listOf(Color(0xFFEBDFCD), Color(0xFFE0D1BA))
                            }
                        )
                    )
            ) {
                WoodGrainOverlay(modifier = Modifier.matchParentSize(), intensity = 1.15f)
                content()
            }
        }
    }
}

@Composable
fun PlayerProfileBanner(
    name: String,
    statusText: String,
    scoreText: String,
    accentColor: Color,
    isActive: Boolean,
    scoreLabel: String = "Score",
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val pulse = rememberInfiniteTransition(label = "active_turn_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "turn_dot_scale"
    )
    val activeScale by animateFloatAsState(
        targetValue = if (isActive) 1.018f else 0.99f,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.72f),
        label = "banner_active_scale"
    )
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    NeumorphicBox(
        isInset = !isActive,
        cornerRadius = 18.dp,
        elevation = if (isActive) 5.dp else 1.dp,
        accentBorderColor = if (isActive) accentColor.copy(alpha = 0.92f) else null,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
                alpha = if (isActive) 1f else 0.86f
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .graphicsLayer {
                                    scaleX = dotScale * 0.96f
                                    scaleY = dotScale * 0.96f
                                }
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.18f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accentColor.copy(alpha = if (isActive) 1f else 0.72f),
                                        accentColor.copy(alpha = if (isActive) 0.82f else 0.48f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) accentColor else neu.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = scoreLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
                AnimatedContent(
                    targetState = scoreText,
                    transitionSpec = {
                        (slideInVertically { -it / 2 } + fadeIn(tween(160)))
                            .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(120)))
                    },
                    label = "shared_score_anim"
                ) { txt ->
                    Text(
                        text = txt,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
fun CollectionTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    onOpenRules: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onRestart: (() -> Unit)? = null,
    backTestTag: String = "shared_back_button"
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NeumorphicButton(
            onClick = onBack,
            cornerRadius = 15.dp,
            modifier = Modifier
                .size(48.dp)
                .testTag(backTestTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = neu.ink,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onOpenRules != null) {
            NeumorphicButton(
                onClick = onOpenRules,
                cornerRadius = 15.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_rules_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = "Rules",
                    tint = neu.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (onOpenSettings != null) {
            NeumorphicButton(
                onClick = onOpenSettings,
                cornerRadius = 15.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Settings",
                    tint = neu.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (onRestart != null) {
            NeumorphicButton(
                onClick = onRestart,
                cornerRadius = 15.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_restart_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = "Restart",
                    tint = neu.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SharedGameActionBar(
    canUndo: Boolean,
    onUndo: () -> Unit,
    onToggleHistory: (() -> Unit)? = null,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    darkMode: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    undoTestTag: String = "shared_undo_button"
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeumorphicButton(
            onClick = onUndo,
            enabled = canUndo,
            cornerRadius = 16.dp,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag(undoTestTag)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    tint = neu.ink,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Undo",
                    style = MaterialTheme.typography.labelLarge,
                    color = neu.ink
                )
            }
        }
        if (onToggleHistory != null) {
            NeumorphicButton(
                onClick = onToggleHistory,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_history_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = "Move history",
                    tint = neu.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        NeumorphicButton(
            onClick = onToggleSound,
            cornerRadius = 16.dp,
            accentBorderColor = if (soundEnabled) neu.emerald.copy(alpha = 0.5f) else null,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = "Sound toggle",
                tint = if (soundEnabled) neu.emerald else neu.mutedInk,
                modifier = Modifier.size(20.dp)
            )
        }
        NeumorphicButton(
            onClick = onToggleHaptics,
            cornerRadius = 16.dp,
            accentBorderColor = if (hapticsEnabled) neu.emerald.copy(alpha = 0.5f) else null,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Vibration,
                contentDescription = "Haptics toggle",
                tint = if (hapticsEnabled) neu.emerald else neu.mutedInk,
                modifier = Modifier.size(20.dp)
            )
        }
        NeumorphicButton(
            onClick = onToggleTheme,
            cornerRadius = 16.dp,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = "Theme toggle",
                tint = neu.ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun DifficultySelector(
    selected: CollectionDifficulty,
    onSelect: (CollectionDifficulty) -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CollectionDifficulty.entries.forEach { diff ->
            val isSelected = diff == selected
            NeumorphicButton(
                onClick = { onSelect(diff) },
                cornerRadius = 14.dp,
                surfaceColor = if (isSelected) neu.elevatedSurface else neu.surface,
                accentBorderColor = if (isSelected) neu.terracotta else null,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("diff_${diff.name.lowercase()}")
            ) {
                Text(
                    text = diff.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) neu.terracotta else neu.ink,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TactileDiscPiece(
    color: Color,
    isKing: Boolean = false,
    isSelected: Boolean = false,
    size: Dp = 34.dp,
    elevatedScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val animScale by animateFloatAsState(
        targetValue = (if (isSelected) 1.14f else 1f) * elevatedScale,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 410f),
        label = "disc_scale"
    )
    val lighterTone = Color(
        red = (color.red + (1f - color.red) * 0.36f).coerceIn(0f, 1f),
        green = (color.green + (1f - color.green) * 0.36f).coerceIn(0f, 1f),
        blue = (color.blue + (1f - color.blue) * 0.36f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val darkerTone = Color(
        red = (color.red * 0.52f).coerceIn(0f, 1f),
        green = (color.green * 0.52f).coerceIn(0f, 1f),
        blue = (color.blue * 0.52f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val deepestTone = Color(
        red = (color.red * 0.32f).coerceIn(0f, 1f),
        green = (color.green * 0.32f).coerceIn(0f, 1f),
        blue = (color.blue * 0.32f).coerceIn(0f, 1f),
        alpha = 1f
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
            }
    ) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Selection radiant halo
        if (isSelected) {
            drawCircle(
                color = neu.amberGlow.copy(alpha = 0.36f),
                radius = r * 1.14f,
                center = center
            )
            drawCircle(
                color = neu.amberGlow,
                radius = r * 1.00f,
                center = center,
                style = Stroke(width = r * 0.13f)
            )
        }

        val bodyR = if (isSelected) r * 0.84f else r * 0.90f
        val baseYShift = if (isKing) bodyR * 0.08f else 0f
        val liftShift = if (isSelected || elevatedScale > 1.05f) r * 0.24f else r * 0.11f

        // Multi-layer grounded contact shadow (drops deeper when lifted)
        drawOval(
            color = Color.Black.copy(alpha = 0.24f),
            topLeft = Offset(center.x - bodyR * 0.94f + liftShift * 0.3f, center.y - bodyR * 0.72f + liftShift + baseYShift),
            size = androidx.compose.ui.geometry.Size(bodyR * 1.96f, bodyR * 1.68f)
        )
        drawOval(
            color = Color.Black.copy(alpha = 0.34f),
            topLeft = Offset(center.x - bodyR * 0.88f + liftShift * 0.18f, center.y - bodyR * 0.78f + liftShift * 0.58f + baseYShift),
            size = androidx.compose.ui.geometry.Size(bodyR * 1.78f, bodyR * 1.56f)
        )

        fun drawDiscBody(yCenter: Float, discRadius: Float, isUpperKingDisc: Boolean) {
            // 3D extruded cylindrical side skirt with subtle bevel highlight
            val skirtDepth = discRadius * (if (isUpperKingDisc) 0.17f else 0.20f)
            drawOval(
                brush = Brush.horizontalGradient(
                    colors = listOf(darkerTone, deepestTone, color.copy(alpha = 0.95f), deepestTone),
                    startX = center.x - discRadius,
                    endX = center.x + discRadius
                ),
                topLeft = Offset(center.x - discRadius, yCenter - discRadius * 0.84f + skirtDepth),
                size = androidx.compose.ui.geometry.Size(discRadius * 2f, discRadius * 1.72f)
            )
            // Ribbed lathe groove ring along side thickness
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(center.x - discRadius * 0.96f, yCenter - discRadius * 0.80f + skirtDepth * 0.75f),
                size = androidx.compose.ui.geometry.Size(discRadius * 1.92f, discRadius * 1.64f),
                style = Stroke(width = discRadius * 0.045f, cap = StrokeCap.Round)
            )

            // Main domed top face (slightly elliptical for natural 3D perspective)
            val faceTopLeft = Offset(center.x - discRadius * 0.98f, yCenter - discRadius * 0.90f)
            val faceSize = androidx.compose.ui.geometry.Size(discRadius * 1.96f, discRadius * 1.72f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(lighterTone, color, darkerTone),
                    center = Offset(center.x - discRadius * 0.30f, yCenter - discRadius * 0.36f),
                    radius = discRadius * 1.52f
                ),
                topLeft = faceTopLeft,
                size = faceSize
            )

            // Gold metallic outer rim bevel on King discs
            if (isUpperKingDisc) {
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFF2B2), Color(0xFFD99A2B), Color(0xFF9C6610)),
                        start = Offset(center.x - discRadius, yCenter - discRadius),
                        end = Offset(center.x + discRadius, yCenter + discRadius)
                    ),
                    topLeft = faceTopLeft,
                    size = faceSize,
                    style = Stroke(width = discRadius * 0.10f)
                )
            }

            // Concentric carved lathe grooves
            drawOval(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(center.x - discRadius * 0.76f, yCenter - discRadius * 0.69f),
                size = androidx.compose.ui.geometry.Size(discRadius * 1.52f, discRadius * 1.32f),
                style = Stroke(width = discRadius * 0.08f)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(center.x - discRadius * 0.67f, yCenter - discRadius * 0.62f),
                size = androidx.compose.ui.geometry.Size(discRadius * 1.34f, discRadius * 1.16f),
                style = Stroke(width = discRadius * 0.045f)
            )
            drawOval(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(center.x - discRadius * 0.48f, yCenter - discRadius * 0.45f),
                size = androidx.compose.ui.geometry.Size(discRadius * 0.96f, discRadius * 0.84f),
                style = Stroke(width = discRadius * 0.04f)
            )

            // Specular glossy upper-left crescent + pinpoint gleam
            drawOval(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(center.x - discRadius * 0.56f, yCenter - discRadius * 0.64f),
                size = androidx.compose.ui.geometry.Size(discRadius * 0.56f, discRadius * 0.28f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.68f),
                radius = discRadius * 0.08f,
                center = Offset(center.x - discRadius * 0.34f, yCenter - discRadius * 0.48f)
            )
        }

        if (isKing) {
            // Lower stacked disc of the 3D Double-Deck King
            drawDiscBody(yCenter = center.y + bodyR * 0.08f, discRadius = bodyR * 0.98f, isUpperKingDisc = false)
            // Soft shadow cast onto lower disc by upper disc
            drawOval(
                color = Color.Black.copy(alpha = 0.35f),
                topLeft = Offset(center.x - bodyR * 0.94f, center.y - bodyR * 0.88f),
                size = androidx.compose.ui.geometry.Size(bodyR * 1.88f, bodyR * 1.56f)
            )
            // Upper gold-rimmed King disc
            val kingY = center.y - bodyR * 0.14f
            drawDiscBody(yCenter = kingY, discRadius = bodyR * 0.92f, isUpperKingDisc = true)

            // Detailed Sculpted Golden Crown emblem on top face
            val crownColor = Color(0xFFFFD166)
            val crownShadow = Color(0xFF7A4B00)
            val crownHighlight = Color(0xFFFFF7C2)
            val cw = bodyR * 0.48f
            val ch = bodyR * 0.31f
            val cy = kingY - bodyR * 0.02f
            val crown = Path().apply {
                moveTo(center.x - cw, cy + ch * 0.60f)
                lineTo(center.x - cw * 1.06f, cy - ch * 0.44f)
                lineTo(center.x - cw * 0.40f, cy + ch * 0.04f)
                lineTo(center.x, cy - ch * 0.78f)
                lineTo(center.x + cw * 0.40f, cy + ch * 0.04f)
                lineTo(center.x + cw * 1.06f, cy - ch * 0.44f)
                lineTo(center.x + cw, cy + ch * 0.60f)
                close()
            }
            drawPath(
                path = crown,
                color = crownShadow.copy(alpha = 0.70f),
                style = Stroke(width = bodyR * 0.12f, join = StrokeJoin.Round)
            )
            drawPath(
                path = crown,
                brush = Brush.verticalGradient(listOf(crownHighlight, crownColor, Color(0xFFC98A1B)))
            )
            drawPath(
                path = crown,
                color = crownHighlight,
                style = Stroke(width = bodyR * 0.045f, join = StrokeJoin.Round)
            )
            drawCircle(crownHighlight, bodyR * 0.07f, Offset(center.x, cy - ch * 0.78f))
            drawCircle(crownHighlight, bodyR * 0.055f, Offset(center.x - cw * 1.02f, cy - ch * 0.44f))
            drawCircle(crownHighlight, bodyR * 0.055f, Offset(center.x + cw * 1.02f, cy - ch * 0.44f))
        } else {
            val yCenter = center.y - bodyR * 0.04f
            drawDiscBody(yCenter = yCenter, discRadius = bodyR, isUpperKingDisc = false)

            // Subtle carved crown emblem matching the turned wooden Draft thumbnail pieces
            val cw = bodyR * 0.40f
            val ch = bodyR * 0.24f
            val cy = yCenter - bodyR * 0.02f
            val etchedCrown = Path().apply {
                moveTo(center.x - cw, cy + ch * 0.58f)
                lineTo(center.x - cw * 1.04f, cy - ch * 0.42f)
                lineTo(center.x - cw * 0.38f, cy + ch * 0.06f)
                lineTo(center.x, cy - ch * 0.72f)
                lineTo(center.x + cw * 0.38f, cy + ch * 0.06f)
                lineTo(center.x + cw * 1.04f, cy - ch * 0.42f)
                lineTo(center.x + cw, cy + ch * 0.58f)
                close()
            }
            drawPath(
                path = etchedCrown,
                color = deepestTone.copy(alpha = 0.58f),
                style = Stroke(width = bodyR * 0.075f, join = StrokeJoin.Round)
            )
            drawPath(
                path = etchedCrown,
                color = lighterTone.copy(alpha = 0.28f),
                style = Stroke(width = bodyR * 0.03f, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun MoveHistoryPanel(
    moves: List<String>,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 24.dp,
            elevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Move History",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                if (moves.isEmpty()) {
                    Text(
                        text = "No moves yet. Make your opening play!",
                        style = MaterialTheme.typography.bodySmall,
                        color = neu.mutedInk
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moves.forEachIndexed { idx, line ->
                            NeumorphicBox(
                                isInset = true,
                                cornerRadius = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${idx + 1}. $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = neu.ink,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
                NeumorphicButton(
                    onClick = onDismiss,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close", color = neu.ink, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun GameResultDialog(
    title: String,
    subtitle: String,
    outcome: MatchOutcome,
    statsLines: List<Pair<String, String>>,
    onRematch: () -> Unit,
    onBackToHub: () -> Unit,
    matchReward: MatchRewardSummary? = null,
    onDoubleMatchXpAd: (() -> Unit)? = null,
    masteryStars: Int? = null,
    xpBreakdown: String? = null,
    shareText: String? = null,
    isPremium: Boolean = false,
    rematchLabel: String = "Play Again",
    backLabel: String = "Back to Games Hub"
) {
    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val accent = when (outcome) {
        MatchOutcome.WIN -> neu.emerald
        MatchOutcome.LOSS -> neu.terracotta
        MatchOutcome.DRAW -> neu.amberGlow
    }
    val stickerKind = when (outcome) {
        MatchOutcome.WIN -> StickerKind.VICTORY_TROPHY
        MatchOutcome.LOSS -> StickerKind.SHIELD_RETRY
        MatchOutcome.DRAW -> StickerKind.DRAW_BALANCE
    }
    val outcomeTag = when (outcome) {
        MatchOutcome.WIN -> "MATCH COMPLETE · VICTORY"
        MatchOutcome.LOSS -> "MATCH COMPLETE · KEEP CLIMBING"
        MatchOutcome.DRAW -> "MATCH COMPLETE · DRAW"
    }
    val pulse = rememberInfiniteTransition(label = "result_trophy")
    val scale by pulse.animateFloat(
        initialValue = if (outcome == MatchOutcome.WIN) 0.96f else 0.98f,
        targetValue = if (outcome == MatchOutcome.WIN) 1.07f else 1.02f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "trophy_scale"
    )
    val tilt by pulse.animateFloat(
        initialValue = if (outcome == MatchOutcome.WIN) -4f else -1f,
        targetValue = if (outcome == MatchOutcome.WIN) 4f else 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "trophy_tilt"
    )
    val dialogPop = remember { Animatable(0.86f) }
    val dialogAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { dialogAlpha.animateTo(1f, tween(220)) }
    LaunchedEffect(Unit) { dialogPop.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 360f)) }

    val resolvedStars = masteryStars ?: when (outcome) {
        MatchOutcome.WIN -> 3
        MatchOutcome.DRAW -> 2
        MatchOutcome.LOSS -> 1
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            NeumorphicBox(
                cornerRadius = 28.dp,
                elevation = 14.dp,
                accentBorderColor = accent.copy(alpha = 0.48f),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .heightIn(max = 660.dp)
                    .graphicsLayer {
                        scaleX = dialogPop.value
                        scaleY = dialogPop.value
                        alpha = dialogAlpha.value
                    }
                    .testTag("shared_result_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = outcomeTag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        textAlign = TextAlign.Center
                    )
                    TsoroStickerBadge(
                        kind = stickerKind,
                        size = 76.dp,
                        tiltDegrees = tilt,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.ink,
                        textAlign = TextAlign.Center
                    )
                    if (outcome == MatchOutcome.WIN || masteryStars != null) {
                        HeritageRatingStars(
                            earned = resolvedStars.coerceIn(0, 3),
                            maxStars = 3,
                            starSize = 24.dp
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk,
                        textAlign = TextAlign.Center
                    )
                    HeritageChevronDivider(color = accent.copy(alpha = 0.28f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        statsLines.forEach { (label, value) ->
                            NeumorphicBox(
                                isInset = true,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = neu.mutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (matchReward != null) {
                        NeumorphicBox(
                            isInset = true,
                            cornerRadius = 14.dp,
                            accentBorderColor = if (matchReward.leveledUp || matchReward.newlyUnlocked.isNotEmpty()) neu.amberGlow else neu.emerald.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("match_reward_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = neu.amberGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "+${matchReward.earnedXp} XP" + if (matchReward.doubleXpClaimed) " (2×!)" else "",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = neu.ink
                                        )
                                    }
                                    Text(
                                        text = if (matchReward.leveledUp) "LVL ${matchReward.newLevel} UP!" else matchReward.newRankTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (matchReward.leveledUp) neu.emerald else neu.mutedInk
                                    )
                                }
                                val breakdownLine = xpBreakdown ?: buildString {
                                    append("Base +${matchReward.baseXp}")
                                    if (matchReward.captureXp > 0) append(" · Captures +${matchReward.captureXp}")
                                    if (matchReward.streakBonusXp > 0) append(" · Streak +${matchReward.streakBonusXp}")
                                }
                                Text(
                                    text = breakdownLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = neu.mutedInk,
                                    textAlign = TextAlign.Center
                                )
                                if (matchReward.newlyUnlocked.isNotEmpty()) {
                                    Text(
                                        text = "Unlocked: ${matchReward.newlyUnlocked.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = neu.terracotta,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        if (!matchReward.doubleXpClaimed && onDoubleMatchXpAd != null) {
                            NeumorphicButton(
                                onClick = onDoubleMatchXpAd,
                                cornerRadius = 14.dp,
                                surfaceColor = neu.amberGlow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("shared_double_xp_ad_button")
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
                                        text = if (isPremium) {
                                            "Claim 2× XP · Royal (+${matchReward.earnedXp})"
                                        } else {
                                            "Watch Ad · 2× XP (+${matchReward.earnedXp})"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF2B1B05),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    NeumorphicButton(
                        onClick = onRematch,
                        cornerRadius = 16.dp,
                        surfaceColor = neu.emerald,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("shared_rematch_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = rematchLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!shareText.isNullOrBlank()) {
                            NeumorphicButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Match Result"))
                                },
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("shared_share_result_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share result",
                                        tint = neu.terracotta,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Share",
                                        color = neu.ink,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                        NeumorphicButton(
                            onClick = onBackToHub,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("shared_hub_button")
                        ) {
                            Text(
                                text = backLabel,
                                color = neu.ink,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (outcome == MatchOutcome.WIN || matchReward?.leveledUp == true) {
                ParticleBurstOverlay(
                    triggerKey = if (matchReward?.leveledUp == true) 2 else 1,
                    originYFraction = 0.22f,
                    particleCount = 36,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }
}

@Composable
fun GameRulesDialog(
    title: String,
    sections: List<Pair<String, String>>,
    note: String? = null,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 24.dp,
            elevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sections.forEach { (heading, body) ->
                        NeumorphicBox(isInset = true, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(heading, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.terracotta)
                                Text(body, style = MaterialTheme.typography.bodySmall, color = neu.ink)
                            }
                        }
                    }
                    if (!note.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )
                    }
                }
                NeumorphicButton(
                    onClick = onDismiss,
                    cornerRadius = 16.dp,
                    surfaceColor = neu.terracotta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Got It", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
