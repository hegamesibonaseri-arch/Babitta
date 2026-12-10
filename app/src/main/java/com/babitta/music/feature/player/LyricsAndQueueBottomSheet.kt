package com.babitta.music.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.data.local.LyricLine
import com.babitta.music.domain.model.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsAndQueueBottomSheet(
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    upNextQueue: List<Track>,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val lyricsListState = rememberLazyListState()

    LaunchedEffect(activeLyricIndex, selectedTab) {
        if (selectedTab == 0 && activeLyricIndex >= 0) {
            lyricsListState.animateScrollToItem(
                index = (activeLyricIndex - 2).coerceAtLeast(0)
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BabittaPalette.CharcoalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Synced Lyrics", "Up Next (${upNextQueue.size})").forEachIndexed { index, label ->
                    FilterChip(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BabittaPalette.BrushedGold,
                            selectedLabelColor = BabittaPalette.ObsidianBg
                        )
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (selectedTab == 0) {
                if (lyrics.isEmpty()) {
                    Text(
                        text = "No .lrc file found in this track's folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BabittaPalette.TextSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        state = lyricsListState,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.height(340.dp)
                    ) {
                        itemsIndexed(lyrics) { index, line ->
                            val isActive = index == activeLyricIndex
                            Text(
                                text = line.text,
                                style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) BabittaPalette.SoftGoldHighlight else BabittaPalette.TextSecondary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(340.dp)
                ) {
                    itemsIndexed(upNextQueue) { _, track ->
                        Column {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = BabittaPalette.TextPrimary
                            )
                            Text(
                                text = "${track.artist} • ${track.audioSpec.format}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BabittaPalette.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
