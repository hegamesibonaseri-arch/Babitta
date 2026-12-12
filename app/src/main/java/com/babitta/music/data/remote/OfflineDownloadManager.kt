package com.babitta.music.data.remote

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import com.babitta.music.core.database.BabittaDao
import com.babitta.music.core.database.toEntity
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.AudioSpec
import com.babitta.music.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
sealed interface DownloadStatus {
    data object Idle : DownloadStatus
    data class Downloading(val progress: Float) : DownloadStatus
    data class Completed(val localUri: String) : DownloadStatus
    data class Failed(val reason: String) : DownloadStatus
}

/**
 * Downloads legal online audio tracks into the public Music/Babitta folder (Scoped Storage)
 * with Wi-Fi-only data-saving enforcement and automatic Room library indexing.
 */
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val babittaDao: BabittaDao,
    private val ioDispatcher: CoroutineDispatcher
) {
    private val _downloads = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadStatus>> = _downloads.asStateFlow()

    fun isUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun downloadTrack(
        key: String,
        title: String,
        artist: String,
        downloadUrl: String,
        format: String,
        artworkUrl: String?,
        wifiOnly: Boolean
    ): Result<Track> = withContext(ioDispatcher) {
        if (wifiOnly && !isUnmeteredWifi()) {
            val msg = "Wi-Fi Only enabled — connect to Wi-Fi to save cellular data"
            _downloads.update { it + (key to DownloadStatus.Failed(msg)) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _downloads.update { it + (key to DownloadStatus.Downloading(0f)) }

        runCatching {
            val ext = format.lowercase().takeIf { it in listOf("mp3", "flac", "ogg", "m4a", "wav") } ?: "mp3"
            val mime = when (ext) {
                "flac" -> "audio/flac"
                "ogg" -> "audio/ogg"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                else -> "audio/mpeg"
            }
            val safeName = title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").take(64).ifBlank { "babitta_track" }
            val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.$ext"

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "BabittaAudioPlayer/1.0 (Android)")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(-1L)
            val savedUriString = try {
                conn.inputStream.use { input ->
                    saveToPublicMusicBabitta(fileName, mime) { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesRead = 0L
                        var lastProgressEmit = -1
                        while (true) {
                            val count = input.read(buffer)
                            if (count <= 0) break
                            output.write(buffer, 0, count)
                            bytesRead += count
                            if (totalBytes > 0L) {
                                val pct = ((bytesRead * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastProgressEmit) {
                                    lastProgressEmit = pct
                                    _downloads.update { it + (key to DownloadStatus.Downloading(pct / 100f)) }
                                }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            val track = Track(
                id = "offline_${UUID.randomUUID()}",
                title = title.ifBlank { safeName },
                artist = artist.ifBlank { "Offline Download" },
                album = "Babitta Offline",
                durationMs = 0L,
                artworkUri = artworkUrl,
                source = AudioSource.LocalFile(
                    contentUri = savedUriString,
                    folderPath = "Music/Babitta/"
                ),
                audioSpec = AudioSpec(
                    format = ext.uppercase(),
                    bitrateKbps = if (ext == "flac") 1411 else 192
                ),
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
            babittaDao.upsertTracks(listOf(track.toEntity()))
            _downloads.update { it + (key to DownloadStatus.Completed(savedUriString)) }
            track
        }.onFailure { err ->
            _downloads.update { it + (key to DownloadStatus.Failed(err.localizedMessage ?: "Download failed")) }
        }
    }

    private fun saveToPublicMusicBabitta(
        fileName: String,
        mimeType: String,
        writer: (java.io.OutputStream) -> Unit
    ): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Babitta")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create MediaStore entry")

            resolver.openOutputStream(uri)?.use(writer)
                ?: throw IllegalStateException("Unable to open output stream")

            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "Babitta"
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use(writer)
            file.toURI().toString()
        }
    }
}
