package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.model.DropboxTrack
import com.example.mediavaultapp.domain.repository.DropboxMusicRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveDropboxTracksUseCase @Inject constructor(
    private val repository: DropboxMusicRepository
) {
    operator fun invoke(): Flow<List<DropboxTrack>> = repository.observeTracks()
}

class SyncDropboxMusicUseCase @Inject constructor(
    private val repository: DropboxMusicRepository
) {
    suspend operator fun invoke(): Result<Int> = repository.syncDropboxTracks()
}

class AddDropboxSharedTrackUseCase @Inject constructor(
    private val repository: DropboxMusicRepository
) {
    suspend operator fun invoke(
        url: String,
        title: String,
        artist: String
    ): Result<DropboxTrack> {
        val cleaned = url.trim()
        return repository.addSharedFileLink(cleaned, title.trim(), artist.trim())
    }
}
