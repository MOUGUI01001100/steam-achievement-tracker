package com.steamtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint

/** Color tokens for the Liquid Glass design system. */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val blobs: List<Color>,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassSelection: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val sheen: Color,
    val hazeTint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val gold: Color,
    val success: Color,
    val danger: Color,
    val track: Color,
)

val DarkGlassColors = GlassColors(
    isDark = true,
    backgroundTop = Color(0xFF070B1A),
    backgroundBottom = Color(0xFF03050C),
    blobs = listOf(Color(0xCC1A6BFF), Color(0xAA7B4DFF), Color(0x8822D3C5)),
    glassFill = Color(0x1AFFFFFF),
    glassFillStrong = Color(0x29FFFFFF),
    glassSelection = Color(0x33FFFFFF),
    glassBorderTop = Color(0x66FFFFFF),
    glassBorderBottom = Color(0x0DFFFFFF),
    sheen = Color(0x14FFFFFF),
    hazeTint = Color(0x400A0F22),
    textPrimary = Color(0xF2FFFFFF),
    textSecondary = Color(0x99EBEBF5),
    textTertiary = Color(0x66EBEBF5),
    accent = Color(0xFF0A84FF),
    accentSecondary = Color(0xFF5E5CE6),
    onAccent = Color.White,
    gold = Color(0xFFFFD60A),
    success = Color(0xFF30D158),
    danger = Color(0xFFFF453A),
    track = Color(0x1FFFFFFF),
)

val LightGlassColors = GlassColors(
    isDark = false,
    backgroundTop = Color(0xFFF2F5FC),
    backgroundBottom = Color(0xFFE6EBF5),
    blobs = listOf(Color(0x995AA9FF), Color(0x80B49CFF), Color(0x7066E3D3)),
    glassFill = Color(0x80FFFFFF),
    glassFillStrong = Color(0xB3FFFFFF),
    glassSelection = Color(0xE6FFFFFF),
    glassBorderTop = Color(0xF2FFFFFF),
    glassBorderBottom = Color(0x4DFFFFFF),
    sheen = Color(0x66FFFFFF),
    hazeTint = Color(0x66FFFFFF),
    textPrimary = Color(0xF2000000),
    textSecondary = Color(0x993C3C43),
    textTertiary = Color(0x4D3C3C43),
    accent = Color(0xFF007AFF),
    accentSecondary = Color(0xFF5856D6),
    onAccent = Color.White,
    gold = Color(0xFFE8A400),
    success = Color(0xFF34C759),
    danger = Color(0xFFFF3B30),
    track = Color(0x1A000000),
)

private val LocalGlassColors = staticCompositionLocalOf { DarkGlassColors }

/** Backdrop the floating glass bars blur. Null when no blur source is installed. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

object GlassTheme {
    val colors: GlassColors
        @Composable @ReadOnlyComposable get() = LocalGlassColors.current
    val typography: GlassTypography get() = GlassTypography

    /** Frosted style for bars that float over content (real backdrop blur via Haze). */
    val barStyle: HazeStyle
        @Composable @ReadOnlyComposable get() = colors.let {
            HazeStyle(
                backgroundColor = it.backgroundBottom,
                tints = listOf(HazeTint(it.hazeTint)),
                blurRadius = 28.dp,
                noiseFactor = 0.04f,
            )
        }
}

@Composable
fun SteamTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val glass = if (darkTheme) DarkGlassColors else LightGlassColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = glass.accent, onPrimary = glass.onAccent, secondary = glass.accentSecondary,
            background = glass.backgroundBottom, surface = glass.backgroundTop,
            onBackground = glass.textPrimary, onSurface = glass.textPrimary,
            onSurfaceVariant = glass.textSecondary, error = glass.danger,
        )
    } else {
        lightColorScheme(
            primary = glass.accent, onPrimary = glass.onAccent, secondary = glass.accentSecondary,
            background = glass.backgroundBottom, surface = glass.backgroundTop,
            onBackground = glass.textPrimary, onSurface = glass.textPrimary,
            onSurfaceVariant = glass.textSecondary, error = glass.danger,
        )
    }
    CompositionLocalProvider(LocalGlassColors provides glass) {
        MaterialTheme(colorScheme = scheme, typography = GlassTypography.material, content = content)
    }
}
