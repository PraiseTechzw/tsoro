package com.example.features.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameId
import com.example.ui.components.HeritageSearchBar
import com.example.ui.components.SheetActionItem
import com.example.ui.theme.LocalNeumorphicColors
import kotlinx.coroutines.delay

internal data class HubTabBadge(
    val count: Int = 0,
    val showDot: Boolean = false
)

/**
 * Floating, rounded, translucent pill tab bar with:
 * - Scroll-responsive shrinking/tucking
 * - Spring-animated reacting icons
 * - Clear live badges (count or subtle dot)
 * - Long-press shortcut menus on every tab
 * - Light haptic feedback on tap/long-press
 * - Thumb-reach Search button + Tap-to-Top support
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FloatingPillTabBar(
    activeTab: HubTab,
    isCompact: Boolean,
    hapticsEnabled: Boolean,
    badges: Map<HubTab, HubTabBadge>,
    shortcutsForTab: (HubTab) -> List<SheetActionItem>,
    onSelectTab: (HubTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val haptics = LocalHapticFeedback.current

    val pillHeight by animateDpAsState(
        targetValue = if (isCompact) 54.dp else 64.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "floating_pill_height"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isCompact) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_pill_scale"
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (isCompact) 0f else 1f,
        animationSpec = tween(160),
        label = "floating_pill_label_alpha"
    )

    val pillBrush = Brush.verticalGradient(
        listOf(
            neu.surface.copy(alpha = if (neu.isDark) 0.88f else 0.90f),
            neu.recessedSurface.copy(alpha = if (neu.isDark) 0.94f else 0.96f)
        )
    )

    Row(
        modifier = modifier
            .scale(pillScale)
            .height(pillHeight)
            .shadow(
                elevation = if (isCompact) 10.dp else 16.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(RoundedCornerShape(32.dp))
            .background(pillBrush)
            .border(
                width = 1.dp,
                color = if (neu.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                shape = RoundedCornerShape(32.dp)
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HubTab.entries.forEach { tab ->
            val selected = activeTab == tab
            val badge = badges[tab] ?: HubTabBadge()
            var showShortcuts by remember(tab) { mutableStateOf(false) }
            var tapPulse by remember(tab) { mutableStateOf(false) }

            LaunchedEffect(tapPulse) {
                if (tapPulse) {
                    delay(140)
                    tapPulse = false
                }
            }

            val iconScale by animateFloatAsState(
                targetValue = when {
                    tapPulse -> 1.28f
                    selected -> 1.12f
                    else -> 1f
                },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "tab_icon_scale_${tab.name}"
            )
            val iconTilt by animateFloatAsState(
                targetValue = if (tapPulse) -9f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "tab_icon_tilt_${tab.name}"
            )

            val iconVec = when (tab) {
                HubTab.GAMES -> Icons.Rounded.GridView
                HubTab.QUESTS -> Icons.Rounded.LocalFireDepartment
                HubTab.STATS -> Icons.Rounded.BarChart
                HubTab.SETTINGS -> Icons.Rounded.Settings
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (selected) neu.terracotta else Color.Transparent)
                        .combinedClickable(
                            onClick = {
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                tapPulse = true
                                onSelectTab(tab)
                            },
                            onLongClick = {
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                showShortcuts = true
                            }
                        )
                        .semantics {
                            contentDescription = if (badge.count > 0) {
                                "${tab.label}, ${badge.count} updates"
                            } else {
                                tab.label
                            }
                        }
                        .testTag("hub_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = if (selected) Color.White else neu.mutedInk,
                                modifier = Modifier
                                    .size(if (isCompact) 21.dp else 19.dp)
                                    .scale(iconScale)
                                    .rotate(iconTilt)
                            )
                            if (!selected && (badge.count > 0 || badge.showDot)) {
                                if (badge.count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(start = 10.dp)
                                            .clip(CircleShape)
                                            .background(neu.amberGlow)
                                            .border(1.dp, neu.surface, CircleShape)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                            .testTag("hub_badge_${tab.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = if (badge.count > 9) "9+" else badge.count.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                lineHeight = 9.sp
                                            ),
                                            color = Color(0xFF281904)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(neu.terracotta)
                                            .border(1.dp, neu.surface, CircleShape)
                                            .testTag("hub_badge_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        if (!isCompact) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else neu.mutedInk,
                                maxLines = 1,
                                modifier = Modifier.alpha(labelAlpha)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = showShortcuts,
                    onDismissRequest = { showShortcuts = false },
                    containerColor = neu.surface
                ) {
                    shortcutsForTab(tab).forEach { shortcut ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = shortcut.label,
                                    color = if (shortcut.isDestructive) neu.danger else neu.ink,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = shortcut.icon?.let { iv ->
                                {
                                    Icon(
                                        imageVector = iv,
                                        contentDescription = null,
                                        tint = if (shortcut.isDestructive) neu.danger else neu.terracotta,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                showShortcuts = false
                                shortcut.onClick()
                            }
                        )
                    }
                }
            }
        }

        // Thumb-reach Search icon embedded right inside the floating pill
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable {
                    if (hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onOpenSearch()
                }
                .testTag("hub_bottom_search_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search games and rules",
                tint = neu.ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Main action button that smoothly grows into a compact Quick-Play launch menu.
 */
