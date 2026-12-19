package com.example.mediavaultapp.presentation.audiobooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.DEFAULT_AUDIOBOOK_QUERY
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.SaveVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.SearchAudiobooksUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AudiobookLoadState {
    data object Loading : AudiobookLoadState
    data class Success(val items: List<AudiobookItem>, val isFromCache: Boolean = false) : AudiobookLoadState
    data class Error(val message: String) : AudiobookLoadState
}

data class AudiobooksUiState(
    val searchQuery: String = "",
    val activeTopic: String? = null,
    val loadState: AudiobookLoadState = AudiobookLoadState.Loading,
    val vaultStatuses: Map<String, DownloadStatus> = emptyMap(),
    val snackbarMessage: String? = null
)

@HiltViewModel
class AudiobooksViewModel @Inject constructor(
    private val searchAudiobooks: SearchAudiobooksUseCase,
    private val saveVaultItem: SaveVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    private val playerRepository: PlayerRepository,
    vaultRepository: VaultRepository
) : ViewModel() {

    private var vaultPaths: Map<String, String?> = emptyMap()
    private val _state = MutableStateFlow(AudiobooksUiState())
    val uiState: StateFlow<AudiobooksUiState> = combine(
        _state,
        vaultRepository.observeItems()
    ) { state, vaultItems ->
        vaultPaths = vaultItems.associate { it.id to it.localFilePath }
        state.copy(vaultStatuses = vaultItems.associate { it.id to it.downloadStatus })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AudiobooksUiState())

    private var submittedQuery = DEFAULT_AUDIOBOOK_QUERY
    private var searchJob: Job? = null

    init {
        loadAudiobooks()
    }

    fun onSearchChange(query: String) {
        _state.update { it.copy(searchQuery = query, activeTopic = null) }
    }

    fun onSearchSubmit() {
        submittedQuery = _state.value.searchQuery.trim().ifBlank { DEFAULT_AUDIOBOOK_QUERY }
        loadAudiobooks()
    }

    fun onClearSearch() {
        _state.update { it.copy(searchQuery = "", activeTopic = null) }
        submittedQuery = DEFAULT_AUDIOBOOK_QUERY
        loadAudiobooks()
    }

    fun onTopicClick(topic: String) {
        _state.update { it.copy(searchQuery = topic, activeTopic = topic) }
        submittedQuery = topic
        loadAudiobooks()
    }

    fun onRetry() = loadAudiobooks()

    fun onClearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun onSaveAudiobook(book: AudiobookItem) {
        viewModelScope.launch {
            saveVaultItem(book.toVaultItem())
                .onSuccess {
                    _state.update { it.copy(snackbarMessage = "Saved \"${book.title}\" to Vault") }
                }
                .onFailure { err ->
                    _state.update { it.copy(snackbarMessage = err.localizedMessage ?: "Failed to save audiobook") }
                }
        }
    }

    fun onPlayAudiobook(book: AudiobookItem) {
        val local = vaultPaths[book.id]
        val uri = local?.takeIf { java.io.File(it).exists() } ?: book.previewAudioUrl
        if (uri.isNullOrBlank()) {
            _state.update { it.copy(snackbarMessage = "No audio stream available for \"${book.title}\"") }
            return
        }
        playerRepository.playTrack(
            PlayableTrack(
                id = book.id,
                title = book.title,
                artist = book.author,
                sourceLabel = if (local != null) "Offline Audiobook" else "Audiobook",
                artworkUrl = book.artworkUrl,
                streamOrLocalUri = uri
            )
        )
    }

    fun onDownloadAudiobook(book: AudiobookItem) {
        viewModelScope.launch {
            downloadVaultItem(book.toVaultItem())
                .onSuccess {
                    _state.update { it.copy(snackbarMessage = "Downloading \"${book.title}\"...") }
                }
                .onFailure { err ->
                    _state.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    private fun loadAudiobooks() {
        searchJob?.cancel()
        val query = submittedQuery
        _state.update { it.copy(loadState = AudiobookLoadState.Loading) }
        searchJob = viewModelScope.launch {
            val next = try {
                val result = searchAudiobooks(query)
                AudiobookLoadState.Success(items = result.items, isFromCache = result.isFromCache)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AudiobookLoadState.Error("Could not load audiobooks. Check your connection and try again.")
            }
            _state.update { it.copy(loadState = next) }
        }
    }

    private fun AudiobookItem.toVaultItem() = VaultItem(
        id = id,
        title = title,
        creator = author,
        type = MediaType.AUDIOBOOK,
        thumbnailUrl = artworkUrl,
        streamUrl = previewAudioUrl,
        notes = description.take(280)
    )
}
