#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

echo "=== 1. Upgrading BabittaPlaybackService.kt (Glance state push + lifecycle safety) ==="
cat << 'EOF' > "$PKG/core/audio/BabittaPlaybackService.kt"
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
EOF

echo "=== 2. Adding Storage Telemetry to LibraryUiState & LibraryViewModel ==="
python3 - << 'PYEOF'
import os

pkg = "app/src/main/java/com/babitta/music"
ui_state_path = f"{pkg}/feature/library/LibraryUiState.kt"
vm_path = f"{pkg}/feature/library/LibraryViewModel.kt"

if os.path.exists(ui_state_path):
    with open(ui_state_path, "r") as f:
        text = f.read()
    if "freeStorageBytes" not in text:
        text = text.replace(
            "val isScanning: Boolean = false",
            "val isScanning: Boolean = false,\n    val freeStorageBytes: Long = 0L,\n    val totalStorageBytes: Long = 1L"
        )
        with open(ui_state_path, "w") as f:
            f.write(text)

if os.path.exists(vm_path):
    with open(vm_path, "r") as f:
        text = f.read()
    if "StatFs" not in text:
        text = text.replace(
            "import android.app.Application",
            "import android.app.Application\nimport android.os.Environment\nimport android.os.StatFs"
        )
        helper = """
    private fun refreshStorageTelemetry() {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            _uiState.update {
                it.copy(
                    freeStorageBytes = stat.availableBytes.coerceAtLeast(0L),
                    totalStorageBytes = stat.totalBytes.coerceAtLeast(1L)
                )
            }
        } catch (_: Exception) {}
    }
"""
        if "init {" in text:
            text = text.replace("init {", "init {\n        refreshStorageTelemetry()", 1)
        if "fun scanLocalFolders(" in text:
            text = text.replace("fun scanLocalFolders(", helper + "\n    fun scanLocalFolders(", 1)
        with open(vm_path, "w") as f:
            f.write(text)
PYEOF

echo "=== 3. Updating MediaLibraryScreen.kt (State-driven telemetry, active track highlight, semantics) ==="
cat << 'EOF' > "$PKG/feature/library/MediaLibraryScreen.kt"
package com.babitta.music.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.domain.model.Track
import com.babitta.music.feature.player.HardwareScrew

