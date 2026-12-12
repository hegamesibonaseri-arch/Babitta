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
    val onlineState by libraryViewModel.onlineState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val eqState by playerViewModel.equalizerState.collectAsStateWithLifecycle()
    val spectrumState by playerViewModel.spectrumState.collectAsStateWithLifecycle()
    val hasLiveSpectrum by playerViewModel.hasLiveSpectrum.collectAsStateWithLifecycle()
    val sleepTimerState by playerViewModel.sleepTimerState.collectAsStateWithLifecycle()
    val abLoopState by playerViewModel.abLoopState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showAudioTools by remember { mutableStateOf(false) }
    var errorDismissed by remember(playerState.playbackError) { mutableStateOf(false) }

    val activeAudioStatusBadge = remember(sleepTimerState.isActive, sleepTimerState.remainingMs, abLoopState) {
        val parts = mutableListOf<String>()
        when (abLoopState) {
            is com.babitta.music.core.audio.AbLoopState.PointASet -> parts.add("A-SET")
            is com.babitta.music.core.audio.AbLoopState.Looping -> parts.add("A-B LOOP")
            is com.babitta.music.core.audio.AbLoopState.Inactive -> Unit
        }
        if (sleepTimerState.isActive && sleepTimerState.remainingMs > 0L) {
            val mins = ((sleepTimerState.remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            parts.add("SLEEP ${mins}m")
        }
        parts.joinToString(" // ").ifBlank { null }
    }

    val titaniumBrush = com.babitta.music.core.ui.theme.BabittaMaterials.TitaniumFaceplateBrush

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
                        onlineState = onlineState,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onSearchLegalCatalog = { libraryViewModel.searchLegalCatalog() },
                        onToggleWifiOnly = libraryViewModel::toggleWifiOnlyDownloads,
                        onTogglePreferLossless = libraryViewModel::togglePreferLossless,
                        onDownloadCatalogItem = libraryViewModel::downloadCatalogItem,
                        onDownloadDirectUrl = libraryViewModel::downloadDirectUrl,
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
            val dur = playerState.durationMs.coerceAtLeast(1L)
            val eqSubNorm = ((eqState.bands.getOrNull(0)?.levelDb ?: 0f) / 24f + 0.5f).coerceIn(0f, 1f)
            val eqMidNorm = ((eqState.bands.getOrNull(2)?.levelDb ?: 0f) / 24f + 0.5f).coerceIn(0f, 1f)
            val eqHighNorm = ((eqState.bands.getOrNull(4)?.levelDb ?: 0f) / 24f + 0.5f).coerceIn(0f, 1f)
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
                onSeekToLyricMs = { targetMs ->
                    val frac = (targetMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    playerViewModel.seekToFraction(frac)
                },
                onSelectQueueIndex = { queueIdx ->
                    if (playerState.upNextQueue.isNotEmpty()) {
                        playerViewModel.playQueue(playerState.upNextQueue, queueIdx.coerceIn(0, playerState.upNextQueue.lastIndex))
                    }
                },
                activeAudioStatusBadge = activeAudioStatusBadge,
                spectrum = spectrumState,
                hasLiveSpectrum = hasLiveSpectrum,
                eqSubNorm = eqSubNorm,
                eqMidNorm = eqMidNorm,
                eqHighNorm = eqHighNorm,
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
