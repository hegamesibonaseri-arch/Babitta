package com.babitta.music.feature.player

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.data.local.LyricLine
import com.babitta.music.domain.model.Track

@Immutable
data class PlayerUiState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val ambientGlowColor: Color = BabittaPalette.BrushedGold,
    val lyrics: List<LyricLine> = emptyList(),
    val activeLyricIndex: Int = -1,
    val upNextQueue: List<Track> = emptyList(),
    val playbackError: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

enum class RepeatMode { OFF, ALL, ONE }
