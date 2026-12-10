package com.babitta.music.feature.library

import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.babitta.music.core.database.BabittaDao
import com.babitta.music.core.database.toDomain
import com.babitta.music.core.database.toEntity
import com.babitta.music.data.local.LocalAudioScanner
import com.babitta.music.domain.model.AudioSource
import com.babitta.music.domain.model.AudioSpec
import com.babitta.music.domain.model.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

enum class LibraryFilter(val label: String) {
    OFFLINE_ONLY("Offline Only"),
    RECENTLY_ADDED("Recently Added"),
    FAVORITES("Favorites")
}

@Immutable
data class FolderGroup(
    val folderPath: String,
    val displayName: String,
    val tracks: List<Track>
)

@Immutable
data class StorageInfo(
    val freeGb: Float = 0f,
    val usedFraction: Float = 0f
)

@Immutable
data class LibraryUiState(
    val tracks: List<Track> = emptyList(),
    val folderGroups: List<FolderGroup> = emptyList(),
    val remoteStreams: List<Track> = emptyList(),
    val activeFilter: LibraryFilter = LibraryFilter.OFFLINE_ONLY,
    val searchQuery: String = "",
    val isScanning: Boolean = false,
    val storageInfo: StorageInfo = StorageInfo()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val babittaDao: BabittaDao,
    private val localAudioScanner: LocalAudioScanner,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val activeFilter = MutableStateFlow(LibraryFilter.OFFLINE_ONLY)
    private val searchQuery = MutableStateFlow("")
    private val isScanning = MutableStateFlow(false)
    private val storageInfo = MutableStateFlow(StorageInfo())

    val uiState: StateFlow<LibraryUiState> = combine(
        babittaDao.observeAllTracks(),
        activeFilter,
        searchQuery,
        isScanning,
        storageInfo
    ) { entities, filter, query, scanning, storage ->
        val allTracks = entities.map { it.toDomain() }
        val queryTrimmed = query.trim()

        val filtered = allTracks
            .filter { track ->
                when (filter) {
                    LibraryFilter.OFFLINE_ONLY -> track.source is AudioSource.LocalFile
                    LibraryFilter.RECENTLY_ADDED -> true
                    LibraryFilter.FAVORITES -> track.isFavorite
                }
            }
            .filter { track ->
                queryTrimmed.isEmpty() ||
                    track.title.contains(queryTrimmed, ignoreCase = true) ||
                    track.artist.contains(queryTrimmed, ignoreCase = true) ||
                    track.album.contains(queryTrimmed, ignoreCase = true)
            }
            .let { list ->
                if (filter == LibraryFilter.RECENTLY_ADDED) list.sortedByDescending { it.dateAddedSec }
                else list
            }

        val folders = filtered
            .filter { it.source is AudioSource.LocalFile }
            .groupBy { (it.source as AudioSource.LocalFile).folderPath }
            .map { (path, folderTracks) ->
                FolderGroup(
                    folderPath = path,
                    displayName = path.substringAfterLast('/').ifBlank { "Internal Music" },
                    tracks = folderTracks
                )
            }
            .sortedBy { it.displayName.lowercase() }

        val remotes = allTracks.filter { it.source is AudioSource.RemoteStream }

        LibraryUiState(
            tracks = filtered,
            folderGroups = folders,
            remoteStreams = remotes,
            activeFilter = filter,
            searchQuery = query,
            isScanning = scanning,
            storageInfo = storage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    init {
        refreshStorageInfo()
    }

    fun setFilter(filter: LibraryFilter) {
        activeFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun scanLocalFolders(allowedFolders: Set<String> = emptySet()) {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            runCatching {
                val scanned = localAudioScanner.scanLocalTracks(allowedFolders)
                babittaDao.upsertTracks(scanned.map { it.toEntity() })
            }
            refreshStorageInfo()
            isScanning.value = false
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            babittaDao.setFavorite(track.id, !track.isFavorite)
        }
    }

    fun addRemoteStream(title: String, provider: String, streamUrl: String) {
        val cleanUrl = streamUrl.trim()
        if (cleanUrl.isBlank()) return
        viewModelScope.launch {
            val streamTrack = Track(
                id = "remote_${UUID.randomUUID()}",
                title = title.trim().ifBlank { "Online Stream" },
                artist = provider.trim().ifBlank { "Direct Stream" },
                album = "Online",
                durationMs = 0L,
                artworkUri = null,
                source = AudioSource.RemoteStream(
                    streamUrl = cleanUrl,
                    providerName = provider.trim().ifBlank { "Stream" }
                ),
                audioSpec = AudioSpec(format = "STREAM"),
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
            babittaDao.upsertTracks(listOf(streamTrack.toEntity()))
        }
    }

    private fun refreshStorageInfo() {
        viewModelScope.launch {
            val info = withContext(ioDispatcher) {
                runCatching {
                    val stat = StatFs(Environment.getDataDirectory().path)
                    val total = stat.totalBytes.coerceAtLeast(1L)
                    val free = stat.availableBytes
                    val freeGb = free / (1024f * 1024f * 1024f)
                    val usedFraction = ((total - free).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    StorageInfo(freeGb = freeGb, usedFraction = usedFraction)
                }.getOrDefault(StorageInfo())
            }
            storageInfo.update { info }
        }
    }
}
