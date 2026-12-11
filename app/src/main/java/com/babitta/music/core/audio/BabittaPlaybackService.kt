package com.babitta.music.core.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class BabittaPlaybackService : MediaSessionService() {

    @Inject lateinit var eqController: BabittaEqualizerController

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private val widgetReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val player = exoPlayer ?: return
            when (intent.action) {
                "com.babitta.music.ACTION_PLAY_PAUSE" -> if (player.isPlaying) player.pause() else player.play()
                "com.babitta.music.ACTION_NEXT" -> player.seekToNextMediaItem()
                "com.babitta.music.ACTION_PREV" -> player.seekToPreviousMediaItem()
            }
        }
    }

    companion object {
        private val _audioSessionId = MutableStateFlow(C.AUDIO_SESSION_ID_UNSET)
        val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val filter = IntentFilter().apply {
            addAction("com.babitta.music.ACTION_PLAY_PAUSE")
            addAction("com.babitta.music.ACTION_NEXT")
            addAction("com.babitta.music.ACTION_PREV")
        }
        ContextCompat.registerReceiver(this, widgetReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .also { player ->
                _audioSessionId.value = player.audioSessionId
                mediaSession = MediaSession.Builder(this, player).build()
            }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(widgetReceiver) } catch (_: Exception) {}
        eqController.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        _audioSessionId.value = C.AUDIO_SESSION_ID_UNSET
        super.onDestroy()
    }
}
