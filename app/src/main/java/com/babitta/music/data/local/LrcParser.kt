package com.babitta.music.data.local

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String
)

class LrcParser @Inject constructor(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    suspend fun parseFile(lrcFilePath: String): List<LyricLine> = withContext(ioDispatcher) {
        val file = File(lrcFilePath)
        if (!file.exists() || !file.canRead()) return@withContext emptyList()
        parseRawText(file.readText(Charsets.UTF_8))
    }

    fun parseRawText(rawLrc: String): List<LyricLine> {
        var offsetMs = 0L
        val parsedLines = mutableListOf<LyricLine>()

        rawLrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            offsetRegex.find(trimmed)?.let { match ->
                offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val lyricText = trimmed.replace(timestampRegex, "").trim()
            if (lyricText.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    1 -> fracRaw.toLong() * 100
                    2 -> fracRaw.toLong() * 10
                    3 -> fracRaw.toLong()
                    else -> 0L
                }
                val totalMs = ((minutes * 60 + seconds) * 1000 + millis + offsetMs).coerceAtLeast(0L)
                parsedLines.add(LyricLine(timeMs = totalMs, text = lyricText))
            }
        }

        return parsedLines.sortedBy { it.timeMs }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
