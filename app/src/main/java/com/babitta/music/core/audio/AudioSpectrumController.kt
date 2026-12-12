package com.babitta.music.core.audio

import android.media.audiofx.Visualizer
import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.hypot
import kotlin.math.log10

/**
 * Captures real-time FFT magnitude bands from the active Media3 audio session.
 * Emits a smoothed 32-band normalized [FloatArray] (0f..1f) for the 3D OLED wavetable.
 * Falls back gracefully (empty/idle) if the device denies Visualizer capture.
 */
@Singleton
class AudioSpectrumController @Inject constructor() {

    companion object {
        const val BAND_COUNT = 32
    }

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private val smoothedBands = FloatArray(BAND_COUNT)

    private val _spectrum = MutableStateFlow(FloatArray(BAND_COUNT))
    val spectrum: StateFlow<FloatArray> = _spectrum.asStateFlow()

    private val _hasLiveCapture = MutableStateFlow(false)
    val hasLiveCapture: StateFlow<Boolean> = _hasLiveCapture.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == attachedSessionId) return
        release()

        runCatching {
            val captureSize = Visualizer.getCaptureSizeRange().last().coerceAtMost(1024)
            val vis = Visualizer(audioSessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            processFft(fft)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            visualizer = vis
            attachedSessionId = audioSessionId
            _hasLiveCapture.value = true
        }.onFailure {
            _hasLiveCapture.value = false
        }
    }

    private fun processFft(fft: ByteArray) {
        val binCount = fft.size / 2
        val out = FloatArray(BAND_COUNT)
        for (band in 0 until BAND_COUNT) {
            // Logarithmic frequency mapping for musical low/mid/high distribution
            val startBin = (1 + (band * band * (binCount - 2)) / (BAND_COUNT * BAND_COUNT))
                .coerceIn(1, binCount - 1)
            val endBin = (1 + ((band + 1) * (band + 1) * (binCount - 2)) / (BAND_COUNT * BAND_COUNT))
                .coerceIn(startBin, binCount - 1)

            var maxMag = 0f
            for (k in startBin..endBin) {
                val real = fft[2 * k].toFloat()
                val imag = if (2 * k + 1 < fft.size) fft[2 * k + 1].toFloat() else 0f
                val mag = hypot(real, imag)
                if (mag > maxMag) maxMag = mag
            }
            val dbNorm = (log10(1f + maxMag) / 2.1f).coerceIn(0f, 1f)
            // Fast attack, smooth decay for tactile OLED phosphor feel
            val prev = smoothedBands[band]
            val smoothed = if (dbNorm > prev) {
                prev + (dbNorm - prev) * 0.65f
            } else {
                prev * 0.82f + dbNorm * 0.18f
            }
            smoothedBands[band] = smoothed
            out[band] = smoothed
        }
        _spectrum.value = out
    }

    fun release() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        _hasLiveCapture.value = false
    }
}
