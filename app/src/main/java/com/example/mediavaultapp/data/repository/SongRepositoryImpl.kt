package com.example.mediavaultapp.data.repository

import com.example.mediavaultapp.data.local.db.CachedSongDao
import com.example.mediavaultapp.data.local.db.FavoriteSongDao
import com.example.mediavaultapp.data.local.db.toCachedEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.local.db.toFavoriteEntity
import com.example.mediavaultapp.data.remote.MusicApi
import com.example.mediavaultapp.data.remote.toSong
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.repository.SongRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SongRepositoryImpl @Inject constructor(
    private val api: MusicApi,
    private val cachedSongDao: CachedSongDao,
    private val favoriteSongDao: FavoriteSongDao
) : SongRepository {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun getItems(query: String): List<Song> = withContext(Dispatchers.IO) {
        val normalizedQuery = query.trim().lowercase()
        try {
            val response = api.search(query)
            val songs = response.results.map { it.toSong() }.distinctBy { it.id }
            val now = System.currentTimeMillis()
            cachedSongDao.deleteByQuery(normalizedQuery)
            cachedSongDao.upsertAll(songs.map { it.toCachedEntity(normalizedQuery, now) })
            songs
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = cachedSongDao.getByQuery(normalizedQuery).ifEmpty {
                cachedSongDao.getRecent()
            }
            if (cached.isNotEmpty()) {
                cached.map { it.toDomain() }
            } else {
                throw e
            }
        }
    }

    override suspend fun getSong(id: Long): Song? = withContext(Dispatchers.IO) {
        cachedSongDao.getById(id)?.toDomain()
            ?: favoriteSongDao.getById(id)?.toDomain()
            ?: api.lookup(id).results.firstOrNull()?.toSong()
    }

    override fun observeFavorites(): Flow<List<Song>> =
        favoriteSongDao.observeFavorites().map { entities -> entities.map { it.toDomain() } }

    override fun toggleFavorite(song: Song) {
        ioScope.launch {
            val existing = favoriteSongDao.getById(song.id)
            if (existing != null) {
                favoriteSongDao.deleteById(song.id)
            } else {
                favoriteSongDao.upsert(song.toFavoriteEntity())
            }
        }
    }
}
