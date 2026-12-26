package com.jiom3u.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.jiom3u.app.model.AppThemeMode

@Immutable
data class AppPalette(
    val bgDeep: Color,
    val bgSurface: Color,
    val bgCard: Color,
    val bgElevated: Color,
    val borderSubtle: Color,
    val accentCyan: Color,
    val accentIndigo: Color,
    val accentLive: Color,
    val accentGreen: Color,
    val accentAmber: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,
    val isLight: Boolean
)

val LightPalette = AppPalette(
    bgDeep = Color(0xFFF3F6FB),
    bgSurface = Color(0xFFFFFFFF),
    bgCard = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFE9EFF8),
    borderSubtle = Color(0xFFCBD5E1),
    accentCyan = Color(0xFF0284C7),
    accentIndigo = Color(0xFF4F46E5),
    accentLive = Color(0xFFE11D48),
    accentGreen = Color(0xFF16A34A),
    accentAmber = Color(0xFFD97706),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    onAccent = Color(0xFFFFFFFF),
    isLight = true
)

val DuskPalette = AppPalette(
    bgDeep = Color(0xFF181626),
    bgSurface = Color(0xFF211E33),
    bgCard = Color(0xFF28243E),
    bgElevated = Color(0xFF332E50),
    borderSubtle = Color(0xFF453F6A),
    accentCyan = Color(0xFF7DD3FC),
    accentIndigo = Color(0xFFA78BFA),
    accentLive = Color(0xFFFB7185),
    accentGreen = Color(0xFF4ADE80),
    accentAmber = Color(0xFFFBBF24),
    textPrimary = Color(0xFFF3F0FF),
    textSecondary = Color(0xFFB8B0D4),
    textMuted = Color(0xFF8B83A8),
    onAccent = Color(0xFF12101F),
    isLight = false
)

val DarkPalette = AppPalette(
    bgDeep = Color(0xFF0A0E17),
    bgSurface = Color(0xFF111827),
    bgCard = Color(0xFF151E30),
    bgElevated = Color(0xFF1C2740),
    borderSubtle = Color(0xFF24324D),
    accentCyan = Color(0xFF38BDF8),
    accentIndigo = Color(0xFF818CF8),
    accentLive = Color(0xFFF43F5E),
    accentGreen = Color(0xFF22C55E),
    accentAmber = Color(0xFFF59E0B),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    onAccent = Color(0xFF06131F),
    isLight = false
)

val OledPalette = AppPalette(
    bgDeep = Color(0xFF000000),
    bgSurface = Color(0xFF050507),
    bgCard = Color(0xFF0D0E12),
    bgElevated = Color(0xFF171921),
    borderSubtle = Color(0xFF262936),
    accentCyan = Color(0xFF38BDF8),
    accentIndigo = Color(0xFF818CF8),
    accentLive = Color(0xFFF43F5E),
    accentGreen = Color(0xFF22C55E),
    accentAmber = Color(0xFFF59E0B),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF6B7280),
    onAccent = Color(0xFF000000),
    isLight = false
)

val LocalAppPalette = staticCompositionLocalOf { DarkPalette }

// Reactive theme tokens — every composable reading these automatically updates when theme changes
val BgDeep: Color @Composable get() = LocalAppPalette.current.bgDeep
val BgSurface: Color @Composable get() = LocalAppPalette.current.bgSurface
val BgCard: Color @Composable get() = LocalAppPalette.current.bgCard
val BgElevated: Color @Composable get() = LocalAppPalette.current.bgElevated
val BorderSubtle: Color @Composable get() = LocalAppPalette.current.borderSubtle

val AccentCyan: Color @Composable get() = LocalAppPalette.current.accentCyan
val AccentIndigo: Color @Composable get() = LocalAppPalette.current.accentIndigo
val AccentLive: Color @Composable get() = LocalAppPalette.current.accentLive
val AccentGreen: Color @Composable get() = LocalAppPalette.current.accentGreen
val AccentAmber: Color @Composable get() = LocalAppPalette.current.accentAmber

val TextPrimary: Color @Composable get() = LocalAppPalette.current.textPrimary
val TextSecondary: Color @Composable get() = LocalAppPalette.current.textSecondary
val TextMuted: Color @Composable get() = LocalAppPalette.current.textMuted
val OnAccent: Color @Composable get() = LocalAppPalette.current.onAccent

