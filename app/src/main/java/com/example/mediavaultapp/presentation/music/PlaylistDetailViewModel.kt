package com.example.mediavaultapp.presentation.music

import androidx.lifecycle.SavedStateHandle
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.presentation.vault.audioTrack
import kotlinx.coroutines.flow.catch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.db.toPlayableTrack
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.PlaylistWithTracks
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import com.example.mediavaultapp.domain.repository.SongRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaylistDetailUiState(
    val isLoading: Boolean = true,
    val data: PlaylistWithTracks? = null,
    val availableTracksToAdd: List<PlayableTrack> = emptyList(),
    val activeTrackId: String? = null,
    val deleted: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playlistRepository: PlaylistRepository,
    private val playerRepository: PlayerRepository,
    vaultRepository: VaultRepository,
    songRepository: SongRepository
) : ViewModel() {

    private val playlistId: String = savedStateHandle.get<String>("playlistId").orEmpty()
    private val _local = MutableStateFlow(false to (null as String?))

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.observePlaylistWithTracks(playlistId),
        vaultRepository.observeItems().map { vault ->
                vault.filter { it.type == MediaType.MUSIC }.mapNotNull { it.audioTrack() }
        },
        songRepository.observeFavorites(),
        playerRepository.playerState,
        _local
    ) { playlistWithTracks, libraryTracks, favSongs, playerState, (deleted, snackbar) ->
        val existingIds = playlistWithTracks?.tracks?.map { it.id }?.toSet().orEmpty()
        val candidates = (
            libraryTracks +
                favSongs.filter { !it.previewUrl.isNullOrBlank() }.map { it.toPlayableTrack() }
            ).distinctBy { it.id }.filterNot { it.id in existingIds }

        PlaylistDetailUiState(
            isLoading = false,
            data = playlistWithTracks,
            availableTracksToAdd = candidates,
            activeTrackId = playerState.currentTrack?.id,
            deleted = deleted,
            snackbarMessage = snackbar
        )
    }.catch { emit(PlaylistDetailUiState(isLoading = false, snackbarMessage = "Unable to open playlist. Go back and retry.")) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistDetailUiState())

    fun onPlayAll(shuffle: Boolean) {
        val tracks = uiState.value.data?.tracks ?: return
        if (tracks.isEmpty()) return
        val ordered = if (shuffle) tracks.shuffled() else tracks
        val playlistName = uiState.value.data?.playlist?.name ?: "Playlist"
        val tagged = ordered.map { it.copy(sourceLabel = playlistName) }
        if (shuffle != playerRepository.playerState.value.shuffleEnabled) {
            playerRepository.toggleShuffle()
        }
        playerRepository.playTrack(tagged.first(), tagged)
    }

    fun onPlayTrack(track: PlayableTrack) {
        val tracks = uiState.value.data?.tracks ?: listOf(track)
        val playlistName = uiState.value.data?.playlist?.name ?: "Playlist"
        val tagged = tracks.map { it.copy(sourceLabel = playlistName) }
        val selected = tagged.firstOrNull { it.id == track.id } ?: track
        playerRepository.playTrack(selected, tagged)
    }

    fun onAddTrack(track: PlayableTrack) {
        viewModelScope.launch {
            playlistRepository.addTrackToPlaylist(playlistId, track)
                .onSuccess {
                    _local.update { it.first to "Added \"${track.title}\"" }
                }
        }
    }

    fun onRemoveTrack(track: PlayableTrack) {
        viewModelScope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, track.id)
                .onSuccess {
                    _local.update { it.first to "Removed \"${track.title}\"" }
                }
        }
    }

    fun onRename(name: String, description: String) {
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, name, description)
                .onSuccess {
                    _local.update { it.first to "Playlist updated" }
                }
                .onFailure { err ->
                    _local.update { it.first to (err.localizedMessage ?: "Could not rename playlist") }
                }
        }
    }

    fun onDeletePlaylist() {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
                .onSuccess {
                    _local.update { true to null }
                }
        }
    }

    fun onClearSnackbar() {
        _local.update { it.first to null }
    }
}
