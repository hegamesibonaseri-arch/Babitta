package com.babitta.music.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

object BabittaPalette {
    val ObsidianBg = Color(0xFF141517)          // Deep Chassis
    val CharcoalSurface = Color(0xFF28292D)     // Matte Anodized Gunmetal Faceplate
    val ElevatedCard = Color(0xFF34363B)        // Raised Hardware Module Surface
    val TitaniumPlate = Color(0xFFC5BEB2)       // Brushed Champagne-Titanium Faceplate
    val TitaniumLight = Color(0xFFD8D2C7)       // Brushed Titanium Highlight
    val TitaniumDark = Color(0xFF8E887E)        // Machined Metallic Bevel / Shadow
    val OledScreenBg = Color(0xFF070A0D)        // Glossy Recessed OLED Display
    val CyanGlow = Color(0xFF38BDF8)            // Primary OLED Wavetable / Spectrum Cyan
    val CyanBright = Color(0xFF7DD3FC)          // High-Intensity Cyan Trace
    val CyanDim = Color(0xFF0EA5E9)             // Secondary Cyan Trace
    val AmberTick = Color(0xFFFF8A3D)           // Hardware Indicator Tick (Orange/Amber)
    val BrassRing = Color(0xFFBFA16A)           // 3.5mm Audio Jack Brass Collar

    // Backwards-compatible aliases
    val BrushedGold = CyanGlow
    val SoftGoldHighlight = TitaniumPlate
    val MutedGoldBorder = Color(0x40C5BEB2)
    val StreamAccentRed = AmberTick
    val TextPrimary = Color(0xFFF1F2F4)
    val TextSecondary = Color(0xFFA0A4AB)
    val ChassisBevelDark = Color(0xFF17181C)
    val TitaniumBevelBorder = Color(0xFF706B63)
    val OledBorder = Color(0xFF4A4D55)
    val RecessedWell = Color(0xFF181A1E)
}

object BabittaMaterials {
    val TitaniumFaceplateBrush: androidx.compose.ui.graphics.Brush =
        androidx.compose.ui.graphics.Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFB5AEA2),
                BabittaPalette.TitaniumLight,
                BabittaPalette.TitaniumPlate,
                Color(0xFFAFA89C)
            )
        )

    val GunmetalChassisBrush: androidx.compose.ui.graphics.Brush =
        androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                Color(0xFF2E3035),
                Color(0xFF222428),
                Color(0xFF141517)
            )
        )
}

@Immutable
data class BabittaExtendedColors(
    val cardBorder: Color = BabittaPalette.MutedGoldBorder,
    val goldHighlight: Color = BabittaPalette.TitaniumPlate,
    val streamBadge: Color = BabittaPalette.AmberTick,
    val oledBg: Color = BabittaPalette.OledScreenBg,
    val cyanGlow: Color = BabittaPalette.CyanGlow,
    val titaniumPlate: Color = BabittaPalette.TitaniumPlate
)

val LocalBabittaColors = staticCompositionLocalOf { BabittaExtendedColors() }

private val BabittaDarkColorScheme = darkColorScheme(
    primary = BabittaPalette.CyanGlow,
    onPrimary = BabittaPalette.OledScreenBg,
    secondary = BabittaPalette.TitaniumPlate,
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
