#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

echo "=== 1. Updating MediaLibraryScreen.kt with Bespoke Gunmetal, Brushed Titanium & OLED Cyan Aesthetic ==="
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(gunmetalBrush)
            .statusBarsPadding()
    ) {
        // Brushed Titanium Header Module Plate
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
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF34373D)
                )
            }
        }

        // Filter Chips Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = uiState.selectedFilter == filter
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

        // Track List or Empty OLED Status Module
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            if (uiState.filteredTracks.isEmpty()) {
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
                    itemsIndexed(uiState.filteredTracks, key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            onClick = { onTrackClick(uiState.filteredTracks, idx) }
                        )
                    }
                }
            }
        }

        // Gunmetal Scan & Storage Telemetry Module Card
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

                // Recessed OLED Storage Meter Bar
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
                        progress = { uiState.storageUsedFraction.coerceIn(0f, 1f) },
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
                        text = "STORAGE: ${"%.1f".format(uiState.freeStorageGb)} GB FREE",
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
                            text = "${uiState.filteredTracks.size} TRACKS",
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
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BabittaPalette.CharcoalSurface)
            .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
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
                fontWeight = FontWeight.SemiBold,
                color = BabittaPalette.TextPrimary,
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
                    tint = BabittaPalette.CyanGlow,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = track.audioSpec.toBadgeLabel(),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = BabittaPalette.CyanGlow
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = BabittaPalette.TitaniumPlate
        )
    }
}
EOF

echo "=== 2. Updating BabittaRootShell.kt Bottom Navigation to Bespoke Titanium & Cyan ==="
cat << 'EOF' > "$PKG/BabittaRootShell.kt"
package com.babitta.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
                    playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(0, (norm - 0.5f) * 24f)
                },
                onMidToneChange = { norm ->
                    playerViewModel.setEqEnabled(true)
                    playerViewModel.setEqBandLevel(2, (norm - 0.5f) * 24f)
                },
                onHighAirChange = { norm ->
                    playerViewModel.setEqEnabled(true)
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

echo "=== 3. Fixing Nullable sampleRateHz in BabittaPlayerContainer.kt ==="
sed -i 's/track.audioSpec.sampleRateHz \/ 1000.0/(track.audioSpec.sampleRateHz ?: 44100) \/ 1000.0/g' "$PKG/feature/player/BabittaPlayerContainer.kt"

echo "=== 4. Committing and Pushing to GitHub ==="
git add .
git commit -m "Apply bespoke hardware UI to MediaLibraryScreen & bottom nav, fix nullable sampleRateHz"
git push origin main

echo "✅ MediaLibraryScreen, Bottom Nav & sampleRateHz fix pushed to GitHub!"
