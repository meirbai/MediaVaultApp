package com.example.mediavaultapp.data.remote

import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

interface YouTubeApi {
    @GET("youtube/v3/search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 20,
        @Query("q") query: String,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse
}

interface YouTubeInnerTubeApi {
    @Headers(
        "Content-Type: application/json",
        "X-YouTube-Client-Name: 1",
        "X-YouTube-Client-Version: 2.20241120.01.00"
    )
    @POST("youtubei/v1/search?prettyPrint=false")
    suspend fun search(@Body body: InnerTubeSearchRequest): JsonObject

    @Headers(
        "Content-Type: application/json",
        "X-YouTube-Client-Name: 1",
        "X-YouTube-Client-Version: 2.20241120.01.00"
    )
    @POST("youtubei/v1/next?prettyPrint=false")
    suspend fun watchNext(@Body body: InnerTubeWatchNextRequest): JsonObject

    @Headers(
        "Content-Type: application/json",
        "X-YouTube-Client-Name: 1",
        "X-YouTube-Client-Version: 2.20241120.01.00"
    )
    @POST("youtubei/v1/browse?prettyPrint=false")
    suspend fun browse(@Body body: InnerTubeBrowseRequest): JsonObject

    @Headers("Content-Type: application/json")
    @POST("youtubei/v1/player?prettyPrint=false")
    suspend fun player(
        @Header("User-Agent") userAgent: String,
        @Header("X-YouTube-Client-Name") clientNameHeader: String,
        @Header("X-YouTube-Client-Version") clientVersionHeader: String,
        @Body body: InnerTubePlayerRequest
    ): JsonObject
}

interface YouTubeOEmbedApi {
    @GET("oembed")
    suspend fun getVideoMetadata(
        @Query("url") videoUrl: String,
        @Query("format") format: String = "json"
    ): YouTubeOEmbedDto
}

data class InnerTubeSearchRequest(
    @SerializedName("query") val query: String,
    @SerializedName("context") val context: InnerTubeContext = InnerTubeContext()
)

data class InnerTubeWatchNextRequest(
    @SerializedName("videoId") val videoId: String,
    @SerializedName("context") val context: InnerTubeContext = InnerTubeContext()
)

data class InnerTubeBrowseRequest(
    @SerializedName("browseId") val browseId: String,
    @SerializedName("params") val params: String? = "EgZ2aWRlb3PyBgQKAjoA",
    @SerializedName("context") val context: InnerTubeContext = InnerTubeContext()
)

data class InnerTubePlayerRequest(
    @SerializedName("videoId") val videoId: String,
    @SerializedName("contentCheckOk") val contentCheckOk: Boolean = true,
    @SerializedName("racyCheckOk") val racyCheckOk: Boolean = true,
    @SerializedName("context") val context: InnerTubeContext
)

data class InnerTubeContext(
    @SerializedName("client") val client: InnerTubeClient = InnerTubeClient()
)

data class InnerTubeClient(
    @SerializedName("clientName") val clientName: String = "WEB",
    @SerializedName("clientVersion") val clientVersion: String = "2.20241120.01.00",
    @SerializedName("deviceMake") val deviceMake: String? = null,
    @SerializedName("deviceModel") val deviceModel: String? = null,
    @SerializedName("androidSdkVersion") val androidSdkVersion: Int? = null,
    @SerializedName("osName") val osName: String? = null,
    @SerializedName("osVersion") val osVersion: String? = null,
    @SerializedName("hl") val hl: String = "en",
    @SerializedName("gl") val gl: String = "US"
)

data class YouTubeSearchResponse(
    @SerializedName("items") val items: List<YouTubeSearchItemDto> = emptyList()
)

data class YouTubeSearchItemDto(
    @SerializedName("id") val id: YouTubeVideoIdDto? = null,
    @SerializedName("snippet") val snippet: YouTubeSnippetDto? = null
)

data class YouTubeVideoIdDto(
    @SerializedName("videoId") val videoId: String? = null
)

data class YouTubeSnippetDto(
    @SerializedName("title") val title: String? = null,
    @SerializedName("channelTitle") val channelTitle: String? = null,
    @SerializedName("channelId") val channelId: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("publishedAt") val publishedAt: String? = null,
    @SerializedName("thumbnails") val thumbnails: YouTubeThumbnailsDto? = null
)

data class YouTubeThumbnailsDto(
    @SerializedName("high") val high: YouTubeThumbnailDto? = null,
    @SerializedName("medium") val medium: YouTubeThumbnailDto? = null,
    @SerializedName("default") val defaultThumb: YouTubeThumbnailDto? = null
)

data class YouTubeThumbnailDto(
    @SerializedName("url") val url: String? = null
)

data class YouTubeOEmbedDto(
    @SerializedName("title") val title: String? = null,
    @SerializedName("author_name") val authorName: String? = null,
    @SerializedName("author_url") val authorUrl: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null
)

fun YouTubeSearchItemDto.toDomain(): VideoItem? {
    val videoId = id?.videoId?.takeIf { it.isNotBlank() } ?: return null
    val sn = snippet ?: return null
    val thumb = sn.thumbnails?.high?.url
        ?: sn.thumbnails?.medium?.url
        ?: sn.thumbnails?.defaultThumb?.url
        ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    return VideoItem(
        id = "yt_$videoId",
        youtubeVideoId = videoId,
        title = sn.title.orEmpty().ifBlank { "YouTube Video" },
        channelTitle = sn.channelTitle.orEmpty().ifBlank { "YouTube" },
        description = sn.description.orEmpty(),
        thumbnailUrl = normalizeImageUrl(thumb, videoId),
        publishedAt = sn.publishedAt?.take(10),
        previewVideoUrl = null,
        isYouTube = true,
        channelId = sn.channelId
    )
}

fun parseInnerTubeSearchResponse(root: JsonObject): List<VideoItem> {
    val renderers = mutableListOf<Pair<String, JsonObject>>()
    collectRenderersByKeys(root, setOf("videoRenderer", "compactVideoRenderer", "gridVideoRenderer"), renderers)
    return renderers
        .mapNotNull { (_, obj) -> parseAnyVideoRenderer(obj) }
        .distinctBy { it.id }
        .take(25)
}

fun parseWatchNextResponse(
    videoId: String,
    watchNextRoot: JsonObject?,
    playerDetailsRoot: JsonObject?,
    fallbackChannelTitle: String = ""
): Pair<VideoItem, List<VideoItem>> {
    val primaryList = mutableListOf<Pair<String, JsonObject>>()
    val secondaryList = mutableListOf<Pair<String, JsonObject>>()
    val relatedRenderers = mutableListOf<Pair<String, JsonObject>>()

    if (watchNextRoot != null) {
        collectRenderersByKeys(watchNextRoot, setOf("videoPrimaryInfoRenderer"), primaryList)
        collectRenderersByKeys(watchNextRoot, setOf("videoSecondaryInfoRenderer"), secondaryList)
        collectRenderersByKeys(
            watchNextRoot,
            setOf("compactVideoRenderer", "videoRenderer"),
            relatedRenderers
        )
    }

    val primary = primaryList.firstOrNull()?.second
    val secondary = secondaryList.firstOrNull()?.second
    val videoDetails = playerDetailsRoot?.getAsJsonObject("videoDetails")

    val title = primary?.extractText("title")
        ?.takeIf { it.isNotBlank() }
        ?: videoDetails?.stringField("title")
        ?: "YouTube Video"

    val viewCount = primary?.getAsJsonObject("viewCount")
        ?.getAsJsonObject("videoViewCountRenderer")
        ?.extractText("viewCount")
        ?.ifBlank {
            primary.getAsJsonObject("viewCount")
                ?.getAsJsonObject("videoViewCountRenderer")
                ?.extractText("shortViewCount")
                .orEmpty()
        }
        ?.takeIf { it.isNotBlank() }
        ?: videoDetails?.stringField("viewCount")?.toLongOrNull()?.let { "${formatCount(it)} views" }

    val publishedAt = primary?.extractText("dateText")?.takeIf { it.isNotBlank() }

    val ownerRenderer = secondary?.getAsJsonObject("owner")?.getAsJsonObject("videoOwnerRenderer")
    val channelTitle = ownerRenderer?.extractText("title")
        ?.takeIf { it.isNotBlank() }
        ?: videoDetails?.stringField("author")
        ?: fallbackChannelTitle.ifBlank { "YouTube" }

    val channelId = ownerRenderer?.extractBrowseId("title")
        ?: ownerRenderer?.getAsJsonObject("navigationEndpoint")
            ?.getAsJsonObject("browseEndpoint")
            ?.stringField("browseId")
        ?: videoDetails?.stringField("channelId")

    val channelAvatar = ownerRenderer?.getAsJsonObject("thumbnail")
        ?.getAsJsonArray("thumbnails")
        ?.lastOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.stringField("url")
        ?.let(::normalizeHttps)

    val subscriberCount = ownerRenderer?.extractText("subscriberCountText")?.takeIf { it.isNotBlank() }

    val fullDescription = secondary?.getAsJsonObject("attributedDescription")
        ?.stringField("content")
        ?.takeIf { it.isNotBlank() }
        ?: secondary?.extractText("description")?.takeIf { it.isNotBlank() }
        ?: videoDetails?.stringField("shortDescription").orEmpty()

    val durationSec = videoDetails?.stringField("lengthSeconds")?.toLongOrNull()
    val durationFormatted = durationSec?.takeIf { it > 0 }?.let { sec ->
        val m = sec / 60
        val s = sec % 60
        "$m:${s.toString().padStart(2, '0')}"
    }

    val enrichedVideo = VideoItem(
        id = "yt_$videoId",
        youtubeVideoId = videoId,
        title = title,
        channelTitle = channelTitle,
        description = fullDescription,
        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        publishedAt = publishedAt,
        isYouTube = true,
        durationText = durationFormatted,
        viewCountText = viewCount,
        channelAvatarUrl = channelAvatar,
        channelId = channelId,
        subscriberCountText = subscriberCount
    )

    val related = relatedRenderers
        .mapNotNull { (_, obj) -> parseAnyVideoRenderer(obj) }
        .filterNot { it.youtubeVideoId == videoId }
        .distinctBy { it.id }
        .take(15)

    return enrichedVideo to related
}

fun parseChannelBrowseResponse(
    channelId: String,
    root: JsonObject,
    fallbackTitle: String = ""
): YouTubeChannelDetails {
    val headerObj = root.getAsJsonObject("header")
    val c4 = headerObj?.getAsJsonObject("c4TabbedHeaderRenderer")
    val metaRenderer = root.getAsJsonObject("metadata")?.getAsJsonObject("channelMetadataRenderer")

    val title = c4?.stringField("title")
        ?: metaRenderer?.stringField("title")
        ?: fallbackTitle.ifBlank { "YouTube Channel" }

    val avatar = c4?.getAsJsonObject("avatar")
        ?.getAsJsonArray("thumbnails")
        ?.lastOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.stringField("url")
        ?.let(::normalizeHttps)
        ?: metaRenderer?.getAsJsonObject("avatar")
            ?.getAsJsonArray("thumbnails")
            ?.lastOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.stringField("url")
            ?.let(::normalizeHttps)

    val banner = c4?.getAsJsonObject("banner")
        ?.getAsJsonArray("thumbnails")
        ?.lastOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.stringField("url")
        ?.let(::normalizeHttps)

    val subscribers = c4?.extractText("subscriberCountText")?.takeIf { it.isNotBlank() }
    val description = metaRenderer?.stringField("description").orEmpty()

    val videoNodes = mutableListOf<Pair<String, JsonObject>>()
    collectRenderersByKeys(root, setOf("gridVideoRenderer", "videoRenderer"), videoNodes)
    val videos = videoNodes
        .mapNotNull { (_, vr) ->
            parseAnyVideoRenderer(vr, defaultChannelTitle = title, defaultChannelId = channelId, defaultAvatar = avatar)
        }
        .distinctBy { it.id }
        .take(30)

    return YouTubeChannelDetails(
        channelId = channelId,
        title = title,
        avatarUrl = avatar,
        bannerUrl = banner,
        subscriberCountText = subscribers,
        description = description,
        videos = videos
    )
}

private fun collectRenderersByKeys(
    element: JsonElement?,
    targetKeys: Set<String>,
    out: MutableList<Pair<String, JsonObject>>
) {
    if (element == null || out.size >= 60) return
    when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            for ((key, child) in obj.entrySet()) {
                if (key in targetKeys && child.isJsonObject) {
                    out += key to child.asJsonObject
                } else {
                    collectRenderersByKeys(child, targetKeys, out)
                }
            }
        }
        element.isJsonArray -> {
            for (item in element.asJsonArray) {
                collectRenderersByKeys(item, targetKeys, out)
            }
        }
    }
}

