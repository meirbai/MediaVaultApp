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
import com.example.mediavaultapp.domain.usecase.SaveVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoPlayerUiState(
    val activeVideoId: String = "",
    val video: VideoItem? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = true,
    val isSavedInVault: Boolean = false,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadProgress: Int = 0,
    val localOfflineFilePath: String? = null,
    val useOfflinePlayer: Boolean = false,
    val isChannelSubscribed: Boolean = false,
    val embedRestricted: Boolean = false,
    val snackbarMessage: String? = null
)

private data class VideoPlayerInternalState(
    val activeVideoId: String = "",
    val video: VideoItem? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = true,
    val useOfflinePlayer: Boolean = false,
    val embedRestricted: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val videoRepository: VideoRepository,
    private val saveVaultItem: SaveVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    vaultRepository: VaultRepository
) : ViewModel() {

    private val initialVideoId: String = savedStateHandle.get<String>("videoId").orEmpty()
    private val _internal = MutableStateFlow(VideoPlayerInternalState(activeVideoId = initialVideoId))

    val uiState: StateFlow<VideoPlayerUiState> = combine(
        _internal,
        vaultRepository.observeItems(),
        videoRepository.observeSubscribedChannels()
    ) { internal, vaultItems, subscribedChannels ->
        val vaultMatch = vaultItems.firstOrNull {
            it.youtubeVideoId == internal.activeVideoId || it.id == "yt_${internal.activeVideoId}"
        }
        val localPath = vaultMatch?.localFilePath?.takeIf { File(it).exists() }
        val channelKey = internal.video?.channelId ?: internal.video?.channelTitle.orEmpty()
        val isSub = subscribedChannels.any {
            it.channelId == channelKey || (internal.video?.channelTitle != null && it.title.equals(internal.video.channelTitle, ignoreCase = true))
        }
        VideoPlayerUiState(
            activeVideoId = internal.activeVideoId,
            video = internal.video,
            relatedVideos = internal.relatedVideos,
            isLoading = internal.isLoading,
            isSavedInVault = vaultMatch != null,
            downloadStatus = vaultMatch?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED,
            downloadProgress = vaultMatch?.downloadProgress ?: 0,
            localOfflineFilePath = localPath,
            useOfflinePlayer = internal.useOfflinePlayer && localPath != null && localPath.endsWith(".mp4"),
            isChannelSubscribed = isSub,
            embedRestricted = internal.embedRestricted,
            snackbarMessage = internal.snackbarMessage
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        VideoPlayerUiState(activeVideoId = initialVideoId)
    )

    init {
        if (initialVideoId.isNotBlank()) {
            loadVideoDetails(initialVideoId)
        }
    }

    fun onSelectRelatedVideo(video: VideoItem) {
        val nextId = video.youtubeVideoId ?: return
        _internal.update {
            it.copy(
                activeVideoId = nextId,
                video = video,
                useOfflinePlayer = false,
                embedRestricted = false
            )
        }
        loadVideoDetails(nextId)
    }

    fun onToggleOfflineMode() {
        _internal.update { it.copy(useOfflinePlayer = !it.useOfflinePlayer) }
    }

    fun onEmbedError() {
        _internal.update { it.copy(embedRestricted = true) }
    }

    fun onToggleSubscribe() {
        val v = _internal.value.video ?: return
        val chId = v.channelId ?: v.channelTitle
        if (chId.isBlank()) return
        viewModelScope.launch {
            videoRepository.toggleChannelSubscription(
                YouTubeChannelDetails(
                    channelId = chId,
                    title = v.channelTitle,
                    avatarUrl = v.channelAvatarUrl,
                    subscriberCountText = v.subscriberCountText
                )
            )
        }
    }

    fun onSaveToVault() {
        val item = buildCurrentVaultItem()
        viewModelScope.launch {
            saveVaultItem(item)
                .onSuccess {
                    _internal.update { it.copy(snackbarMessage = "Saved to your Vault") }
                }
                .onFailure { err ->
                    _internal.update { it.copy(snackbarMessage = err.localizedMessage ?: "Could not save video") }
                }
        }
    }

    fun onDownloadVideo(audioOnly: Boolean) {
        val item = buildCurrentVaultItem()
        viewModelScope.launch {
            downloadVaultItem(item, audioOnly = audioOnly)
                .onSuccess {
                    val kind = if (audioOnly) "audio (M4A)" else "video (MP4)"
                    _internal.update { it.copy(snackbarMessage = "Downloading YouTube $kind...") }
                }
                .onFailure { err ->
                    _internal.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onClearSnackbar() {
        _internal.update { it.copy(snackbarMessage = null) }
    }

    private fun buildCurrentVaultItem(): VaultItem {
        val current = _internal.value.video ?: VideoItem(
            id = "yt_${_internal.value.activeVideoId}",
            youtubeVideoId = _internal.value.activeVideoId,
            title = "YouTube Video",
            channelTitle = "YouTube",
            description = "",
            thumbnailUrl = "https://i.ytimg.com/vi/${_internal.value.activeVideoId}/hqdefault.jpg",
            publishedAt = null
        )
        return VaultItem(
            id = current.id,
            title = current.title,
            creator = current.channelTitle,
            type = MediaType.VIDEO,
            thumbnailUrl = current.bestThumbnailUrl,
            youtubeVideoId = current.youtubeVideoId,
            notes = current.description.take(500)
        )
    }

    private fun loadVideoDetails(youtubeId: String) {
        viewModelScope.launch {
            _internal.update { it.copy(isLoading = true, embedRestricted = false) }
            videoRepository.getFullWatchInfo(youtubeId)
                .onSuccess { info ->
                    _internal.update {
                        it.copy(
                            isLoading = false,
                            video = info.video,
                            relatedVideos = info.relatedVideos
                        )
                    }
                }
                .onFailure {
                    val fallback = videoRepository.getVideoByYouTubeId(youtubeId)
                    _internal.update {
                        it.copy(
                            isLoading = false,
                            video = fallback ?: it.video
                        )
                    }
                }
        }
    }
}
