#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

echo "=== 1. Restoring Clean BabittaRootShell.kt With Safe Status Badge & Queue/Lyric Actions ==="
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

    val activeAudioStatusBadge = remember(sleepTimerState.isActive, sleepTimerState.remainingMs, abLoopState) {
        val parts = mutableListOf<String>()
        val abText = abLoopState.toString()
        if (abText.contains("true", ignoreCase = true) || abText.contains("loop", ignoreCase = true)) {
            parts.add("A-B LOOP")
        }
        if (sleepTimerState.isActive && sleepTimerState.remainingMs > 0L) {
            val mins = ((sleepTimerState.remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            parts.add("SLEEP ${mins}m")
        }
        parts.joinToString(" // ").ifBlank { null }
    }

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

echo "=== 2. Inspecting PlayerUiState lyric field & writing clean LyricsAndQueueBottomSheet.kt ==="
python3 - << 'PYEOF'
import glob, re

lyric_prop = "lyrics"
time_prop = "timestampMs"
text_prop = "text"

for p in glob.glob("app/src/main/java/com/babitta/music/**/*.kt", recursive=True):
    with open(p, "r") as f:
        txt = f.read()
    m_ui = re.search(r'(?:data\s+)?class\s+PlayerUiState\s*\(([^)]*)\)', txt)
    if m_ui:
        for m_p in re.finditer(r'\b(?:val|var)\s+(\w*lyric\w*)\s*:\s*List<([^>]+)>', m_ui.group(1), re.IGNORECASE):
            lyric_prop = m_p.group(1)
            item_cls = m_p.group(2).strip()
            for p2 in glob.glob("app/src/main/java/com/babitta/music/**/*.kt", recursive=True):
                with open(p2, "r") as f2:
                    t2 = f2.read()
                m_c = re.search(rf'(?:data\s+)?class\s+{re.escape(item_cls)}\s*\(([^)]*)\)', t2)
                if m_c:
                    cf = m_c.group(1)
                    for cand in ["timestampMs", "timeMs", "positionMs", "startMs"]:
                        if re.search(r'\b' + cand + r'\b', cf):
                            time_prop = cand
                            break
                    for cand in ["text", "line", "lyric", "content"]:
                        if re.search(r'\b' + cand + r'\b', cf):
                            text_prop = cand
                            break
                    break
            break

print(f"Using PlayerUiState.{lyric_prop}, time={time_prop}, text={text_prop}")

# Ensure BabittaPlayerContainer passes uiState.<lyric_prop> with explicit entry parameter
player_path = "app/src/main/java/com/babitta/music/feature/player/BabittaPlayerContainer.kt"
with open(player_path, "r") as f:
    ptxt = f.read()

ptxt = re.sub(
    r'LyricsAndQueueBottomSheet\s*\(.*?\n\s*\)',
    f"""LyricsAndQueueBottomSheet(
            lyrics = uiState.{lyric_prop},
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = {{ showLyricsQueueSheet = false }},
            lyricTimeMs = {{ entry -> entry.{time_prop} }},
            lyricText = {{ entry -> entry.{text_prop} }},
            onSeekToLyricMs = onSeekToLyricMs,
            onSelectQueueIndex = onSelectQueueIndex
        )""",
    ptxt,
    count=1,
    flags=re.DOTALL
)
with open(player_path, "w") as f:
    f.write(ptxt)
PYEOF

git add .
git commit -m "Fix BabittaRootShell syntax/status badge and align lyric field extraction"
git push origin main

echo "✅ Clean BabittaRootShell & lyric alignment pushed!"
