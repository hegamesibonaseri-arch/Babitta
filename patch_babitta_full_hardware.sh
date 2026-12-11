#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

echo "=== 1. Installing 3D Bespoke App Icon ==="
mkdir -p app/src/main/res/mipmap-xxxhdpi
ICON_SRC=""
if [ -f ~/storage/downloads/babitta_icon.png ]; then
  ICON_SRC=~/storage/downloads/babitta_icon.png
  rm -f app/src/main/res/mipmap-xxxhdpi/ic_launcher.*
  cp "$ICON_SRC" app/src/main/res/mipmap-xxxhdpi/ic_launcher.png
elif [ -f ~/storage/downloads/babitta_icon.jpg ]; then
  ICON_SRC=~/storage/downloads/babitta_icon.jpg
  rm -f app/src/main/res/mipmap-xxxhdpi/ic_launcher.*
  cp "$ICON_SRC" app/src/main/res/mipmap-xxxhdpi/ic_launcher.jpg
elif [ -f ~/storage/downloads/babitta_icon.jpeg ]; then
  ICON_SRC=~/storage/downloads/babitta_icon.jpeg
  rm -f app/src/main/res/mipmap-xxxhdpi/ic_launcher.*
  cp "$ICON_SRC" app/src/main/res/mipmap-xxxhdpi/ic_launcher.jpg
fi

if [ -n "$ICON_SRC" ]; then
  echo "Found 3D icon: $ICON_SRC"
  if ! grep -q 'android:icon="@mipmap/ic_launcher"' app/src/main/AndroidManifest.xml; then
    sed -i 's/android:label="Babitta"/android:icon="@mipmap\/ic_launcher"\n        android:roundIcon="@mipmap\/ic_launcher"\n        android:label="Babitta"/' app/src/main/AndroidManifest.xml
  fi
else
  echo "NOTE: babitta_icon.jpg/png not found in ~/storage/downloads yet — skipping icon copy (you can re-run after saving it)."
fi

echo "=== 2. Updating Theme.kt ==="
cat << 'EOF' > "$PKG/core/ui/theme/Theme.kt"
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
EOF

echo "=== 3. Creating Bespoke Hardware UI Components (HardwareComponents.kt) ==="
cat << 'EOF' > "$PKG/feature/player/HardwareComponents.kt"
package com.babitta.music.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babitta.music.core.ui.theme.BabittaPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HardwareScrew(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(r, r)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF6B6E75), Color(0xFF2B2D31)),
                center = Offset(r * 0.7f, r * 0.7f),
                radius = r * 1.4f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFF141517),
            radius = r * 0.48f,
            center = c
        )
        drawCircle(
            color = Color(0xFF9EA2AA).copy(alpha = 0.5f),
            radius = r,
            center = c,
            style = Stroke(width = 1f)
        )
    }
}

@Composable
fun HardwareJackSocket(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(r, r)
        // Outer brass hex/ring collar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE3C892), BabittaPalette.BrassRing, Color(0xFF6E5834)),
                center = Offset(r * 0.75f, r * 0.75f),
                radius = r * 1.3f
            ),
            radius = r,
            center = c
        )
        // Inner dark metallic bevel
        drawCircle(
            color = Color(0xFF2B2D31),
            radius = r * 0.70f,
            center = c
        )
        // Deep 3.5mm socket hole
        drawCircle(
            color = Color(0xFF050608),
            radius = r * 0.45f,
            center = c
        )
    }
}

