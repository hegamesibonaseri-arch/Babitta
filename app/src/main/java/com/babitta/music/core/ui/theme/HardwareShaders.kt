package com.babitta.music.core.ui.theme

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext

private const val BRUSHED_TITANIUM_AGSL = """
    uniform float2 iResolution;
    uniform float2 iTilt;

    float hash(float n) {
        return fract(sin(n) * 43758.5453123);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        // Anisotropic horizontal micro-grain
        float grain = (hash(floor(fragCoord.y * 1.4)) - 0.5) * 0.045
                    + (hash(floor(fragCoord.y * 3.1) + floor(fragCoord.x * 0.06)) - 0.5) * 0.025;

        // Gyroscope-driven studio specular band
        float lightCenter = clamp(0.45 + iTilt.x * 0.35, 0.1, 0.9);
        float spec = exp(-pow((uv.x - lightCenter) * 3.2, 2.0)) * 0.14;
        float topBevel = smoothstep(0.0, 0.08, uv.y) * 0.04;
        float bottomShadow = smoothstep(1.0, 0.88, uv.y) * 0.05;

        // Base champagne-titanium tone
        float3 base = float3(0.755, 0.729, 0.682);
        float3 col = base + float3(grain) + float3(spec) - float3(0.04 - topBevel) - float3(0.05 - bottomShadow);
        return half4(clamp(col, 0.0, 1.0), 1.0);
    }
"""

private const val OLED_GLASS_AGSL = """
    uniform float2 iResolution;
    uniform float2 iTilt;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        // Subtle OLED micro-scanline
        float scanline = 0.035 * (0.5 + 0.5 * sin(fragCoord.y * 3.14159));
        // Curved glass diagonal sheen shifted by tilt
        float sheenPos = (uv.x * 0.7 + uv.y * 0.5) - (0.35 + iTilt.x * 0.18);
        float sheen = exp(-pow(sheenPos * 7.5, 2.0)) * 0.075;
        // Recessed bezel vignette
        float2 d = abs(uv - 0.5) * 2.0;
        float vig = smoothstep(0.72, 1.0, max(d.x, d.y)) * 0.42;

        float3 rgb = float3(0.72, 0.88, 1.0) * sheen;
        float alpha = clamp(scanline + vig + sheen, 0.0, 0.65);
        return half4(rgb, alpha);
    }
"""

/**
 * Tracks subtle device tilt (-1f..1f) for physically reactive metallic sheen and OLED reflections.
 */
@Composable
fun rememberDeviceTilt(): State<Offset> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val tx = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val ty = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                val prev = tiltState.value
                // Low-pass filter for buttery-smooth metallic specular glide
                tiltState.value = Offset(
                    x = prev.x + (tx - prev.x) * 0.12f,
                    y = prev.y + (ty - prev.y) * 0.12f
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    return tiltState
}

/**
 * Applies a GPU-accelerated AGSL brushed-titanium faceplate shader on Android 13+ (API 33+)
 * with automatic fallback to [BabittaMaterials.TitaniumFaceplateBrush] on older devices.
 */
fun Modifier.brushedTitaniumSurface(tilt: Offset = Offset.Zero): Modifier = this.drawBehind {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = RuntimeShader(BRUSHED_TITANIUM_AGSL).apply {
            setFloatUniform("iResolution", size.width, size.height)
            setFloatUniform("iTilt", tilt.x, tilt.y)
        }
        drawRect(brush = ShaderBrush(shader))
    } else {
        drawRect(brush = BabittaMaterials.TitaniumFaceplateBrush)
    }
}

/**
 * Overlays recessed OLED curved-glass specular reflection, scanlines, and bezel vignette.
 */
fun Modifier.oledGlassOverlay(tilt: Offset = Offset.Zero): Modifier = this.drawWithContent {
    drawContent()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = RuntimeShader(OLED_GLASS_AGSL).apply {
            setFloatUniform("iResolution", size.width, size.height)
            setFloatUniform("iTilt", tilt.x, tilt.y)
        }
        drawRect(brush = ShaderBrush(shader))
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.05f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.25f)
                )
            )
        )
    }
}
