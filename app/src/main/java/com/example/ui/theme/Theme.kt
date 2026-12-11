package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SpinEvoDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ArenaVoidBg,
    primaryContainer = ArenaSurfaceElevated,
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = ArenaSurfaceCard,
    onSecondaryContainer = NeonMagenta,
    tertiary = NeonGold,
    onTertiary = ArenaVoidBg,
    background = ArenaVoidBg,
    onBackground = TextPrimary,
    surface = ArenaDeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = ArenaSurfaceCard,
    onSurfaceVariant = TextSecondary,
    outline = ArenaBorderGlow,
    error = NeonDangerRed,
    onError = TextPrimary
)

@Composable
fun SpinEvoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SpinEvoDarkColorScheme,
        typography = SpinEvoTypography,
        content = content
    )
}
