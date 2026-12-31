package com.tinyflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF090E1A)
val BgSurface = Color(0xFF111827)
val BgCard = Color(0xFF182235)
val BgCardElevated = Color(0xFF212E45)
val BorderSubtle = Color(0xFF2A3955)

val BrandIndigo = Color(0xFF6366F1)
val BrandIndigoLight = Color(0xFF818CF8)
val BrandCyan = Color(0xFF22D3EE)
val AccentEmerald = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentRose = Color(0xFFFB7185)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

private val TinyFlowDarkColors = darkColorScheme(
    primary = BrandIndigoLight,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = BrandCyan,
    onSecondary = Color(0xFF06202B),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = AccentEmerald,
    background = BgDeep,
    onBackground = TextPrimary,
    surface = BgSurface,
    onSurface = TextPrimary,
    surfaceVariant = BgCard,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRose,
    onError = Color(0xFF2A0912)
)

@Composable
fun TinyFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TinyFlowDarkColors,
        content = content
    )
}
