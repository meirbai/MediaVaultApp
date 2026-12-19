package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.DropboxConfig
import com.example.mediavaultapp.domain.model.DropboxTrack
import kotlinx.coroutines.flow.Flow

interface DropboxMusicRepository {
    val config: Flow<DropboxConfig>
    fun observeTracks(): Flow<List<DropboxTrack>>
    suspend fun saveConfig(accessToken: String, folderPath: String, sharedFolderUrl: String)
    suspend fun syncDropboxTracks(): Result<Int>
    suspend fun addSharedFileLink(
        sharedFileUrl: String,
        customTitle: String = "",
        customArtist: String = ""
    ): Result<DropboxTrack>
    suspend fun resolvePlayableUrl(track: DropboxTrack): Result<String>
    suspend fun deleteTrack(id: String): Result<Unit>
}
