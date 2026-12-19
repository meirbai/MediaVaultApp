package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.model.Song
import javax.inject.Inject

const val ALL_GENRES = "All"

class GetFilteredSongsUseCase @Inject constructor() {
    operator fun invoke(
        items: List<Song>,
        genre: String,
        favoritesOnly: Boolean,
        favoriteIds: Set<Long>
    ): List<Song> {
        return items.filter { song ->
            val matchesGenre = genre == ALL_GENRES || song.genre == genre
            val matchesFavorites = !favoritesOnly || song.id in favoriteIds

            matchesGenre && matchesFavorites
        }
    }
}
