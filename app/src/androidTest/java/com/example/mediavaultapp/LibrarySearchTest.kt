package com.example.mediavaultapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.repository.SongRepository
import com.example.mediavaultapp.domain.usecase.GetFilteredSongsUseCase
import com.example.mediavaultapp.presentation.list.LibraryRoute
import com.example.mediavaultapp.presentation.list.LibraryViewModel
import java.io.IOException
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibrarySearchTest {
    @get:Rule val compose = createComposeRule()

    @Test fun typingSubmitRetryAndBlankSearch() {
        val queries = mutableListOf<String>()
        val repository = object : SongRepository {
            override suspend fun getItems(query: String): List<Song> {
                queries += query
                if (queries.size == 2) throw IOException("Simulated offline request")
                val title = if (query == "beatles") "Hey Jude" else "One More Time"
                return listOf(Song(1, title, query, "Pop"))
            }

            override suspend fun getSong(id: Long): Song? = null
            override fun observeFavorites() = flowOf(emptyList<Song>())
            override fun toggleFavorite(song: Song) = Unit
        }

        compose.setContent {
            val library = viewModel { LibraryViewModel(repository, GetFilteredSongsUseCase()) }
            LibraryRoute(onBack = {}, onSongClick = {}, viewModel = library)
        }

        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("  Daft Punk  ")
        compose.onNodeWithText("Hey Jude").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("beatles"), queries) }

        field.performImeAction()
        compose.onNodeWithText("Could not load songs. Check your connection and retry.").assertIsDisplayed()
        field.performTextReplacement("unsubmitted draft")
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("One More Time").assertIsDisplayed()

        field.performTextReplacement(" ")
        field.performImeAction()
        compose.onNodeWithText("Hey Jude").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("beatles", "Daft Punk", "Daft Punk", "beatles"), queries) }
    }
}
