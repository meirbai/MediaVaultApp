package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.data.remote.extractYouTubeVideoId
import com.example.mediavaultapp.data.remote.parseArtistAndTitle
import com.example.mediavaultapp.data.remote.parseContentDispositionFileName
import com.example.mediavaultapp.data.remote.parseInnerTubeSearchResponse
import com.example.mediavaultapp.data.remote.toDropboxBinaryDownloadUrl
import com.example.mediavaultapp.data.remote.toDropboxDirectFileUrl
import com.example.mediavaultapp.data.remote.toDropboxFolderZipUrl
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.SortOrder
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultUseCasesTest {

    @Test
    fun saveUpdateDeleteAndFilterVaultItems() = runBlocking {
        val repo = FakeVaultRepository()
        val save = SaveVaultItemUseCase(repo)
        val update = UpdateVaultItemUseCase(repo)
        val delete = DeleteVaultItemUseCase(repo)
        val observe = ObserveVaultItemsUseCase(repo)

        // Validation rejects blank title
        val invalid = save(VaultItem(id = "bad", title = "   ", creator = "Test", type = MediaType.VIDEO))
        assertTrue(invalid.isFailure)

        // Create
        save(VaultItem(id = "v1", title = "Zeta Video", creator = "Channel", type = MediaType.VIDEO))
        save(VaultItem(id = "a1", title = "Alpha Book", creator = "Author", type = MediaType.AUDIOBOOK))

        // Filter & sort
        val allSorted = observe(sortOrder = SortOrder.TITLE_ASC).first()
        assertEquals(listOf("Alpha Book", "Zeta Video"), allSorted.map { it.title })

        val onlyAudio = observe(filterType = MediaType.AUDIOBOOK).first()
        assertEquals(listOf("a1"), onlyAudio.map { it.id })

        // Update
        update(id = "v1", title = "Updated Video", creator = "New Channel", notes = "Watched", isFavorite = true)
        val updated = repo.observeItem("v1").first()
        assertEquals("Updated Video", updated?.title)
        assertEquals("Watched", updated?.notes)
        assertEquals(true, updated?.isFavorite)

        // Delete
        delete("v1")
        assertNull(repo.observeItem("v1").first())
    }

    @Test
    fun youtubeUrlExtractorHandlesStandardShortAndShortsLinks() {
        assertEquals("dQw4w9WgXcQ", extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("dQw4w9WgXcQ", extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(extractYouTubeVideoId("https://example.com/not-youtube"))
    }

    @Test
    fun innerTubeParserExtractsVideoIdHdThumbnailAndDuration() {
        val sampleJson = """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "videoRenderer": {
                                  "videoId": "jfKfPfyJRdk",
                                  "title": { "runs": [{ "text": "lofi hip hop radio" }] },
                                  "ownerText": { "runs": [{ "text": "Lofi Girl" }] },
                                  "lengthText": { "simpleText": "14:22" },
                                  "shortViewCountText": { "simpleText": "2.1M views" },
                                  "thumbnail": {
                                    "thumbnails": [
                                      { "url": "https://i.ytimg.com/vi/jfKfPfyJRdk/hq720.jpg" }
                                    ]
                                  }
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val parsed = parseInnerTubeSearchResponse(JsonParser.parseString(sampleJson).asJsonObject)
        assertEquals(1, parsed.size)
        assertEquals("jfKfPfyJRdk", parsed[0].youtubeVideoId)
        assertEquals("lofi hip hop radio", parsed[0].title)
        assertEquals("Lofi Girl", parsed[0].channelTitle)
        assertEquals("14:22", parsed[0].durationText)
        assertEquals("https://i.ytimg.com/vi/jfKfPfyJRdk/hq720.jpg", parsed[0].bestThumbnailUrl)
    }

    @Test
    fun dropboxHelpersConvertLinksAndParseFilenames() {
        assertEquals(
            "https://dl.dropboxusercontent.com/scl/fi/abc/Daft%20Punk%20-%20Veridis%20Quo.mp3?rlkey=xyz&dl=1",
            toDropboxDirectFileUrl("https://www.dropbox.com/scl/fi/abc/Daft%20Punk%20-%20Veridis%20Quo.mp3?rlkey=xyz&dl=0")
        )
        assertEquals(
            "https://www.dropbox.com/scl/fo/folder123/h?rlkey=abc&dl=1",
            toDropboxFolderZipUrl("https://www.dropbox.com/scl/fo/folder123/h?rlkey=abc&dl=0")
        )
        assertEquals(
            "https://www.dropbox.com/scl/fi/abc/Daft%20Punk%20-%20Veridis%20Quo.mp3?rlkey=xyz&st=123&dl=1",
            toDropboxBinaryDownloadUrl("https://dropbox.com/scl/fi/abc/Daft%20Punk%20-%20Veridis%20Quo.mp3?rlkey=xyz&st=123&dl=0")
        )
        assertEquals(
            "The Beatles - Hey Jude.mp3",
            parseContentDispositionFileName("attachment; filename=\"fallback.mp3\"; filename*=UTF-8''The%20Beatles%20-%20Hey%20Jude.mp3")
        )
        assertEquals("Daft Punk" to "Veridis Quo", parseArtistAndTitle("Daft Punk - Veridis Quo.mp3"))
    }

    private class FakeVaultRepository : VaultRepository {
        private val items = MutableStateFlow<List<VaultItem>>(emptyList())

        override fun observeItems(): Flow<List<VaultItem>> = items

        override fun observeItem(id: String): Flow<VaultItem?> =
            items.map { list -> list.firstOrNull { it.id == id } }

        override suspend fun syncFromCloud(): Result<Unit> = Result.success(Unit)

        override suspend fun saveItem(item: VaultItem): Result<Unit> {
            items.value = items.value.filterNot { it.id == item.id } + item
            return Result.success(Unit)
        }

        override suspend fun updateItem(
            id: String,
            title: String,
            creator: String,
            notes: String,
            isFavorite: Boolean
        ): Result<Unit> {
            items.value = items.value.map {
                if (it.id == id) it.copy(title = title, creator = creator, notes = notes, isFavorite = isFavorite)
                else it
            }
            return Result.success(Unit)
        }

        override suspend fun deleteItem(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }

        override suspend fun downloadItem(item: VaultItem, audioOnly: Boolean): Result<Unit> = saveItem(item)
    }
}
