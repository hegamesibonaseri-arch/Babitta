package com.babitta.music.core.audio

import android.media.audiofx.Equalizer
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

enum class EqPreset(val label: String, val bandOffsetsDb: List<Float>) {
    STUDIO_FLAT("Studio Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    VOCAL_CLARITY("Vocal Clarity", listOf(-2f, 0f, 3.5f, 4f, 1.5f)),
    DEEP_BASS("Deep Bass", listOf(5f, 3f, 0f, 1f, 2f)),
    ACOUSTIC("Acoustic", listOf(2f, 1f, 0.5f, 2.5f, 3f)),
    CUSTOM("Custom", emptyList())
}

@Immutable
data class EqBand(
    val index: Short,
    val centerFreqHz: Int,
    val levelDb: Float
)

@Immutable
data class EqualizerState(
    val isEnabled: Boolean = false,
    val minDb: Float = -15f,
    val maxDb: Float = 15f,
    val bands: List<EqBand> = emptyList(),
    val activePreset: EqPreset = EqPreset.STUDIO_FLAT
)

@Singleton
class BabittaEqualizerController @Inject constructor() {

    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    /** Attaches the EQ to Media3's active audio session. Safe to call repeatedly. */
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == attachedSessionId) return
        release()

        runCatching {
            val eq = Equalizer(/* priority = */ 0, audioSessionId).apply {
                enabled = _state.value.isEnabled
            }
            equalizer = eq
            attachedSessionId = audioSessionId

            val range = eq.bandLevelRange // Returned in millibels (100 mB = 1 dB)
            val minDb = range[0] / 100f
            val maxDb = range[1] / 100f

            val bands = (0 until eq.numberOfBands).map { i ->
                val bandIdx = i.toShort()
                EqBand(
                    index = bandIdx,
                    centerFreqHz = eq.getCenterFreq(bandIdx) / 1000, // mHz -> Hz
                    levelDb = eq.getBandLevel(bandIdx) / 100f
                )
            }

            _state.update {
                it.copy(minDb = minDb, maxDb = maxDb, bands = bands)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        equalizer?.enabled = enabled
        _state.update { it.copy(isEnabled = enabled) }
    }

    fun setBandLevel(bandIndex: Short, levelDb: Float) {
        val current = _state.value
        val clampedDb = levelDb.coerceIn(current.minDb, current.maxDb)
        val millibels = (clampedDb * 100f).toInt().toShort()

        runCatching { equalizer?.setBandLevel(bandIndex, millibels) }

        _state.update { state ->
            state.copy(
                activePreset = EqPreset.CUSTOM,
                bands = state.bands.map { band ->
                    if (band.index == bandIndex) band.copy(levelDb = clampedDb) else band
                }
            )
        }
    }

    fun applyPreset(preset: EqPreset) {
        if (preset == EqPreset.CUSTOM) return
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            val targetDb = preset.bandOffsetsDb.getOrElse(idx) { 0f }
                .coerceIn(current.minDb, current.maxDb)
            val millibels = (targetDb * 100f).toInt().toShort()
            runCatching { equalizer?.setBandLevel(band.index, millibels) }
            band.copy(levelDb = targetDb)
        }

        _state.update {
            it.copy(activePreset = preset, bands = updatedBands)
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
