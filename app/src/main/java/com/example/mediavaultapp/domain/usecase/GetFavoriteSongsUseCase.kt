package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.repository.SongRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.map
//R4
class GetFavoriteSongsUseCase @Inject constructor(private val repository: SongRepository) {
    operator fun invoke() = repository.observeFavorites().map { songs ->
        songs.sortedByDescending { it.releaseYear }
    }
}
