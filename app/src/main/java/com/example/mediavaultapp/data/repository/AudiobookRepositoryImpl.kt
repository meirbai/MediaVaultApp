package com.example.mediavaultapp.data.repository

import com.example.mediavaultapp.data.local.db.CachedAudiobookDao
import com.example.mediavaultapp.data.local.db.toCachedEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.remote.MusicApi
import com.example.mediavaultapp.data.remote.toDomain
import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.MediaLoadResult
import com.example.mediavaultapp.domain.repository.AudiobookRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AudiobookRepositoryImpl @Inject constructor(
    private val musicApi: MusicApi,
    private val cachedAudiobookDao: CachedAudiobookDao
) : AudiobookRepository {

    override suspend fun searchAudiobooks(query: String): MediaLoadResult<AudiobookItem> =
        withContext(Dispatchers.IO) {
            val normalizedQuery = query.trim().lowercase()
            try {
                val items = musicApi.searchAudiobooks(query)
                    .results
                    .mapNotNull { it.toDomain() }
                    .distinctBy { it.id }
                val now = System.currentTimeMillis()
                cachedAudiobookDao.deleteByQuery(normalizedQuery)
                cachedAudiobookDao.upsertAll(items.map { it.toCachedEntity(normalizedQuery, now) })
                MediaLoadResult(items = items, isFromCache = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cached = cachedAudiobookDao.getByQuery(normalizedQuery).ifEmpty {
                    cachedAudiobookDao.getRecent()
                }
                if (cached.isNotEmpty()) {
                    MediaLoadResult(items = cached.map { it.toDomain() }, isFromCache = true)
                } else {
                    throw e
                }
            }
        }
}