@Composable
internal fun QuickPlayMorphMenu(
    expanded: Boolean,
    savedGame: GameId?,
    onDismiss: () -> Unit,
    onResumeGame: (GameId) -> Unit,
    onOpenGame: (GameId) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current

    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy), expandFrom = Alignment.Bottom) +
            scaleIn(initialScale = 0.85f) + fadeIn(tween(140)),
        exit = shrinkVertically(tween(140), shrinkTowards = Alignment.Bottom) +
            scaleOut(targetScale = 0.85f) + fadeOut(tween(120)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = neu.surface,
            shadowElevation = 14.dp,
            modifier = Modifier
                .width(214.dp)
                .border(1.dp, neu.border, RoundedCornerShape(22.dp))
                .testTag("quick_play_morph_menu")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Quick Launch",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.mutedInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
                if (savedGame != null) {
                    MorphMenuRow(
                        label = "Resume ${savedGame.shortTitle}",
                        icon = Icons.Rounded.PlayArrow,
                        accent = neu.amberGlow,
                        onClick = {
                            onDismiss()
                            onResumeGame(savedGame)
                        }
                    )
                    HorizontalDivider(color = neu.border.copy(alpha = 0.6f))
                }
                GameId.entries.forEach { game ->
                    MorphMenuRow(
                        label = game.shortTitle,
                        icon = Icons.Rounded.GridView,
                        accent = neu.terracotta,
                        onClick = {
                            onDismiss()
                            onOpenGame(game)
                        }
                    )
                }
                HorizontalDivider(color = neu.border.copy(alpha = 0.6f))
                MorphMenuRow(
                    label = "Rules Guide",
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    accent = neu.emerald,
                    onClick = {
                        onDismiss()
                        onOpenGuide()
                    }
                )
            }
        }
    }
}

@Composable
internal fun QuickPlayFabButton(
    expanded: Boolean,
    hapticsEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val haptics = LocalHapticFeedback.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "fab_morph_rotation"
    )

    Surface(
        shape = CircleShape,
        color = if (expanded) neu.ink else neu.emerald,
        shadowElevation = 12.dp,
        modifier = modifier
            .size(56.dp)
            .clickable {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onToggle()
            }
            .testTag("quick_play_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                label = "fab_icon_morph"
            ) { isOpen ->
                Icon(
                    imageVector = if (isOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                    contentDescription = if (isOpen) "Close quick launch menu" else "Quick launch a game",
                    tint = if (isOpen) neu.surface else Color.White,
                    modifier = Modifier
                        .size(26.dp)
                        .rotate(if (isOpen) 0f else rotation)
                )
            }
        }
    }
}

