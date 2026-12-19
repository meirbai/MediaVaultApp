package com.example.mediavaultapp

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mediavaultapp.data.local.db.MediaVaultDatabase
import com.example.mediavaultapp.data.local.db.VideoPlaylistEntity
import com.example.mediavaultapp.data.local.db.VideoPlaylistEntry
import com.example.mediavaultapp.data.remote.DropboxApi
import com.example.mediavaultapp.data.repository.DropboxMusicRepositoryImpl
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class DropboxPlaylistTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun shareLinkSyncBypassesStaleTokenAndImportsNestedAudio() = runBlocking {
        val directory = File(app.cacheDir, "dropbox-sync-test").apply { mkdirs() }
        val isolated = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
        }
        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(ZipEntry("Album/Artist - Track.mp3"))
            zip.write(ByteArray(2048))
            zip.closeEntry()
        }
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("www.dropbox.com", request.url.host)
            assertEquals("1", request.url.queryParameter("dl"))
            assertEquals("key", request.url.queryParameter("rlkey"))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(archive.toByteArray().toResponseBody()).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://api.dropboxapi.com/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(DropboxApi::class.java)
        val db = Room.inMemoryDatabaseBuilder(app, MediaVaultDatabase::class.java).build()
        try {
            val repository = DropboxMusicRepositoryImpl(isolated, api, client, db.dropboxTrackDao())
            repository.saveConfig("expired", "/missing", "www.dropbox.com/scl/fo/test?rlkey=key#preview")
            repeat(2) { assertEquals(1, repository.syncDropboxTracks().getOrThrow()) }
            val track = repository.observeTracks().first().single()
            assertEquals("Track", track.title)
            assertEquals(2048L, File(repository.resolvePlayableUrl(track).getOrThrow()).length())
        } finally {
            db.close()
            directory.deleteRecursively()
        }
    }

    @Test fun videoPlaylistSurvivesReopenAndStaysSeparateFromMusic() = runBlocking {
        val dbFile = File.createTempFile("playlist-test-", ".db", app.cacheDir)
        fun openDb() = Room.databaseBuilder(app, MediaVaultDatabase::class.java, dbFile.absolutePath).build()
        val first = openDb()
        try {
            val dao = first.videoPlaylistDao()
            val entry = VideoPlaylistEntry("pl", "video", "My Video", 1)
            dao.create(VideoPlaylistEntity("pl", "Watch later"), entry)
            dao.add(entry)
        } finally {
            first.close()
        }
        val reopened = openDb()
        try {
            val dao = reopened.videoPlaylistDao()
            assertEquals("My Video", dao.observe().first().single().entries.single().title)
            assertTrue(reopened.playlistDao().observePlaylists().first().isEmpty())
            dao.delete("pl")
            assertTrue(dao.observe().first().isEmpty())
        } finally {
            reopened.close()
            android.database.sqlite.SQLiteDatabase.deleteDatabase(dbFile)
        }
    }
}