@Composable
fun RotaryHardwareKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    knobSize: Dp = 54.dp
) {
    val haptics = LocalHapticFeedback.current
    var internalValue by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(knobSize + 14.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = -dragAmount / 240f
                        val next = (internalValue + delta).coerceIn(0f, 1f)
                        if (kotlin.math.abs(next - internalValue) >= 0.04f) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        internalValue = next
                        onValueChange(next)
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension / 2f
            val knobRadius = outerRadius * 0.74f

            // Precision tick marks around 270 deg sweep (135 deg to 405 deg)
            val tickCount = 13
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / (tickCount - 1)
                val angleDeg = 135.0 + frac * 270.0
                val angleRad = angleDeg * PI / 180.0
                val startR = knobRadius + 3.dp.toPx()
                val endR = outerRadius - 1.dp.toPx()
                val tickColor = if (frac <= internalValue) BabittaPalette.CyanGlow else Color(0xFF6B707A)
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (startR * cos(angleRad)).toFloat(),
                        center.y + (startR * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (endR * cos(angleRad)).toFloat(),
                        center.y + (endR * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = if (i == 0 || i == tickCount - 1 || i == tickCount / 2) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Knurled dark outer skirt
            drawCircle(
                color = Color(0xFF121316),
                radius = knobRadius + 1.5.dp.toPx(),
                center = center
            )

            // Brushed machined aluminum cap
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFD6D2C9),
                        Color(0xFF8A8882),
                        Color(0xFFE5E1D8),
                        Color(0xFF7B7973),
                        Color(0xFFD6D2C9)
                    ),
                    center = center
                ),
                radius = knobRadius * 0.86f,
                center = center
            )

            // Inner specular bevel
            drawCircle(
                color = Color(0xFF2A2C30).copy(alpha = 0.55f),
                radius = knobRadius * 0.86f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Amber/Cyan position indicator notch
            val pointerDeg = 135.0 + internalValue * 270.0
            val pointerRad = pointerDeg * PI / 180.0
            val pStart = knobRadius * 0.28f
            val pEnd = knobRadius * 0.82f
            drawLine(
                color = BabittaPalette.AmberTick,
                start = Offset(
                    center.x + (pStart * cos(pointerRad)).toFloat(),
                    center.y + (pStart * sin(pointerRad)).toFloat()
                ),
                end = Offset(
                    center.x + (pEnd * cos(pointerRad)).toFloat(),
                    center.y + (pEnd * sin(pointerRad)).toFloat()
                ),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = BabittaPalette.TitaniumPlate
        )
    }
}

@Composable
fun HardwareToggleSwitch(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = modifier.clickable {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // LED status indicator dot
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (isActive) BabittaPalette.AmberTick else Color(0xFF3A3D44))
                .border(0.5.dp, Color(0xFF141517), CircleShape)
        )
        Spacer(Modifier.height(5.dp))

        // Metallic toggle switch nut + lever
        Canvas(modifier = Modifier.size(30.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            // Hex nut base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC5BEB2), Color(0xFF5A5D63)),
                    center = Offset(c.x - 3f, c.y - 3f),
                    radius = r * 1.2f
                ),
                radius = r * 0.88f,
                center = c
            )
            // Recessed collar
            drawCircle(
                color = Color(0xFF1B1C20),
                radius = r * 0.56f,
                center = c
            )
            // Metallic bat lever (tilted up when active, down when off)
            val leverTipY = if (isActive) c.y - r * 0.65f else c.y + r * 0.65f
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFECEAE4), Color(0xFF7D8088))
                ),
                start = c,
                end = Offset(c.x, leverTipY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (isActive) BabittaPalette.AmberTick else BabittaPalette.TextSecondary
        )
    }
}

