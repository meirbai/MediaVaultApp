package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.MediaLoadResult
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.repository.AudiobookRepository
import com.example.mediavaultapp.domain.repository.DEFAULT_AUDIOBOOK_QUERY
import com.example.mediavaultapp.domain.repository.DEFAULT_VIDEO_QUERY
import com.example.mediavaultapp.domain.repository.VideoRepository
import javax.inject.Inject

class SearchVideosUseCase @Inject constructor(
    private val repository: VideoRepository
) {
    suspend operator fun invoke(query: String): MediaLoadResult<VideoItem> {
        val cleaned = query.trim().ifBlank { DEFAULT_VIDEO_QUERY }
        return repository.searchVideos(cleaned)
    }
}

class ResolveYouTubeUrlUseCase @Inject constructor(
    private val repository: VideoRepository
) {
    suspend operator fun invoke(url: String): Result<VideoItem> {
        val cleaned = url.trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a YouTube URL"))
        }
        return repository.resolveYouTubeUrl(cleaned)
    }
}

class SearchAudiobooksUseCase @Inject constructor(
    private val repository: AudiobookRepository
) {
    suspend operator fun invoke(query: String): MediaLoadResult<AudiobookItem> {
        val cleaned = query.trim().ifBlank { DEFAULT_AUDIOBOOK_QUERY }
        return repository.searchAudiobooks(cleaned)
    }
}
