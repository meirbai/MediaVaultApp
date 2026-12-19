package com.example.mediavaultapp

import androidx.test.platform.app.InstrumentationRegistry
import com.example.mediavaultapp.data.local.db.PlaylistEntity
import com.example.mediavaultapp.data.local.db.VideoPlaylistEntity
import com.example.mediavaultapp.di.AccountDatabases
import com.google.firebase.auth.FirebaseAuth
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AccountIsolationTest {
    @Test fun separateLibrariesSurviveSwitchAndReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        fun store() = AccountDatabases(context, FirebaseAuth.getInstance())
        val accounts = store()
        val ids = List(2) { "test-" + UUID.randomUUID() }
        val (a, b) = ids.map { accounts.forOwner(it).db }
        val names = listOf(a, b).map { requireNotNull(it.openHelper.databaseName) }
        try {
            assertNotEquals(names.first(), names.last())
            a.playlistDao().upsertPlaylist(PlaylistEntity("same", "First", "", null, 1))
            assertTrue(b.playlistDao().observePlaylists().first().isEmpty())
            b.playlistDao().upsertPlaylist(PlaylistEntity("same", "Second", "", null, 2))
            a.videoPlaylistDao().insert(VideoPlaylistEntity("late", "First only"))
            assertTrue(b.videoPlaylistDao().observe().first().isEmpty())
            assertSame(a, accounts.forOwner(ids.first()).db)
            a.close()
            b.close()
            val reopened = store()
            assertEquals(listOf("First", "Second"), ids.map {
                val db = reopened.forOwner(it).db
                try { db.playlistDao().observePlaylists().first().single().name }
                finally { db.close() }
            })
        } finally {
            a.close()
            b.close()
            names.forEach { context.deleteDatabase(it) }
        }
    }
}
