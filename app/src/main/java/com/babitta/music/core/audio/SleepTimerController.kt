package com.babitta.music.core.audio

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L
)

@Singleton
class SleepTimerController @Inject constructor() {

    private var timerJob: Job? = null
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    companion object {
        private const val FADE_OUT_DURATION_MS = 10_000L
        private const val FADE_STEP_MS = 200L
    }

    fun start(
        scope: CoroutineScope,
        durationMinutes: Int,
        onVolumeChange: (Float) -> Unit,
        onTimerComplete: () -> Unit
    ) {
        cancel(onVolumeRestore = { onVolumeChange(1f) })
        val totalMs = durationMinutes * 60_000L
        if (totalMs <= 0L) return

        timerJob = scope.launch {
            var remaining = totalMs
            _state.value = SleepTimerState(isActive = true, remainingMs = remaining)

            while (remaining > FADE_OUT_DURATION_MS) {
                delay(1_000L)
                remaining -= 1_000L
                _state.value = SleepTimerState(isActive = true, remainingMs = remaining)
            }

            val steps = (remaining / FADE_STEP_MS).toInt().coerceAtLeast(1)
            for (step in steps downTo 0) {
                val volume = (step.toFloat() / steps).coerceIn(0f, 1f)
                onVolumeChange(volume)
                _state.value = SleepTimerState(isActive = true, remainingMs = step * FADE_STEP_MS)
                delay(FADE_STEP_MS)
            }

            onTimerComplete()
            onVolumeChange(1f)
            _state.value = SleepTimerState(isActive = false, remainingMs = 0L)
        }
    }

    fun cancel(onVolumeRestore: () -> Unit = {}) {
        timerJob?.cancel()
        timerJob = null
        onVolumeRestore()
        _state.value = SleepTimerState(isActive = false, remainingMs = 0L)
    }
}
