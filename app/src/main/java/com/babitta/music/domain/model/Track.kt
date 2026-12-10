package com.babitta.music.domain.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface AudioSource {
    data class LocalFile(
        val contentUri: String,
        val folderPath: String,
        val lrcFilePath: String? = null // Auto-detected sidecar .lrc lyrics
    ) : AudioSource

    data class RemoteStream(
        val streamUrl: String,
        val providerName: String,       // e.g., "Radio", "Podcast", "Navidrome"
        val externalHandoffUrl: String? = null
    ) : AudioSource
}

@Immutable
data class AudioSpec(
    val format: String,                 // e.g., "FLAC", "WAV", "MP3"
    val bitDepth: Int? = null,          // e.g., 24
    val sampleRateHz: Int? = null,      // e.g., 96000
    val bitrateKbps: Int? = null        // e.g., 320
) {
    /** Formats a compact Hi-Res badge such as "FLAC • 24-bit / 96kHz" or "MP3 • 320kbps". */
    fun toBadgeLabel(): String = buildString {
        append(format.uppercase())
        when {
            bitDepth != null && sampleRateHz != null -> {
                val khz = sampleRateHz / 1000f
                val khzText = if (khz % 1f == 0f) "${khz.toInt()}kHz" else "${"%.1f".format(khz)}kHz"
                append(" • $bitDepth-bit / $khzText")
            }
            bitrateKbps != null && bitrateKbps > 0 -> append(" • ${bitrateKbps}kbps")
        }
    }
}

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val source: AudioSource,
    val audioSpec: AudioSpec,
    val waveformPeaks: List<Float> = emptyList(), // Normalized 0f..1f peaks cached in Room
    val isFavorite: Boolean = false,
    val dateAddedSec: Long = 0L
)