@Composable
fun OledWavetableVisualizer(
    isPlaying: Boolean,
    subBoost: Float,
    midTone: Float,
    highAir: Float,
    sampleRateLabel: String,
    bitrateLabel: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "oled_wavetable")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 2400 else 9000, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "wavetable_phase"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BabittaPalette.OledScreenBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left dB scale column
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(end = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("+18", "+12", " 0", "dB", "-12", "-24", "-48").forEach { tick ->
                    Text(
                        text = tick,
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BabittaPalette.TextSecondary.copy(alpha = 0.75f),
                        lineHeight = 11.sp
                    )
                }
            }

            // 3D Cyan Wavetable Mesh Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, top = 4.dp, bottom = 14.dp, end = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val layers = 11
                val points = 42
                val ampScale = (if (isPlaying) 0.28f else 0.12f) + (subBoost * 0.14f)
                val freqMult = 2.0f + midTone * 2.2f
                val harmonic = 0.35f + highAir * 0.45f

                // Subtle diagonal perspective baseline
                drawLine(
                    color = BabittaPalette.CyanGlow.copy(alpha = 0.16f),
                    start = Offset(0f, h * 0.52f),
                    end = Offset(w, h * 0.52f),
                    strokeWidth = 1f
                )

                for (layer in 0 until layers) {
                    val depth = layer.toFloat() / (layers - 1)
                    val path = Path()
                    val yOffset = h * (0.28f + depth * 0.42f)
                    val xShift = (depth - 0.5f) * w * 0.12f
                    val alpha = (0.22f + (1f - kotlin.math.abs(depth - 0.5f) * 1.4f) * 0.72f).coerceIn(0.18f, 0.95f)

                    for (i in 0..points) {
                        val u = i.toFloat() / points
                        val x = (u * w * 0.88f + w * 0.06f + xShift).coerceIn(0f, w)
                        val envelope = sin(u * PI).toFloat()
                        val primaryWave = sin(u * freqMult * PI + phase + depth * 2.4f).toFloat()
                        val overtone = sin(u * freqMult * 2.0 * PI - phase * 1.3f + depth * 3.1f).toFloat() * harmonic
                        val y = yOffset - (primaryWave + overtone) * (h * ampScale * envelope)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    val strokeColor = if (layer == layers / 2) {
                        BabittaPalette.AmberTick.copy(alpha = 0.85f)
                    } else {
                        BabittaPalette.CyanGlow.copy(alpha = alpha)
                    }

                    drawPath(
                        path = path,
                        color = strokeColor,
                        style = Stroke(width = if (layer == layers / 2) 1.6.dp.toPx() else 1.1.dp.toPx())
                    )
                }

                // Bottom frequency axis line + ticks
                val axisY = h - 1.dp.toPx()
                drawLine(
                    color = BabittaPalette.TextSecondary.copy(alpha = 0.5f),
                    start = Offset(0f, axisY),
                    end = Offset(w, axisY),
                    strokeWidth = 1f
                )
                for (t in 0..10) {
                    val tx = (t / 10f) * w
                    drawLine(
                        color = BabittaPalette.TextSecondary.copy(alpha = 0.5f),
                        start = Offset(tx, axisY),
                        end = Offset(tx, axisY - 4.dp.toPx()),
                        strokeWidth = 1f
                    )
                }
            }

            // Bottom Hz labels
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10Hz", fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text("10Hz - 22kHz", fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text("TAP FOR ART", fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.CyanGlow.copy(alpha = 0.7f))
            }
        }

        // OLED Footer Telemetry Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .border(0.5.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SAMPLE: $sampleRateLabel",
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = "BITRATE: $bitrateLabel",
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = "BUFFER: STABLE",
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanBright
            )
        }
    }
}
EOF

echo "=== 4. Updating WaveformScrubber.kt ==="
cat << 'EOF' > "$PKG/feature/player/WaveformScrubber.kt"
package com.babitta.music.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.babitta.music.core.ui.theme.BabittaPalette

