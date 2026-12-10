package com.babitta.music.core.audio

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
sealed interface AbLoopState {
    data object Inactive : AbLoopState
    data class PointASet(val startMs: Long) : AbLoopState
    data class Looping(val startMs: Long, val endMs: Long) : AbLoopState
}

@Singleton
class AbLoopController @Inject constructor() {

    private val _state = MutableStateFlow<AbLoopState>(AbLoopState.Inactive)
    val state: StateFlow<AbLoopState> = _state.asStateFlow()

    fun onToggleLoopPoint(currentPositionMs: Long) {
        _state.value = when (val current = _state.value) {
            is AbLoopState.Inactive -> AbLoopState.PointASet(startMs = currentPositionMs)
            is AbLoopState.PointASet -> {
                if (currentPositionMs > current.startMs + 500L) {
                    AbLoopState.Looping(startMs = current.startMs, endMs = currentPositionMs)
                } else {
                    AbLoopState.Inactive
                }
            }
            is AbLoopState.Looping -> AbLoopState.Inactive
        }
    }

    fun checkLoopBoundary(currentPositionMs: Long, onSeekTo: (Long) -> Unit) {
        val current = _state.value
        if (current is AbLoopState.Looping && currentPositionMs >= current.endMs) {
            onSeekTo(current.startMs)
        }
    }

    fun clear() {
        _state.value = AbLoopState.Inactive
    }
}
