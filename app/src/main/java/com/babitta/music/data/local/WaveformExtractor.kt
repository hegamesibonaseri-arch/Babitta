package com.babitta.music.data.local

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max

class WaveformExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun extractPeaks(
        contentUri: Uri,
        barCount: Int = 96
    ): Result<List<Float>> = withContext(ioDispatcher) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null

        try {
            extractor.setDataSource(context, contentUri, null)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: return@withContext Result.failure(IllegalArgumentException("No audio track found"))

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val durationUs = format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)

            val bucketMax = FloatArray(barCount)
            val bufferInfo = MediaCodec.BufferInfo()

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000L)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)!!
                        val sampleSize = extractor.readSampleData(inBuffer, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIndex, 0, sampleSize, extractor.sampleTime, 0
                            )
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIndex >= 0) {
                    val outBuffer = codec.getOutputBuffer(outIndex)
                    if (outBuffer != null && bufferInfo.size > 0) {
                        val bucketIndex = ((bufferInfo.presentationTimeUs.toDouble() / durationUs) * barCount)
                            .toInt()
                            .coerceIn(0, barCount - 1)

                        val shortBuffer = outBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var localPeak = 0
                        val stride = 16
                        var i = 0
                        while (i < shortBuffer.remaining()) {
                            val amp = abs(shortBuffer.get(i).toInt())
                            if (amp > localPeak) localPeak = amp
                            i += stride
                        }
                        val normalized = localPeak / 32768f
                        bucketMax[bucketIndex] = max(bucketMax[bucketIndex], normalized)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val globalMax = bucketMax.maxOrNull()?.takeIf { it > 0.01f } ?: 1f
            val peaks = bucketMax.map { (it / globalMax).coerceIn(0.08f, 1.0f) }
            Result.success(peaks)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
