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
import com.babitta.music.core.ui.theme.BabittaMaterials
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.LocalBabittaColors
import com.babitta.music.core.ui.theme.brushedTitaniumSurface
import com.babitta.music.core.ui.theme.oledGlassOverlay
import com.babitta.music.core.ui.theme.rememberDeviceTilt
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
    onSeekToLyricMs: (Long) -> Unit = {},
    onSelectQueueIndex: (Int) -> Unit = {},
    activeAudioStatusBadge: String? = null,
    spectrum: FloatArray = FloatArray(32),
    hasLiveSpectrum: Boolean = false,
    eqSubNorm: Float = 0.5f,
    eqMidNorm: Float = 0.5f,
    eqHighNorm: Float = 0.5f,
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
                    onHighAirChange = onHighAirChange,
                    activeAudioStatusBadge = activeAudioStatusBadge,
                    spectrum = spectrum,
                    hasLiveSpectrum = hasLiveSpectrum,
                    eqSubNorm = eqSubNorm,
                    eqMidNorm = eqMidNorm,
                    eqHighNorm = eqHighNorm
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
            onDismiss = { showLyricsQueueSheet = false },
            lyricTimeMs = { entry -> entry.timeMs },
            lyricText = { entry -> entry.text },
            onSeekToLyricMs = onSeekToLyricMs,
            onSelectQueueIndex = onSelectQueueIndex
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
    onHighAirChange: (Float) -> Unit,
    activeAudioStatusBadge: String? = null,
    spectrum: FloatArray = FloatArray(32),
    hasLiveSpectrum: Boolean = false,
    eqSubNorm: Float = 0.5f,
    eqMidNorm: Float = 0.5f,
    eqHighNorm: Float = 0.5f
) {
    val track = uiState.currentTrack ?: return
    val context = LocalContext.current
    val deviceTilt by com.babitta.music.core.ui.theme.rememberDeviceTilt()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var lastAppliedVol by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var volumeKnob by remember {
        mutableFloatStateOf(lastAppliedVol.toFloat() / maxVol)
    }
    var subBoostKnob by remember(eqSubNorm) { mutableFloatStateOf(eqSubNorm) }
    var midToneKnob by remember(eqMidNorm) { mutableFloatStateOf(eqMidNorm) }
    var highAirKnob by remember(eqHighNorm) { mutableFloatStateOf(eqHighNorm) }
    var showVisualizer by remember { mutableStateOf(true) }

    val statusLabel = when {
        uiState.playbackError != null -> "ERROR"
        uiState.isPlaying -> "PLAYING"
        else -> "PAUSED"
    }

    val sourceLabel = when (val src = track.source) {
        is AudioSource.LocalFile -> "OFFLINE // ${src.folderPath.substringAfterLast('/').ifBlank { "LOCAL" }.uppercase()}"
        is AudioSource.RemoteStream -> "ONLINE // ${src.providerName.uppercase()}"
    }

    val gunmetalBrush = com.babitta.music.core.ui.theme.BabittaMaterials.GunmetalChassisBrush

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
                        .brushedTitaniumSurface(deviceTilt)
                        .border(0.5.dp, BabittaPalette.TitaniumBevelBorder)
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
                            .border(2.dp, BabittaPalette.OledBorder, RoundedCornerShape(14.dp))
                            .padding(5.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showVisualizer = !showVisualizer }
                            .oledGlassOverlay(deviceTilt)
                    ) {
                        if (showVisualizer) {
                            OledWavetableVisualizer(
                                isPlaying = uiState.isPlaying,
                                isScreenActive = true,
                                subBoost = subBoostKnob,
                                midTone = midToneKnob,
                                highAir = highAirKnob,
                                sampleRateLabel = "${(track.audioSpec.sampleRateHz ?: 44100) / 1000.0} kHz",
                                bitrateLabel = "${track.audioSpec.bitrateKbps ?: 320} kbps",
                                statusLabel = statusLabel,
                                spectrum = spectrum,
                                hasLiveSpectrum = hasLiveSpectrum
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
                        .brushedTitaniumSurface(deviceTilt)
                        .border(0.5.dp, BabittaPalette.TitaniumBevelBorder)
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
