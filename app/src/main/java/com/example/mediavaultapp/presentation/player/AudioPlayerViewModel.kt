package com.example.mediavaultapp.presentation.player

import kotlinx.coroutines.flow.catch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.AppSessionTracker
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.PlayerState
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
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

data class AudioPlayerUiState(
    val player: PlayerState = PlayerState(),
    val playlists: List<Playlist> = emptyList(),
    val isFullPlayerOpen: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class AudioPlayerViewModel @Inject constructor(
    private val playerRepository: PlayerRepository,
    private val playlistRepository: PlaylistRepository,
    private val downloadVaultItem: DownloadVaultItemUseCase,
    private val sessionTracker: AppSessionTracker
) : ViewModel() {

    private val _local = MutableStateFlow(false to (null as String?))

    init {
        viewModelScope.launch {
            playerRepository.playerState.collect { state ->
                val track = state.currentTrack
                if (track != null) {
                    sessionTracker.consumeColdLaunchBanner()
                    sessionTracker.recordWatchedMedia(track.id)
                }
            }
        }
    }

    val uiState: StateFlow<AudioPlayerUiState> = combine(
        playerRepository.playerState,
        playlistRepository.observePlaylists().catch { emit(emptyList()) },
        _local
    ) { player, playlists, (isOpen, snackbar) ->
        AudioPlayerUiState(
            player = player,
            playlists = playlists,
            isFullPlayerOpen = isOpen && player.currentTrack != null,
            snackbarMessage = snackbar ?: player.errorMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AudioPlayerUiState())

    fun openFullPlayer() {
        _local.update { true to it.second }
    }

    fun playVaultAudioItem(item: VaultItem): Boolean {
        val localFile = item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
        val ytUri = item.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { "ytmusic://$it" }
        val uri = localFile?.absolutePath ?: item.streamUrl ?: ytUri
        if (uri.isNullOrBlank()) {
            _local.update { it.first to "No offline file or audio stream attached to \"${item.title}\" yet." }
            return false
        }
        val track = PlayableTrack(
            id = item.id,
            title = item.title,
            artist = item.creator,
            sourceLabel = if (localFile != null) "Offline ${item.type.label}" else item.type.label,
            artworkUrl = item.thumbnailUrl,
            streamOrLocalUri = uri
        )
        playerRepository.playTrack(track, listOf(track))
        _local.update { true to it.second }
        return true
    }

    fun closeFullPlayer() {
        _local.update { false to it.second }
    }

    fun onTogglePlayPause() = playerRepository.togglePlayPause()

    fun onSeekTo(positionMs: Int) = playerRepository.seekTo(positionMs)

    fun onSeekBy(deltaMs: Int) = playerRepository.seekBy(deltaMs)

    fun onSkipNext() = playerRepository.skipNext()

    fun onSkipPrevious() = playerRepository.skipPrevious()

    fun onToggleShuffle() = playerRepository.toggleShuffle()

    fun onCycleRepeatMode() = playerRepository.cycleRepeatMode()

    fun onSetSpeed(speed: Float) = playerRepository.setPlaybackSpeed(speed)

    fun onSetSleepTimer(minutes: Int?) {
        playerRepository.setSleepTimerMinutes(minutes)
        val msg = if (minutes == null) "Sleep timer turned off" else "Sleep timer set for $minutes min"
        _local.update { it.first to msg }
    }

    fun onJumpToQueueIndex(index: Int) = playerRepository.jumpToQueueIndex(index)

    fun onRemoveFromQueue(index: Int) = playerRepository.removeFromQueue(index)

    fun onDismissPlayer() {
        _local.update { false to null }
        playerRepository.dismissPlayer()
    }

    fun onAddCurrentToPlaylist(playlist: Playlist) {
        val track = playerRepository.playerState.value.currentTrack ?: return
        addTrackToPlaylist(playlist, track)
    }

    fun addTrackToPlaylist(playlist: Playlist, track: PlayableTrack) {
        viewModelScope.launch {
            playlistRepository.addTrackToPlaylist(playlist.id, track)
                .onSuccess {
                    _local.update { it.first to "Added \"${track.title}\" to ${playlist.name}" }
                }
        }
    }

    fun createPlaylistWithTrack(name: String, track: PlayableTrack?) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name)
                .onSuccess { created ->
                    if (track != null) {
                        playlistRepository.addTrackToPlaylist(created.id, track)
                        _local.update { it.first to "Created \"${created.name}\" & added track" }
                    } else {
                        _local.update { it.first to "Created playlist \"${created.name}\"" }
                    }
                }
                .onFailure { err ->
                    _local.update { it.first to (err.localizedMessage ?: "Could not create playlist") }
                }
        }
    }

    fun onDownloadCurrentToVault() {
        val track = playerRepository.playerState.value.currentTrack ?: return
        viewModelScope.launch {
            val ytId = track.streamOrLocalUri
                ?.takeIf { it.startsWith("ytmusic://") }
                ?.removePrefix("ytmusic://")
                ?: track.id.takeIf { it.startsWith("yt_") && it.length > 3 }?.removePrefix("yt_")
            val item = VaultItem(
                id = if (ytId != null) "yt_$ytId" else track.id,
                title = track.title,
                creator = track.artist,
                type = MediaType.MUSIC,
                thumbnailUrl = track.artworkUrl,
                youtubeVideoId = ytId,
                streamUrl = track.streamOrLocalUri?.takeIf { it.startsWith("http") },
                localFilePath = track.streamOrLocalUri?.takeIf { it.startsWith("/") },
                notes = "Saved from ${track.sourceLabel}"
            )
            downloadVaultItem(item, audioOnly = true)
                .onSuccess {
                    _local.update { it.first to "Downloading \"${track.title}\" to offline Vault" }
                }
                .onFailure { err ->
                    _local.update { it.first to (err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onClearSnackbar() {
        playerRepository.clearError()
        _local.update { it.first to null }
    }
}
