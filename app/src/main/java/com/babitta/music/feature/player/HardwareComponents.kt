package com.babitta.music.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
        // Recessed socket shadow
        drawCircle(
            color = Color(0xFF0E0F12).copy(alpha = 0.65f),
            radius = r * 1.05f,
            center = Offset(c.x + 0.6f, c.y + 0.8f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF8A8E96), Color(0xFF3E4147), Color(0xFF1F2125)),
                center = Offset(r * 0.65f, r * 0.65f),
                radius = r * 1.4f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFF141517),
            radius = r * 0.45f,
            center = c
        )
        drawLine(
            color = Color(0xFFB5B9C2).copy(alpha = 0.5f),
            start = Offset(c.x - r * 0.34f, c.y - r * 0.1f),
            end = Offset(c.x + r * 0.34f, c.y + r * 0.1f),
            strokeWidth = 1.1f
        )
    }
}

@Composable
fun HardwareJackSocket(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(r, r)
        drawCircle(
            color = Color(0xFF0A0B0D).copy(alpha = 0.7f),
            radius = r * 1.04f,
            center = Offset(c.x + 1f, c.y + 1.5f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF0D8A8), BabittaPalette.BrassRing, Color(0xFF5A4728)),
                center = Offset(r * 0.7f, r * 0.7f),
                radius = r * 1.35f
            ),
            radius = r,
            center = c
        )
        drawCircle(color = Color(0xFF23252A), radius = r * 0.68f, center = c)
        drawCircle(color = Color(0xFF040507), radius = r * 0.44f, center = c)
    }
}

/**
 * Bespoke 3D machined knurled aluminum rotary knob with ambient occlusion shadow,
 * rotating knurl ridges, studio specular lighting, and mechanical detent haptics.
 */
@Composable
fun RotaryHardwareKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onDragStart: () -> Unit = {},
    modifier: Modifier = Modifier,
    knobSize: Dp = 54.dp
) {
    val haptics = LocalHapticFeedback.current
    var internalValue by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val animatedValue by animateFloatAsState(
        targetValue = internalValue,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "knob_spring"
    )
    val percent = (animatedValue * 100).toInt()

    Column(
        modifier = modifier.semantics {
            contentDescription = "$label rotary knob"
            stateDescription = "$percent percent"
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(knobSize + 14.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / 240f
                            val next = (internalValue + delta).coerceIn(0f, 1f)
                            if (kotlin.math.abs(next - internalValue) >= 0.04f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            internalValue = next
                            onValueChange(next)
                        }
                    )
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension / 2f
            val knobRadius = outerRadius * 0.74f

            // Precision perimeter scale ticks
            val tickCount = 13
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / (tickCount - 1)
                val angleDeg = 135.0 + frac * 270.0
                val angleRad = angleDeg * PI / 180.0
                val startR = knobRadius + 3.dp.toPx()
                val endR = outerRadius - 1.dp.toPx()
                val tickColor = if (frac <= animatedValue) BabittaPalette.CyanGlow else Color(0xFF5A5F69)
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

            // 3D cast drop shadow + ambient occlusion ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                    center = Offset(center.x + 2.dp.toPx(), center.y + 3.5.dp.toPx()),
                    radius = knobRadius * 1.18f
                ),
                radius = knobRadius * 1.18f,
                center = Offset(center.x + 2.dp.toPx(), center.y + 3.5.dp.toPx())
            )

            // Dark anodized skirt
            drawCircle(
                color = Color(0xFF14161A),
                radius = knobRadius + 1.2.dp.toPx(),
                center = center
            )

            // Rotating machined knurled edge ridges (24 teeth)
            val knurlCount = 24
            val rotOffsetRad = (animatedValue * 270.0) * PI / 180.0
            for (k in 0 until knurlCount) {
                val a = (k.toDouble() / knurlCount) * 2.0 * PI + rotOffsetRad
                val innerR = knobRadius * 0.85f
                val outerR = knobRadius * 0.99f
                val lit = (cos(a + 0.85) * 0.5 + 0.5).toFloat()
                drawLine(
                    color = Color(0xFF4A4D54).copy(alpha = 0.55f + lit * 0.45f),
                    start = Offset(center.x + (innerR * cos(a)).toFloat(), center.y + (innerR * sin(a)).toFloat()),
                    end = Offset(center.x + (outerR * cos(a)).toFloat(), center.y + (outerR * sin(a)).toFloat()),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Brushed aluminum top face with fixed studio light sweep
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFDCD8CE),
                        Color(0xFF8B8983),
                        Color(0xFFF0ECE2),
                        Color(0xFF76746E),
                        Color(0xFFDCD8CE)
                    ),
                    center = center
                ),
                radius = knobRadius * 0.84f,
                center = center
            )

            // Top-left 3D chamfer specular highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                    center = Offset(center.x - knobRadius * 0.28f, center.y - knobRadius * 0.28f),
                    radius = knobRadius * 0.72f
                ),
                radius = knobRadius * 0.84f,
                center = center
            )

            // Machined bevel rim
            drawCircle(
                color = Color(0xFF2A2C30).copy(alpha = 0.6f),
                radius = knobRadius * 0.84f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Recessed amber indicator groove
            val pointerDeg = 135.0 + animatedValue * 270.0
            val pointerRad = pointerDeg * PI / 180.0
            val pStart = knobRadius * 0.26f
            val pEnd = knobRadius * 0.80f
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
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = BabittaPalette.TitaniumPlate
        )
    }
}

