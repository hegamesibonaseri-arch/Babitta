package com.babitta.music.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

object BabittaPalette {
    val ObsidianBg = Color(0xFF101114)
    val CharcoalSurface = Color(0xFF1A1B1F)
    val ElevatedCard = Color(0xFF232429)
    val BrushedGold = Color(0xFFD4AF37)
    val SoftGoldHighlight = Color(0xFFE5B869)
    val MutedGoldBorder = Color(0x33D4AF37) // 20% alpha for glassmorphic card edges
    val StreamAccentRed = Color(0xFFE53935)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9EA0A8)
}

@Immutable
data class BabittaExtendedColors(
    val cardBorder: Color = BabittaPalette.MutedGoldBorder,
    val goldHighlight: Color = BabittaPalette.SoftGoldHighlight,
    val streamBadge: Color = BabittaPalette.StreamAccentRed
)

val LocalBabittaColors = staticCompositionLocalOf { BabittaExtendedColors() }

private val BabittaDarkColorScheme = darkColorScheme(
    primary = BabittaPalette.BrushedGold,
    onPrimary = BabittaPalette.ObsidianBg,
    secondary = BabittaPalette.SoftGoldHighlight,
    onSecondary = BabittaPalette.ObsidianBg,
    background = BabittaPalette.ObsidianBg,
    onBackground = BabittaPalette.TextPrimary,
    surface = BabittaPalette.CharcoalSurface,
    onSurface = BabittaPalette.TextPrimary,
    surfaceVariant = BabittaPalette.ElevatedCard,
    onSurfaceVariant = BabittaPalette.TextSecondary
)

@Composable
fun BabittaTheme(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalBabittaColors provides BabittaExtendedColors()
    ) {
        MaterialTheme(
            colorScheme = BabittaDarkColorScheme,
            content = content
        )
    }
}
