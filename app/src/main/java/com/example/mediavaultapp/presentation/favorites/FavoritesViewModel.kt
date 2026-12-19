package com.example.mediavaultapp.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.repository.SongRepository
import com.example.mediavaultapp.domain.usecase.GetFavoriteSongsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class FavoritesUiState(
    val loading: Boolean = false,
    val songs: List<Song> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    getFavoriteSongs: GetFavoriteSongsUseCase,
    private val repository: SongRepository
) : ViewModel() {

    val uiState: StateFlow<FavoritesUiState> = getFavoriteSongs()
        .map { FavoritesUiState(songs = it) }
        .catch { emit(FavoritesUiState(error = it.localizedMessage ?: "Failed to load favorites")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState(loading = true))

    fun toggleFavorite(song: Song) = repository.toggleFavorite(song)
}
