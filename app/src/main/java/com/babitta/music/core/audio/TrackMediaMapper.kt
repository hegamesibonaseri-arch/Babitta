package com.babitta.music.core.audio

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.Track

fun Track.toMediaItem(): MediaItem {
    val uriString = when (val src = source) {
        is AudioSource.LocalFile -> src.contentUri
        is AudioSource.RemoteStream -> src.streamUrl
    }

    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse))
        .build()

    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uriString)
        .setMediaMetadata(metadata)
        .build()
}
