package com.babitta.music.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
        if (peaks.isNotEmpty()) peaks else List(64) { index ->
            if (index % 3 == 0) 0.35f else 0.18f
        }
    }

    val activeProgress = if (isDragging) dragProgress else progress
    val goldBrush = remember {
        Brush.verticalGradient(
            colors = listOf(BabittaPalette.SoftGoldHighlight, BabittaPalette.BrushedGold)
        )
    }
    val inactiveColor = Color(0xFF3A3C45)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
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
                        val step = (dragProgress * 20).toInt()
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
        val barCount = displayPeaks.size
        val gapPx = 3.dp.toPx()
        val barWidth = ((size.width - gapPx * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

        displayPeaks.forEachIndexed { index, amplitude ->
            val barFraction = index.toFloat() / barCount.coerceAtLeast(1)
            val isPlayed = barFraction <= activeProgress
            val barHeight = (amplitude * size.height).coerceAtLeast(4.dp.toPx())
            val x = index * (barWidth + gapPx)
            val topY = centerY - (barHeight / 2f)

            if (isPlayed) {
                drawRoundRect(
                    brush = goldBrush,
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
    }
}
