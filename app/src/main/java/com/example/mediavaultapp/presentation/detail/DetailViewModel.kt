package com.example.mediavaultapp.presentation.detail

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.SongRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MediaVault"

data class DetailUiState(
    val isLoading: Boolean = true,
    val song: Song? = null,
    val error: String? = null,
    val isFavorite: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: SongRepository,
    private val downloadVaultItem: DownloadVaultItemUseCase
) : ViewModel() {

    private val songId: Long = savedStateHandle.get<Long>("songId") ?: -1L

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    init {
        Log.d(TAG, "DetailViewModel@${hashCode()} init (songId=$songId)")
        loadSong()
        viewModelScope.launch {
            repository.observeFavorites().collect { songs ->
                _uiState.update { it.copy(isFavorite = songs.any { song -> song.id == songId }) }
            }
        }
    }

    fun onRetry() = loadSong()

    fun onToggleFavorite() {
        _uiState.value.song?.let(repository::toggleFavorite)
    }

    fun onDownloadToVault() {
        val song = _uiState.value.song ?: return
        viewModelScope.launch {
            val item = VaultItem(
                id = "song_${song.id}",
                title = song.title,
                creator = song.artist,
                type = MediaType.MUSIC,
                thumbnailUrl = song.artworkUrl,
                streamUrl = song.previewUrl,
                notes = listOfNotNull(song.genre, song.releaseYear?.toString()).joinToString(" • ")
            )
            downloadVaultItem(item)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Downloading \"${song.title}\" to Vault...") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onClearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun loadSong() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val song = try {
                repository.getSong(songId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Could not load this song. Check your connection."
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = false, song = song) }
        }
    }
}
