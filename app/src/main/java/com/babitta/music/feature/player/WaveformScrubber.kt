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
