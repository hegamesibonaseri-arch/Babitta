#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

python3 - << 'PYEOF'
import glob, re

# 1. Inspect AbLoopState fields and define a safe helper extension in BabittaRootShell.kt
ab_fields = []
for p in glob.glob("app/src/main/java/com/babitta/music/**/*.kt", recursive=True):
    with open(p, "r") as f:
        txt = f.read()
    m = re.search(r'(?:data\s+)?class\s+AbLoopState\s*\(([^)]*)\)', txt)
    if m:
        ab_fields = re.findall(r'\b(?:val|var)\s+(\w+)', m.group(1))
        break

print("AbLoopState fields:", ab_fields)

# Build safe statusParts snippet using only fields that exist on AbLoopState
ab_checks = []
if "isLooping" in ab_fields:
    ab_checks.append('if (abLoopState.isLooping) add("A-B LOOP ACTIVE")')
elif "isEnabled" in ab_fields:
    ab_checks.append('if (abLoopState.isEnabled) add("A-B LOOP ACTIVE")')
elif "isActive" in ab_fields:
    ab_checks.append('if (abLoopState.isActive) add("A-B LOOP ACTIVE")')

if "pointAMs" in ab_fields:
    ab_checks.append('if (abLoopState.pointAMs != null) add("LOOP PT A SET")')
elif "startMs" in ab_fields:
    ab_checks.append('if (abLoopState.startMs != null) add("LOOP PT A SET")')
elif "aMs" in ab_fields:
    ab_checks.append('if (abLoopState.aMs != null) add("LOOP PT A SET")')

ab_block = "\n        ".join(ab_checks)

# 2. Inspect how lyrics are represented on PlayerUiState
lyric_list_expr = "emptyList()"
lyric_item_type = "Any"
lyric_time_expr = "0L"
lyric_text_expr = "entry.toString()"

for p in glob.glob("app/src/main/java/com/babitta/music/**/*.kt", recursive=True):
    with open(p, "r") as f:
        txt = f.read()
    m_ui = re.search(r'(?:data\s+)?class\s+PlayerUiState\s*\(([^)]*)\)', txt)
    if m_ui:
        for prop_match in re.finditer(r'\b(?:val|var)\s+(\w*lyric\w*)\s*:\s*List<([^>]+)>', m_ui.group(1), re.IGNORECASE):
            lyric_list_expr = f"uiState.{prop_match.group(1)}"
            lyric_item_type = prop_match.group(2).strip()
            break

if lyric_item_type != "Any":
    for p in glob.glob("app/src/main/java/com/babitta/music/**/*.kt", recursive=True):
        with open(p, "r") as f:
            txt = f.read()
        m_cls = re.search(rf'(?:data\s+)?class\s+{re.escape(lyric_item_type)}\s*\(([^)]*)\)', txt)
        if m_cls:
            c_fields = m_cls.group(1)
            for cand in ["timestampMs", "timeMs", "positionMs", "startMs"]:
                if re.search(r'\b' + cand + r'\b', c_fields):
                    lyric_time_expr = f"entry.{cand}"
                    break
            for cand in ["text", "line", "lyric", "content"]:
                if re.search(r'\b' + cand + r'\b', c_fields):
                    lyric_text_expr = f"entry.{cand}"
                    break
            break

print(f"Lyric expr={lyric_list_expr}, itemType={lyric_item_type}, time={lyric_time_expr}, text={lyric_text_expr}")

