package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.repository.SongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SongUseCasesTest {
    private val early = Song(1, "Yesterday", "The Beatles", "Pop", 1965)
    private val late = Song(2, "Come Together", "The Beatles", "Rock", 1969)
    private val undated = Song(3, "Rock demo", "Other artist", "Rock")

    @Test fun filteringCombinesGenreAndFavorites() {
        val filter = GetFilteredSongsUseCase()
        val songs = listOf(early, late, undated)
        assertEquals(listOf(late), filter(songs, "Rock", true, setOf(1, 2)))
        assertEquals(emptyList<Song>(), filter(songs, "Rock", true, setOf(1)))
        assertEquals(songs, filter(songs, ALL_GENRES, false, emptySet()))
    }

    @Test fun favoritesAreSortedByReleaseYearWithUnknownYearsLast() = runBlocking {
        val repo = FakeSongRepository(listOf(undated, early, late))
        val favorites = GetFavoriteSongsUseCase(repo)()
        assertEquals(listOf(late, early, undated), favorites.first())
        repo.toggleFavorite(late)
        assertEquals(listOf(early, undated), favorites.first())
    }

    private class FakeSongRepository(private val catalog: List<Song>) : SongRepository {
        private val saved = MutableStateFlow(catalog)
        override fun observeFavorites() = saved
        override suspend fun getItems(query: String) = catalog
        override suspend fun getSong(id: Long) = catalog.find { it.id == id }
        override fun toggleFavorite(song: Song) {
            saved.value = if (song in saved.value) saved.value - song else saved.value + song
        }
    }
}
