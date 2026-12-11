#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

# 1. Add lifecycle-runtime-compose (2.11.0) for collectAsStateWithLifecycle()
if ! grep -q "lifecycle-runtime-compose" gradle/libs.versions.toml; then
  sed -i '/palette = "1.0.0"/a\lifecycle = "2.11.0"' gradle/libs.versions.toml
  sed -i '/androidx-palette = /a\androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }' gradle/libs.versions.toml
fi

if ! grep -q "androidx.lifecycle.runtime.compose" app/build.gradle.kts; then
  sed -i '/implementation(libs.androidx.palette)/a\    implementation(libs.androidx.lifecycle.runtime.compose)' app/build.gradle.kts
fi

# 2. Update PlayerUiState.kt (add playbackError)
cat << 'EOF' > "$PKG/feature/player/PlayerUiState.kt"
package com.babitta.music.feature.player

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.data.local.LyricLine
import com.babitta.music.domain.model.Track

@Immutable
data class PlayerUiState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val ambientGlowColor: Color = BabittaPalette.BrushedGold,
    val lyrics: List<LyricLine> = emptyList(),
    val activeLyricIndex: Int = -1,
    val upNextQueue: List<Track> = emptyList(),
    val playbackError: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

enum class RepeatMode { OFF, ALL, ONE }
EOF

# 3. Update BabittaPlaybackService.kt (Widget BroadcastReceiver + EQ release)
cat << 'EOF' > "$PKG/core/audio/BabittaPlaybackService.kt"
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
EOF

# 4. Patch PlayerViewModel.kt (add EQ methods + onPlayerError)
if ! grep -q "fun setEqEnabled" "$PKG/feature/player/PlayerViewModel.kt"; then
  sed -i 's/import androidx.media3.common.Player/import androidx.media3.common.PlaybackException\nimport androidx.media3.common.Player/' "$PKG/feature/player/PlayerViewModel.kt"
  sed -i 's/import com.babitta.music.core.audio.EqualizerState/import com.babitta.music.core.audio.EqPreset\nimport com.babitta.music.core.audio.EqualizerState/' "$PKG/feature/player/PlayerViewModel.kt"
  sed -i '/override fun onIsPlayingChanged/i\        override fun onPlayerError(error: PlaybackException) {\n            _uiState.update { it.copy(isPlaying = false, playbackError = error.localizedMessage ?: "Playback failed") }\n        }\n' "$PKG/feature/player/PlayerViewModel.kt"
  sed -i '/fun cancelSleepTimer()/i\    fun setEqEnabled(enabled: Boolean) = eqController.setEnabled(enabled)\n    fun applyEqPreset(preset: EqPreset) = eqController.applyPreset(preset)\n    fun setEqBandLevel(bandIndex: Short, levelDb: Float) = eqController.setBandLevel(bandIndex, levelDb)\n' "$PKG/feature/player/PlayerViewModel.kt"
fi

# 5. Update BabittaRootShell.kt (single SharedTransitionLayout + collectAsStateWithLifecycle + AudioTools wiring)
cat << 'EOF' > "$PKG/BabittaRootShell.kt"
package com.babitta.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.feature.library.LibraryViewModel
import com.babitta.music.feature.library.MediaLibraryScreen
import com.babitta.music.feature.online.OnlineDiscoverScreen
import com.babitta.music.feature.player.AudioToolsBottomSheet
import com.babitta.music.feature.player.BabittaPlayerContainer
import com.babitta.music.feature.player.PlayerViewModel

