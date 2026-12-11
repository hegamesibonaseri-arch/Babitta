package com.babitta.music.feature.library

import android.os.Environment
import android.os.StatFs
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

    val (freeGb, usedFraction) = remember(uiState.isScanning) {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBytes.toDouble()
            val totalBytes = stat.totalBytes.coerceAtLeast(1L).toDouble()
            val freeG = freeBytes / (1024.0 * 1024.0 * 1024.0)
            val usedFrac = ((totalBytes - freeBytes) / totalBytes).toFloat().coerceIn(0f, 1f)
            freeG to usedFrac
        } catch (_: Exception) {
            0.0 to 0f
        }
    }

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
