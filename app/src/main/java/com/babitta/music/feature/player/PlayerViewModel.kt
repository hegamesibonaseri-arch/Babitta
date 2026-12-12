package com.babitta.music.feature.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.babitta.music.core.audio.AbLoopController
import com.babitta.music.core.audio.AbLoopState
import com.babitta.music.core.audio.AmbientGlowExtractor
import com.babitta.music.core.audio.BabittaEqualizerController
import com.babitta.music.core.audio.BabittaPlaybackService
import com.babitta.music.core.audio.EqPreset
import com.babitta.music.core.audio.EqualizerState
import com.babitta.music.core.audio.SleepTimerController
import com.babitta.music.core.audio.SleepTimerState
import com.babitta.music.core.audio.toMediaItem
import com.babitta.music.core.database.BabittaDao
import com.babitta.music.data.local.LrcParser
import com.babitta.music.data.local.WaveformExtractor
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.Track
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val babittaDao: BabittaDao,
    private val waveformExtractor: WaveformExtractor,
    private val lrcParser: LrcParser,
    private val ambientGlowExtractor: AmbientGlowExtractor,
    private val eqController: BabittaEqualizerController,
    private val spectrumController: com.babitta.music.core.audio.AudioSpectrumController,
    private val sleepTimerController: SleepTimerController,
    private val abLoopController: AbLoopController
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val equalizerState: StateFlow<EqualizerState> = eqController.state
    val spectrumState: StateFlow<FloatArray> = spectrumController.spectrum
    val hasLiveSpectrum: StateFlow<Boolean> = spectrumController.hasLiveCapture
    val sleepTimerState: StateFlow<SleepTimerState> = sleepTimerController.state
    val abLoopState: StateFlow<AbLoopState> = abLoopController.state

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionPollingJob: Job? = null

    private var activeQueueById: Map<String, Track> = emptyMap()
    private var activeQueueList: List<Track> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            _uiState.update { it.copy(isPlaying = false, playbackError = error.localizedMessage ?: "Playback failed") }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val trackId = mediaItem?.mediaId ?: return
            val track = activeQueueById[trackId] ?: return
            onActiveTrackChanged(track)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(isShuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            }
            _uiState.update { it.copy(repeatMode = mapped) }
        }
    }

    init {
        connectToPlaybackService()
        observeAudioSessionForEq()
    }

    private fun connectToPlaybackService() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, BabittaPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener({
            runCatching { future.get() }.onSuccess { controller ->
                mediaController = controller
                controller.addListener(playerListener)
                syncInitialControllerState(controller)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun observeAudioSessionForEq() {
        viewModelScope.launch {
            BabittaPlaybackService.audioSessionId.collect { sessionId ->
                eqController.attachToSession(sessionId)
                spectrumController.attachToSession(sessionId)
            }
        }
    }

    private fun syncInitialControllerState(controller: MediaController) {
        _uiState.update {
            it.copy(
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(1L),
                isShuffleEnabled = controller.shuffleModeEnabled
            )
        }
        if (controller.isPlaying) startPositionPolling()
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return

        activeQueueList = tracks
        activeQueueById = tracks.associateBy { it.id }

        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        controller.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, 0L)
        controller.prepare()
        controller.play()

        onActiveTrackChanged(tracks[safeIndex])
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun skipNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
        } else {
            controller.seekToPreviousMediaItem()
        }
    }

    fun seekToFraction(fraction: Float) {
        val controller = mediaController ?: return
        val duration = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        val targetMs = (fraction.coerceIn(0f, 1f) * duration).toLong()
        controller.seekTo(targetMs)
        _uiState.update { it.copy(positionMs = targetMs) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleAbLoopPoint() {
        val pos = mediaController?.currentPosition ?: _uiState.value.positionMs
        abLoopController.onToggleLoopPoint(pos)
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerController.start(
            scope = viewModelScope,
            durationMinutes = minutes,
            onVolumeChange = { vol -> mediaController?.volume = vol },
            onTimerComplete = { mediaController?.pause() }
        )
    }

    fun setEqEnabled(enabled: Boolean) = eqController.setEnabled(enabled)
    fun applyEqPreset(preset: EqPreset) = eqController.applyPreset(preset)
    fun setEqBandLevel(bandIndex: Short, levelDb: Float) = eqController.setBandLevel(bandIndex, levelDb)

    fun cancelSleepTimer() {
        sleepTimerController.cancel(onVolumeRestore = { mediaController?.volume = 1f })
    }

    private fun onActiveTrackChanged(track: Track) {
        abLoopController.clear()

        val currentIdx = activeQueueList.indexOfFirst { it.id == track.id }
        val upNext = if (currentIdx >= 0 && currentIdx < activeQueueList.lastIndex) {
            activeQueueList.subList(currentIdx + 1, activeQueueList.size)
        } else emptyList()

        _uiState.update {
            it.copy(
                currentTrack = track,
                durationMs = track.durationMs.coerceAtLeast(1L),
                positionMs = 0L,
                lyrics = emptyList(),
                activeLyricIndex = -1,
                upNextQueue = upNext
            )
        }

        viewModelScope.launch {
            val glow = ambientGlowExtractor.extractGlowColor(track.artworkUri)
            _uiState.update { it.copy(ambientGlowColor = glow) }
        }

        val localSource = track.source as? AudioSource.LocalFile
        if (localSource?.lrcFilePath != null) {
            viewModelScope.launch {
                val parsedLyrics = lrcParser.parseFile(localSource.lrcFilePath)
                _uiState.update { it.copy(lyrics = parsedLyrics) }
            }
        }

        if (localSource != null && track.waveformPeaks.isEmpty()) {
            viewModelScope.launch {
                waveformExtractor.extractPeaks(Uri.parse(localSource.contentUri))
                    .onSuccess { peaks ->
                        babittaDao.updateWaveformPeaks(track.id, peaks)
                        val updatedTrack = track.copy(waveformPeaks = peaks)
                        activeQueueById = activeQueueById + (track.id to updatedTrack)
                        _uiState.update { state ->
                            if (state.currentTrack?.id == track.id) {
                                state.copy(currentTrack = updatedTrack)
                            } else state
                        }
                    }
            }
        }
    }

    private fun startPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = viewModelScope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs

                    abLoopController.checkLoopBoundary(pos) { loopStartMs ->
                        controller.seekTo(loopStartMs)
                    }

                    val activeLyric = lrcParser.findActiveLineIndex(_uiState.value.lyrics, pos)
                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            activeLyricIndex = activeLyric
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    override fun onCleared() {
        stopPositionPolling()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
