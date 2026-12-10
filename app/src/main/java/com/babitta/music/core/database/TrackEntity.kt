package com.babitta.music.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.AudioSpec
import com.babitta.music.domain.model.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val isLocal: Boolean,
    val uriOrUrl: String,
    val folderOrProvider: String,
    val lrcOrHandoffUrl: String?,
    val format: String,
    val bitDepth: Int?,
    val sampleRateHz: Int?,
    val bitrateKbps: Int?,
    val waveformPeaks: List<Float>,
    val isFavorite: Boolean,
    val dateAddedSec: Long
)

fun TrackEntity.toDomain(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUri = artworkUri,
    source = if (isLocal) {
        AudioSource.LocalFile(
            contentUri = uriOrUrl,
            folderPath = folderOrProvider,
            lrcFilePath = lrcOrHandoffUrl
        )
    } else {
        AudioSource.RemoteStream(
            streamUrl = uriOrUrl,
            providerName = folderOrProvider,
            externalHandoffUrl = lrcOrHandoffUrl
        )
    },
    audioSpec = AudioSpec(
        format = format,
        bitDepth = bitDepth,
        sampleRateHz = sampleRateHz,
        bitrateKbps = bitrateKbps
    ),
    waveformPeaks = waveformPeaks,
    isFavorite = isFavorite,
    dateAddedSec = dateAddedSec
)

fun Track.toEntity(): TrackEntity {
    val (isLocal, uriOrUrl, folderOrProvider, extra) = when (val src = source) {
        is AudioSource.LocalFile -> Quad(true, src.contentUri, src.folderPath, src.lrcFilePath)
        is AudioSource.RemoteStream -> Quad(false, src.streamUrl, src.providerName, src.externalHandoffUrl)
    }
    return TrackEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUri = artworkUri,
        isLocal = isLocal,
        uriOrUrl = uriOrUrl,
        folderOrProvider = folderOrProvider,
        lrcOrHandoffUrl = extra,
        format = audioSpec.format,
        bitDepth = audioSpec.bitDepth,
        sampleRateHz = audioSpec.sampleRateHz,
        bitrateKbps = audioSpec.bitrateKbps,
        waveformPeaks = waveformPeaks,
        isFavorite = isFavorite,
        dateAddedSec = dateAddedSec
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
