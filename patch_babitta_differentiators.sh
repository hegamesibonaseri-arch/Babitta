#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

echo "=== 1. Upgrading MediaLibraryScreen.kt with Folder Grouping + Active Track & Accessibility ==="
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
import androidx.compose.material.icons.rounded.Folder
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.Track
import com.babitta.music.feature.player.HardwareScrew

private enum class LibraryViewMode(val label: String) {
    TRACKS("ALL TRACKS"),
    FOLDERS("BY FOLDER")
}

private fun Track.folderName(): String = when (val src = source) {
    is AudioSource.LocalFile -> src.folderPath.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "ROOT" }
    is AudioSource.RemoteStream -> src.providerName.ifBlank { "ONLINE" }
}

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

    var viewMode by remember { mutableStateOf(LibraryViewMode.TRACKS) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    val folderGroups = remember(tracks) {
        tracks.groupBy { it.folderName() }
            .entries
            .sortedBy { it.key.lowercase() }
    }

    val visibleTracks = remember(tracks, viewMode, selectedFolder) {
        if (viewMode == LibraryViewMode.FOLDERS && selectedFolder != null) {
            tracks.filter { it.folderName() == selectedFolder }
        } else {
            tracks
        }
    }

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

        // View Mode Switcher (ALL TRACKS vs BY FOLDER) + Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryViewMode.entries) { mode ->
                val isSelected = viewMode == mode && selectedFolder == null
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        viewMode = mode
                        selectedFolder = null
                    },
                    label = {
                        Text(
                            text = mode.label,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.ElevatedCard,
                        labelColor = BabittaPalette.CyanBright,
                        selectedContainerColor = BabittaPalette.AmberTick,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    )
                )
            }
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
            } else if (viewMode == LibraryViewMode.FOLDERS && selectedFolder == null) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(folderGroups, key = { it.key }) { (folderName, folderTracks) ->
                        FolderRowItem(
                            folderName = folderName,
                            trackCount = folderTracks.size,
                            onClick = { selectedFolder = folderName }
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (viewMode == LibraryViewMode.FOLDERS && selectedFolder != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BabittaPalette.OledScreenBg)
                                .border(1.dp, BabittaPalette.CyanGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable { selectedFolder = null }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "FOLDER // $selectedFolder (${visibleTracks.size})",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.CyanBright
                            )
                            Text(
                                text = "ALL FOLDERS",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = BabittaPalette.AmberTick
                            )
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        itemsIndexed(visibleTracks, key = { _: Int, t: Track -> t.id }) { idx: Int, track: Track ->
                            TrackRowItem(
                                track = track,
                                isActive = track.id == activeTrackId,
                                onClick = { onTrackClick(visibleTracks, idx) }
                            )
                        }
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
                            text = "${folderGroups.size} FOLDERS // ${tracks.size} TRACKS",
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
private fun FolderRowItem(
    folderName: String,
    trackCount: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BabittaPalette.CharcoalSurface)
            .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = "Folder $folderName, $trackCount tracks" }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = BabittaPalette.CyanGlow,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folderName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = BabittaPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$trackCount AUDIO FILES",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = BabittaPalette.TitaniumPlate
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open folder $folderName",
            tint = BabittaPalette.TitaniumPlate
        )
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

