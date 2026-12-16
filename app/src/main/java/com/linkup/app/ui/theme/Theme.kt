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
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentTeal: Color,
    val purpleGlow: Color,
    val border: Color,
    val specularBorder: Color,
    val linkoinGold: Color,
    val warning: Color,
    val liveRed: Color,
    val glassBg: Color
)

val DarkPalette = LinkUpPalette(
    isDark = true,
    bg = Color(0xFF07080B),
    surface = Color(0xFF111318),
    surfaceElevated = Color(0xFF181B22),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFF9CA3AF),
    accentTeal = Color(0xFF3EE4C0),
    purpleGlow = Color(0xFFA78BFA),
    border = Color.White.copy(alpha = 0.08f),
    specularBorder = Color.White.copy(alpha = 0.16f),
    linkoinGold = Color(0xFFFBBF24),
    warning = Color(0xFFF59E0B),
    liveRed = Color(0xFFFF4D6D),
    glassBg = Color(0xFF13161D).copy(alpha = 0.78f)
)

val LightPalette = LinkUpPalette(
    isDark = false,
    bg = Color(0xFFF4F6F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF9FAFB),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF64748B),
    accentTeal = Color(0xFF0D9488),
    purpleGlow = Color(0xFF7C3AED),
    border = Color.Black.copy(alpha = 0.07f),
    specularBorder = Color.White.copy(alpha = 0.85f),
    linkoinGold = Color(0xFFD97706),
    warning = Color(0xFFD97706),
    liveRed = Color(0xFFE11D48),
    glassBg = Color(0xFFFFFFFF).copy(alpha = 0.82f)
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
            onPrimary = Color(0xFF06090B),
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