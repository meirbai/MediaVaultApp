package com.example.mediavaultapp.presentation.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.AppSessionTracker
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.repository.VideoRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.SaveVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GlobalVideoUiState(
    val activeVideoId: String? = null,
    val playlistRestart: Long = 0,
    val localVaultItemId: String? = null,
    val isExpanded: Boolean = false,
    val isPlaying: Boolean = false,
    val video: VideoItem? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val isSavedInVault: Boolean = false,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadProgress: Int = 0,
    val localOfflineFilePath: String? = null,
    val useOfflinePlayer: Boolean = false,
    val isChannelSubscribed: Boolean = false,
    val embedRestricted: Boolean = false,
    val snackbarMessage: String? = null
) {
    val hasActiveVideo: Boolean
        get() = !activeVideoId.isNullOrBlank() || !localOfflineFilePath.isNullOrBlank()
}

private data class GlobalVideoInternal(
    val activeVideoId: String? = null,
    val playlistRestart: Long = 0,
    val localVaultItemId: String? = null,
    val directLocalPath: String? = null,
    val isExpanded: Boolean = false,
    val isPlaying: Boolean = false,
    val video: VideoItem? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val useOfflinePlayer: Boolean = false,
    val embedRestricted: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class GlobalVideoPlayerViewModel @Inject constructor(
    private val videoRepository: VideoRepository,
    private val saveVaultItem: SaveVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    private val playerRepository: PlayerRepository,
    private val sessionTracker: AppSessionTracker,
    vaultRepository: VaultRepository
) : ViewModel() {

    private val _internal = MutableStateFlow(GlobalVideoInternal())
    private var detailsJob: Job? = null

    private val savedItems = vaultRepository.observeItems()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<GlobalVideoUiState> = combine(
        _internal,
        savedItems,
        videoRepository.observeSubscribedChannels()
    ) { internal, vaultItems, subscribedChannels ->
        val vid = internal.activeVideoId
        val vaultMatch = vaultItems.firstOrNull { item ->
            (internal.localVaultItemId != null && item.id == internal.localVaultItemId) ||
                (vid != null && (item.youtubeVideoId == vid || item.id == "yt_$vid"))
        }
        val localPath = (vaultMatch?.localFilePath ?: internal.directLocalPath)
            ?.takeIf { File(it).exists() }
        val isPlayableLocalMp4 = localPath != null && (
            localPath.endsWith(".mp4", ignoreCase = true) ||
                localPath.endsWith(".m4v", ignoreCase = true)
            )
        val channelKey = internal.video?.channelId ?: internal.video?.channelTitle.orEmpty()
        val isSub = subscribedChannels.any {
            it.channelId == channelKey ||
                (internal.video?.channelTitle != null && it.title.equals(internal.video.channelTitle, ignoreCase = true))
        }
        val effectiveOffline = (internal.useOfflinePlayer && isPlayableLocalMp4) ||
            (vid.isNullOrBlank() && isPlayableLocalMp4)

        val effectiveVideo = if (vaultMatch != null && internal.video != null) {
            internal.video.copy(
                title = vaultMatch.title.ifBlank { internal.video.title },
                channelTitle = vaultMatch.creator.ifBlank { internal.video.channelTitle }
            )
        } else {
            internal.video
        }

        GlobalVideoUiState(
            activeVideoId = vid,
            playlistRestart = internal.playlistRestart,
            localVaultItemId = vaultMatch?.id ?: internal.localVaultItemId,
            isExpanded = internal.isExpanded && (vid != null || isPlayableLocalMp4),
            isPlaying = internal.isPlaying,
            video = effectiveVideo,
            relatedVideos = internal.relatedVideos,
            isLoading = internal.isLoading,
            isSavedInVault = vaultMatch != null,
            downloadStatus = vaultMatch?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED,
            downloadProgress = vaultMatch?.downloadProgress ?: 0,
            localOfflineFilePath = localPath,
            useOfflinePlayer = effectiveOffline,
            isChannelSubscribed = isSub,
            embedRestricted = internal.embedRestricted,
            snackbarMessage = internal.snackbarMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GlobalVideoUiState())

    private var upcoming = emptyList<String>()

    fun playPlaylist(ids: List<String>) {
        for ((index, id) in ids.withIndex()) {
            val saved = savedItems.value.firstOrNull { item ->
                item.type == MediaType.VIDEO && (item.youtubeVideoId == id || "vault:${item.id}" == id)
            }
            val local = saved?.localFilePath?.let { File(it) }
            if (saved != null && local != null && local.isFile && local.extension.lowercase() in setOf("mp4", "m4v")) {
                openVaultVideo(saved)
            } else if (!id.startsWith("vault:")) {
                val restart = _internal.value.activeVideoId == id
                openVideo(id)
                if (restart) _internal.update { it.copy(playlistRestart = it.playlistRestart + 1, useOfflinePlayer = false) }
            } else continue
            upcoming = ids.drop(index + 1)
            return
        }
        upcoming = emptyList()
        _internal.update { it.copy(snackbarMessage = "No available videos left in this playlist") }
    }

    fun onVideoEnded() {
        if (upcoming.isEmpty()) return
        val expanded = _internal.value.isExpanded
        playPlaylist(upcoming)
        _internal.update { it.copy(isExpanded = expanded) }
    }

    fun openVideo(videoId: String, preferOffline: Boolean = false) {
        upcoming = emptyList()
        if (videoId.isBlank()) return
        sessionTracker.consumeColdLaunchBanner()
        sessionTracker.recordWatchedMedia("yt_$videoId")
        if (playerRepository.playerState.value.isPlaying) {
            playerRepository.togglePlayPause()
        }
        val alreadyLoaded = _internal.value.activeVideoId == videoId
        _internal.update {
            it.copy(
                activeVideoId = videoId,
                localVaultItemId = "yt_$videoId",
                directLocalPath = null,
                isExpanded = true,
                useOfflinePlayer = preferOffline || (alreadyLoaded && it.useOfflinePlayer),
                embedRestricted = if (alreadyLoaded) it.embedRestricted else false
            )
        }
        if (!alreadyLoaded) {
            loadVideoDetails(videoId)
        }
    }

    fun openVaultVideo(item: VaultItem) {
        detailsJob?.cancel()
        upcoming = emptyList()
        sessionTracker.consumeColdLaunchBanner()
        sessionTracker.recordWatchedMedia(item.id)
        if (playerRepository.playerState.value.isPlaying) {
            playerRepository.togglePlayPause()
        }
        val localFile = item.localFilePath?.takeIf { File(it).exists() }
        val hasLocalMp4 = localFile != null && (
            localFile.endsWith(".mp4", ignoreCase = true) ||
                localFile.endsWith(".m4v", ignoreCase = true)
            )
        val ytId = item.youtubeVideoId

        val videoModel = VideoItem(
            id = item.id,
            youtubeVideoId = ytId,
            title = item.title,
            channelTitle = item.creator,
            description = item.notes,
            thumbnailUrl = item.thumbnailUrl,
            publishedAt = null,
            isYouTube = ytId != null
        )

        _internal.update {
            it.copy(
                activeVideoId = ytId,
                localVaultItemId = item.id,
                directLocalPath = localFile,
                isExpanded = true,
                video = videoModel,
                relatedVideos = emptyList(),
                isLoading = false,
                useOfflinePlayer = hasLocalMp4,
                embedRestricted = false
            )
        }
        if (!ytId.isNullOrBlank()) {
            loadVideoDetails(ytId)
        }
    }

    fun minimizeVideo() {
        _internal.update { it.copy(isExpanded = false) }
    }

    fun expandVideo() {
        if (uiState.value.hasActiveVideo) {
            if (playerRepository.playerState.value.isPlaying) {
                playerRepository.togglePlayPause()
            }
            _internal.update { it.copy(isExpanded = true) }
        }
    }

    fun closeVideo() {
        upcoming = emptyList()
        detailsJob?.cancel()
        _internal.update { GlobalVideoInternal() }
    }

    fun onPlaybackStateChanged(playing: Boolean) {
        _internal.update { it.copy(isPlaying = playing) }
    }

    fun onSelectRelatedVideo(video: VideoItem) {
        upcoming = emptyList()
        val nextId = video.youtubeVideoId ?: return
        _internal.update {
            it.copy(
                activeVideoId = nextId,
                localVaultItemId = "yt_$nextId",
                directLocalPath = null,
                isExpanded = true,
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
        val item = buildCurrentVaultItem() ?: return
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
        val item = buildCurrentVaultItem() ?: return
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

    private fun buildCurrentVaultItem(): VaultItem? {
        val vid = _internal.value.activeVideoId ?: return null
        val current = _internal.value.video ?: VideoItem(
            id = "yt_$vid",
            youtubeVideoId = vid,
            title = "YouTube Video",
            channelTitle = "YouTube",
            description = "",
            thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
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
        detailsJob?.cancel()
        detailsJob = viewModelScope.launch {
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