@Composable
fun MediaLibraryScreen(
    uiState: LibraryUiState,
    onFilterSelected: (LibraryFilter) -> Unit,
    onScanLocalFolders: () -> Unit,
    onTrackClick: (List<Track>, Int) -> Unit,
    activeTrackId: String? = null,
    modifier: Modifier = Modifier
) {
    val titaniumBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFB5AEA2), BabittaPalette.TitaniumLight, BabittaPalette.TitaniumPlate, Color(0xFFAFA89C))
        )
    }
    val gunmetalBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF2B2D32), Color(0xFF1F2125), Color(0xFF141517))
        )
    }

    val freeGb = uiState.freeStorageBytes / (1024.0 * 1024.0 * 1024.0)
    val totalGb = uiState.totalStorageBytes.coerceAtLeast(1L) / (1024.0 * 1024.0 * 1024.0)
    val usedFraction = ((totalGb - freeGb) / totalGb).toFloat().coerceIn(0f, 1f)
    val tracks = uiState.tracks

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(gunmetalBrush)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(titaniumBrush)
                .border(0.5.dp, Color(0xFF706B63))
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            HardwareScrew(modifier = Modifier.align(Alignment.TopStart), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.TopEnd), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.BottomStart), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd), size = 10.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "BABITTA // MEDIA LIBRARY & FOLDERS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFF141517)
                )
                Text(
                    text = "MODULE 00: LOCAL AUDIO STORAGE & INDEX",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF34373D)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = uiState.activeFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterSelected(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.CharcoalSurface,
                        labelColor = BabittaPalette.TitaniumPlate,
                        selectedContainerColor = BabittaPalette.CyanGlow,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = BabittaPalette.TitaniumDark.copy(alpha = 0.5f),
                        selectedBorderColor = BabittaPalette.CyanBright
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BabittaPalette.OledScreenBg)
                        .border(1.5.dp, Color(0xFF3E424B), RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "OLED READOUT // NO CACHED AUDIO",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = BabittaPalette.AmberTick
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (uiState.isScanning) {
                                "Scanning local storage for audio & .lrc files..."
                            } else {
                                "No local audio files cached yet. Tap Scan below."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = BabittaPalette.TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(tracks, key = { _: Int, t: Track -> t.id }) { idx: Int, track: Track ->
                        TrackRowItem(
                            track = track,
                            isActive = track.id == activeTrackId,
                            onClick = { onTrackClick(tracks, idx) }
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
            color = BabittaPalette.CharcoalSurface
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (uiState.isScanning) BabittaPalette.ElevatedCard
                            else BabittaPalette.TitaniumPlate
                        )
                        .border(
                            1.dp,
                            if (uiState.isScanning) BabittaPalette.CyanGlow.copy(alpha = 0.5f) else Color(0xFF706B63),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !uiState.isScanning, onClick = onScanLocalFolders)
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BabittaPalette.CyanGlow
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "SCANNING LOCAL FOLDERS...",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.CyanGlow
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Color(0xFF141517),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "SCAN LOCAL FOLDERS",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF141517)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(BabittaPalette.OledScreenBg)
                        .border(0.5.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
                        .padding(2.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp)),
                        color = BabittaPalette.CyanGlow,
                        trackColor = Color(0xFF1A222D)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STORAGE: ${"%.1f".format(freeGb)} GB FREE",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = BabittaPalette.TitaniumPlate
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = BabittaPalette.CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${tracks.size} TRACKS",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.CyanGlow
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isActive) BabittaPalette.CyanGlow else BabittaPalette.TitaniumDark.copy(alpha = 0.35f)
    val bgColor = if (isActive) Color(0xFF232B35) else BabittaPalette.CharcoalSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .semantics {
                contentDescription = "${track.title} by ${track.artist}${if (isActive) ", currently playing" else ""}"
            }
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = track.artworkUri,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BabittaPalette.OledScreenBg)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isActive) BabittaPalette.CyanBright else BabittaPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = BabittaPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (isActive) BabittaPalette.AmberTick else BabittaPalette.CyanGlow,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isActive) "ACTIVE // ${track.audioSpec.toBadgeLabel()}" else track.audioSpec.toBadgeLabel(),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (isActive) BabittaPalette.AmberTick else BabittaPalette.CyanGlow
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Play ${track.title}",
            tint = if (isActive) BabittaPalette.CyanGlow else BabittaPalette.TitaniumPlate
        )
    }
}
EOF

echo "=== 4. Upgrading HardwareComponents.kt (Reduced-motion / active-state awareness & accessibility semantics) ==="
cat << 'EOF' > "$PKG/feature/player/HardwareComponents.kt"
package com.babitta.music.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babitta.music.core.ui.theme.BabittaPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HardwareScrew(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(r, r)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF6B6E75), Color(0xFF2B2D31)),
                center = Offset(r * 0.7f, r * 0.7f),
                radius = r * 1.4f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFF141517),
            radius = r * 0.48f,
            center = c
        )
        drawLine(
            color = Color(0xFF9EA2AA).copy(alpha = 0.45f),
            start = Offset(c.x - r * 0.35f, c.y),
            end = Offset(c.x + r * 0.35f, c.y),
            strokeWidth = 1f
        )
        drawCircle(
            color = Color(0xFF9EA2AA).copy(alpha = 0.5f),
            radius = r,
            center = c,
            style = Stroke(width = 1f)
        )
    }
}

