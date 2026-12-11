package com.babitta.music.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
                    onOpenAudioTools = onOpenAudioTools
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
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding()
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(18.dp))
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
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BabittaPalette.ElevatedCard)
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
                        color = BabittaPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = BabittaPalette.BrushedGold
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = BabittaPalette.TextPrimary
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
    onOpenAudioTools: () -> Unit = {},
    onOpenLyricsQueue: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    val extendedColors = LocalBabittaColors.current

    val artScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "album_art_scale"
    )

    val sourceLabel = when (val src = track.source) {
        is AudioSource.LocalFile -> "Offline • ${src.folderPath.substringAfterLast('/')}"
        is AudioSource.RemoteStream -> "Online • ${src.providerName}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BabittaPalette.ObsidianBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        uiState.ambientGlowColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    radius = 950f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        with(sharedTransitionScope) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse Player",
                            tint = BabittaPalette.TextPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(BabittaPalette.CharcoalSurface)
                            .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = BabittaPalette.SoftGoldHighlight
                        )
                    }

                    IconButton(onClick = onOpenAudioTools) { Icon(Icons.Rounded.Tune, contentDescription = "Audio Tools & EQ", tint = BabittaPalette.BrushedGold) }
                }

                Spacer(Modifier.height(24.dp))

                AsyncImage(
                    model = track.artworkUri,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "artwork_${track.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                        .scale(artScale)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(24.dp))
                        .background(BabittaPalette.ElevatedCard)
                )

                Spacer(Modifier.height(28.dp))

                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BabittaPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BabittaPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(BabittaPalette.ElevatedCard)
                        .border(0.75.dp, BabittaPalette.BrushedGold.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = track.audioSpec.toBadgeLabel(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = BabittaPalette.SoftGoldHighlight
                    )
                }

                Spacer(Modifier.height(24.dp))

                WaveformScrubber(
                    peaks = track.waveformPeaks,
                    progress = uiState.progress,
                    onSeek = onSeek
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(uiState.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = BabittaPalette.TextSecondary
                    )
                    Text(
                        text = formatDuration(uiState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = BabittaPalette.TextSecondary
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (uiState.isShuffleEnabled) BabittaPalette.BrushedGold else BabittaPalette.TextSecondary
                        )
                    }
                    IconButton(onClick = onSkipPrevious) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = BabittaPalette.TextPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(BabittaPalette.CharcoalSurface)
                            .border(2.dp, BabittaPalette.BrushedGold, CircleShape)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = BabittaPalette.BrushedGold,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = onSkipNext) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = BabittaPalette.TextPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = onCycleRepeat) {
                        val (icon, tint) = when (uiState.repeatMode) {
                            RepeatMode.OFF -> Icons.Rounded.Repeat to BabittaPalette.TextSecondary
                            RepeatMode.ALL -> Icons.Rounded.Repeat to BabittaPalette.BrushedGold
                            RepeatMode.ONE -> Icons.Rounded.RepeatOne to BabittaPalette.BrushedGold
                        }
                        Icon(imageVector = icon, contentDescription = "Repeat", tint = tint)
                    }
                }

                Spacer(Modifier.weight(1f))

                Surface(
                    onClick = onOpenLyricsQueue,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = BabittaPalette.CharcoalSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            extendedColors.cardBorder,
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = BabittaPalette.BrushedGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Lyrics & Up Next Queue",
                            style = MaterialTheme.typography.labelLarge,
                            color = BabittaPalette.TextPrimary
                        )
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
