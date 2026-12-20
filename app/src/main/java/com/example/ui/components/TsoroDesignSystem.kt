package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroBorder
import com.example.ui.theme.TsoroRadius
import com.example.ui.theme.TsoroSpacing

/**
 * Reusable heritage section header with optional trailing count/action label.
 */
@Composable
fun HeritageSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.size(TsoroSpacing.xs))
            trailing()
        }
    }
}

/**
 * Clean high-contrast status badge / pill.
 */
@Composable
fun HeritagePill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (filled) accentColor else accentColor.copy(alpha = 0.16f))
            .then(
                if (!filled) Modifier.border(TsoroBorder.hairline, accentColor.copy(alpha = 0.45f), CircleShape)
                else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (filled) Color.White else accentColor,
            maxLines = 1
        )
    }
}

/**
 * Accessible empty state card with icon, message, and optional hint.
 */
@Composable
fun HeritageEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = TsoroRadius.card,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TsoroSpacing.lg, vertical = TsoroSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TsoroSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(neu.amberGlow.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = neu.amberGlow,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = neu.mutedInk,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Reusable confirmation dialog for destructive or important actions (e.g., resetting stats or restarting an active match).
 */
@Composable
fun HeritageConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String = "Cancel",
    isDestructive: Boolean = false,
    confirmTestTag: String = "confirm_dialog_yes",
    cancelTestTag: String = "confirm_dialog_cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val confirmBg = if (isDestructive) neu.danger else neu.emerald

    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = TsoroRadius.dialog,
            elevation = 8.dp,
            accentBorderColor = if (isDestructive) neu.danger.copy(alpha = 0.65f) else neu.border,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("heritage_confirm_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(TsoroSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TsoroSpacing.sm)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = neu.mutedInk
                )
                Spacer(modifier = Modifier.height(TsoroSpacing.xxs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TsoroSpacing.xs)
                ) {
                    NeumorphicButton(
                        onClick = onDismiss,
                        cornerRadius = TsoroRadius.button,
                        surfaceColor = neu.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(cancelTestTag)
                    ) {
                        Text(
                            text = cancelLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = neu.ink
                        )
                    }
                    NeumorphicButton(
                        onClick = onConfirm,
                        cornerRadius = TsoroRadius.button,
                        surfaceColor = confirmBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(confirmTestTag)
                    ) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