@Composable
fun BabittaRootShell(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel
) {
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val eqState by playerViewModel.equalizerState.collectAsStateWithLifecycle()
    val sleepTimerState by playerViewModel.sleepTimerState.collectAsStateWithLifecycle()
    val abLoopState by playerViewModel.abLoopState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showAudioTools by remember { mutableStateOf(false) }

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BabittaPalette.ObsidianBg)
    ) {
        Scaffold(
            containerColor = BabittaPalette.ObsidianBg,
            bottomBar = {
                if (!isPlayerExpanded) {
                    NavigationBar(containerColor = BabittaPalette.CharcoalSurface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Rounded.Folder, contentDescription = "Local Folders") },
                            label = { Text("Local Folders") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BabittaPalette.ObsidianBg,
                                selectedTextColor = BabittaPalette.BrushedGold,
                                indicatorColor = BabittaPalette.BrushedGold,
                                unselectedIconColor = BabittaPalette.TextSecondary,
                                unselectedTextColor = BabittaPalette.TextSecondary
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Rounded.Public, contentDescription = "Online") },
                            label = { Text("Online") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BabittaPalette.ObsidianBg,
                                selectedTextColor = BabittaPalette.BrushedGold,
                                indicatorColor = BabittaPalette.BrushedGold,
                                unselectedIconColor = BabittaPalette.TextSecondary,
                                unselectedTextColor = BabittaPalette.TextSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            val extraBottom = if (playerState.currentTrack != null && !isPlayerExpanded) 78.dp else 0.dp
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(bottom = extraBottom)
            ) {
                when (selectedTab) {
                    0 -> MediaLibraryScreen(
                        uiState = libraryState,
                        onFilterSelected = libraryViewModel::setFilter,
                        onScanLocalFolders = { libraryViewModel.scanLocalFolders() },
                        onTrackClick = { queue, index -> playerViewModel.playQueue(queue, index) }
                    )
                    1 -> OnlineDiscoverScreen(
                        remoteStreams = libraryState.remoteStreams,
                        searchQuery = libraryState.searchQuery,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onAddStream = libraryViewModel::addRemoteStream,
                        onPlayStream = { queue, index -> playerViewModel.playQueue(queue, index) }
                    )
                }
            }
        }

        // Single SharedTransitionLayout instance for smooth mini <-> full morph
        if (playerState.currentTrack != null) {
            BabittaPlayerContainer(
                uiState = playerState,
                isExpanded = isPlayerExpanded,
                onExpandChange = { isPlayerExpanded = it },
                onPlayPause = playerViewModel::togglePlayPause,
                onSkipNext = playerViewModel::skipNext,
                onSkipPrevious = playerViewModel::skipPrevious,
                onSeek = playerViewModel::seekToFraction,
                onToggleShuffle = playerViewModel::toggleShuffle,
                onCycleRepeat = playerViewModel::cycleRepeatMode,
                onOpenAudioTools = { showAudioTools = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isPlayerExpanded) 0.dp else 80.dp)
            )
        }

        if (showAudioTools) {
            AudioToolsBottomSheet(
                eqState = eqState,
                sleepTimerState = sleepTimerState,
                abLoopState = abLoopState,
                onToggleEq = playerViewModel::setEqEnabled,
                onSelectPreset = playerViewModel::applyEqPreset,
                onBandLevelChange = playerViewModel::setEqBandLevel,
                onStartSleepTimer = playerViewModel::startSleepTimer,
                onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                onToggleAbLoop = playerViewModel::toggleAbLoopPoint,
                onDismiss = { showAudioTools = false }
            )
        }
    }
}
EOF

# 6. Patch BabittaPlayerContainer.kt (add onOpenAudioTools + Tune icon + AutoMirrored QueueMusic)
sed -i 's/import androidx.compose.material.icons.rounded.QueueMusic/import androidx.compose.material.icons.automirrored.rounded.QueueMusic\nimport androidx.compose.material.icons.rounded.Tune/' "$PKG/feature/player/BabittaPlayerContainer.kt"
sed -i 's/Icons.Rounded.QueueMusic/Icons.AutoMirrored.Rounded.QueueMusic/g' "$PKG/feature/player/BabittaPlayerContainer.kt"
sed -i 's/onCycleRepeat: () -> Unit,/onCycleRepeat: () -> Unit,\n    onOpenAudioTools: () -> Unit = {},/g' "$PKG/feature/player/BabittaPlayerContainer.kt"
sed -i 's/onOpenLyricsQueue = { showLyricsQueueSheet = true }/onOpenLyricsQueue = { showLyricsQueueSheet = true },\n                    onOpenAudioTools = onOpenAudioTools/' "$PKG/feature/player/BabittaPlayerContainer.kt"
sed -i 's/Spacer(Modifier.size(48.dp))/IconButton(onClick = onOpenAudioTools) { Icon(Icons.Rounded.Tune, contentDescription = "Audio Tools \& EQ", tint = BabittaPalette.BrushedGold) }/' "$PKG/feature/player/BabittaPlayerContainer.kt"

# 7. Safe external handoff in OnlineDiscoverScreen.kt
sed -i 's/context.startActivity(Intent(Intent.ACTION_VIEW, ytMusicUri))/try { context.startActivity(Intent(Intent.ACTION_VIEW, ytMusicUri)) } catch (_: Exception) {}/' "$PKG/feature/online/OnlineDiscoverScreen.kt"

# 8. Clear deprecation warnings in MainActivity.kt & MediaLibraryScreen.kt
sed -i 's/import androidx.hilt.navigation.compose.hiltViewModel/import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel/' "$PKG/MainActivity.kt"
sed -i 's/import androidx.compose.material.icons.rounded.KeyboardArrowRight/import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight/' "$PKG/feature/library/MediaLibraryScreen.kt"
sed -i 's/Icons.Rounded.KeyboardArrowRight/Icons.AutoMirrored.Rounded.KeyboardArrowRight/g' "$PKG/feature/library/MediaLibraryScreen.kt"

# 9. Commit & push to trigger GitHub Actions
git add .
git commit -m "Apply audit fixes: single SharedTransitionLayout, wired EQ/AudioTools, Glance receiver, lifecycle-safe flows"
git push origin main

echo "✅ All audit fixes applied and pushed to GitHub!"