@Composable
fun HardwareJackSocket(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(r, r)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE3C892), BabittaPalette.BrassRing, Color(0xFF6E5834)),
                center = Offset(r * 0.75f, r * 0.75f),
                radius = r * 1.3f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFF2B2D31),
            radius = r * 0.70f,
            center = c
        )
        drawCircle(
            color = Color(0xFF050608),
            radius = r * 0.45f,
            center = c
        )
    }
}

@Composable
fun RotaryHardwareKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onDragStart: () -> Unit = {},
    modifier: Modifier = Modifier,
    knobSize: Dp = 54.dp
) {
    val haptics = LocalHapticFeedback.current
    var internalValue by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val percent = (internalValue * 100).toInt()

    Column(
        modifier = modifier.semantics {
            contentDescription = "$label rotary knob"
            stateDescription = "$percent percent"
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(knobSize + 14.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / 240f
                            val next = (internalValue + delta).coerceIn(0f, 1f)
                            if (kotlin.math.abs(next - internalValue) >= 0.04f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            internalValue = next
                            onValueChange(next)
                        }
                    )
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension / 2f
            val knobRadius = outerRadius * 0.74f

            val tickCount = 13
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / (tickCount - 1)
                val angleDeg = 135.0 + frac * 270.0
                val angleRad = angleDeg * PI / 180.0
                val startR = knobRadius + 3.dp.toPx()
                val endR = outerRadius - 1.dp.toPx()
                val tickColor = if (frac <= internalValue) BabittaPalette.CyanGlow else Color(0xFF6B707A)
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (startR * cos(angleRad)).toFloat(),
                        center.y + (startR * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (endR * cos(angleRad)).toFloat(),
                        center.y + (endR * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = if (i == 0 || i == tickCount - 1 || i == tickCount / 2) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = Color(0xFF121316),
                radius = knobRadius + 1.5.dp.toPx(),
                center = center
            )

            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFD6D2C9),
                        Color(0xFF8A8882),
                        Color(0xFFE5E1D8),
                        Color(0xFF7B7973),
                        Color(0xFFD6D2C9)
                    ),
                    center = center
                ),
                radius = knobRadius * 0.86f,
                center = center
            )

            drawCircle(
                color = Color(0xFF2A2C30).copy(alpha = 0.55f),
                radius = knobRadius * 0.86f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            val pointerDeg = 135.0 + internalValue * 270.0
            val pointerRad = pointerDeg * PI / 180.0
            val pStart = knobRadius * 0.28f
            val pEnd = knobRadius * 0.82f
            drawLine(
                color = BabittaPalette.AmberTick,
                start = Offset(
                    center.x + (pStart * cos(pointerRad)).toFloat(),
                    center.y + (pStart * sin(pointerRad)).toFloat()
                ),
                end = Offset(
                    center.x + (pEnd * cos(pointerRad)).toFloat(),
                    center.y + (pEnd * sin(pointerRad)).toFloat()
                ),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = BabittaPalette.TitaniumPlate
        )
    }
}

@Composable
fun HardwareToggleSwitch(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .semantics {
                contentDescription = "$label toggle switch"
                stateDescription = if (isActive) "Engaged" else "Off"
                role = Role.Switch
            }
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (isActive) BabittaPalette.AmberTick else Color(0xFF3A3D44))
                .border(0.5.dp, Color(0xFF141517), CircleShape)
        )

        Canvas(modifier = Modifier.size(30.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC5BEB2), Color(0xFF5A5D63)),
                    center = Offset(c.x - 3f, c.y - 3f),
                    radius = r * 1.2f
                ),
                radius = r * 0.88f,
                center = c
            )
            drawCircle(
                color = Color(0xFF1B1C20),
                radius = r * 0.56f,
                center = c
            )
            val leverTipY = if (isActive) c.y - r * 0.65f else c.y + r * 0.65f
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFECEAE4), Color(0xFF7D8088))
                ),
                start = c,
                end = Offset(c.x, leverTipY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (isActive) BabittaPalette.AmberTick else BabittaPalette.TextSecondary
        )
    }
}