echo "=== 2. Upgrading LyricsAndQueueBottomSheet.kt (Tap-to-jump Lyric Seeking + Queue Track Jumping) ==="
cat << 'EOF' > "$PKG/feature/player/LyricsAndQueueBottomSheet.kt"
package com.babitta.music.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.domain.model.LyricLine
import com.babitta.music.domain.model.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsAndQueueBottomSheet(
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    upNextQueue: List<Track>,
    onDismiss: () -> Unit,
    onSeekToLyricMs: (Long) -> Unit = {},
    onSelectQueueIndex: (Int) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BabittaPalette.CharcoalSurface,
        contentColor = BabittaPalette.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Text(
                            text = "SYNCED LYRICS (TAP TO JUMP)",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.ElevatedCard,
                        labelColor = BabittaPalette.TitaniumPlate,
                        selectedContainerColor = BabittaPalette.CyanGlow,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    )
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = {
                        Text(
                            text = "UP NEXT (${upNextQueue.size})",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.ElevatedCard,
                        labelColor = BabittaPalette.TitaniumPlate,
                        selectedContainerColor = BabittaPalette.AmberTick,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    )
                )
            }

            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                if (lyrics.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BabittaPalette.OledScreenBg)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No .lrc lyrics found for this track.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BabittaPalette.TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(lyrics) { index, line ->
                            val isCurrent = index == activeLyricIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) BabittaPalette.OledScreenBg else Color.Transparent)
                                    .border(
                                        width = if (isCurrent) 1.dp else 0.dp,
                                        color = if (isCurrent) BabittaPalette.CyanGlow else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSeekToLyricMs(line.timestampMs)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatTimestamp(line.timestampMs),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isCurrent) BabittaPalette.AmberTick else BabittaPalette.TextSecondary,
                                    modifier = Modifier.width(54.dp)
                                )
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) BabittaPalette.CyanBright else BabittaPalette.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                if (upNextQueue.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BabittaPalette.OledScreenBg)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Queue is empty.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BabittaPalette.TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(upNextQueue, key = { idx, t -> "${t.id}_$idx" }) { index, queuedTrack ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BabittaPalette.OledScreenBg)
                                    .clickable {
                                        onSelectQueueIndex(index)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = BabittaPalette.AmberTick,
                                    modifier = Modifier.width(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = queuedTrack.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BabittaPalette.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = queuedTrack.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BabittaPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${queuedTrack.title}",
                                    tint = BabittaPalette.CyanGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun formatTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
EOF

echo "=== 3. Adding Live A-B Loop & Sleep Timer Status Pill + Lyric/Queue Callbacks to BabittaPlayerContainer.kt ==="
python3 - << 'PYEOF'
path = "app/src/main/java/com/babitta/music/feature/player/BabittaPlayerContainer.kt"
with open(path, "r") as f:
    src = f.read()

# Add optional callbacks & live status parameters to BabittaPlayerContainer
old_sig = """    onSubBoostChange: (Float) -> Unit = {},
    onMidToneChange: (Float) -> Unit = {},
    onHighAirChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val track = uiState.currentTrack ?: return
    var showLyricsQueueSheet by remember { mutableStateOf(false) }"""

new_sig = """    onSubBoostChange: (Float) -> Unit = {},
    onMidToneChange: (Float) -> Unit = {},
    onHighAirChange: (Float) -> Unit = {},
    onSeekToLyricMs: (Long) -> Unit = {},
    onSelectQueueIndex: (Int) -> Unit = {},
    activeAudioStatusBadge: String? = null,
    modifier: Modifier = Modifier
) {
    val track = uiState.currentTrack ?: return
    var showLyricsQueueSheet by remember { mutableStateOf(false) }"""

if old_sig in src:
    src = src.replace(old_sig, new_sig, 1)

# Pass activeAudioStatusBadge to FullNowPlayingScreen
src = src.replace(
    "onHighAirChange = onHighAirChange\n                )",
    "onHighAirChange = onHighAirChange,\n                    activeAudioStatusBadge = activeAudioStatusBadge\n                )",
    1
)

# Pass lyric jump & queue selection callbacks to LyricsAndQueueBottomSheet
old_sheet = """        LyricsAndQueueBottomSheet(
            lyrics = uiState.lyrics,
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = { showLyricsQueueSheet = false }
        )"""

new_sheet = """        LyricsAndQueueBottomSheet(
            lyrics = uiState.lyrics,
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = { showLyricsQueueSheet = false },
            onSeekToLyricMs = onSeekToLyricMs,
            onSelectQueueIndex = onSelectQueueIndex
        )"""

if old_sheet in src:
    src = src.replace(old_sheet, new_sheet, 1)

# Add activeAudioStatusBadge parameter to FullNowPlayingScreen and display a compact pill next to the audio spec badge
old_full_sig = """    onSubBoostChange: (Float) -> Unit,
    onMidToneChange: (Float) -> Unit,
    onHighAirChange: (Float) -> Unit
) {"""

new_full_sig = """    onSubBoostChange: (Float) -> Unit,
    onMidToneChange: (Float) -> Unit,
    onHighAirChange: (Float) -> Unit,
    activeAudioStatusBadge: String? = null
) {"""

if old_full_sig in src:
    src = src.replace(old_full_sig, new_full_sig, 1)

old_badge_end = """                            Text(
                                text = track.audioSpec.toBadgeLabel(),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.TitaniumLight
                            )
                        }"""

new_badge_end = """                            Text(
                                text = track.audioSpec.toBadgeLabel(),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BabittaPalette.TitaniumLight
                            )
                        }
                        if (!activeAudioStatusBadge.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = activeAudioStatusBadge,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = BabittaPalette.AmberTick,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF231B14))
                                    .border(1.dp, BabittaPalette.AmberTick.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }"""

if old_badge_end in src:
    src = src.replace(old_badge_end, new_badge_end, 1)

with open(path, "w") as f:
    f.write(src)
print("Updated BabittaPlayerContainer.kt with A-B/Sleep status pill & lyric/queue callbacks")
PYEOF

echo "=== 4. Wiring A-B Loop, Sleep Timer Badge, Queue Selection & Lyric Seek in BabittaRootShell.kt ==="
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

    val statusParts = buildList {
        if (abLoopState.isLooping) {
            add("A-B LOOP ACTIVE")
        } else if (abLoopState.pointAMs != null) {
            add("LOOP PT A SET")
        }
        if (sleepTimerState.isActive && sleepTimerState.remainingMs > 0L) {
            val mins = ((sleepTimerState.remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            add("SLEEP ${mins}m")
        }
    }
    val activeAudioStatusBadge = statusParts.joinToString(" // ").ifBlank { null }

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
            val dur = playerState.durationMs.coerceAtLeast(1L)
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

echo "=== 5. Committing & Pushing Differentiators ==="
git add .
git commit -m "Add folder grouping, live A-B/sleep hardware status badge, and tap-to-jump lyrics/queue"
git push origin main

echo "✅ Folder grouping, A-B/sleep status readout, and lyric/queue jump ergonomics pushed!"
