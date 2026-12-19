package com.example.mediavaultapp.presentation.videos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.repository.VideoRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChannelUiState(
    val isLoading: Boolean = true,
    val channel: YouTubeChannelDetails? = null,
    val isSubscribed: Boolean = false,
    val vaultStatuses: Map<String, Pair<DownloadStatus, Int>> = emptyMap(),
    val error: String? = null,
    val snackbarMessage: String? = null
)

private data class ChannelInternalState(
    val isLoading: Boolean = true,
    val channel: YouTubeChannelDetails? = null,
    val error: String? = null,
    val snackbarMessage: String? = null
)

@HiltViewModel
class ChannelViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val videoRepository: VideoRepository,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    vaultRepository: VaultRepository
) : ViewModel() {

    private val channelId: String = savedStateHandle.get<String>("channelId").orEmpty()
    private val channelNameArg: String = savedStateHandle.get<String>("channelName").orEmpty()

    private val _internal = MutableStateFlow(ChannelInternalState())

    val uiState: StateFlow<ChannelUiState> = combine(
        _internal,
        videoRepository.observeSubscribedChannels(),
        vaultRepository.observeItems()
    ) { internal, subs, vaultItems ->
        val isSub = subs.any {
            it.channelId == channelId ||
                (internal.channel != null && it.title.equals(internal.channel.title, ignoreCase = true))
        }
        ChannelUiState(
            isLoading = internal.isLoading,
            channel = internal.channel,
            isSubscribed = isSub,
            vaultStatuses = vaultItems.associate { it.id to (it.downloadStatus to it.downloadProgress) },
            error = internal.error,
            snackbarMessage = internal.snackbarMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChannelUiState())

    init {
        loadChannel()
    }

    fun onRetry() = loadChannel()

    fun onToggleSubscribe() {
        val ch = _internal.value.channel ?: return
        viewModelScope.launch {
            videoRepository.toggleChannelSubscription(ch)
        }
    }

    fun onDownloadVideo(video: VideoItem, audioOnly: Boolean) {
        viewModelScope.launch {
            val item = VaultItem(
                id = video.id,
                title = video.title,
                creator = video.channelTitle,
                type = MediaType.VIDEO,
                thumbnailUrl = video.bestThumbnailUrl,
                youtubeVideoId = video.youtubeVideoId,
                notes = video.description
            )
            downloadVaultItem(item, audioOnly = audioOnly)
                .onSuccess {
                    _internal.update { it.copy(snackbarMessage = "Downloading \"${video.title}\"...") }
                }
                .onFailure { err ->
                    _internal.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onClearSnackbar() {
        _internal.update { it.copy(snackbarMessage = null) }
    }

    private fun loadChannel() {
        viewModelScope.launch {
            _internal.update { it.copy(isLoading = true, error = null) }
            videoRepository.getChannelDetails(channelId, channelNameArg)
                .onSuccess { details ->
                    _internal.update { it.copy(isLoading = false, channel = details) }
                }
                .onFailure { err ->
                    _internal.update {
                        it.copy(
                            isLoading = false,
                            error = err.localizedMessage ?: "Could not load channel"
                        )
                    }
                }
        }
    }
}
