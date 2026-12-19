package com.example.mediavaultapp.data.remote

import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.model.VideoItem
import com.google.gson.annotations.SerializedName

data class SearchResponse(
    @SerializedName("results") val results: List<TrackDto> = emptyList()
)

data class TrackDto(
    @SerializedName("trackId") val trackId: Long = 0L,
    @SerializedName("trackName") val trackName: String? = null,
    @SerializedName("artistName") val artistName: String? = null,
    @SerializedName("primaryGenreName") val primaryGenreName: String? = null,
    @SerializedName("releaseDate") val releaseDate: String? = null,
    @SerializedName("artworkUrl100") val artworkUrl100: String? = null,
    @SerializedName("previewUrl") val previewUrl: String? = null
)

fun TrackDto.toSong() = Song(
    id = trackId,
    title = trackName.orEmpty().ifBlank { "Untitled Track" },
    artist = artistName.orEmpty().ifBlank { "Unknown Artist" },
    genre = primaryGenreName.orEmpty().ifBlank { "Music" },
    releaseYear = releaseDate?.take(4)?.toIntOrNull(),
    artworkUrl = artworkUrl100?.replace("100x100bb", "300x300bb"),
    previewUrl = previewUrl
)

data class AudiobookSearchResponse(
    @SerializedName("results") val results: List<AudiobookDto> = emptyList()
)

data class AudiobookDto(
    @SerializedName("collectionId") val collectionId: Long? = null,
    @SerializedName("collectionName") val collectionName: String? = null,
    @SerializedName("artistName") val artistName: String? = null,
    @SerializedName("primaryGenreName") val primaryGenreName: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("artworkUrl100") val artworkUrl100: String? = null,
    @SerializedName("previewUrl") val previewUrl: String? = null,
    @SerializedName("releaseDate") val releaseDate: String? = null
)

fun AudiobookDto.toDomain(): AudiobookItem? {
    val id = collectionId ?: return null
    val title = collectionName?.trim().orEmpty()
    if (title.isBlank()) return null
    return AudiobookItem(
        id = "ab_$id",
        title = title,
        author = artistName?.trim().orEmpty().ifBlank { "Unknown Author" },
        genre = primaryGenreName?.trim().orEmpty().ifBlank { "Audiobook" },
        description = description?.replace(Regex("<[^>]*>"), "")?.trim().orEmpty(),
        artworkUrl = artworkUrl100?.replace("100x100bb", "300x300bb"),
        previewAudioUrl = previewUrl,
        releaseYear = releaseDate?.take(4)?.toIntOrNull()
    )
}

data class MusicVideoSearchResponse(
    @SerializedName("results") val results: List<MusicVideoDto> = emptyList()
)

data class MusicVideoDto(
    @SerializedName("trackId") val trackId: Long? = null,
    @SerializedName("trackName") val trackName: String? = null,
    @SerializedName("artistName") val artistName: String? = null,
    @SerializedName("primaryGenreName") val primaryGenreName: String? = null,
    @SerializedName("artworkUrl100") val artworkUrl100: String? = null,
    @SerializedName("previewUrl") val previewUrl: String? = null,
    @SerializedName("releaseDate") val releaseDate: String? = null
)

fun MusicVideoDto.toVideoDomain(): VideoItem? {
    val id = trackId ?: return null
    val title = trackName?.trim().orEmpty()
    if (title.isBlank()) return null
    return VideoItem(
        id = "mv_$id",
        youtubeVideoId = null,
        title = title,
        channelTitle = artistName?.trim().orEmpty().ifBlank { "Unknown Channel" },
        description = primaryGenreName?.trim().orEmpty().ifBlank { "Music Video" },
        thumbnailUrl = artworkUrl100?.replace("100x100bb", "400x400bb"),
        publishedAt = releaseDate?.take(10),
        previewVideoUrl = previewUrl,
        isYouTube = false
    )
}
