package com.example.mediavaultapp.presentation.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import com.example.mediavaultapp.domain.repository.DEFAULT_VIDEO_QUERY
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.repository.VideoRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.ResolveYouTubeUrlUseCase
import com.example.mediavaultapp.domain.usecase.SaveVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.SearchVideosUseCase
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

sealed interface VideoLoadState {
    data object Loading : VideoLoadState
    data class Success(val items: List<VideoItem>, val isFromCache: Boolean = false) : VideoLoadState
    data class Error(val message: String) : VideoLoadState
}

data class VideosUiState(
    val searchQuery: String = "",
    val activeTopic: String? = null,
    val loadState: VideoLoadState = VideoLoadState.Loading,
    val subscribedChannels: List<YouTubeChannelDetails> = emptyList(),
    val vaultStatuses: Map<String, Pair<DownloadStatus, Int>> = emptyMap(),
    val isResolvingUrl: Boolean = false,
    val urlError: String? = null,
    val snackbarMessage: String? = null
)

@HiltViewModel
class VideosViewModel @Inject constructor(
    private val searchVideos: SearchVideosUseCase,
    private val resolveYouTubeUrl: ResolveYouTubeUrlUseCase,
    private val saveVaultItem: SaveVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    videoRepository: VideoRepository,
    vaultRepository: VaultRepository
) : ViewModel() {

    private val _state = MutableStateFlow(VideosUiState())
    val uiState: StateFlow<VideosUiState> = combine(
        _state,
        vaultRepository.observeItems(),
        videoRepository.observeSubscribedChannels()
    ) { state, vaultItems, channels ->
        state.copy(
            vaultStatuses = vaultItems.associate { it.id to (it.downloadStatus to it.downloadProgress) },
            subscribedChannels = channels
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VideosUiState())

    private var submittedQuery = DEFAULT_VIDEO_QUERY
    private var searchJob: Job? = null

    init {
        loadVideos()
    }

    fun onSearchChange(query: String) {
        _state.update { it.copy(searchQuery = query, activeTopic = null) }
    }

    fun onSearchSubmit() {
        submittedQuery = _state.value.searchQuery.trim().ifBlank { DEFAULT_VIDEO_QUERY }
        loadVideos()
    }

    fun onClearSearch() {
        _state.update { it.copy(searchQuery = "", activeTopic = null) }
        submittedQuery = DEFAULT_VIDEO_QUERY
        loadVideos()
    }

    fun onTopicClick(topic: String) {
        _state.update { it.copy(searchQuery = topic, activeTopic = topic) }
        submittedQuery = topic
        loadVideos()
    }

    fun onRetry() = loadVideos()

    fun onClearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun onClearUrlError() {
        _state.update { it.copy(urlError = null) }
    }

    fun onSaveVideo(video: VideoItem) {
        viewModelScope.launch {
            saveVaultItem(video.toVaultItem())
                .onSuccess {
                    _state.update { it.copy(snackbarMessage = "Saved \"${video.title}\" to Vault") }
                }
                .onFailure { err ->
                    _state.update { it.copy(snackbarMessage = err.localizedMessage ?: "Failed to save video") }
                }
        }
    }

    fun onDownloadVideo(video: VideoItem, audioOnly: Boolean) {
        viewModelScope.launch {
            downloadVaultItem(video.toVaultItem(), audioOnly = audioOnly)
                .onSuccess {
                    val label = if (audioOnly) "audio (M4A)" else "video (MP4)"
                    _state.update { it.copy(snackbarMessage = "Downloading $label: \"${video.title}\"") }
                }
                .onFailure { err ->
                    _state.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onAddYouTubeUrl(url: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(isResolvingUrl = true, urlError = null) }
            resolveYouTubeUrl(url)
                .onSuccess { video ->
                    saveVaultItem(video.toVaultItem())
                    _state.update {
                        it.copy(
                            isResolvingUrl = false,
                            urlError = null,
                            snackbarMessage = "Imported \"${video.title}\" to Vault"
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isResolvingUrl = false,
                            urlError = err.localizedMessage ?: "Could not load YouTube URL"
                        )
                    }
                }
        }
    }

    private fun loadVideos() {
        searchJob?.cancel()
        val query = submittedQuery
        _state.update { it.copy(loadState = VideoLoadState.Loading) }
        searchJob = viewModelScope.launch {
            val next = try {
                val result = searchVideos(query)
                VideoLoadState.Success(items = result.items, isFromCache = result.isFromCache)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                VideoLoadState.Error("Could not load videos. Check your connection and try again.")
            }
            _state.update { it.copy(loadState = next) }
        }
    }

    private fun VideoItem.toVaultItem() = VaultItem(
        id = id,
        title = title,
        creator = channelTitle,
        type = MediaType.VIDEO,
        thumbnailUrl = bestThumbnailUrl,
        streamUrl = previewVideoUrl,
        youtubeVideoId = youtubeVideoId,
        notes = description
    )
}
