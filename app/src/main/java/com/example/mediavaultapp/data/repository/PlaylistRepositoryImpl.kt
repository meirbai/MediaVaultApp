package com.example.mediavaultapp.data.repository

import com.example.mediavaultapp.data.local.db.PlaylistDao
import com.example.mediavaultapp.data.local.db.PlaylistEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.local.db.toPlaylistTrackEntity
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.PlaylistWithTracks
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class PlaylistRepositoryImpl @Inject constructor(
    private val playlistDao: PlaylistDao
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<Playlist>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistTracks()
    ) { playlists, allTracks ->
        val grouped = allTracks.groupBy { it.playlistId }
        playlists.map { entity ->
            val tracks = grouped[entity.id].orEmpty()
            val firstCover = tracks.firstNotNullOfOrNull { it.artworkUrl }
            entity.toDomain(trackCount = tracks.size, fallbackCover = firstCover)
        }
    }

    override fun observePlaylistWithTracks(playlistId: String): Flow<PlaylistWithTracks?> = combine(
        playlistDao.observePlaylistById(playlistId),
        playlistDao.observeTracksForPlaylist(playlistId)
    ) { playlistEntity, trackEntities ->
        playlistEntity?.let { entity ->
            val domainTracks = trackEntities.map { it.toDomain() }
            val firstCover = domainTracks.firstNotNullOfOrNull { it.artworkUrl }
            PlaylistWithTracks(
                playlist = entity.toDomain(trackCount = domainTracks.size, fallbackCover = firstCover),
                tracks = domainTracks
            )
        }
    }

    override suspend fun createPlaylist(name: String, description: String): Result<Playlist> =
        withContext(Dispatchers.IO) {
            val trimmed = name.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
            }
            val now = System.currentTimeMillis()
            val entity = PlaylistEntity(
                id = "pl_${UUID.randomUUID()}",
                name = trimmed,
                description = description.trim(),
                coverUrl = null,
                createdAtMillis = now
            )
            playlistDao.upsertPlaylist(entity)
            Result.success(entity.toDomain(trackCount = 0))
        }

    override suspend fun renamePlaylist(
        playlistId: String,
        name: String,
        description: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        }
        playlistDao.updatePlaylistInfo(playlistId, trimmed, description.trim())
        Result.success(Unit)
    }

    override suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            playlistDao.deleteTracksForPlaylist(playlistId)
            playlistDao.deletePlaylist(playlistId)
            Result.success(Unit)
        }

    override suspend fun addTrackToPlaylist(
        playlistId: String,
        track: PlayableTrack
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        playlistDao.upsertPlaylistTrack(track.toPlaylistTrackEntity(playlistId, now))
        if (!track.artworkUrl.isNullOrBlank()) {
            playlistDao.setCoverIfEmpty(playlistId, track.artworkUrl)
        }
        Result.success(Unit)
    }

    override suspend fun removeTrackFromPlaylist(
        playlistId: String,
        trackId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
        Result.success(Unit)
    }
}
