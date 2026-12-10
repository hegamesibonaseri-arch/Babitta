package com.babitta.music.feature.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.babitta.music.core.audio.AbLoopState
import com.babitta.music.core.audio.EqPreset
import com.babitta.music.core.audio.EqualizerState
import com.babitta.music.core.audio.SleepTimerState
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.LocalBabittaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioToolsBottomSheet(
    eqState: EqualizerState,
    sleepTimerState: SleepTimerState,
    abLoopState: AbLoopState,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Short, Float) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalBabittaColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BabittaPalette.CharcoalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "5-BAND EQUALIZER",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = BabittaPalette.SoftGoldHighlight
                )
                Switch(
                    checked = eqState.isEnabled,
                    onCheckedChange = onToggleEq,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BabittaPalette.ObsidianBg,
                        checkedTrackColor = BabittaPalette.BrushedGold
                    )
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val presets = EqPreset.entries.filter { it != EqPreset.CUSTOM }
                items(presets) { preset ->
                    FilterChip(
                        selected = eqState.activePreset == preset,
                        onClick = { onSelectPreset(preset) },
                        enabled = eqState.isEnabled,
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BabittaPalette.BrushedGold,
                            selectedLabelColor = BabittaPalette.ObsidianBg
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                eqState.bands.forEach { band ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatFreq(band.centerFreqHz),
                            style = MaterialTheme.typography.labelSmall,
                            color = BabittaPalette.TextSecondary,
                            modifier = Modifier.fillMaxWidth(0.16f)
                        )
                        Slider(
                            value = band.levelDb,
                            onValueChange = { onBandLevelChange(band.index, it) },
                            valueRange = eqState.minDb..eqState.maxDb,
                            enabled = eqState.isEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = BabittaPalette.BrushedGold,
                                activeTrackColor = BabittaPalette.BrushedGold,
                                inactiveTrackColor = BabittaPalette.ElevatedCard
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "%+.1f dB".format(band.levelDb),
                            style = MaterialTheme.typography.labelSmall,
                            color = BabittaPalette.TextPrimary,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = extendedColors.cardBorder)

            Text(
                text = "FADE-OUT SLEEP TIMER",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = BabittaPalette.SoftGoldHighlight
            )

            if (sleepTimerState.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val mins = (sleepTimerState.remainingMs / 60_000L)
                    val secs = (sleepTimerState.remainingMs / 1_000L) % 60
                    Text(
                        text = "Fading out in %02d:%02d".format(mins, secs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BabittaPalette.TextPrimary
                    )
                    OutlinedButton(onClick = onCancelSleepTimer) {
                        Text("Cancel", color = BabittaPalette.BrushedGold)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        FilterChip(
                            selected = false,
                            onClick = { onStartSleepTimer(minutes) },
                            label = { Text("${minutes}m") }
                        )
                    }
                }
            }

            HorizontalDivider(color = extendedColors.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "A-B SECTION LOOP",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BabittaPalette.SoftGoldHighlight
                    )
                    val statusText = when (abLoopState) {
                        is AbLoopState.Inactive -> "Tap to mark Point A"
                        is AbLoopState.PointASet -> "A set at ${formatMs(abLoopState.startMs)} • Tap for B"
                        is AbLoopState.Looping -> "Looping ${formatMs(abLoopState.startMs)} → ${formatMs(abLoopState.endMs)}"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = BabittaPalette.TextSecondary
                    )
                }

                Button(
                    onClick = onToggleAbLoop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (abLoopState is AbLoopState.Looping) BabittaPalette.BrushedGold else BabittaPalette.ElevatedCard,
                        contentColor = if (abLoopState is AbLoopState.Looping) BabittaPalette.ObsidianBg else BabittaPalette.TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, extendedColors.cardBorder, RoundedCornerShape(10.dp))
                ) {
                    val btnLabel = when (abLoopState) {
                        is AbLoopState.Inactive -> "Set A"
                        is AbLoopState.PointASet -> "Set B"
                        is AbLoopState.Looping -> "Clear"
                    }
                    Text(btnLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun formatFreq(hz: Int): String =
    if (hz >= 1000) "${"%.1f".format(hz / 1000f)}kHz" else "${hz}Hz"

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}