private fun parseAnyVideoRenderer(
    vr: JsonObject,
    defaultChannelTitle: String = "",
    defaultChannelId: String? = null,
    defaultAvatar: String? = null
): VideoItem? {
    val videoId = vr.stringField("videoId")?.takeIf { it.isNotBlank() } ?: return null
    val title = vr.extractText("title").ifBlank { return null }
    val channel = vr.extractText("ownerText")
        .ifBlank { vr.extractText("longBylineText") }
        .ifBlank { vr.extractText("shortBylineText") }
        .ifBlank { defaultChannelTitle }
        .ifBlank { "YouTube" }

    val channelId = vr.extractBrowseId("ownerText")
        ?: vr.extractBrowseId("longBylineText")
        ?: vr.extractBrowseId("shortBylineText")
        ?: defaultChannelId

    val duration = vr.extractText("lengthText").takeIf { it.isNotBlank() }
    val views = vr.extractText("shortViewCountText")
        .ifBlank { vr.extractText("viewCountText") }
        .takeIf { it.isNotBlank() }
    val published = vr.extractText("publishedTimeText").takeIf { it.isNotBlank() }

    val snippetDesc = vr.getAsJsonArray("detailedMetadataSnippets")
        ?.firstOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.extractText("snippetText")
        .orEmpty()

    val rawThumb = vr.getAsJsonObject("thumbnail")
        ?.getAsJsonArray("thumbnails")
        ?.lastOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.stringField("url")
    val thumbnailUrl = normalizeImageUrl(rawThumb, videoId)

    val avatarUrl = vr.getAsJsonObject("channelThumbnailSupportedRenderers")
        ?.getAsJsonObject("channelThumbnailWithLinkRenderer")
        ?.getAsJsonObject("thumbnail")
        ?.getAsJsonArray("thumbnails")
        ?.lastOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?.stringField("url")
        ?.let(::normalizeHttps)
        ?: vr.getAsJsonObject("channelThumbnail")
            ?.getAsJsonArray("thumbnails")
            ?.lastOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.stringField("url")
            ?.let(::normalizeHttps)
        ?: defaultAvatar

    return VideoItem(
        id = "yt_$videoId",
        youtubeVideoId = videoId,
        title = title,
        channelTitle = channel,
        description = snippetDesc,
        thumbnailUrl = thumbnailUrl,
        publishedAt = published,
        previewVideoUrl = null,
        isYouTube = true,
        durationText = duration,
        viewCountText = views,
        channelAvatarUrl = avatarUrl,
        channelId = channelId
    )
}

