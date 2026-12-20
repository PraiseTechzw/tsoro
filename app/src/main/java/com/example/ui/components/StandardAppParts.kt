package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNeumorphicColors

data class SheetActionItem(
    val label: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val isDestructive: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit
)

/**
 * Standard Material 3 Action Sheet with built-in Grabber (DragHandle),
 * clearly separated destructive actions, and an explicit Cancel row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeritageActionSheet(
    title: String,
    subtitle: String? = null,
    actions: List<SheetActionItem>,
    onDismiss: () -> Unit,
    cancelLabel: String = "Cancel"
) {
    val neu = LocalNeumorphicColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = neu.surface,
        contentColor = neu.ink,
        dragHandle = { BottomSheetDefaults.DragHandle(color = neu.mutedInk.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = neu.mutedInk
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            actions.forEach { action ->
                val tint = if (action.isDestructive) neu.danger else neu.ink
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (action.isDestructive) neu.danger.copy(alpha = 0.10f)
                            else neu.recessedSurface
                        )
                        .clickable {
                            onDismiss()
                            action.onClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .let { mod -> if (action.testTag != null) mod.testTag(action.testTag) else mod },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (action.icon != null) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tint
                        )
                        if (!action.subtitle.isNullOrBlank()) {
                            Text(
                                text = action.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = neu.border, modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 14.dp)
                    .testTag("action_sheet_cancel"),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = neu.mutedInk
                )
            }
        }
    }
}

/**
 * Standard Material 3 Overflow Menu (three dots) keeping gameplay top bars calm and uncluttered.
 */
@Composable
fun HeritageOverflowMenu(
    items: List<SheetActionItem>,
    contentDescription: String = "More options",
    testTag: String = "overflow_menu_button"
) {
    val neu = LocalNeumorphicColors.current
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = contentDescription,
                tint = neu.ink
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = neu.surface
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = item.label,
                            color = if (item.isDestructive) neu.danger else neu.ink,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = item.icon?.let { iconVec ->
                        {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = if (item.isDestructive) neu.danger else neu.mutedInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        item.onClick()
                    },
                    modifier = if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier
                )
            }
        }
    }
}

/**
 * Standard Material 3 PlainTooltip wrapper around an accessible 48dp IconButton.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeritageTooltipIconButton(
    tooltip: String,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color? = null,
    testTag: String? = null
) {
    val neu = LocalNeumorphicColors.current
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = neu.ink,
                contentColor = neu.surface
            ) {
                Text(tooltip, style = MaterialTheme.typography.labelSmall)
            }
        },
        state = rememberTooltipState()
    ) {
        IconButton(
            onClick = onClick,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: neu.ink
            )
        }
    }
}

/**
 * Standard expandable Accordion row for rules, FAQs, and dense reference content.
 */
@Composable
fun HeritageAccordionItem(
    title: String,
    body: String,
    initiallyExpanded: Boolean = false,
    badge: String? = null,
    accentColor: Color? = null,
    testTag: String? = null
) {
    val neu = LocalNeumorphicColors.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "accordion_chevron"
    )
    val accent = accentColor ?: neu.terracotta

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(neu.recessedSurface)
            .border(1.dp, if (expanded) accent.copy(alpha = 0.45f) else neu.border, RoundedCornerShape(14.dp))
            .let { mod -> if (testTag != null) mod.testTag(testTag) else mod }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (expanded) accent else neu.ink
                )
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = if (expanded) accent else neu.mutedInk,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(rotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = neu.ink.copy(alpha = 0.88f),
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            )
        }
    }
}

/**
 * Standard live Search bar with magnifying glass icon and clear action.
 */
@Composable
fun HeritageSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search…",
    testTag: String = "search_bar",
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = neu.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = neu.mutedInk
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = neu.mutedInk
                    )
                }
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = neu.terracotta,
            unfocusedBorderColor = neu.border,
            focusedContainerColor = neu.recessedSurface,
            unfocusedContainerColor = neu.recessedSurface,
            cursorColor = neu.terracotta,
            focusedTextColor = neu.ink,
            unfocusedTextColor = neu.ink
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