@Composable
fun WaveformScrubber(
    peaks: List<Float>,
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(progress) }
    var lastHapticStep by remember { mutableStateOf(-1) }

    val displayPeaks = remember(peaks) {
        if (peaks.isNotEmpty()) peaks else List(76) { index ->
            val wave = kotlin.math.abs(kotlin.math.sin(index * 0.27)).toFloat()
            (0.16f + wave * 0.70f).coerceIn(0.14f, 0.94f)
        }
    }

    val activeProgress = if (isDragging) dragProgress else progress
    val cyanBrush = remember {
        Brush.verticalGradient(
            colors = listOf(BabittaPalette.CyanBright, BabittaPalette.CyanGlow, BabittaPalette.CyanDim)
        )
    }
    val inactiveColor = Color(0xFF3E444E)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF181A1E))
            .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(displayPeaks) {
                    detectTapGestures { offset ->
                        val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeek(newProgress)
                    }
                }
                .pointerInput(displayPeaks) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                            val step = (dragProgress * 24).toInt()
                            if (step != lastHapticStep) {
                                lastHapticStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            onSeek(dragProgress)
                        },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val playheadX = (activeProgress * size.width).coerceIn(0f, size.width)

            // Center horizontal rail
            drawLine(Color(0xFF2B3038), Offset(0f, centerY), Offset(size.width, centerY), strokeWidth = 1.5f)
            drawLine(BabittaPalette.CyanGlow, Offset(0f, centerY), Offset(playheadX, centerY), strokeWidth = 2.dp.toPx())

            val barCount = displayPeaks.size
            val gapPx = 2.dp.toPx()
            val barWidth = ((size.width - gapPx * (barCount - 1)) / barCount).coerceAtLeast(1.8f)
            val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

            displayPeaks.forEachIndexed { index, amplitude ->
                val barFraction = index.toFloat() / barCount.coerceAtLeast(1)
                val isPlayed = barFraction <= activeProgress
                val barHeight = (amplitude * size.height * 0.88f).coerceAtLeast(4.dp.toPx())
                val x = index * (barWidth + gapPx)
                val topY = centerY - (barHeight / 2f)

                if (isPlayed) {
                    drawRoundRect(
                        brush = cyanBrush,
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = cornerRadius
                    )
                } else {
                    drawRoundRect(
                        color = inactiveColor,
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = cornerRadius
                    )
                }
            }

            // Glowing cyan playhead needle + dot
            drawLine(
                color = BabittaPalette.CyanBright,
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, size.height),
                strokeWidth = 1.8.dp.toPx()
            )
            drawCircle(
                color = BabittaPalette.CyanBright,
                radius = 4.dp.toPx(),
                center = Offset(playheadX, centerY)
            )
        }
    }
}
EOF

