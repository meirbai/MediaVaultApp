package com.example.mediavaultapp.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.mediavaultapp.data.local.db.*
import com.example.mediavaultapp.di.AccountDatabases
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

// Keep each record independent so concurrent edits to unrelated lists never overwrite one another.
class LibrarySync @Inject constructor(
    private val accounts: AccountDatabases,
    private val cloud: FirebaseFirestore,
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()

    private fun records(db: MediaVaultDatabase) = combine(
        db.playlistDao().observePlaylists(),
        db.playlistDao().observeAllPlaylistTracks(),
        db.videoPlaylistDao().observe(),
        db.favoriteSongDao().observeFavorites(),
        db.subscribedChannelDao().observeAll()
    ) { lists, tracks, videos, favorites, channels ->
        buildMap<String, String> {
            fun add(kind: String, id: String, value: Any) {
                val key = android.util.Base64.encodeToString(id.toByteArray(), 11)
                put("${kind}_$key", gson.toJson(value))
            }
            lists.forEach { add("music", it.id, it.copy(coverUrl = it.coverUrl.web())) }
            tracks.filterNot { it.isDropbox }.forEach {
                add("track", it.playlistId + "/" + it.trackId, it.copy(
                    artworkUrl = it.artworkUrl.web(), dropboxPath = null,
                    streamOrLocalUri = it.streamOrLocalUri?.takeIf { url ->
                        url.startsWith("ytmusic://") || url.startsWith("https://") && !url.contains("googlevideo.com")
                    }
                ))
            }
            videos.forEach { add("video", it.playlist.id, it.copy(entries = it.orderedEntries)) }
            favorites.forEach { add("favorite", it.id.toString(), it) }
            channels.forEach { add("channel", it.channelId, it) }
        }
    }.distinctUntilChanged()

    private fun String?.web() = this?.takeIf { it.startsWith("https://") }

    private suspend fun restore(db: MediaVaultDatabase, key: String, json: String?) {
        val id = String(android.util.Base64.decode(key.substringAfter('_'), 11), Charsets.UTF_8)
        val music = db.playlistDao()
        when (key.substringBefore('_')) {
            "music" -> if (json == null) music.deletePlaylist(id)
                else music.upsertPlaylist(gson.fromJson(json, PlaylistEntity::class.java))
            "track" -> if (json == null) music.removeTrackFromPlaylist(id.substringBefore('/'), id.substringAfter('/'))
                else music.upsertPlaylistTrack(gson.fromJson(json, PlaylistTrackEntity::class.java))
            "video" -> {
                val dao = db.videoPlaylistDao()
                dao.delete(id)
                if (json != null) {
                    val group = gson.fromJson(json, VideoPlaylist::class.java)
                    dao.insert(group.playlist)
                    group.entries.forEach { dao.add(it) }
                }
            }
            "favorite" -> if (json == null) db.favoriteSongDao().deleteById(id.toLong())
                else db.favoriteSongDao().upsert(gson.fromJson(json, FavoriteSongEntity::class.java))
            "channel" -> if (json == null) db.subscribedChannelDao().deleteById(id)
                else db.subscribedChannelDao().upsert(gson.fromJson(json, SubscribedChannelEntity::class.java))
        }
    }

    suspend fun run(uid: String) = withContext(Dispatchers.IO) {
        val db = accounts.current().takeIf { it.uid == uid }?.db ?: return@withContext
        val collection = cloud.collection("users").document(uid).collection("library")
        val baseline = context.getSharedPreferences("sync_${db.openHelper.databaseName}", Context.MODE_PRIVATE)
        while (isActive) {
            try {
                // Only apply remote edits to records unchanged since the last acknowledged sync.
                val remote = collection.get(Source.SERVER).await().documents.associate { it.id to it.getString("json") }
                val previous = baseline.all
                db.withTransaction {
                    val local = records(db).first()
                    for (key in previous.keys + remote.keys) {
                        if (previous[key] == local[key] && remote[key] != local[key]) restore(db, key, remote[key])
                    }
                }
                var known = remote
                records(db).collect { current ->
                    for (key in known.keys + current.keys) {
                        val value = current[key]
                        if (known[key] == value) continue
                        if (value == null) collection.document(key).delete().await()
                        else collection.document(key).set(mapOf("json" to value)).await()
                    }
                    baseline.edit().clear().apply { current.forEach { (key, value) -> putString(key, value) } }.commit()
                    known = current
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibrarySync", "Library sync unavailable. Retrying.", e)
                delay(30000)
            }
        }
    }
}
