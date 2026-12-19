package com.example.mediavaultapp.data.remote

import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TAG = "YouTubeStreamExtractor"

data class ResolvedYouTubeStream(
    val primaryUrl: String,
    val companionAudioUrl: String? = null,
    val extension: String,
    val mimeType: String,
    val userAgent: String = YouTubeStreamExtractor.IOS_USER_AGENT
)

@Singleton
class YouTubeStreamExtractor @Inject constructor(
    private val innerTubeApi: YouTubeInnerTubeApi,
    private val okHttpClient: OkHttpClient
) {

    suspend fun extractDownloadableStream(
        videoId: String,
        audioOnly: Boolean = false
    ): Result<ResolvedYouTubeStream> = withContext(Dispatchers.IO) {
        // Primary: YouTube InnerTube IOS client (verified HTTP 200/206 direct avc1 video/mp4 + mp4a audio/mp4)
        tryIosClient(videoId, audioOnly)?.let {
            Log.d(TAG, "Resolved $videoId via IOS client (ext=${it.extension}, muxed=${it.companionAudioUrl == null})")
            return@withContext Result.success(it)
        }

        // Secondary: ANDROID_VR client
        tryAndroidVrClient(videoId, audioOnly)?.let {
            Log.d(TAG, "Resolved $videoId via ANDROID_VR client")
            return@withContext Result.success(it)
        }

        // Tertiary: Public Piped / Invidious mirrors
        for (pipedBase in PIPED_INSTANCES) {
            tryPipedInstance(pipedBase, videoId, audioOnly)?.let {
                Log.d(TAG, "Resolved $videoId via Piped ($pipedBase)")
                return@withContext Result.success(it)
            }
        }
        for (invBase in INVIDIOUS_INSTANCES) {
            tryInvidiousInstance(invBase, videoId, audioOnly)?.let {
                Log.d(TAG, "Resolved $videoId via Invidious ($invBase)")
                return@withContext Result.success(it)
            }
        }

        Result.failure(
            IllegalStateException("Could not extract downloadable stream for this video.")
        )
    }

    suspend fun fetchPlayerDetailsJson(videoId: String): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            innerTubeApi.player(
                userAgent = IOS_USER_AGENT,
                clientNameHeader = "5",
                clientVersionHeader = IOS_CLIENT_VERSION,
                body = InnerTubePlayerRequest(
                    videoId = videoId,
                    context = InnerTubeContext(client = iosClientSpec())
                )
            )
        }.getOrNull()
    }

    private suspend fun tryIosClient(videoId: String, audioOnly: Boolean): ResolvedYouTubeStream? =
        runCatching {
            val root = innerTubeApi.player(
                userAgent = IOS_USER_AGENT,
                clientNameHeader = "5",
                clientVersionHeader = IOS_CLIENT_VERSION,
                body = InnerTubePlayerRequest(
                    videoId = videoId,
                    context = InnerTubeContext(client = iosClientSpec())
                )
            )
            extractFromPlayerResponse(root, audioOnly, IOS_USER_AGENT)
        }.onFailure { err ->
            Log.w(TAG, "IOS extraction failed for $videoId: ${err.message}")
        }.getOrNull()

    private suspend fun tryAndroidVrClient(videoId: String, audioOnly: Boolean): ResolvedYouTubeStream? =
        runCatching {
            val root = innerTubeApi.player(
                userAgent = VR_USER_AGENT,
                clientNameHeader = "28",
                clientVersionHeader = VR_CLIENT_VERSION,
                body = InnerTubePlayerRequest(
                    videoId = videoId,
                    context = InnerTubeContext(
                        client = InnerTubeClient(
                            clientName = "ANDROID_VR",
                            clientVersion = VR_CLIENT_VERSION,
                            deviceModel = "Quest 3",
                            androidSdkVersion = 32,
                            osName = "Android",
                            osVersion = "12L"
                        )
                    )
                )
            )
            extractFromPlayerResponse(root, audioOnly, VR_USER_AGENT)
        }.onFailure { err ->
            Log.w(TAG, "ANDROID_VR extraction failed for $videoId: ${err.message}")
        }.getOrNull()

    private fun extractFromPlayerResponse(
        root: JsonObject,
        audioOnly: Boolean,
        userAgent: String
    ): ResolvedYouTubeStream? {
        val streamingData = root.getAsJsonObject("streamingData") ?: return null
        val adaptive = streamingData.getAsJsonArray("adaptiveFormats")
        val muxed = streamingData.getAsJsonArray("formats")

        val bestAudioUrl = pickBestMp4AudioUrl(adaptive)

        if (audioOnly) {
            if (bestAudioUrl != null) {
                return ResolvedYouTubeStream(
                    primaryUrl = bestAudioUrl,
                    companionAudioUrl = null,
                    extension = "m4a",
                    mimeType = "audio/mp4",
                    userAgent = userAgent
                )
            }
        }

        // Prefer a pre-muxed MP4 if available
        pickBestMuxedMp4Url(muxed)?.let { muxedUrl ->
            return ResolvedYouTubeStream(
                primaryUrl = muxedUrl,
                companionAudioUrl = null,
                extension = "mp4",
                mimeType = "video/mp4",
                userAgent = userAgent
            )
        }

        // Otherwise pair an H.264 MP4 video track (<= 720p, ideal 480p/360p for fast download) + MP4 AAC audio track
        val bestVideoUrl = pickBestAvcMp4VideoUrl(adaptive)
        if (bestVideoUrl != null) {
            return ResolvedYouTubeStream(
                primaryUrl = bestVideoUrl,
                companionAudioUrl = bestAudioUrl,
                extension = "mp4",
                mimeType = "video/mp4",
                userAgent = userAgent
            )
        }

        return null
    }

    private fun pickBestMuxedMp4Url(formats: JsonArray?): String? {
        if (formats == null) return null
        var bestUrl: String? = null
        var bestHeight = -1
        for (el in formats) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val mime = obj.get("mimeType")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            if (mime.contains("video/mp4", ignoreCase = true)) {
                val height = obj.get("height")?.takeIf { it.isJsonPrimitive }?.asInt ?: 360
                if (height in 1..720 && height > bestHeight) {
                    bestHeight = height
                    bestUrl = url
                }
            }
        }
        return bestUrl
    }

    private fun pickBestAvcMp4VideoUrl(formats: JsonArray?): String? {
        if (formats == null) return null
        var bestUnder480: Pair<Int, String>? = null
        var bestUnder720: Pair<Int, String>? = null
        var anyAvc: Pair<Int, String>? = null

        for (el in formats) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val mime = obj.get("mimeType")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            if (mime.contains("video/mp4", ignoreCase = true) && mime.contains("avc1", ignoreCase = true)) {
                val height = obj.get("height")?.takeIf { it.isJsonPrimitive }?.asInt ?: 360
                if (height in 240..480 && (bestUnder480 == null || height > bestUnder480.first)) {
                    bestUnder480 = height to url
                }
                if (height in 240..720 && (bestUnder720 == null || height > bestUnder720.first)) {
                    bestUnder720 = height to url
                }
                if (anyAvc == null || height < anyAvc.first) {
                    anyAvc = height to url
                }
            }
        }
        // Prefer 480p/360p for fast reliable mobile downloads, then 720p, then any avc1
        return bestUnder480?.second ?: bestUnder720?.second ?: anyAvc?.second
    }

    private fun pickBestMp4AudioUrl(formats: JsonArray?): String? {
        if (formats == null) return null
        var bestUrl: String? = null
        var bestBitrate = -1
        for (el in formats) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val mime = obj.get("mimeType")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            if (mime.startsWith("audio/mp4", ignoreCase = true)) {
                val bitrate = obj.get("bitrate")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
                if (bitrate > bestBitrate) {
                    bestBitrate = bitrate
                    bestUrl = url
                }
            }
        }
        return bestUrl
    }

    private fun tryPipedInstance(baseUrl: String, videoId: String, audioOnly: Boolean): ResolvedYouTubeStream? =
        runCatching {
            val req = Request.Builder().url("$baseUrl/streams/$videoId").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bodyStr = resp.body?.string() ?: return null
                val json = JsonParser.parseString(bodyStr).asJsonObject
                if (audioOnly) {
                    val audioArr = json.getAsJsonArray("audioStreams") ?: return null
                    for (el in audioArr) {
                        val obj = el.asJsonObject
                        val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                        val mime = obj.get("mimeType")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        if (mime.contains("mp4") || mime.contains("m4a")) {
                            return ResolvedYouTubeStream(url, null, "m4a", "audio/mp4")
                        }
                    }
                } else {
                    val videoArr = json.getAsJsonArray("videoStreams") ?: return null
                    for (el in videoArr) {
                        val obj = el.asJsonObject
                        val videoOnly = obj.get("videoOnly")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: true
                        val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                        val format = obj.get("format")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        if (!videoOnly && (format.contains("MPEG_4", ignoreCase = true) || format.isEmpty())) {
                            return ResolvedYouTubeStream(url, null, "mp4", "video/mp4")
                        }
                    }
                }
                null
            }
        }.getOrNull()

    private fun tryInvidiousInstance(baseUrl: String, videoId: String, audioOnly: Boolean): ResolvedYouTubeStream? =
        runCatching {
            val req = Request.Builder().url("$baseUrl/api/v1/videos/$videoId").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bodyStr = resp.body?.string() ?: return null
                val json = JsonParser.parseString(bodyStr).asJsonObject
                if (audioOnly) {
                    val adaptive = json.getAsJsonArray("adaptiveFormats") ?: return null
                    for (el in adaptive) {
                        val obj = el.asJsonObject
                        val type = obj.get("type")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                        if (type.startsWith("audio/mp4")) {
                            return ResolvedYouTubeStream(url, null, "m4a", "audio/mp4")
                        }
                    }
                } else {
                    val muxed = json.getAsJsonArray("formatStreams") ?: return null
                    for (el in muxed) {
                        val obj = el.asJsonObject
                        val url = obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                        return ResolvedYouTubeStream(url, null, "mp4", "video/mp4")
                    }
                }
                null
            }
        }.getOrNull()

    private fun iosClientSpec() = InnerTubeClient(
        clientName = "IOS",
        clientVersion = IOS_CLIENT_VERSION,
        deviceMake = "Apple",
        deviceModel = "iPhone16,2",
        osName = "iPhone",
        osVersion = "18.3.2.22D82"
    )

    companion object {
        const val IOS_CLIENT_VERSION = "20.10.4"
        const val IOS_USER_AGENT =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        const val VR_CLIENT_VERSION = "1.65.10"
        const val VR_USER_AGENT =
            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

        private val PIPED_INSTANCES = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de"
        )
        private val INVIDIOUS_INSTANCES = listOf(
            "https://inv.nadeko.net",
            "https://yewtu.be"
        )
    }
}