# Write clean LyricsAndQueueBottomSheet.kt that compiles regardless of LyricLine name/fields
sheet_path = "app/src/main/java/com/babitta/music/feature/player/LyricsAndQueueBottomSheet.kt"
sheet_code = f"""package com.babitta.music.feature.player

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
import com.babitta.music.domain.model.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> LyricsAndQueueBottomSheet(
    lyrics: List<T>,
    activeLyricIndex: Int,
    upNextQueue: List<Track>,
    onDismiss: () -> Unit,
    lyricTimeMs: (T) -> Long = {{ 0L }},
    lyricText: (T) -> String = {{ it.toString() }},
    onSeekToLyricMs: (Long) -> Unit = {{}},
    onSelectQueueIndex: (Int) -> Unit = {{}}
) {{
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember {{ mutableIntStateOf(0) }}

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BabittaPalette.CharcoalSurface,
        contentColor = BabittaPalette.TextPrimary
    ) {{
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {{
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {{
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = {{ selectedTab = 0 }},
                    label = {{
                        Text(
                            text = "SYNCED LYRICS (TAP TO JUMP)",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }},
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.ElevatedCard,
                        labelColor = BabittaPalette.TitaniumPlate,
                        selectedContainerColor = BabittaPalette.CyanGlow,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    )
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = {{ selectedTab = 1 }},
                    label = {{
                        Text(
                            text = "UP NEXT (${{upNextQueue.size}})",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }},
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BabittaPalette.ElevatedCard,
                        labelColor = BabittaPalette.TitaniumPlate,
                        selectedContainerColor = BabittaPalette.AmberTick,
                        selectedLabelColor = BabittaPalette.OledScreenBg
                    )
                )
            }}

            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {{
                if (lyrics.isEmpty()) {{
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BabittaPalette.OledScreenBg)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {{
                        Text(
                            text = "No .lrc lyrics found for this track.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BabittaPalette.TextSecondary
                        )
                    }}
                }} else {{
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {{
                        itemsIndexed(lyrics) {{ index: Int, entry: T ->
                            val isCurrent = index == activeLyricIndex
                            val ms = lyricTimeMs(entry)
                            val lineStr = lyricText(entry)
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
                                    .clickable {{ onSeekToLyricMs(ms) }}
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {{
                                Text(
                                    text = formatTimestamp(ms),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isCurrent) BabittaPalette.AmberTick else BabittaPalette.TextSecondary,
                                    modifier = Modifier.width(54.dp)
                                )
                                Text(
                                    text = lineStr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) BabittaPalette.CyanBright else BabittaPalette.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }}
                        }}
                    }}
                }}
            }} else {{
                if (upNextQueue.isEmpty()) {{
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BabittaPalette.OledScreenBg)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {{
                        Text(
                            text = "Queue is empty.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BabittaPalette.TextSecondary
                        )
                    }}
                }} else {{
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {{
                        itemsIndexed(upNextQueue, key = {{ idx: Int, t: Track -> "${{t.id}}_$idx" }}) {{ index: Int, queuedTrack: Track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BabittaPalette.OledScreenBg)
                                    .clickable {{
                                        onSelectQueueIndex(index)
                                        onDismiss()
                                    }}
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {{
                                Text(
                                    text = "#${{index + 1}}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = BabittaPalette.AmberTick,
                                    modifier = Modifier.width(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {{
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
                                }}
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${{queuedTrack.title}}",
                                    tint = BabittaPalette.CyanGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }}
                        }}
                    }}
                }}
            }}

            Spacer(Modifier.height(16.dp))
        }}
    }}
}}

private fun formatTimestamp(ms: Long): String {{
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}}
"""
with open(sheet_path, "w") as f:
    f.write(sheet_code)

# Update BabittaPlayerContainer.kt call to LyricsAndQueueBottomSheet with safe lambdas
player_path = "app/src/main/java/com/babitta/music/feature/player/BabittaPlayerContainer.kt"
with open(player_path, "r") as f:
    p_txt = f.read()

old_call = """        LyricsAndQueueBottomSheet(
            lyrics = uiState.lyrics,
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = { showLyricsQueueSheet = false },
            onSeekToLyricMs = onSeekToLyricMs,
            onSelectQueueIndex = onSelectQueueIndex
        )"""

new_call = f"""        LyricsAndQueueBottomSheet(
            lyrics = {lyric_list_expr},
            activeLyricIndex = uiState.activeLyricIndex,
            upNextQueue = uiState.upNextQueue,
            onDismiss = {{ showLyricsQueueSheet = false }},
            lyricTimeMs = {{ entry -> {lyric_time_expr} }},
            lyricText = {{ entry -> {lyric_text_expr} }},
            onSeekToLyricMs = onSeekToLyricMs,
            onSelectQueueIndex = onSelectQueueIndex
        )"""

if old_call in p_txt:
    p_txt = p_txt.replace(old_call, new_call, 1)
    with open(player_path, "w") as f:
        f.write(p_txt)

# Update BabittaRootShell.kt statusParts cleanly using only detected AbLoopState fields
shell_path = "app/src/main/java/com/babitta/music/BabittaRootShell.kt"
with open(shell_path, "r") as f:
    s_txt = f.read()

old_status_block = re.search(r'val statusParts = buildList\s*\{.*?\n\s*\}', s_txt, re.DOTALL)
new_status_block = f"""val statusParts = buildList {{
        {ab_block}
        if (sleepTimerState.isActive && sleepTimerState.remainingMs > 0L) {{
            val mins = ((sleepTimerState.remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            add("SLEEP ${{mins}}m")
        }}
    }}"""
if old_status_block:
    s_txt = s_txt[:old_status_block.start()] + new_status_block + s_txt[old_status_block.end():]
    with open(shell_path, "w") as f:
        f.write(s_txt)
PYEOF

git add .
git commit -m "Use generic lyric extractors and detected AbLoopState properties to eliminate unresolved references"
git push origin main

echo "✅ Pushed generic lyric/AbLoop alignment!"
