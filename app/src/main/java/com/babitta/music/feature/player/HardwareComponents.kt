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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
        drawLine(
            color = Color(0xFF9EA2AA).copy(alpha = 0.45f),
            start = Offset(c.x - r * 0.35f, c.y),
            end = Offset(c.x + r * 0.35f, c.y),
            strokeWidth = 1f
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
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE3C892), BabittaPalette.BrassRing, Color(0xFF6E5834)),
                center = Offset(r * 0.75f, r * 0.75f),
                radius = r * 1.3f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFF2B2D31),
            radius = r * 0.70f,
            center = c
        )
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
    onDragStart: () -> Unit = {},
    modifier: Modifier = Modifier,
    knobSize: Dp = 54.dp
) {
    val haptics = LocalHapticFeedback.current
    var internalValue by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val percent = (internalValue * 100).toInt()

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

            drawCircle(
                color = Color(0xFF121316),
                radius = knobRadius + 1.5.dp.toPx(),
                center = center
            )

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

            drawCircle(
                color = Color(0xFF2A2C30).copy(alpha = 0.55f),
                radius = knobRadius * 0.86f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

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

@Composable
fun HardwareToggleSwitch(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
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
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (isActive) BabittaPalette.AmberTick else Color(0xFF3A3D44))
                .border(0.5.dp, Color(0xFF141517), CircleShape)
        )

        Canvas(modifier = Modifier.size(30.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC5BEB2), Color(0xFF5A5D63)),
                    center = Offset(c.x - 3f, c.y - 3f),
                    radius = r * 1.2f
                ),
                radius = r * 0.88f,
                center = c
            )
            drawCircle(
                color = Color(0xFF1B1C20),
                radius = r * 0.56f,
                center = c
            )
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

        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (isActive) BabittaPalette.AmberTick else BabittaPalette.TextSecondary
        )
    }
}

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
                val layers = 11
                val points = 42
                val ampScale = (if (isPlaying) 0.28f else 0.14f) + (subBoost * 0.14f)
                val freqMult = 2.0f + midTone * 2.2f
                val harmonic = 0.35f + highAir * 0.45f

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
                Text("10Hz", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text("10Hz-22kHz", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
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
