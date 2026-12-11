package com.babitta.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.BabittaTheme
import com.babitta.music.feature.library.LibraryViewModel
import com.babitta.music.feature.player.PlayerViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Pure dark Edge-to-Edge system bars matching Babitta's obsidian canvas
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(BabittaPalette.ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(BabittaPalette.ObsidianBg.toArgb())
        )

        setContent {
            BabittaTheme {
                val libraryViewModel: LibraryViewModel = hiltViewModel()
                val playerViewModel: PlayerViewModel = hiltViewModel()

                val requiredPermissions = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.READ_MEDIA_AUDIO)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }.toTypedArray()

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val audioGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        results[Manifest.permission.READ_MEDIA_AUDIO] == true
                    } else {
                        results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
                    }
                    if (audioGranted) {
                        libraryViewModel.scanLocalFolders()
                    }
                }

                LaunchedEffect(Unit) {
                    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_AUDIO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val alreadyGranted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        audioPerm
                    ) == PackageManager.PERMISSION_GRANTED

                    if (alreadyGranted) {
                        libraryViewModel.scanLocalFolders()
                    } else {
                        permissionLauncher.launch(requiredPermissions)
                    }
                }

                BabittaRootShell(
                    libraryViewModel = libraryViewModel,
                    playerViewModel = playerViewModel
                )
            }
        }
    }
}