@Composable
private fun MorphMenuRow(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = neu.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Push-over side drawer panel that sits behind the shifted main Hub canvas.
 */
@Composable
internal fun HubPushOverDrawer(
    playerName: String,
    level: Int,
    rankTitle: String,
    isDark: Boolean,
    isPremium: Boolean,
    onOpenGame: (GameId) -> Unit,
    onOpenStoneSkins: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenDailyPuzzle: () -> Unit,
    onOpenPremium: () -> Unit,
    onToggleTheme: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(268.dp)
            .background(neu.recessedSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.tsoro_launcher_art),
                contentDescription = "Tsoro emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playerName.ifBlank { "Player" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = neu.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Lvl $level · $rankTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.terracotta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = neu.border)

        Text(
            text = "GAMES",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = neu.mutedInk
        )
        GameId.entries.forEach { game ->
            DrawerItemRow(
                label = game.title,
                icon = Icons.Rounded.PlayArrow,
                tint = neu.terracotta,
                onClick = {
                    onClose()
                    onOpenGame(game)
                }
            )
        }

        HorizontalDivider(color = neu.border)

        Text(
            text = "SHORTCUTS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = neu.mutedInk
        )
        DrawerItemRow(
            label = "Daily Puzzle",
            icon = Icons.Rounded.Extension,
            tint = neu.amberGlow,
            onClick = {
                onClose()
                onOpenDailyPuzzle()
            }
        )
        DrawerItemRow(
            label = "Stone Skins",
            icon = Icons.Rounded.Palette,
            tint = neu.terracotta,
            onClick = {
                onClose()
                onOpenStoneSkins()
            }
        )
        DrawerItemRow(
            label = "Rules Guide",
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            tint = neu.emerald,
            onClick = {
                onClose()
                onOpenGuide()
            }
        )
        DrawerItemRow(
            label = if (isDark) "Switch to Light Stone" else "Switch to Dark Stone",
            icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            tint = neu.ink,
            onClick = onToggleTheme
        )
        if (!isPremium) {
            DrawerItemRow(
                label = "Royal Membership",
                icon = Icons.Rounded.WorkspacePremium,
                tint = Color(0xFFD99A2B),
                onClick = {
                    onClose()
                    onOpenPremium()
                }
            )
        }
    }
}

@Composable
private fun DrawerItemRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = neu.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Bottom-anchored thumb-reach Search sheet searching games, rules text, and recent history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HubQuickSearchSheet(
    collection: CollectionPreferencesSnapshot,
    onOpenGame: (GameId) -> Unit,
    onOpenGuide: (GameId?) -> Unit,
    onJumpToStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val needle = query.trim()

    val gameHits = remember(needle) {
        GameId.entries.filter { game ->
            val detail = guideDetailForGame(game)
            needle.isEmpty() ||
                game.title.contains(needle, true) ||
                detail.movement.contains(needle, true) ||
                detail.objective.contains(needle, true)
        }
    }
    val historyHits = remember(needle, collection.recentHistory) {
        if (needle.isEmpty()) emptyList()
        else collection.recentHistory.filter { entry ->
            entry.summary.contains(needle, true) ||
                entry.resolvedOpponent.contains(needle, true) ||
                entry.modeLabel.contains(needle, true)
        }.take(4)
    }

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
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Quick Search",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )

            gameHits.forEach { game ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(neu.recessedSurface)
                        .clickable {
                            onDismiss()
                            onOpenGame(game)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = game.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                        Text(
                            text = "${game.playerCountLabel} · ${game.estimatedMinutes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )
                    }
                    Text(
                        text = "Rules",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = neu.terracotta,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onOpenGuide(game)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (historyHits.isNotEmpty()) {
                Text(
                    text = "Matching Matches",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.mutedInk
                )
                historyHits.forEach { hit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(neu.recessedSurface)
                            .clickable {
                                onDismiss()
                                onJumpToStats()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${hit.resolvedOpponent} · ${hit.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = neu.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = hit.outcome.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.emerald
                        )
                    }
                }
            }

            // Bottom-anchored search input right in thumb reach
            HeritageSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search games, rules, or matches…",
                testTag = "hub_quick_search_input"
            )
        }
    }
}
