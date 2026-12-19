package com.example.mediavaultapp.data.repository

import com.example.mediavaultapp.BuildConfig
import com.example.mediavaultapp.data.local.db.CachedVideoDao
import com.example.mediavaultapp.data.local.db.SubscribedChannelDao
import com.example.mediavaultapp.data.local.db.SubscribedChannelEntity
import com.example.mediavaultapp.data.local.db.toCachedEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.remote.InnerTubeBrowseRequest
import com.example.mediavaultapp.data.remote.InnerTubeSearchRequest
import com.example.mediavaultapp.data.remote.InnerTubeWatchNextRequest
import com.example.mediavaultapp.data.remote.YouTubeApi
import com.example.mediavaultapp.data.remote.YouTubeInnerTubeApi
import com.example.mediavaultapp.data.remote.YouTubeOEmbedApi
import com.example.mediavaultapp.data.remote.YouTubeStreamExtractor
import com.example.mediavaultapp.data.remote.extractYouTubeVideoId
import com.example.mediavaultapp.data.remote.parseChannelBrowseResponse
import com.example.mediavaultapp.data.remote.parseInnerTubeSearchResponse
import com.example.mediavaultapp.data.remote.parseWatchNextResponse
import com.example.mediavaultapp.data.remote.toDomain
import com.example.mediavaultapp.domain.model.MediaLoadResult
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import com.example.mediavaultapp.domain.repository.FullVideoWatchInfo
import com.example.mediavaultapp.domain.repository.VideoRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class VideoRepositoryImpl @Inject constructor(
    private val youTubeInnerTubeApi: YouTubeInnerTubeApi,
    private val youTubeApi: YouTubeApi,
    private val youTubeOEmbedApi: YouTubeOEmbedApi,
    private val youTubeStreamExtractor: YouTubeStreamExtractor,
    private val cachedVideoDao: CachedVideoDao,
    private val subscribedChannelDao: SubscribedChannelDao
) : VideoRepository {

    override suspend fun searchVideos(query: String): MediaLoadResult<VideoItem> =
        withContext(Dispatchers.IO) {
            val normalizedQuery = query.trim().lowercase()
            try {
                val innerTubeVideos = runCatching {
                    val json = youTubeInnerTubeApi.search(InnerTubeSearchRequest(query = query))
                    parseInnerTubeSearchResponse(json)
                }.getOrDefault(emptyList())

                val videos = if (innerTubeVideos.isNotEmpty()) {
                    innerTubeVideos
                } else if (BuildConfig.YOUTUBE_API_KEY.isNotBlank()) {
                    youTubeApi.searchVideos(query = query, apiKey = BuildConfig.YOUTUBE_API_KEY)
                        .items
                        .mapNotNull { it.toDomain() }
                        .distinctBy { it.id }
                } else {
                    throw IllegalStateException("YouTube search returned no videos")
                }

                val now = System.currentTimeMillis()
                cachedVideoDao.deleteByQuery(normalizedQuery)
                cachedVideoDao.upsertAll(
                    videos.mapIndexed { index, item ->
                        item.toCachedEntity(normalizedQuery, now + index)
                    }
                )
                MediaLoadResult(items = videos, isFromCache = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cached = cachedVideoDao.getByQuery(normalizedQuery).ifEmpty {
                    cachedVideoDao.getRecent()
                }
                if (cached.isNotEmpty()) {
                    MediaLoadResult(items = cached.map { it.toDomain() }, isFromCache = true)
                } else {
                    throw e
                }
            }
        }

    override suspend fun getVideoByYouTubeId(youtubeVideoId: String): VideoItem? =
        withContext(Dispatchers.IO) {
            cachedVideoDao.getByYouTubeId(youtubeVideoId)?.toDomain()
                ?: resolveYouTubeUrl("https://www.youtube.com/watch?v=$youtubeVideoId").getOrNull()
        }

    override suspend fun getFullWatchInfo(youtubeVideoId: String): Result<FullVideoWatchInfo> =
        withContext(Dispatchers.IO) {
            try {
                val cached = cachedVideoDao.getByYouTubeId(youtubeVideoId)?.toDomain()
                val (watchNextJson, playerJson) = coroutineScope {
                    val nextDeferred = async {
                        runCatching {
                            youTubeInnerTubeApi.watchNext(InnerTubeWatchNextRequest(videoId = youtubeVideoId))
                        }.getOrNull()
                    }
                    val playerDeferred = async {
                        youTubeStreamExtractor.fetchPlayerDetailsJson(youtubeVideoId)
                    }
                    nextDeferred.await() to playerDeferred.await()
                }

                val (parsedVideo, relatedFromNext) = parseWatchNextResponse(
                    videoId = youtubeVideoId,
                    watchNextRoot = watchNextJson,
                    playerDetailsRoot = playerJson,
                    fallbackChannelTitle = cached?.channelTitle.orEmpty()
                )

                val mergedVideo = parsedVideo.copy(
                    title = parsedVideo.title.takeIf { it != "YouTube Video" } ?: cached?.title ?: "YouTube Video",
                    channelTitle = parsedVideo.channelTitle.takeIf { it != "YouTube" } ?: cached?.channelTitle ?: "YouTube",
                    channelAvatarUrl = parsedVideo.channelAvatarUrl ?: cached?.channelAvatarUrl,
                    channelId = parsedVideo.channelId ?: cached?.channelId,
                    viewCountText = parsedVideo.viewCountText ?: cached?.viewCountText,
                    publishedAt = parsedVideo.publishedAt ?: cached?.publishedAt,
                    durationText = parsedVideo.durationText ?: cached?.durationText
                )

                val finalRelated = if (relatedFromNext.isNotEmpty()) {
                    relatedFromNext
                } else {
                    runCatching {
                        searchVideos(mergedVideo.channelTitle).items.filterNot { it.youtubeVideoId == youtubeVideoId }
                    }.getOrDefault(emptyList())
                }

                Result.success(FullVideoWatchInfo(video = mergedVideo, relatedVideos = finalRelated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getChannelDetails(
        channelId: String,
        fallbackChannelName: String
    ): Result<YouTubeChannelDetails> = withContext(Dispatchers.IO) {
        try {
            val isSub = subscribedChannelDao.getById(channelId) != null
            val browseJson = if (channelId.startsWith("UC")) {
                runCatching {
                    youTubeInnerTubeApi.browse(InnerTubeBrowseRequest(browseId = channelId))
                }.getOrNull()
            } else null

            val parsed = if (browseJson != null) {
                parseChannelBrowseResponse(channelId, browseJson, fallbackChannelName)
            } else {
                null
            }

            val videos = if (!parsed?.videos.isNullOrEmpty()) {
                parsed?.videos.orEmpty()
            } else {
                val query = parsed?.title?.takeIf { it.isNotBlank() }
                    ?: fallbackChannelName.ifBlank { channelId }
                runCatching { searchVideos(query).items }.getOrDefault(emptyList())
            }

            val details = YouTubeChannelDetails(
                channelId = channelId,
                title = parsed?.title?.takeIf { it.isNotBlank() } ?: fallbackChannelName.ifBlank { "Channel" },
                avatarUrl = parsed?.avatarUrl ?: videos.firstOrNull()?.channelAvatarUrl,
                bannerUrl = parsed?.bannerUrl,
                subscriberCountText = parsed?.subscriberCountText,
                description = parsed?.description.orEmpty(),
                videos = videos,
                isSubscribed = isSub
            )
            Result.success(details)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeSubscribedChannels(): Flow<List<YouTubeChannelDetails>> =
        subscribedChannelDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun toggleChannelSubscription(channel: YouTubeChannelDetails) =
        withContext(Dispatchers.IO) {
            val existing = subscribedChannelDao.getById(channel.channelId)
            if (existing != null) {
                subscribedChannelDao.deleteById(channel.channelId)
            } else {
                subscribedChannelDao.upsert(
                    SubscribedChannelEntity(
                        channelId = channel.channelId,
                        title = channel.title,
                        avatarUrl = channel.avatarUrl,
                        subscriberCountText = channel.subscriberCountText,
                        subscribedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }

    override suspend fun resolveYouTubeUrl(url: String): Result<VideoItem> =
        withContext(Dispatchers.IO) {
            try {
                val videoId = extractYouTubeVideoId(url)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Enter a valid YouTube link (youtube.com/watch?v=... or youtu.be/...)")
                    )
                val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
                val meta = youTubeOEmbedApi.getVideoMetadata(canonicalUrl)
                val video = VideoItem(
                    id = "yt_$videoId",
                    youtubeVideoId = videoId,
                    title = meta.title?.trim().orEmpty().ifBlank { "YouTube Video ($videoId)" },
                    channelTitle = meta.authorName?.trim().orEmpty().ifBlank { "YouTube" },
                    description = "Imported from YouTube",
                    thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    publishedAt = null,
                    previewVideoUrl = null,
                    isYouTube = true
                )
                Result.success(video)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
