package com.linkup.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LinkUpPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentTeal: Color,
    val purpleGlow: Color,
    val border: Color,
    val linkoinGold: Color,
    val warning: Color,
    val liveRed: Color,
    val glassBg: Color
)

val DarkPalette = LinkUpPalette(
    isDark = true,
    bg = Color(0xFF0C0C0C),
    surface = Color(0xFF1E1E1E),
    textPrimary = Color(0xFFE1E1E1),
    textSecondary = Color(0xFFA0A0A0),
    accentTeal = Color(0xFF42D7B8),
    purpleGlow = Color(0xFF9B59B6),
    border = Color.White.copy(alpha = 0.10f),
    linkoinGold = Color(0xFFFFD700),
    warning = Color(0xFFFFAB40),
    liveRed = Color(0xFFFF4757),
    glassBg = Color(0xFF1E1E1E).copy(alpha = 0.72f)
)

val LightPalette = LinkUpPalette(
    isDark = false,
    bg = Color(0xFFF0F2F5),
    surface = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF6B7280),
    accentTeal = Color(0xFF0D9488),
    purpleGlow = Color(0xFF7E22CE),
    border = Color.Black.copy(alpha = 0.08f),
    linkoinGold = Color(0xFFD97706),
    warning = Color(0xFFFFAB40),
    liveRed = Color(0xFFFF4757),
    glassBg = Color(0xFFFFFFFF).copy(alpha = 0.85f)
)

val LocalLinkUpColors = staticCompositionLocalOf { DarkPalette }

object LinkUpTheme {
    val colors: LinkUpPalette
        @Composable get() = LocalLinkUpColors.current
}

@Composable
fun LinkUpTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accentTeal,
            secondary = palette.purpleGlow,
            background = palette.bg,
            surface = palette.surface,
            onPrimary = Color(0xFF0C0C0C),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accentTeal,
            secondary = palette.purpleGlow,
            background = palette.bg,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalLinkUpColors provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}