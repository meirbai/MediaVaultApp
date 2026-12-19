package com.example.mediavaultapp.presentation.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.SortOrder
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.SettingsRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.usecase.DeleteVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.ObserveVaultItemsUseCase
import com.example.mediavaultapp.domain.usecase.SaveVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultUiState(
    val loading: Boolean = false,
    val items: List<VaultItem> = emptyList(),
    val searchQuery: String = "",
    val selectedType: MediaType? = null,
    val downloadedOnly: Boolean = false,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val totalOfflineBytes: Long = 0L,
    val isSyncing: Boolean = false,
    val error: String? = null,
    val snackbarMessage: String? = null
)

private data class VaultFilterState(
    val searchQuery: String = "",
    val selectedType: MediaType? = null,
    val downloadedOnly: Boolean = false,
    val isSyncing: Boolean = false,
    val error: String? = null,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VaultViewModel @Inject constructor(
    private val observeVaultItems: ObserveVaultItemsUseCase,
    private val saveVaultItem: SaveVaultItemUseCase,
    private val deleteVaultItem: DeleteVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    private val vaultRepository: VaultRepository,
    private val playlistRepository: PlaylistRepository,
    private val playerRepository: PlayerRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _filterState = MutableStateFlow(VaultFilterState())

    val uiState: StateFlow<VaultUiState> = combine(
        _filterState,
        settingsRepository.settings
    ) { filter, settings ->
        filter to settings.sortOrder
    }.flatMapLatest { (filter, sortOrder) ->
        observeVaultItems(
            filterType = filter.selectedType,
            sortOrder = sortOrder,
            downloadedOnly = filter.downloadedOnly
        ).catch { e ->
            _filterState.update { it.copy(error = e.localizedMessage ?: "Failed to load vault") }
            emit(emptyList())
        }.combine(_filterState) { rawItems, latestFilter ->
            val query = latestFilter.searchQuery.trim()
            val filtered = if (query.isEmpty()) {
                rawItems
            } else {
                rawItems.filter { item ->
                    item.title.contains(query, ignoreCase = true) ||
                        item.creator.contains(query, ignoreCase = true) ||
                        item.notes.contains(query, ignoreCase = true)
                }
            }
            val offlineBytes = filtered.sumOf { item ->
                item.localFilePath?.let { path ->
                    val f = File(path)
                    if (f.exists()) f.length() else 0L
                } ?: 0L
            }
            VaultUiState(
                items = filtered,
                searchQuery = latestFilter.searchQuery,
                selectedType = latestFilter.selectedType,
                downloadedOnly = latestFilter.downloadedOnly,
                sortOrder = sortOrder,
                totalOfflineBytes = offlineBytes,
                isSyncing = latestFilter.isSyncing,
                error = latestFilter.error,
                snackbarMessage = latestFilter.snackbarMessage
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VaultUiState(loading = true))

    fun onSearchQueryChange(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun onSelectType(type: MediaType?) {
        _filterState.update { it.copy(selectedType = type) }
    }

    fun onToggleDownloadedOnly() {
        _filterState.update { it.copy(downloadedOnly = !it.downloadedOnly) }
    }

    fun onToggleSortOrder() {
        val next = if (settingsRepository.settings.value.sortOrder == SortOrder.NEWEST) {
            SortOrder.TITLE_ASC
        } else {
            SortOrder.NEWEST
        }
        settingsRepository.setSortOrder(next)
    }

    val musicPlaylists = playlistRepository.observePlaylists()
        .catch { notifyUser("Could not load music playlists. Reopen Vault to retry."); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createMusicPlaylist(name: String, description: String, track: PlayableTrack?) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name, description).onSuccess { playlist ->
                if (track != null) playlistRepository.addTrackToPlaylist(playlist.id, track)
                notifyUser("Created ${playlist.name}")
            }
        }
    }

    fun deleteMusicPlaylist(id: String) {
        viewModelScope.launch { playlistRepository.deletePlaylist(id) }
    }

    fun addMusic(id: String, track: PlayableTrack) {
        viewModelScope.launch {
            playlistRepository.addTrackToPlaylist(id, track).onSuccess { notifyUser("Added to playlist") }
        }
    }

    fun notifyUser(message: String) {
        _filterState.update { it.copy(snackbarMessage = message) }
    }

    fun onPlayAudioItem(item: VaultItem): Boolean {
        val target = item.audioTrack()
        if (target == null) {
            notifyUser("No offline file or stream URL attached to ${item.title} yet.")
            return false
        }
        val musicQueue = uiState.value.items
            .filter { it.type == item.type }
            .mapNotNull { it.audioTrack() }
            .ifEmpty { listOf(target) }
        playerRepository.playTrack(target, musicQueue)
        return true
    }

    fun onPlayAllVaultMusic(shuffle: Boolean): Boolean {
        val tracks = uiState.value.items
            .filter { it.type == MediaType.MUSIC }
            .mapNotNull { it.audioTrack() }
        if (tracks.isEmpty()) {
            notifyUser("No playable music in your Vault yet.")
            return false
        }
        val ordered = if (shuffle) tracks.shuffled() else tracks
        if (shuffle != playerRepository.playerState.value.shuffleEnabled) {
            playerRepository.toggleShuffle()
        }
        playerRepository.playTrack(ordered.first(), ordered)
        return true
    }

    fun onSyncCloud() {
        viewModelScope.launch {
            _filterState.update { it.copy(isSyncing = true, error = null) }
            vaultRepository.syncFromCloud()
                .onSuccess {
                    _filterState.update { it.copy(isSyncing = false, snackbarMessage = "Synced with cloud") }
                }
                .onFailure { err ->
                    _filterState.update {
                        it.copy(
                            isSyncing = false,
                            snackbarMessage = err.localizedMessage ?: "Cloud sync failed"
                        )
                    }
                }
        }
    }

    fun onCreateItem(
        title: String,
        creator: String,
        type: MediaType,
        url: String,
        notes: String
    ) {
        viewModelScope.launch {
            val cleanUrl = url.trim().ifBlank { null }
            val item = VaultItem(
                id = "custom_${UUID.randomUUID()}",
                title = title,
                creator = creator,
                type = type,
                streamUrl = cleanUrl,
                notes = notes
            )
            saveVaultItem(item)
                .onSuccess {
                    _filterState.update { it.copy(snackbarMessage = "Added \"${title.trim()}\" to Vault") }
                }
                .onFailure { err ->
                    _filterState.update { it.copy(snackbarMessage = err.localizedMessage ?: "Could not add item") }
                }
        }
    }

    fun onDownloadItem(item: VaultItem) {
        viewModelScope.launch {
            downloadVaultItem(item)
                .onSuccess {
                    _filterState.update { it.copy(snackbarMessage = "Downloading \"${item.title}\"...") }
                }
                .onFailure { err ->
                    _filterState.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onDeleteItem(item: VaultItem) {
        viewModelScope.launch {
            deleteVaultItem(item.id)
                .onSuccess {
                    _filterState.update { it.copy(snackbarMessage = "Deleted \"${item.title}\"") }
                }
                .onFailure { err ->
                    _filterState.update { it.copy(snackbarMessage = err.localizedMessage ?: "Delete failed") }
                }
        }
    }

    fun onClearSnackbar() {
        _filterState.update { it.copy(snackbarMessage = null) }
    }
}

internal fun VaultItem.audioTrack(): PlayableTrack? {
    if (type == MediaType.VIDEO) return null
    val local = localFilePath?.let { File(it) }?.takeIf { it.isFile && it.length() > 512L }
    val ytUri = youtubeVideoId?.takeIf { it.isNotBlank() }?.let { "ytmusic://$it" }
    val uri = local?.absolutePath ?: streamUrl?.takeIf { it.isNotBlank() } ?: ytUri ?: return null
    return PlayableTrack(
        id = id,
        title = title,
        artist = creator,
        sourceLabel = if (local != null) "Offline ${type.label}" else type.label,
        artworkUrl = thumbnailUrl,
        streamOrLocalUri = uri
    )
}