private fun JsonObject.extractBrowseId(key: String): String? {
    val node = getAsJsonObject(key) ?: return null
    val runs = node.getAsJsonArray("runs") ?: return null
    for (run in runs) {
        if (run.isJsonObject) {
            val browseId = run.asJsonObject
                .getAsJsonObject("navigationEndpoint")
                ?.getAsJsonObject("browseEndpoint")
                ?.stringField("browseId")
            if (!browseId.isNullOrBlank()) return browseId
        }
    }
    return null
}

private fun normalizeHttps(raw: String): String = when {
    raw.startsWith("//") -> "https:$raw"
    raw.startsWith("http://") -> raw.replaceFirst("http://", "https://")
    else -> raw
}

private fun normalizeImageUrl(rawUrl: String?, videoId: String): String {
    val clean = rawUrl?.trim().orEmpty()
    return when {
        clean.startsWith("https://") -> clean
        clean.startsWith("http://") -> clean.replaceFirst("http://", "https://")
        clean.startsWith("//") -> "https:$clean"
        else -> "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }
}

private fun formatCount(n: Long): String = when {
    n >= 1_000_000_000L -> "${"%.1f".format(n / 1_000_000_000.0)}B"
    n >= 1_000_000L -> "${"%.1f".format(n / 1_000_000.0)}M"
    n >= 1_000L -> "${"%.1f".format(n / 1_000.0)}K"
    else -> n.toString()
}

private fun JsonObject.stringField(key: String): String? {
    val el = get(key) ?: return null
    return if (el.isJsonPrimitive) el.asString else null
}

private fun JsonObject.extractText(key: String): String {
    val node = get(key) ?: return ""
    if (!node.isJsonObject) return ""
    val obj = node.asJsonObject
    obj.stringField("simpleText")?.let { return it }
    val runs = obj.getAsJsonArray("runs") ?: return ""
    return buildString {
        for (run in runs) {
            if (run.isJsonObject) {
                run.asJsonObject.stringField("text")?.let(::append)
            }
        }
    }.trim()
}

fun extractYouTubeVideoId(url: String): String? {
    val trimmed = url.trim()
    val patterns = listOf(
        Regex("(?:youtube\\.com/watch\\?.*v=)([a-zA-Z0-9_-]{11})"),
        Regex("(?:youtu\\.be/)([a-zA-Z0-9_-]{11})"),
        Regex("(?:youtube\\.com/shorts/)([a-zA-Z0-9_-]{11})"),
        Regex("(?:youtube\\.com/embed/)([a-zA-Z0-9_-]{11})"),
        Regex("(?:youtube\\.com/live/)([a-zA-Z0-9_-]{11})")
    )
    for (pattern in patterns) {
        val match = pattern.find(trimmed)
        if (match != null && match.groupValues.size > 1) {
            return match.groupValues[1]
        }
    }
    return if (trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) trimmed else null
}
