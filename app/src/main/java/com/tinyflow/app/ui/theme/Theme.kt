package com.tinyflow.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Light Palette — Warm, quiet, tactile editorial
val WarmAlabaster = Color(0xFFF7F6F2)
val SoftStone = Color(0xFFEFECE6)
val StoneBorder = Color(0xFFE2DDD5)
val DeepCharcoal = Color(0xFF18181B)
val MutedSlate = Color(0xFF6E6D68)

// Dark Palette & Floating Overlay — Obsidian Ink
val ObsidianInk = Color(0xFF141619)
val ObsidianSurface = Color(0xFF1B1E23)
val ObsidianBorder = Color(0xFF2A2E35)
val OffWhite = Color(0xFFF4F4F0)
val DarkMutedSlate = Color(0xFF8E9196)

// Single Brand Accent — Burnt Terracotta
val BurntTerracotta = Color(0xFFD95D39)
val TerracottaSoftLight = Color(0xFFF5E3DC)
val TerracottaSoftDark = Color(0xFF2E1B16)

// Quiet neutral status confirmation
val QuietSuccess = Color(0xFF2F6F4E)
val QuietSuccessDark = Color(0xFF5FA67F)

@Immutable
data class TinyFlowPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val overlayBg: Color,
    val overlayBorder: Color,
    val overlayFg: Color
)

private val LightPalette = TinyFlowPalette(
    isDark = false,
    background = WarmAlabaster,
    surface = SoftStone,
    border = StoneBorder,
    textPrimary = DeepCharcoal,
    textSecondary = MutedSlate,
    accent = BurntTerracotta,
    accentSoft = TerracottaSoftLight,
    success = QuietSuccess,
    overlayBg = ObsidianInk,
    overlayBorder = ObsidianBorder,
    overlayFg = OffWhite
)

private val DarkPalette = TinyFlowPalette(
    isDark = true,
    background = ObsidianInk,
    surface = ObsidianSurface,
    border = ObsidianBorder,
    textPrimary = OffWhite,
    textSecondary = DarkMutedSlate,
    accent = BurntTerracotta,
    accentSoft = TerracottaSoftDark,
    success = QuietSuccessDark,
    overlayBg = ObsidianInk,
    overlayBorder = ObsidianBorder,
    overlayFg = OffWhite
)

val LocalTinyFlowPalette = staticCompositionLocalOf { LightPalette }

object TinyFlowColors {
    val current: TinyFlowPalette
        @Composable get() = LocalTinyFlowPalette.current
}

private val LightColorScheme = lightColorScheme(
    primary = BurntTerracotta,
    onPrimary = OffWhite,
    primaryContainer = TerracottaSoftLight,
    onPrimaryContainer = DeepCharcoal,
    secondary = DeepCharcoal,
    onSecondary = WarmAlabaster,
    background = WarmAlabaster,
    onBackground = DeepCharcoal,
    surface = SoftStone,
    onSurface = DeepCharcoal,
    surfaceVariant = SoftStone,
    onSurfaceVariant = MutedSlate,
    outline = StoneBorder,
    outlineVariant = StoneBorder,
    error = BurntTerracotta,
    onError = OffWhite
)

private val DarkColorScheme = darkColorScheme(
    primary = BurntTerracotta,
    onPrimary = OffWhite,
    primaryContainer = TerracottaSoftDark,
    onPrimaryContainer = OffWhite,
    secondary = OffWhite,
    onSecondary = ObsidianInk,
    background = ObsidianInk,
    onBackground = OffWhite,
    surface = ObsidianSurface,
    onSurface = OffWhite,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = DarkMutedSlate,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = BurntTerracotta,
    onError = OffWhite
)

val MonoFont = FontFamily.Monospace
val SansFont = FontFamily.SansSerif

private val TinyFlowTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun TinyFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val scheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalTinyFlowPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TinyFlowTypography,
            content = content
        )
    }
}
