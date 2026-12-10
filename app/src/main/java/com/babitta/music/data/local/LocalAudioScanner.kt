package com.babitta.music.data.local

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.AudioSpec
import com.babitta.music.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class LocalAudioScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        private const val MIN_DURATION_MS = 15_000L
        private val EXCLUDED_FOLDER_KEYWORDS = listOf(
            "whatsapp voice notes",
            "whatsapp audio",
            "call recordings",
            "recordings/call",
            "ringtones",
            "alarms",
            "notifications"
        )
    }

    suspend fun scanLocalTracks(allowedFolders: Set<String> = emptySet()): List<Track> =
        withContext(ioDispatcher) {
            val tracks = mutableListOf<Track>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
            val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val folderPath = when {
                        relPathCol >= 0 -> cursor.getString(relPathCol).orEmpty()
                        filePath.isNotBlank() -> File(filePath).parent.orEmpty()
                        else -> "Internal/Music"
                    }

                    val lowerFolder = folderPath.lowercase()
                    if (EXCLUDED_FOLDER_KEYWORDS.any { lowerFolder.contains(it) }) continue
                    if (allowedFolders.isNotEmpty() && allowedFolders.none { folderPath.startsWith(it, ignoreCase = true) }) {
                        continue
                    }

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    val mimeType = cursor.getString(mimeCol).orEmpty()
                    val audioSpec = extractAudioSpec(contentUri, mimeType, filePath)
                    val lrcPath = findSidecarLrc(filePath)

                    tracks.add(
                        Track(
                            id = "local_$id",
                            title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" },
                            artist = cursor.getString(artistCol).orEmpty()
                                .takeIf { it != "<unknown>" && it.isNotBlank() } ?: "Unknown Artist",
                            album = cursor.getString(albumCol).orEmpty().ifBlank { "Unknown Album" },
                            durationMs = cursor.getLong(durationCol),
                            artworkUri = artworkUri,
                            source = AudioSource.LocalFile(
                                contentUri = contentUri.toString(),
                                folderPath = folderPath.trimEnd('/'),
                                lrcFilePath = lrcPath
                            ),
                            audioSpec = audioSpec,
                            dateAddedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
            tracks
        }

    private fun extractAudioSpec(uri: Uri, mimeType: String, filePath: String): AudioSpec {
        val format = File(filePath).extension.takeIf { it.isNotBlank() }?.uppercase()
            ?: mimeType.substringAfter("/", "AUDIO").uppercase()

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.div(1000)

            val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
            } else null

            val bitDepth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
            } else null

            AudioSpec(
                format = format,
                bitDepth = bitDepth,
                sampleRateHz = sampleRate,
                bitrateKbps = bitrateKbps
            )
        } catch (_: Exception) {
            AudioSpec(format = format)
        } finally {
            retriever.release()
        }
    }

    private fun findSidecarLrc(audioFilePath: String): String? {
        if (audioFilePath.isBlank()) return null
        val audioFile = File(audioFilePath)
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        return lrcFile.takeIf { it.exists() && it.canRead() }?.absolutePath
    }
}