/**
 * 3D spring-snapping hardware toggle switch with metallic bat handle, cast shadow, and LED halo.
 */
@Composable
fun HardwareToggleSwitch(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val leverPos by animateFloatAsState(
        targetValue = if (isActive) -1f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 540f),
        label = "toggle_lever_spring"
    )

    Column(
        modifier = modifier
            .semantics {
                contentDescription = "$label toggle switch"
                stateDescription = if (isActive) "Engaged" else "Off"
                role = Role.Switch
            }
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // LED status indicator with glow halo when active
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isActive) BabittaPalette.AmberTick else Color(0xFF3A3D44))
                .border(
                    width = if (isActive) 1.dp else 0.5.dp,
                    color = if (isActive) BabittaPalette.AmberTick.copy(alpha = 0.5f) else Color(0xFF141517),
                    shape = CircleShape
                )
        )

        Canvas(modifier = Modifier.size(32.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f

            // Hex nut bushing with 3D lighting
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFD5CFC4), Color(0xFF5A5D63)),
                    center = Offset(c.x - 3f, c.y - 3f),
                    radius = r * 1.2f
                ),
                radius = r * 0.86f,
                center = c
            )
            drawCircle(color = Color(0xFF141619), radius = r * 0.54f, center = c)

            val leverTipY = c.y + leverPos * r * 0.68f
            // Cast shadow of metallic bat lever
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(c.x + 1.5f, c.y + 2f),
                end = Offset(c.x + 2.5f, leverTipY + 2.5f),
                strokeWidth = 5.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Chrome bat lever
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF4F2EC), Color(0xFF8C9099), Color(0xFF555860))
                ),
                start = c,
                end = Offset(c.x, leverTipY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (isActive) BabittaPalette.AmberTick else BabittaPalette.TextSecondary
        )
    }
}

/**
 * Real-time 3D perspective OLED wavetable terrain visualizer.
 * Renders a 14-slice receding Z-depth history of live FFT audio bands (or harmonic fallback)
 * with perspective foreshortening, painter's-algorithm occlusion, and zero per-frame Path allocations.
 */