fun previewPaletteFor(mode: AppThemeMode, systemDark: Boolean): AppPalette = when (mode) {
    AppThemeMode.SYSTEM -> if (systemDark) DarkPalette else LightPalette
    AppThemeMode.LIGHT -> LightPalette
    AppThemeMode.DUSK -> DuskPalette
    AppThemeMode.DARK -> DarkPalette
    AppThemeMode.OLED -> OledPalette
}

private fun buildTypography(p: AppPalette): Typography = Typography(
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        color = p.textPrimary,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = p.textPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = p.textPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = p.textSecondary
    ),
    bodySmall = TextStyle(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Normal,
        color = p.textMuted
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = p.textPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp
    )
)

private fun buildColorScheme(p: AppPalette): ColorScheme = if (p.isLight) {
    lightColorScheme(
        primary = p.accentCyan,
        onPrimary = p.onAccent,
        secondary = p.accentIndigo,
        onSecondary = Color.White,
        background = p.bgDeep,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        surfaceVariant = p.bgCard,
        onSurfaceVariant = p.textSecondary,
        outline = p.borderSubtle,
        error = p.accentLive,
        onError = Color.White
    )
} else {
    darkColorScheme(
        primary = p.accentCyan,
        onPrimary = p.onAccent,
        secondary = p.accentIndigo,
        onSecondary = p.onAccent,
        background = p.bgDeep,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        surfaceVariant = p.bgCard,
        onSurfaceVariant = p.textSecondary,
        outline = p.borderSubtle,
        error = p.accentLive,
        onError = Color.White
    )
}

@Composable
fun JioM3UTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = if (themeMode == AppThemeMode.SYSTEM) {
        if (systemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    } else {
        themeMode
    }
    val basePalette = previewPaletteFor(effectiveMode, systemDark)
    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && useDynamicColor

    val (palette, colorScheme) = if (supportsDynamic) {
        val dyn = if (basePalette.isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
        when (effectiveMode) {
            AppThemeMode.LIGHT -> {
                val p = basePalette.copy(
                    bgDeep = dyn.background,
                    bgSurface = dyn.surface,
                    bgCard = dyn.surfaceContainerLow,
                    bgElevated = dyn.surfaceContainerHigh,
                    borderSubtle = dyn.outlineVariant,
                    accentCyan = dyn.primary,
                    accentIndigo = dyn.secondary,
                    onAccent = dyn.onPrimary
                )
                p to dyn.copy(
                    background = p.bgDeep,
                    surface = p.bgSurface,
                    surfaceVariant = p.bgCard,
                    outline = p.borderSubtle
                )
            }
            AppThemeMode.DARK -> {
                val p = basePalette.copy(
                    bgDeep = dyn.background,
                    bgSurface = dyn.surfaceContainer,
                    bgCard = dyn.surfaceContainerLow,
                    bgElevated = dyn.surfaceContainerHigh,
                    borderSubtle = dyn.outlineVariant,
                    accentCyan = dyn.primary,
                    accentIndigo = dyn.secondary,
                    onAccent = dyn.onPrimary
                )
                p to dyn.copy(
                    background = p.bgDeep,
                    surface = p.bgSurface,
                    surfaceVariant = p.bgCard,
                    outline = p.borderSubtle
                )
            }
            // Dusk keeps signature warm twilight surfaces with Material You dynamic accents
            AppThemeMode.DUSK -> {
                val p = basePalette.copy(
                    accentCyan = dyn.primary,
                    accentIndigo = dyn.secondary,
                    onAccent = dyn.onPrimary
                )
                p to buildColorScheme(p)
            }
            // OLED keeps pure #000000 true black surfaces with Material You dynamic accents
            AppThemeMode.OLED -> {
                val p = basePalette.copy(
                    accentCyan = dyn.primary,
                    accentIndigo = dyn.secondary,
                    onAccent = dyn.onPrimary
                )
                p to buildColorScheme(p)
            }
            AppThemeMode.SYSTEM -> basePalette to buildColorScheme(basePalette)
        }
    } else {
        basePalette to buildColorScheme(basePalette)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.bgDeep.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = palette.bgSurface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = palette.isLight
            controller.isAppearanceLightNavigationBars = palette.isLight
        }
    }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(palette),
            content = content
        )
    }
}
