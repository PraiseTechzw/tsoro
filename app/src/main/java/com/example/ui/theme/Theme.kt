package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NeumorphicColors(
    val isDark: Boolean,
    val surface: Color,
    val elevatedSurface: Color,
    val recessedSurface: Color,
    val border: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val ink: Color,
    val mutedInk: Color,
    val terracotta: Color,
    val emerald: Color,
    val amberGlow: Color,
    val danger: Color
)

val LightNeumorphicColors = NeumorphicColors(
    isDark = false,
    surface = WarmSandSurface,
    elevatedSurface = WarmSandElevated,
    recessedSurface = WarmSandRecessed,
    border = WarmSandBorder,
    lightShadow = WarmSandLightShadow,
    darkShadow = WarmSandDarkShadow,
    ink = WarmSandInk,
    mutedInk = WarmSandMutedInk,
    terracotta = DeepTerracotta,
    emerald = ForestEmerald,
    amberGlow = AntiqueGold,
    danger = DangerCrimsonLight
)

val DarkNeumorphicColors = NeumorphicColors(
    isDark = true,
    surface = DarkStoneSurface,
    elevatedSurface = DarkStoneElevated,
    recessedSurface = DarkStoneRecessed,
    border = DarkStoneBorder,
    lightShadow = DarkStoneLightShadow,
    darkShadow = DarkStoneDarkShadow,
    ink = DarkStoneInk,
    mutedInk = DarkStoneMutedInk,
    terracotta = DeepTerracottaBright,
    emerald = ForestEmeraldBright,
    amberGlow = AntiqueGoldBright,
    danger = DangerCrimsonDark
)

val LocalNeumorphicColors = staticCompositionLocalOf { DarkNeumorphicColors }

private val TsoroShapes = Shapes(
    small = TsoroRadius.chipShape,
    medium = TsoroRadius.cardShape,
    large = TsoroRadius.dialogShape
)

private val TsoroLightScheme = lightColorScheme(
    primary = DeepTerracotta,
    onPrimary = Color.White,
    secondary = ForestEmerald,
    onSecondary = Color.White,
    tertiary = AntiqueGold,
    onTertiary = Color.White,
    error = DangerCrimsonLight,
    background = WarmSandSurface,
    onBackground = WarmSandInk,
    surface = WarmSandSurface,
    onSurface = WarmSandInk,
    surfaceVariant = WarmSandRecessed,
    onSurfaceVariant = WarmSandMutedInk,
    outline = WarmSandBorder
)

private val TsoroDarkScheme = darkColorScheme(
    primary = DeepTerracottaBright,
    onPrimary = Color.White,
    secondary = ForestEmeraldBright,
    onSecondary = Color.White,
    tertiary = AntiqueGoldBright,
    onTertiary = Color(0xFF1F1607),
    error = DangerCrimsonDark,
    background = DarkStoneSurface,
    onBackground = DarkStoneInk,
    surface = DarkStoneElevated,
    onSurface = DarkStoneInk,
    surfaceVariant = DarkStoneRecessed,
    onSurfaceVariant = DarkStoneMutedInk,
    outline = DarkStoneBorder
)

@Composable
fun TsoroTheme(
    darkStoneMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val neuColors = if (darkStoneMode) DarkNeumorphicColors else LightNeumorphicColors
    val colorScheme = if (darkStoneMode) TsoroDarkScheme else TsoroLightScheme

    CompositionLocalProvider(LocalNeumorphicColors provides neuColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TsoroTypography,
            shapes = TsoroShapes,
            content = content
        )
    }
}