@Composable
fun OledWavetableVisualizer(
    isPlaying: Boolean,
    isScreenActive: Boolean,
    subBoost: Float,
    midTone: Float,
    highAir: Float,
    sampleRateLabel: String,
    bitrateLabel: String,
    statusLabel: String,
    spectrum: FloatArray = FloatArray(32),
    hasLiveSpectrum: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shouldAnimate = isPlaying && isScreenActive
    val infiniteTransition = rememberInfiniteTransition(label = "oled_wavetable")
    val animatedPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "wavetable_phase"
    )
    val phase = if (shouldAnimate) animatedPhase else 0.75f

    val sliceCount = 14
    val pointCount = 32
    // Pre-allocated Z-history ring buffer and reusable Path objects (zero GC churn per frame)
    val history = remember { Array(sliceCount) { FloatArray(pointCount) } }
    var headSlice by remember { mutableIntStateOf(0) }
    val strokePaths = remember { Array(sliceCount) { Path() } }
    val fillPaths = remember { Array(sliceCount) { Path() } }

    LaunchedEffect(spectrum, isPlaying) {
        if (hasLiveSpectrum && isPlaying && spectrum.isNotEmpty()) {
            headSlice = (headSlice + 1) % sliceCount
            val target = history[headSlice]
            for (i in 0 until pointCount) {
                val srcIdx = (i * spectrum.size) / pointCount
                target[i] = spectrum[srcIdx.coerceIn(0, spectrum.lastIndex)]
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BabittaPalette.OledScreenBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(end = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("+18", "+12", " 0", "dB", "-12", "-24", "-48").forEach { tick ->
                    Text(
                        text = tick,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BabittaPalette.TextSecondary.copy(alpha = 0.75f),
                        lineHeight = 11.sp
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 28.dp, top = 4.dp, bottom = 16.dp, end = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val ampScale = (if (isPlaying) 0.34f else 0.12f) + (subBoost * 0.14f)
                val freqMult = 2.0f + midTone * 2.2f
                val harmonic = 0.35f + highAir * 0.45f

                // Horizon reference grid
                drawLine(
                    color = BabittaPalette.CyanGlow.copy(alpha = 0.14f),
                    start = Offset(w * 0.14f, h * 0.24f),
                    end = Offset(w * 0.86f, h * 0.24f),
                    strokeWidth = 1f
                )

                // Draw back-to-front (painter's algorithm) for true 3D occlusion
                for (zIdx in 0 until sliceCount) {
                    val depth = zIdx.toFloat() / (sliceCount - 1) // 0 = far back, 1 = foreground
                    val perspWidth = w * (0.64f + depth * 0.36f)
                    val xOrigin = (w - perspWidth) * 0.5f
                    val baselineY = h * (0.26f + depth * 0.62f)
                    val sliceAmp = h * ampScale * (0.45f + depth * 0.55f)

                    val ringIdx = (headSlice - (sliceCount - 1 - zIdx) + sliceCount * 2) % sliceCount
                    val sliceBins = history[ringIdx]

                    val strokePath = strokePaths[zIdx].apply { reset() }
                    val fillPath = fillPaths[zIdx].apply { reset() }

                    var peakEnergy = 0f
                    for (i in 0 until pointCount) {
                        val u = i.toFloat() / (pointCount - 1)
                        val x = xOrigin + u * perspWidth
                        val envelope = sin(u * PI).toFloat()
                        val sample = if (hasLiveSpectrum && isPlaying) {
                            sliceBins[i] * (0.6f + envelope * 0.4f)
                        } else {
                            val primary = sin(u * freqMult * PI + phase + depth * 2.6f).toFloat()
                            val overtone = sin(u * freqMult * 2.0 * PI - phase * 1.3f + depth * 3.1f).toFloat() * harmonic
                            kotlin.math.abs(primary + overtone) * 0.52f * envelope
                        }
                        if (sample > peakEnergy) peakEnergy = sample
                        val y = (baselineY - sample * sliceAmp).coerceIn(2f, h - 2f)

                        if (i == 0) {
                            strokePath.moveTo(x, y)
                            fillPath.moveTo(x, baselineY)
                            fillPath.lineTo(x, y)
                        } else {
                            strokePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(xOrigin + perspWidth, baselineY)
                    fillPath.close()

                    // Occlusion fill hides rear slices behind front peaks
                    drawPath(
                        path = fillPath,
                        color = BabittaPalette.OledScreenBg.copy(alpha = 0.88f)
                    )

                    val fogAlpha = (0.18f + depth * 0.82f).coerceIn(0.18f, 1f)
                    val strokeColor = when {
                        zIdx == sliceCount - 1 -> BabittaPalette.CyanBright
                        peakEnergy > 0.68f -> BabittaPalette.AmberTick.copy(alpha = fogAlpha)
                        else -> BabittaPalette.CyanGlow.copy(alpha = fogAlpha)
                    }

                    drawPath(
                        path = strokePath,
                        color = strokeColor,
                        style = Stroke(width = (0.85f + depth * 1.15f).dp.toPx())
                    )
                }

                // Bottom frequency axis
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

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("20Hz", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text(
                    text = if (hasLiveSpectrum) "3D FFT // LIVE" else "3D WAVETABLE",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = BabittaPalette.TextSecondary
                )
                Text("ART", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.CyanGlow)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .border(0.5.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SR: $sampleRateLabel",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = "BR: $bitrateLabel",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = statusLabel,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = if (statusLabel == "ERROR") BabittaPalette.AmberTick else BabittaPalette.CyanBright
            )
        }
    }
}