@Composable
fun OledWavetableVisualizer(
    isPlaying: Boolean,
    isScreenActive: Boolean,
    subBoost: Float,
    midTone: Float,
    highAir: Float,
    sampleRateLabel: String,
    bitrateLabel: String,
    statusLabel: String,
    modifier: Modifier = Modifier
) {
    val shouldAnimate = isPlaying && isScreenActive
    val infiniteTransition = rememberInfiniteTransition(label = "oled_wavetable")
    val animatedPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "wavetable_phase"
    )
    val phase = if (shouldAnimate) animatedPhase else 0.75f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BabittaPalette.OledScreenBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(end = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("+18", "+12", " 0", "dB", "-12", "-24", "-48").forEach { tick ->
                    Text(
                        text = tick,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BabittaPalette.TextSecondary.copy(alpha = 0.75f),
                        lineHeight = 11.sp
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 28.dp, top = 4.dp, bottom = 16.dp, end = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val layers = 11
                val points = 42
                val ampScale = (if (isPlaying) 0.28f else 0.14f) + (subBoost * 0.14f)
                val freqMult = 2.0f + midTone * 2.2f
                val harmonic = 0.35f + highAir * 0.45f

                drawLine(
                    color = BabittaPalette.CyanGlow.copy(alpha = 0.16f),
                    start = Offset(0f, h * 0.52f),
                    end = Offset(w, h * 0.52f),
                    strokeWidth = 1f
                )

                for (layer in 0 until layers) {
                    val depth = layer.toFloat() / (layers - 1)
                    val path = Path()
                    val yOffset = h * (0.28f + depth * 0.42f)
                    val xShift = (depth - 0.5f) * w * 0.12f
                    val alpha = (0.22f + (1f - kotlin.math.abs(depth - 0.5f) * 1.4f) * 0.72f).coerceIn(0.18f, 0.95f)

                    for (i in 0..points) {
                        val u = i.toFloat() / points
                        val x = (u * w * 0.88f + w * 0.06f + xShift).coerceIn(0f, w)
                        val envelope = sin(u * PI).toFloat()
                        val primaryWave = sin(u * freqMult * PI + phase + depth * 2.4f).toFloat()
                        val overtone = sin(u * freqMult * 2.0 * PI - phase * 1.3f + depth * 3.1f).toFloat() * harmonic
                        val y = yOffset - (primaryWave + overtone) * (h * ampScale * envelope)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    val strokeColor = if (layer == layers / 2) {
                        BabittaPalette.AmberTick.copy(alpha = 0.85f)
                    } else {
                        BabittaPalette.CyanGlow.copy(alpha = alpha)
                    }

                    drawPath(
                        path = path,
                        color = strokeColor,
                        style = Stroke(width = if (layer == layers / 2) 1.6.dp.toPx() else 1.1.dp.toPx())
                    )
                }

                val axisY = h - 1.dp.toPx()
                drawLine(
                    color = BabittaPalette.TextSecondary.copy(alpha = 0.5f),
                    start = Offset(0f, axisY),
                    end = Offset(w, axisY),
                    strokeWidth = 1f
                )
                for (t in 0..10) {
                    val tx = (t / 10f) * w
                    drawLine(
                        color = BabittaPalette.TextSecondary.copy(alpha = 0.5f),
                        start = Offset(tx, axisY),
                        end = Offset(tx, axisY - 4.dp.toPx()),
                        strokeWidth = 1f
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10Hz", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text("10Hz-22kHz", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                Text("ART", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.CyanGlow)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .border(0.5.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SR: $sampleRateLabel",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = "BR: $bitrateLabel",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.CyanGlow
            )
            Text(
                text = statusLabel,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = if (statusLabel == "ERROR") BabittaPalette.AmberTick else BabittaPalette.CyanBright
            )
        }
    }
}
EOF

echo "=== 5. Updating BabittaPlayerContainer.kt (Coalesced AudioManager volume, responsive OLED & transport) ==="
cat << 'EOF' > "$PKG/feature/player/BabittaPlayerContainer.kt"
package com.babitta.music.feature.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.LocalBabittaColors
import com.babitta.music.domain.model.AudioSource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BabittaPlayerContainer(
    uiState: PlayerUiState,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenAudioTools: () -> Unit = {},
    onSubBoostChange: (Float) -> Unit = {},
    onMidToneChange: (Float) -> Unit = {},
    onHighAirChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val track = uiState.currentTrack ?: return
    var showLyricsQueueSheet by remember { mutableStateOf(false) }

    SharedTransitionLayout(modifier = modifier) {
        AnimatedContent(
            targetState = isExpanded,
            label = "babitta_player_morph"
        ) { expanded ->
            if (expanded) {
                FullNowPlayingScreen(
                    uiState = uiState,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onCollapse = { onExpandChange(false) },
                    onPlayPause = onPlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeek = onSeek,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onOpenLyricsQueue = { showLyricsQueueSheet = true },
                    onOpenAudioTools = onOpenAudioTools,
                    onSubBoostChange = onSubBoostChange,
                    onMidToneChange = onMidToneChange,
                    onHighAirChange = onHighAirChange
                )
            } else {
                MiniPlayerBar(
                    uiState = uiState,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onExpand = { onExpandChange(true) },
                    onPlayPause = onPlayPause,
                    onSkipNext = onSkipNext
                )
            }
        }
    }

    if (showLyricsQueueSheet) {
        LyricsAndQueueBottomSheet(
            lyrics = uiState.lyrics,
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = { showLyricsQueueSheet = false }
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MiniPlayerBar(
    uiState: PlayerUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    val extendedColors = LocalBabittaColors.current

    with(sharedTransitionScope) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onExpand),
            color = BabittaPalette.CharcoalSurface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = track.artworkUri,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "artwork_${track.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, BabittaPalette.CyanGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .background(BabittaPalette.OledScreenBg)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BabittaPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = BabittaPalette.CyanGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = BabittaPalette.CyanGlow
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = BabittaPalette.TitaniumPlate
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FullNowPlayingScreen(
    uiState: PlayerUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLyricsQueue: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onSubBoostChange: (Float) -> Unit,
    onMidToneChange: (Float) -> Unit,
    onHighAirChange: (Float) -> Unit
) {
    val track = uiState.currentTrack ?: return
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var lastAppliedVol by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var volumeKnob by remember {
        mutableFloatStateOf(lastAppliedVol.toFloat() / maxVol)
    }
    var subBoostKnob by remember { mutableFloatStateOf(0.5f) }
    var midToneKnob by remember { mutableFloatStateOf(0.5f) }
    var highAirKnob by remember { mutableFloatStateOf(0.5f) }
    var showVisualizer by remember { mutableStateOf(true) }

    val statusLabel = when {
        uiState.playbackError != null -> "ERROR"
        uiState.isPlaying -> "PLAYING"
        else -> "PAUSED"
    }

    val sourceLabel = when (val src = track.source) {
        is AudioSource.LocalFile -> "OFFLINE // ${src.folderPath.substringAfterLast('/').uppercase()}"
        is AudioSource.RemoteStream -> "ONLINE // ${src.providerName.uppercase()}"
    }

    val titaniumBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFB5AEA2), BabittaPalette.TitaniumLight, BabittaPalette.TitaniumPlate, Color(0xFFAFA89C))
        )
    }
    val gunmetalBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF2E3035), Color(0xFF222428), Color(0xFF191B1E))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gunmetalBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        with(sharedTransitionScope) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(titaniumBrush)
                        .border(0.5.dp, Color(0xFF706B63))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    HardwareScrew(modifier = Modifier.align(Alignment.TopStart))
                    HardwareScrew(modifier = Modifier.align(Alignment.TopEnd))
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomStart))
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BABITTA // BESPOKE AUDIO PLAYER",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF141517)
                            )
                            Text(
                                text = "MODULE 01: MAIN REPRODUCER / TRANSPORT",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF36383E)
                            )
                            Text(
                                text = sourceLabel,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF4A4D54)
                            )
                        }

                        IconButton(onClick = onCollapse, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse Player",
                                tint = Color(0xFF141517)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 156.dp, max = 204.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF111317))
                            .border(2.dp, Color(0xFF4A4D55), RoundedCornerShape(14.dp))
                            .padding(5.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showVisualizer = !showVisualizer }
                    ) {
                        if (showVisualizer) {
                            OledWavetableVisualizer(
                                isPlaying = uiState.isPlaying,
                                isScreenActive = true,
                                subBoost = subBoostKnob,
                                midTone = midToneKnob,
                                highAir = highAirKnob,
                                sampleRateLabel = "${(track.audioSpec.sampleRateHz ?: 44100) / 1000.0} kHz",
                                bitrateLabel = "${track.audioSpec.bitrateKbps} kbps",
                                statusLabel = statusLabel
                            )
                        } else {
                            AsyncImage(
                                model = track.artworkUri,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .sharedElement(
                                        sharedContentState = rememberSharedContentState(key = "artwork_${track.id}"),
                                        animatedVisibilityScope = animatedVisibilityScope
                                    )
                                    .fillMaxSize()
                                    .background(BabittaPalette.OledScreenBg)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "NOW PLAYING // ACTIVE DECK",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TextSecondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.title.uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BabittaPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        Text(
                            text = track.artist.uppercase(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.8.sp,
                            color = BabittaPalette.TitaniumPlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1A1C20))
                                .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = 6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(BabittaPalette.CyanGlow, BabittaPalette.AmberTick)
                                        )
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = track.audioSpec.toBadgeLabel(),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.TitaniumLight
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    WaveformScrubber(
                        peaks = track.waveformPeaks,
                        progress = uiState.progress,
                        onSeek = onSeek
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(uiState.positionMs),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TitaniumPlate
                        )
                        Text(
                            text = formatDuration(uiState.durationMs),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.TextSecondary
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RotaryHardwareKnob(
                            label = "VOL",
                            value = volumeKnob,
                            onValueChange = { v ->
                                volumeKnob = v
                                val targetVol = (v * maxVol).toInt().coerceIn(0, maxVol)
                                if (targetVol != lastAppliedVol) {
                                    lastAppliedVol = targetVol
                                    try {
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                        RotaryHardwareKnob(
                            label = "SUB",
                            value = subBoostKnob,
                            onValueChange = { v ->
                                subBoostKnob = v
                                onSubBoostChange(v)
                            }
                        )
                        RotaryHardwareKnob(
                            label = "MID",
                            value = midToneKnob,
                            onValueChange = { v ->
                                midToneKnob = v
                                onMidToneChange(v)
                            }
                        )
                        RotaryHardwareKnob(
                            label = "HIGH",
                            value = highAirKnob,
                            onValueChange = { v ->
                                highAirKnob = v
                                onHighAirChange(v)
                            }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HardwareToggleSwitch(
                            label = "SHUFFLE",
                            isActive = uiState.isShuffleEnabled,
                            onClick = onToggleShuffle
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFD0CBC1), Color(0xFF7B7E85))
                                        )
                                    )
                                    .border(2.dp, Color(0xFF17181C), CircleShape)
                                    .clickable(onClick = onSkipPrevious),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous Track",
                                    tint = Color(0xFF141517),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("PREV", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                        }

                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(BabittaPalette.CyanGlow.copy(alpha = 0.75f), Color(0xFF1A1C20))
                                    )
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFFE2DDD3),
                                            Color(0xFF909299),
                                            Color(0xFFEBE7DE),
                                            Color(0xFF81838A),
                                            Color(0xFFE2DDD3)
                                        )
                                    )
                                )
                                .border(1.5.dp, BabittaPalette.CyanBright.copy(alpha = 0.8f), CircleShape)
                                .clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                tint = Color(0xFF141517),
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFD0CBC1), Color(0xFF7B7E85))
                                        )
                                    )
                                    .border(2.dp, Color(0xFF17181C), CircleShape)
                                    .clickable(onClick = onSkipNext),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next Track",
                                    tint = Color(0xFF141517),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("NEXT", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextSecondary)
                        }

                        HardwareToggleSwitch(
                            label = if (uiState.repeatMode == RepeatMode.ONE) "RPT-1" else "REPEAT",
                            isActive = uiState.repeatMode != RepeatMode.OFF,
                            onClick = onCycleRepeat
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(titaniumBrush)
                        .border(0.5.dp, Color(0xFF706B63))
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomStart), size = 10.dp)
                    HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd), size = 10.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.clickable(onClick = onOpenAudioTools),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("EQ / FREQ", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("MOD 02", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }

                        Row(
                            modifier = Modifier.clickable(onClick = onOpenLyricsQueue),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("LYRICS", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("MOD 03", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }

                        Row(
                            modifier = Modifier.clickable(onClick = onOpenLyricsQueue),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareJackSocket(size = 18.dp)
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text("QUEUE", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141517))
                                Text("MOD 04", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF33363C))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
EOF

echo "=== 6. Updating BabittaRootShell.kt (Active track highlight, playbackError banner, clean EQ knob updates) ==="
cat << 'EOF' > "$PKG/BabittaRootShell.kt"
package com.babitta.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var errorDismissed by remember(playerState.playbackError) { mutableStateOf(false) }

    val titaniumBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFB5AEA2), BabittaPalette.TitaniumLight, BabittaPalette.TitaniumPlate, Color(0xFFAFA89C))
        )
    }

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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(titaniumBrush)
                            .border(0.5.dp, Color(0xFF706B63))
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.Folder, contentDescription = "Local Folders") },
                                label = {
                                    Text(
                                        text = "LOCAL FOLDERS",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BabittaPalette.CyanBright,
                                    selectedTextColor = Color(0xFF141517),
                                    indicatorColor = Color(0xFF141517),
                                    unselectedIconColor = Color(0xFF2B2D32),
                                    unselectedTextColor = Color(0xFF2B2D32)
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.Public, contentDescription = "Online") },
                                label = {
                                    Text(
                                        text = "ONLINE",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BabittaPalette.CyanBright,
                                    selectedTextColor = Color(0xFF141517),
                                    indicatorColor = Color(0xFF141517),
                                    unselectedIconColor = Color(0xFF2B2D32),
                                    unselectedTextColor = Color(0xFF2B2D32)
                                )
                            )
                        }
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
                        onTrackClick = { queue, index -> playerViewModel.playQueue(queue, index) },
                        activeTrackId = playerState.currentTrack?.id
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

        if (playerState.playbackError != null && !errorDismissed) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .border(1.dp, BabittaPalette.AmberTick, RoundedCornerShape(10.dp)),
                color = BabittaPalette.OledScreenBg,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUDIO ERR // ${playerState.playbackError}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BabittaPalette.AmberTick,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { errorDismissed = true }) {
                        Text("OK", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.CyanGlow)
                    }
                }
            }
        }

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
                onSubBoostChange = { norm ->
                    if (!eqState.isEnabled) playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(0, (norm - 0.5f) * 24f)
                },
                onMidToneChange = { norm ->
                    if (!eqState.isEnabled) playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(2, (norm - 0.5f) * 24f)
                },
                onHighAirChange = { norm ->
                    if (!eqState.isEnabled) playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(4, (norm - 0.5f) * 24f)
                },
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

echo "=== 7. Committing Refinements ==="
git add .
git commit -m "Refine service Glance sync, coalesced knob updates, library storage/active state, and accessibility"
git push origin main

echo "✅ All approved audit refinements applied and pushed!"