echo "=== 5. Updating BabittaPlayerContainer.kt with Full Bespoke Hardware UI ==="
cat << 'EOF' > "$PKG/feature/player/BabittaPlayerContainer.kt"
package com.babitta.music.feature.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.LocalBabittaColors
import com.babitta.music.domain.model.AudioSource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BabittaPlayerContainer(
    uiState: PlayerUiState,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenAudioTools: () -> Unit = {},
    onSubBoostChange: (Float) -> Unit = {},
    onMidToneChange: (Float) -> Unit = {},
    onHighAirChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val track = uiState.currentTrack ?: return
    var showLyricsQueueSheet by remember { mutableStateOf(false) }

    SharedTransitionLayout(modifier = modifier) {
        AnimatedContent(
            targetState = isExpanded,
            label = "babitta_player_morph"
        ) { expanded ->
            if (expanded) {
                FullNowPlayingScreen(
                    uiState = uiState,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onCollapse = { onExpandChange(false) },
                    onPlayPause = onPlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeek = onSeek,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onOpenLyricsQueue = { showLyricsQueueSheet = true },
                    onOpenAudioTools = onOpenAudioTools,
                    onSubBoostChange = onSubBoostChange,
                    onMidToneChange = onMidToneChange,
                    onHighAirChange = onHighAirChange
                )
            } else {
                MiniPlayerBar(
                    uiState = uiState,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onExpand = { onExpandChange(true) },
                    onPlayPause = onPlayPause,
                    onSkipNext = onSkipNext
                )
            }
        }
    }

    if (showLyricsQueueSheet) {
        LyricsAndQueueBottomSheet(
            lyrics = uiState.lyrics,
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = { showLyricsQueueSheet = false }
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MiniPlayerBar(
    uiState: PlayerUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    val extendedColors = LocalBabittaColors.current

    with(sharedTransitionScope) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onExpand),
            color = BabittaPalette.CharcoalSurface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = track.artworkUri,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "artwork_${track.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, BabittaPalette.CyanGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .background(BabittaPalette.OledScreenBg)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BabittaPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = BabittaPalette.CyanGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = BabittaPalette.CyanGlow
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = BabittaPalette.TitaniumPlate
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FullNowPlayingScreen(
    uiState: PlayerUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLyricsQueue: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onSubBoostChange: (Float) -> Unit,
    onMidToneChange: (Float) -> Unit,
    onHighAirChange: (Float) -> Unit
) {
    val track = uiState.currentTrack ?: return
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var volumeKnob by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
    }
    var subBoostKnob by remember { mutableFloatStateOf(0.5f) }
    var midToneKnob by remember { mutableFloatStateOf(0.5f) }
    var highAirKnob by remember { mutableFloatStateOf(0.5f) }
    var showVisualizer by remember { mutableStateOf(true) }

    val sourceLabel = when (val src = track.source) {
        is AudioSource.LocalFile -> "OFFLINE // ${src.folderPath.substringAfterLast('/').uppercase()}"
        is AudioSource.RemoteStream -> "ONLINE // ${src.providerName.uppercase()}"
    }

    val titaniumBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFB5AEA2), BabittaPalette.TitaniumLight, BabittaPalette.TitaniumPlate, Color(0xFFAFA89C))
        )
    }
    val gunmetalBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF2E3035), Color(0xFF222428), Color(0xFF191B1E))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gunmetalBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        with(sharedTransitionScope) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. TOP BRUSHED TITANIUM FACEPLATE WITH CORNER SCREWS
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(titaniumBrush)
                        .border(0.5.dp, Color(0xFF706B63))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    HardwareScrew(modifier = Modifier.align(Alignment.TopStart))
                    HardwareScrew(modifier = Modifier.align(Alignment.TopEnd))
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomStart))
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BABITTA // BESPOKE AUDIO PLAYER",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF141517)
                            )
                            Text(
                                text = "MODULE 01: MAIN REPRODUCER / TRANSPORT",
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF36383E)
                            )
                            Text(
                                text = sourceLabel,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF4A4D54)
                            )
                        }

                        IconButton(onClick = onCollapse, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse Player",
                                tint = Color(0xFF141517)
                            )
                        }
                    }
                }

                // 2. GUNMETAL ANODIZED MAIN CHASSIS
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Recessed Glossy OLED Display (Tap to toggle 3D Wavetable <-> Album Art)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(188.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF111317))
                            .border(2.dp, Color(0xFF4A4D55), RoundedCornerShape(14.dp))
                            .padding(5.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showVisualizer = !showVisualizer }
                    ) {
                        if (showVisualizer) {
                            OledWavetableVisualizer(
                                isPlaying = uiState.isPlaying,
                                subBoost = subBoostKnob,
                                midTone = midToneKnob,
                                highAir = highAirKnob,
                                sampleRateLabel = "${track.audioSpec.sampleRateHz / 1000.0} kHz",
                                bitrateLabel = "${track.audioSpec.bitrateKbps} kbps"
                            )
                        } else {
                            AsyncImage(
                                model = track.artworkUri,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .sharedElement(
                                        sharedContentState = rememberSharedContentState(key = "artwork_${track.id}"),
                                        animatedVisibilityScope = animatedVisibilityScope
                                    )
                                    .fillMaxSize()
                                    .background(BabittaPalette.OledScreenBg)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Track Metadata & Hi-Res Hardware Badge
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "NOW PLAYING // ACTIVE DECK",
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TextSecondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.title.uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BabittaPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        Text(
                            text = track.artist.uppercase(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.8.sp,
                            color = BabittaPalette.TitaniumPlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1A1C20))
                                .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = 6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(BabittaPalette.CyanGlow, BabittaPalette.AmberTick)
                                        )
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = track.audioSpec.toBadgeLabel(),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.TitaniumLight
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Cyan Waveform Scrubber + Timestamps
                    WaveformScrubber(
                        peaks = track.waveformPeaks,
                        progress = uiState.progress,
                        onSeek = onSeek
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(uiState.positionMs),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TitaniumPlate
                        )
                        Text(
                            text = formatDuration(uiState.durationMs),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TextSecondary
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // 4 Machined Metallic Rotary Knobs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RotaryHardwareKnob(
                            label = "VOLUME",
                            value = volumeKnob,
                            onValueChange = { v ->
                                volumeKnob = v
                                val targetVol = (v * maxVol).toInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            }
                        )
                        RotaryHardwareKnob(
                            label = "SUB BOOST",
                            value = subBoostKnob,
                            onValueChange = { v ->
                                subBoostKnob = v
                                onSubBoostChange(v)
                            }
                        )
                        RotaryHardwareKnob(
                            label = "MID / TONE",
                            value = midToneKnob,
                            onValueChange = { v ->
                                midToneKnob = v
                                onMidToneChange(v)
                            }
                        )
                        RotaryHardwareKnob(
                            label = "HIGH / AIR",
                            value = highAirKnob,
                            onValueChange = { v ->
                                highAirKnob = v
                                onHighAirChange(v)
                            }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Metallic Toggle Switches & Machined Transport Ring
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HardwareToggleSwitch(
                            label = "SHUFFLE",
                            isActive = uiState.isShuffleEnabled,
                            onClick = onToggleShuffle
                        )

                        // Machined Previous Button
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFD0CBC1), Color(0xFF7B7E85))
                                        )
                                    )
                                    .border(2.dp, Color(0xFF17181C), CircleShape)
                                    .clickable(onClick = onSkipPrevious),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = Color(0xFF141517),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("PREV", fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                        }

                        // Large Brushed Titanium Play/Pause Button with Cyan Halo
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(BabittaPalette.CyanGlow.copy(alpha = 0.75f), Color(0xFF1A1C20))
                                    )
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFFE2DDD3),
                                            Color(0xFF909299),
                                            Color(0xFFEBE7DE),
                                            Color(0xFF81838A),
                                            Color(0xFFE2DDD3)
                                        )
                                    )
                                )
                                .border(1.5.dp, BabittaPalette.CyanBright.copy(alpha = 0.8f), CircleShape)
                                .clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                tint = Color(0xFF141517),
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        // Machined Next Button
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFD0CBC1), Color(0xFF7B7E85))
                                        )
                                    )
                                    .border(2.dp, Color(0xFF17181C), CircleShape)
                                    .clickable(onClick = onSkipNext),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = Color(0xFF141517),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("NEXT", fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                        }

                        HardwareToggleSwitch(
                            label = if (uiState.repeatMode == RepeatMode.ONE) "RPT-1" else "REPEAT",
                            isActive = uiState.repeatMode != RepeatMode.OFF,
                            onClick = onCycleRepeat
                        )
                    }
                }

                // 3. BOTTOM BRUSHED TITANIUM PATCHBAY BAR (EQ, LYRICS, QUEUE)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(titaniumBrush)
                        .border(0.5.dp, Color(0xFF706B63))
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomStart), size = 10.dp)
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd), size = 10.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.clickable(onClick = onOpenAudioTools),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("MODULE 02:", fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("EQ / FREQ", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }

                        Row(
                            modifier = Modifier.clickable(onClick = onOpenLyricsQueue),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("MODULE 03:", fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("LYRICS / LRC", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }

                        Row(
                            modifier = Modifier.clickable(onClick = onOpenLyricsQueue),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("MODULE 04:", fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("QUEUE", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
EOF

echo "=== 6. Wiring Rotary EQ Knobs in BabittaRootShell.kt ==="
cat << 'EOF' > "$PKG/BabittaRootShell.kt"
package com.babitta.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.feature.library.LibraryViewModel
import com.babitta.music.feature.library.MediaLibraryScreen
import com.babitta.music.feature.online.OnlineDiscoverScreen
import com.babitta.music.feature.player.AudioToolsBottomSheet
import com.babitta.music.feature.player.BabittaPlayerContainer
import com.babitta.music.feature.player.PlayerViewModel

@Composable
fun BabittaRootShell(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel
) {
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val eqState by playerViewModel.equalizerState.collectAsStateWithLifecycle()
    val sleepTimerState by playerViewModel.sleepTimerState.collectAsStateWithLifecycle()
    val abLoopState by playerViewModel.abLoopState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showAudioTools by remember { mutableStateOf(false) }

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BabittaPalette.ObsidianBg)
    ) {
        Scaffold(
            containerColor = BabittaPalette.ObsidianBg,
            bottomBar = {
                if (!isPlayerExpanded) {
                    NavigationBar(containerColor = BabittaPalette.CharcoalSurface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Rounded.Folder, contentDescription = "Local Folders") },
                            label = { Text("Local Folders") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BabittaPalette.OledScreenBg,
                                selectedTextColor = BabittaPalette.CyanGlow,
                                indicatorColor = BabittaPalette.CyanGlow,
                                unselectedIconColor = BabittaPalette.TextSecondary,
                                unselectedTextColor = BabittaPalette.TextSecondary
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Rounded.Public, contentDescription = "Online") },
                            label = { Text("Online") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BabittaPalette.OledScreenBg,
                                selectedTextColor = BabittaPalette.CyanGlow,
                                indicatorColor = BabittaPalette.CyanGlow,
                                unselectedIconColor = BabittaPalette.TextSecondary,
                                unselectedTextColor = BabittaPalette.TextSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            val extraBottom = if (playerState.currentTrack != null && !isPlayerExpanded) 78.dp else 0.dp
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(bottom = extraBottom)
            ) {
                when (selectedTab) {
                    0 -> MediaLibraryScreen(
                        uiState = libraryState,
                        onFilterSelected = libraryViewModel::setFilter,
                        onScanLocalFolders = { libraryViewModel.scanLocalFolders() },
                        onTrackClick = { queue, index -> playerViewModel.playQueue(queue, index) }
                    )
                    1 -> OnlineDiscoverScreen(
                        remoteStreams = libraryState.remoteStreams,
                        searchQuery = libraryState.searchQuery,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onAddStream = libraryViewModel::addRemoteStream,
                        onPlayStream = { queue, index -> playerViewModel.playQueue(queue, index) }
                    )
                }
            }
        }

        if (playerState.currentTrack != null) {
            BabittaPlayerContainer(
                uiState = playerState,
                isExpanded = isPlayerExpanded,
                onExpandChange = { isPlayerExpanded = it },
                onPlayPause = playerViewModel::togglePlayPause,
                onSkipNext = playerViewModel::skipNext,
                onSkipPrevious = playerViewModel::skipPrevious,
                onSeek = playerViewModel::seekToFraction,
                onToggleShuffle = playerViewModel::toggleShuffle,
                onCycleRepeat = playerViewModel::cycleRepeatMode,
                onOpenAudioTools = { showAudioTools = true },
                onSubBoostChange = { norm ->
                    playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(0, (norm - 0.5f) * 24f)
                },
                onMidToneChange = { norm ->
                    playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(2, (norm - 0.5f) * 24f)
                },
                onHighAirChange = { norm ->
                    playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(4, (norm - 0.5f) * 24f)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isPlayerExpanded) 0.dp else 80.dp)
            )
        }

        if (showAudioTools) {
            AudioToolsBottomSheet(
                eqState = eqState,
                sleepTimerState = sleepTimerState,
                abLoopState = abLoopState,
                onToggleEq = playerViewModel::setEqEnabled,
                onSelectPreset = playerViewModel::applyEqPreset,
                onBandLevelChange = playerViewModel::setEqBandLevel,
                onStartSleepTimer = playerViewModel::startSleepTimer,
                onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                onToggleAbLoop = playerViewModel::toggleAbLoopPoint,
                onDismiss = { showAudioTools = false }
            )
        }
    }
}
EOF

echo "=== 7. Committing and Pushing to GitHub ==="
git add .
git commit -m "Implement full bespoke hardware synth UI (3D OLED wavetable, rotary knobs, toggle switches, patchbay & 3D icon)"
git push origin main

echo "✅ Full Bespoke Hardware UI & 3D Icon pushed to GitHub Actions!"
