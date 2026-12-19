package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.PlaylistWithTracks
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {
    fun observePlaylists(): Flow<List<Playlist>>
    fun observePlaylistWithTracks(playlistId: String): Flow<PlaylistWithTracks?>
    suspend fun createPlaylist(name: String, description: String = ""): Result<Playlist>
    suspend fun renamePlaylist(playlistId: String, name: String, description: String): Result<Unit>
    suspend fun deletePlaylist(playlistId: String): Result<Unit>
    suspend fun addTrackToPlaylist(playlistId: String, track: PlayableTrack): Result<Unit>
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String): Result<Unit>
}
