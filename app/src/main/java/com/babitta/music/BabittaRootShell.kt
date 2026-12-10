package com.babitta.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.feature.library.LibraryViewModel
import com.babitta.music.feature.library.MediaLibraryScreen
import com.babitta.music.feature.online.OnlineDiscoverScreen
import com.babitta.music.feature.player.BabittaPlayerContainer
import com.babitta.music.feature.player.PlayerViewModel

@Composable
fun BabittaRootShell(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel
) {
    val libraryState by libraryViewModel.uiState.collectAsState()
    val playerState by playerViewModel.uiState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Local Folders, 1 = Online
    var isPlayerExpanded by remember { mutableStateOf(false) }

    // Hardware/gesture back collapses the full-screen player before exiting the app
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
                    Column {
                        if (playerState.currentTrack != null) {
                            BabittaPlayerContainer(
                                uiState = playerState,
                                isExpanded = false,
                                onExpandChange = { isPlayerExpanded = it },
                                onPlayPause = playerViewModel::togglePlayPause,
                                onSkipNext = playerViewModel::skipNext,
                                onSkipPrevious = playerViewModel::skipPrevious,
                                onSeek = playerViewModel::seekToFraction,
                                onToggleShuffle = playerViewModel::toggleShuffle,
                                onCycleRepeat = playerViewModel::cycleRepeatMode
                            )
                        }

                        NavigationBar(containerColor = BabittaPalette.CharcoalSurface) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.Folder, contentDescription = "Local Folders") },
                                label = { Text("Local Folders") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BabittaPalette.ObsidianBg,
                                    selectedTextColor = BabittaPalette.BrushedGold,
                                    indicatorColor = BabittaPalette.BrushedGold,
                                    unselectedIconColor = BabittaPalette.TextSecondary,
                                    unselectedTextColor = BabittaPalette.TextSecondary
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.Public, contentDescription = "Online") },
                                label = { Text("Online") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BabittaPalette.ObsidianBg,
                                    selectedTextColor = BabittaPalette.BrushedGold,
                                    indicatorColor = BabittaPalette.BrushedGold,
                                    unselectedIconColor = BabittaPalette.TextSecondary,
                                    unselectedTextColor = BabittaPalette.TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    0 -> MediaLibraryScreen(
                        uiState = libraryState,
                        onFilterSelected = libraryViewModel::setFilter,
                        onScanLocalFolders = { libraryViewModel.scanLocalFolders() },
                        onTrackClick = { queue, index ->
                            playerViewModel.playQueue(queue, index)
                        }
                    )
                    1 -> OnlineDiscoverScreen(
                        remoteStreams = libraryState.remoteStreams,
                        searchQuery = libraryState.searchQuery,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onAddStream = libraryViewModel::addRemoteStream,
                        onPlayStream = { queue, index ->
                            playerViewModel.playQueue(queue, index)
                        }
                    )
                }
            }
        }

        // Full-Screen Now Playing overlay
        if (isPlayerExpanded && playerState.currentTrack != null) {
            BabittaPlayerContainer(
                uiState = playerState,
                isExpanded = true,
                onExpandChange = { isPlayerExpanded = it },
                onPlayPause = playerViewModel::togglePlayPause,
                onSkipNext = playerViewModel::skipNext,
                onSkipPrevious = playerViewModel::skipPrevious,
                onSeek = playerViewModel::seekToFraction,
                onToggleShuffle = playerViewModel::toggleShuffle,
                onCycleRepeat = playerViewModel::cycleRepeatMode,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
