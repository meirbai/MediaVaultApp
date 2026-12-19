package com.example.mediavaultapp.data.remote

import com.google.gson.annotations.SerializedName
import java.net.URLDecoder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface DropboxApi {
    @POST("2/files/list_folder")
    suspend fun listFolder(
        @Header("Authorization") bearerToken: String,
        @Body body: DropboxListFolderRequest
    ): DropboxListFolderResponse

    @POST("2/files/list_folder/continue")
    suspend fun listFolderContinue(
        @Header("Authorization") bearerToken: String,
        @Body body: DropboxContinueRequest
    ): DropboxListFolderResponse

    @POST("2/files/get_temporary_link")
    suspend fun getTemporaryLink(
        @Header("Authorization") bearerToken: String,
        @Body body: DropboxTempLinkRequest
    ): DropboxTempLinkResponse
}

data class DropboxSharedLinkParam(
    @SerializedName("url") val url: String
)

data class DropboxListFolderRequest(
    @SerializedName("path") val path: String,
    @SerializedName("recursive") val recursive: Boolean = false,
    @SerializedName("shared_link") val sharedLink: DropboxSharedLinkParam? = null
)

data class DropboxContinueRequest(
    @SerializedName("cursor") val cursor: String
)

data class DropboxListFolderResponse(
    @SerializedName("entries") val entries: List<DropboxEntryDto> = emptyList(),
    @SerializedName("cursor") val cursor: String? = null,
    @SerializedName("has_more") val hasMore: Boolean = false
)

data class DropboxEntryDto(
    @SerializedName(".tag") val tag: String? = null,
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("path_lower") val pathLower: String? = null,
    @SerializedName("path_display") val pathDisplay: String? = null,
    @SerializedName("size") val size: Long? = null
)

data class DropboxTempLinkRequest(
    @SerializedName("path") val path: String
)

data class DropboxTempLinkResponse(
    @SerializedName("link") val link: String? = null
)

private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "aac", "flac")

fun isAudioFileName(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in AUDIO_EXTENSIONS && !name.startsWith("._") && !name.startsWith(".")
}

fun parseArtistAndTitle(fileName: String): Pair<String, String> {
    val withoutExt = fileName.substringBeforeLast('.').replace('_', ' ').trim()
    val dashParts = withoutExt.split(" - ", " – ", " — ", limit = 2)
    return if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
        dashParts[0].trim() to dashParts[1].trim()
    } else {
        "Dropbox Cloud" to withoutExt.ifBlank { fileName }
    }
}

fun toDropboxBinaryDownloadUrl(rawUrl: String): String {
    val text = rawUrl.trim()
    val candidate = if ("://" in text) text else "https://$text"
    val url = candidate.toHttpUrlOrNull()
        ?: throw IllegalArgumentException("Enter a Dropbox file or folder share link.")
    val host = url.host
    require(host == "dropbox.com" || host == "www.dropbox.com" ||
        host == "dropboxusercontent.com" || host.endsWith(".dropboxusercontent.com")) {
        "Enter a Dropbox file or folder share link."
    }
    if (host.endsWith("dropboxusercontent.com") && !url.encodedPath.startsWith("/scl/")) {
        return url.toString()
    }
    return url.newBuilder()
        .scheme("https")
        .host("www.dropbox.com")
        .fragment(null)
        .removeAllQueryParameters("raw")
        .setQueryParameter("dl", "1")
        .build().toString()
}

fun toDropboxFolderZipUrl(sharedFolderUrl: String): String = toDropboxBinaryDownloadUrl(sharedFolderUrl)

fun toDropboxDirectFileUrl(sharedUrl: String): String =
    toDropboxBinaryDownloadUrl(sharedUrl).replace("https://www.dropbox.com/", "https://dl.dropboxusercontent.com/")

fun parseContentDispositionFileName(contentDisposition: String?): String? {
    if (contentDisposition.isNullOrBlank()) return null
    val utf8Match = Regex("filename\\*=UTF-8''([^;\\s]+)", RegexOption.IGNORE_CASE)
        .find(contentDisposition)?.groupValues?.getOrNull(1)
    if (!utf8Match.isNullOrBlank()) {
        return runCatching { URLDecoder.decode(utf8Match.trim('"', '\''), "UTF-8") }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }
    val quotedMatch = Regex("filename=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        .find(contentDisposition)?.groupValues?.getOrNull(1)
    if (!quotedMatch.isNullOrBlank()) {
        return runCatching { URLDecoder.decode(quotedMatch, "UTF-8") }
            .getOrDefault(quotedMatch).takeIf { it.isNotBlank() }
    }
    val bareMatch = Regex("filename=([^;\\s]+)", RegexOption.IGNORE_CASE)
        .find(contentDisposition)?.groupValues?.getOrNull(1)
    if (!bareMatch.isNullOrBlank()) {
        val clean = bareMatch.trim('"', '\'')
        return runCatching { URLDecoder.decode(clean, "UTF-8") }
            .getOrDefault(clean).takeIf { it.isNotBlank() }
    }
    return null
}

fun extractFileNameFromDropboxUrl(url: String): String {
    val pathPart = url.substringBefore('?').trimEnd('/')
    val rawSegment = pathPart.substringAfterLast('/')
    val decoded = runCatching { URLDecoder.decode(rawSegment, "UTF-8") }
        .getOrDefault(rawSegment)
    return if (decoded.isBlank() || decoded == "h") "Dropbox Track.mp3" else decoded
}
