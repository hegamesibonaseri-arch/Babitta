package com.babitta.music.core.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.babitta.music.feature.widget.BabittaGlanceWidget
import com.babitta.music.feature.widget.BabittaWidgetKeys
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BabittaPlaybackService : MediaSessionService() {

    @Inject lateinit var eqController: BabittaEqualizerController

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncWidgetState(exoPlayer)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncWidgetState(exoPlayer)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncWidgetState(exoPlayer)
        }
    }

    private val widgetReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val player = exoPlayer ?: return
            when (intent.action) {
                "com.babitta.music.ACTION_PLAY_PAUSE" -> {
                    if (player.isPlaying) player.pause() else player.play()
                    syncWidgetState(player)
                }
                "com.babitta.music.ACTION_NEXT" -> {
                    player.seekToNextMediaItem()
                    syncWidgetState(player)
                }
                "com.babitta.music.ACTION_PREV" -> {
                    player.seekToPreviousMediaItem()
                    syncWidgetState(player)
                }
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
                player.addListener(playerListener)
                mediaSession = MediaSession.Builder(this, player).build()
            }
    }

    private fun syncWidgetState(player: ExoPlayer?) {
        val currentPlayer = player ?: return
        val meta = currentPlayer.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "No Track Loaded"
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Babitta Audio"
        val isPlaying = currentPlayer.isPlaying

        serviceScope.launch {
            try {
                val manager = GlanceAppWidgetManager(this@BabittaPlaybackService)
                val glanceIds = manager.getGlanceIds(BabittaGlanceWidget::class.java)
                val widget = BabittaGlanceWidget()
                glanceIds.forEach { glanceId ->
                    updateAppWidgetState(this@BabittaPlaybackService, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[BabittaWidgetKeys.TRACK_TITLE] = title
                            this[BabittaWidgetKeys.TRACK_ARTIST] = artist
                            this[BabittaWidgetKeys.IS_PLAYING] = isPlaying
                        }
                    }
                    widget.update(this@BabittaPlaybackService, glanceId)
                }
            } catch (_: Exception) {
                // Glance state update is best-effort when no widget is placed
            }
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
        exoPlayer?.removeListener(playerListener)
        eqController.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        _audioSessionId.value = C.AUDIO_SESSION_ID_UNSET
        serviceScope.cancel()
        super.onDestroy()
    }
}
