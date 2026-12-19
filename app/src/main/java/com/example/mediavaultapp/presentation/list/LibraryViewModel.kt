//P

package com.example.mediavaultapp.presentation.list

import com.example.mediavaultapp.domain.repository.DEFAULT_SONG_QUERY
import com.example.mediavaultapp.domain.usecase.ALL_GENRES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.repository.SongRepository
import com.example.mediavaultapp.domain.usecase.GetFilteredSongsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MediaVault"

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: SongRepository,
    filterSongs: GetFilteredSongsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.map { state ->
        val items = (state.load as? SongLoadState.Success)?.items.orEmpty()
        val visibleSongs = filterSongs(
            items = items,
            genre = state.selectedGenre,
            favoritesOnly = state.favoritesOnly,
            favoriteIds = state.favoriteIds
        )
        state.copy(visibleSongs = visibleSongs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState())

    private var submittedQuery = DEFAULT_SONG_QUERY
    private var searchJob: Job? = null

    init {
        Log.d(TAG, "LibraryViewModel@${hashCode()} init")
        observeFavorites()
        loadSongs()
    }

    // ---------- Events (user actions) ----------
    // Typing edits the draft. Search and Retry are the only actions that reload the list.
    fun onSearchChange(text: String) {
        _uiState.update { it.copy(searchQuery = text) }
    }

    // Called when the user presses Search.
    fun onSearchSubmit() {
        submittedQuery = _uiState.value.searchQuery.trim().ifBlank { DEFAULT_SONG_QUERY }
        loadSongs()
    }

    fun onGenreSelected(genre: String) {
        _uiState.update { it.copy(selectedGenre = genre) }
    }

    fun onFavoritesOnlyChange(enabled: Boolean) {
        _uiState.update { it.copy(favoritesOnly = enabled) }
    }

    fun onToggleFavorite(song: Song) = repository.toggleFavorite(song)

    private fun observeFavorites() {
        viewModelScope.launch {
            repository.observeFavorites().collect { songs ->
                _uiState.update { it.copy(favoriteIds = songs.map { song -> song.id }.toSet()) }
            }
        }
    }

    fun onRetry() {
        loadSongs()
    }

    private fun loadSongs() {
        searchJob?.cancel()
        val query = submittedQuery

        _uiState.update { it.copy(load = SongLoadState.Loading) }


        searchJob = viewModelScope.launch {
            val result = try {
                val songs = repository.getItems(query)
                SongLoadState.Success(songs)
            }   catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Song search failed", e)
                //R3 - the line that runs when there is no internet
                SongLoadState.Error("Could not load songs. Check your connection and retry.")
            }

            _uiState.update { state ->
                val genre = if (result is SongLoadState.Success && result.items.none { it.genre == state.selectedGenre }) {
                    ALL_GENRES
                } else {
                    state.selectedGenre
                }
                state.copy(load = result, selectedGenre = genre)
            }
        }
    }

}