/**
 * Persistent contextual Banner displayed across the top until resolved or dismissed.
 */
@Composable
fun HeritageBanner(
    message: String,
    isWarning: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    testTag: String = "status_banner",
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val accent = if (isWarning) neu.terracotta else neu.emerald

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = neu.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("${testTag}_action")
            )
        }
        if (onDismiss != null) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("${testTag}_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss banner",
                    tint = neu.mutedInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

data class BreadcrumbCrumb(
    val label: String,
    val onClick: (() -> Unit)? = null
)

/**
 * Navigation Breadcrumbs for 2-3+ level flows (e.g., Hub > Online > Room ABC123).
 */
@Composable
fun HeritageBreadcrumbs(
    crumbs: List<BreadcrumbCrumb>,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("breadcrumbs"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        crumbs.forEachIndexed { idx, crumb ->
            val isLast = idx == crumbs.lastIndex
            val clickableModifier = if (!isLast && crumb.onClick != null) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = crumb.onClick)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            } else {
                Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            }
            Text(
                text = crumb.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isLast) neu.ink else neu.terracotta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = clickableModifier
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = neu.mutedInk,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Overlapping Avatar Stack with optional +N overflow indicator.
 */
@Composable
fun HeritageAvatarStack(
    initials: List<String>,
    maxVisible: Int = 3,
    avatarSize: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val palette = listOf(neu.terracotta, neu.emerald, neu.amberGlow, Color(0xFF5D7B93))
    val visible = initials.take(maxVisible)
    val overflow = (initials.size - maxVisible).coerceAtLeast(0)
    val step = avatarSize * 0.65f
    val totalCount = visible.size + if (overflow > 0) 1 else 0

    Box(
        modifier = modifier
            .width(if (totalCount == 0) 0.dp else avatarSize + step * (totalCount - 1))
            .height(avatarSize)
            .semantics {
                contentDescription = "${initials.size} players active"
            }
    ) {
        visible.forEachIndexed { idx, init ->
            Box(
                modifier = Modifier
                    .offset(x = step * idx)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(palette[idx % palette.size])
                    .border(2.dp, neu.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = init.take(1).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White
                )
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset(x = step * visible.size)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(neu.ink)
                    .border(2.dp, neu.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = neu.surface
                )
            }
        }
    }
}

/**
 * In-game mastery / rating stars (strictly for match/stage performance, never for app-store review prompts).
 */
@Composable
fun HeritageRatingStars(
    earned: Int,
    maxStars: Int = 3,
    starSize: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = modifier.semantics {
            contentDescription = "$earned of $maxStars mastery stars"
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..maxStars) {
            val filled = i <= earned
            Icon(
                imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (filled) neu.amberGlow else neu.mutedInk.copy(alpha = 0.45f),
                modifier = Modifier.size(starSize)
            )
        }
    }
}

/**
 * Snapped Picker Wheel (scrolling wheel for ordered short lists such as reminder hours).
 */
@Composable
fun HeritageWheelPicker(
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val itemHeight = 44.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)))
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val centerIndex by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(centerIndex) {
        if (centerIndex != selectedIndex) {
            onSelectedIndexChanged(centerIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight * 3)
            .clip(RoundedCornerShape(16.dp))
            .background(neu.recessedSurface),
        contentAlignment = Alignment.Center
    ) {
        // Center selection highlight bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(itemHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(neu.terracotta.copy(alpha = 0.14f))
                .border(1.dp, neu.terracotta.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        )
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(options) { idx, label ->
                val isSelected = idx == centerIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable { onSelectedIndexChanged(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = if (isSelected) neu.ink else neu.mutedInk.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

/**
 * Standard Material 3 Slider row for approximate continuous settings (e.g. sound level / pace).
 */
@Composable
fun HeritageSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    testTag: String = "slider_row",
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(neu.recessedSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = neu.ink
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = neu.terracotta
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = neu.terracotta,
                activeTrackColor = neu.terracotta,
                inactiveTrackColor = neu.border
            )
        )
    }
}
