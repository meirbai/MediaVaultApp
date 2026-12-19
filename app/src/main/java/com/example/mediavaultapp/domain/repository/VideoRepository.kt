package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.MediaLoadResult
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import kotlinx.coroutines.flow.Flow

const val DEFAULT_VIDEO_QUERY = "lofi hip hop mix"

data class FullVideoWatchInfo(
    val video: VideoItem,
    val relatedVideos: List<VideoItem>
)

interface VideoRepository {
    suspend fun searchVideos(query: String = DEFAULT_VIDEO_QUERY): MediaLoadResult<VideoItem>
    suspend fun getVideoByYouTubeId(youtubeVideoId: String): VideoItem?
    suspend fun getFullWatchInfo(youtubeVideoId: String): Result<FullVideoWatchInfo>
    suspend fun getChannelDetails(
        channelId: String,
        fallbackChannelName: String = ""
    ): Result<YouTubeChannelDetails>
    fun observeSubscribedChannels(): Flow<List<YouTubeChannelDetails>>
    suspend fun toggleChannelSubscription(channel: YouTubeChannelDetails)
    suspend fun resolveYouTubeUrl(url: String): Result<VideoItem>
}
