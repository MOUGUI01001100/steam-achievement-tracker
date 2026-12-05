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

/**
 * iOS 26 palette (same tokens as Agricompte): grouped background, white/gray surfaces,
 * system colors, and a deep blue "wallet" hero card.
 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val field: Color,
    val thumb: Color,
    val pressedRow: Color,
    val primary: Color,
    val primarySoft: Color,
    val text: Color,
    val textSoft: Color,
    val muted: Color,
    val faint: Color,
    val divider: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerFill: Color,
    val success: Color,
    val successSoft: Color,
    val successFill: Color,
    val warning: Color,
    val warningSoft: Color,
    val warningFill: Color,
    val gold: Color,
    val goldSoft: Color,
    val purple: Color,
    val purpleSoft: Color,
    val floating: Color,
    val floatingBorder: Color,
    val glassButton: Color,
    val glassButtonBorder: Color,
    val barTint: Color,
    val shadow: Color,
    val heroTop: Color,
    val heroBottom: Color,
    val heroSolid: Color,
    val tileGray: Color,
    val tileIndigo: Color,
    val tileOrange: Color,
    val tileTeal: Color,
)

val LightColors = AppColors(
    isDark = false,
    bg = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEFEFF4),
    field = Color(0xFFE3E3E8),
    thumb = Color(0xFFFFFFFF),
    pressedRow = Color(0xFFE5E5EA),
    primary = Color(0xFF007AFF),
    primarySoft = Color(0xFFE5F0FF),
    text = Color(0xFF000000),
    textSoft = Color(0xFF3C3C43),
    muted = Color(0xFF6C6C71),
    faint = Color(0xFFC4C4C7),
    divider = Color(0xFFD8D8DC),
    danger = Color(0xFFE0352B),
    dangerSoft = Color(0xFFFFEAE8),
    dangerFill = Color(0xFFFF3B30),
    success = Color(0xFF248A3D),
    successSoft = Color(0xFFE3F6E8),
    successFill = Color(0xFF34C759),
    warning = Color(0xFFC46A00),
    warningSoft = Color(0xFFFFF2DE),
    warningFill = Color(0xFFFF9500),
    gold = Color(0xFFB07800),
    goldSoft = Color(0xFFFFF4D6),
    purple = Color(0xFF8944C8),
    purpleSoft = Color(0xFFF3E8FC),
    floating = Color(0xF7FAFAFC),
    floatingBorder = Color(0x0F000000),
    glassButton = Color(0xDBFFFFFF),
    glassButtonBorder = Color(0x0D000000),
    barTint = Color(0x8CF6F8FB),
    shadow = Color(0xFF0F172A),
    heroTop = Color(0xFF004C9E),
    heroBottom = Color(0xFF002042),
    heroSolid = Color(0xFF00336B),
    tileGray = Color(0xFF8E8E93),
    tileIndigo = Color(0xFF5856D6),
    tileOrange = Color(0xFFFF9500),
    tileTeal = Color(0xFF30B0C7),
)

val DarkColors = AppColors(
    isDark = true,
    bg = Color(0xFF000000),
    surface = Color(0xFF1C1C1E),
    surfaceAlt = Color(0xFF2C2C2E),
    field = Color(0xFF1C1C1E),
    thumb = Color(0xFF636366),
    pressedRow = Color(0xFF3A3A3C),
    primary = Color(0xFF0A84FF),
    primarySoft = Color(0xFF0B2643),
    text = Color(0xFFFFFFFF),
    textSoft = Color(0xFFD8D8DE),
    muted = Color(0xFF8D8D93),
    faint = Color(0xFF5A5A5F),
    divider = Color(0xFF38383A),
    danger = Color(0xFFFF6961),
    dangerSoft = Color(0xFF3B1715),
    dangerFill = Color(0xFFFF453A),
    success = Color(0xFF30D158),
    successSoft = Color(0xFF0F2E1A),
    successFill = Color(0xFF30D158),
    warning = Color(0xFFFFB340),
    warningSoft = Color(0xFF3A2808),
    warningFill = Color(0xFFFF9F0A),
    gold = Color(0xFFFFD60A),
    goldSoft = Color(0xFF3A3005),
    purple = Color(0xFFBF5AF2),
    purpleSoft = Color(0xFF2E1A3A),
    floating = Color(0xF72C2C30),
    floatingBorder = Color(0x1FFFFFFF),
    glassButton = Color(0x1CFFFFFF),
    glassButtonBorder = Color(0x1AFFFFFF),
    barTint = Color(0x8C1C1C20),
    shadow = Color(0xFF000000),
    heroTop = Color(0xFF004C9E),
    heroBottom = Color(0xFF002042),
    heroSolid = Color(0xFF00336B),
    tileGray = Color(0xFF8E8E93),
    tileIndigo = Color(0xFF5E5CE6),
    tileOrange = Color(0xFFFF9F0A),
    tileTeal = Color(0xFF40C8E0),
)

/** Concentric corner radii, as in Agricompte (xs pills/fields … xl sheets). */
object Radius {
    val xs = 10.dp
    val sm = 12.dp
    val md = 20.dp
    val lg = 28.dp
    val xl = 34.dp
}

private val LocalAppColors = staticCompositionLocalOf { LightColors }

/** Content the floating tab bar blurs. Null when no blur source is installed. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
    val type: GlassTypography get() = GlassTypography

    /** Frosted style of the floating tab bar. */
    val barStyle: HazeStyle
        @Composable @ReadOnlyComposable get() = HazeStyle(
            backgroundColor = colors.bg,
            tints = listOf(HazeTint(colors.barTint)),
            blurRadius = 22.dp,
            noiseFactor = 0f,
        )
}

@Composable
fun SteamTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Settings › Accent colour (null keeps the blue). */
    accent: Color? = null,
    /** Pure black surfaces for OLED screens. */
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val base = if (!darkTheme) LightColors else if (amoled) AmoledColors else DarkColors
    val c = if (accent == null) base else base.copy(
        primary = accent,
        primarySoft = androidx.compose.ui.graphics.lerp(base.bg, accent, if (darkTheme) 0.22f else 0.14f),
    )
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = c.primary, onPrimary = Color.White, background = c.bg, surface = c.surface,
            surfaceContainerHigh = c.surface, onBackground = c.text, onSurface = c.text,
            onSurfaceVariant = c.muted, error = c.danger,
        )
    } else {
        lightColorScheme(
            primary = c.primary, onPrimary = Color.White, background = c.bg, surface = c.surface,
            surfaceContainerHigh = c.surface, onBackground = c.text, onSurface = c.text,
            onSurfaceVariant = c.muted, error = c.danger,
        )
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = GlassTypography.material, content = content)
    }
}

/** AMOLED: everything sits on true black; cards are only a touch lighter, so pixels stay off. */
val AmoledColors = DarkColors.copy(
    surface = Color(0xFF0D0D0F),
    surfaceAlt = Color(0xFF17171A),
    field = Color(0xFF0D0D0F),
    pressedRow = Color(0xFF222226),
    divider = Color(0xFF242427),
    floating = Color(0xF7141416),
)
