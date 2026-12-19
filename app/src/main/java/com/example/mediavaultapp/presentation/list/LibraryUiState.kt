//P

package com.example.mediavaultapp.presentation.list

import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.usecase.ALL_GENRES

sealed interface SongLoadState {
    data object Loading : SongLoadState
    data class Success(val items: List<Song>) : SongLoadState
    data class Error(val message: String) : SongLoadState
}

data class LibraryUiState(
    val load: SongLoadState = SongLoadState.Loading,
    val searchQuery: String = "",
    val selectedGenre: String = ALL_GENRES,
    val favoritesOnly: Boolean = false,
    val favoriteIds: Set<Long> = emptySet(),
    val visibleSongs: List<Song> = emptyList()
)
