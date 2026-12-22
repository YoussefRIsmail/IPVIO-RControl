package com.ipvio.rcontrol.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ipvio.rcontrol.data.AppThemeMode

data class RControlColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val keyRed: Color,
    val keyGreen: Color,
    val keyYellow: Color,
    val keyBlue: Color
)

private val DarkPalette = RControlColors(
    background = Color(0xFF0A0E14),
    surface = Color(0xFF131922),
    surfaceElevated = Color(0xFF1C2431),
    surfaceBorder = Color(0xFF283345),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF7B879B),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0xFF0C2A3B),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFF87171),
    keyRed = Color(0xFFEF4444),
    keyGreen = Color(0xFF22C55E),
    keyYellow = Color(0xFFEAB308),
    keyBlue = Color(0xFF3B82F6)
)

private val LightPalette = RControlColors(
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEBEFF5),
    surfaceBorder = Color(0xFFD6DEE8),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0xFFE0F2FE),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    keyRed = Color(0xFFDC2626),
    keyGreen = Color(0xFF16A34A),
    keyYellow = Color(0xFFCA8A04),
    keyBlue = Color(0xFF2563EB)
)

val LocalRControlColors = staticCompositionLocalOf { DarkPalette }

object RControlTheme {
    val colors: RControlColors
        @Composable get() = LocalRControlColors.current
}

@Composable
fun IpvioRControlTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val palette = if (isDark) DarkPalette else LightPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF06131C),
            secondary = palette.success,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.surfaceBorder,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.success,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.surfaceBorder,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalRControlColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
