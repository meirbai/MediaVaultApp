package com.example.mediavaultapp.domain.model

enum class MediaType(val label: String) {
    VIDEO("Video"),
    AUDIOBOOK("Audiobook"),
    MUSIC("Music")
}

enum class DownloadStatus(val label: String) {
    NOT_DOWNLOADED("Cloud"),
    DOWNLOADING("Downloading..."),
    DOWNLOADED("Offline"),
    FAILED("Failed")
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    TITLE_ASC("Title A-Z");

    companion object {
        fun fromName(name: String?): SortOrder =
            entries.firstOrNull { it.name == name } ?: NEWEST
    }
}

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String
)

data class MediaLoadResult<T>(
    val items: List<T>,
    val isFromCache: Boolean = false
)

data class VideoItem(
    val id: String,
    val youtubeVideoId: String?,
    val title: String,
    val channelTitle: String,
    val description: String,
    val thumbnailUrl: String?,
    val publishedAt: String?,
    val previewVideoUrl: String? = null,
    val isYouTube: Boolean = true,
    val durationText: String? = null,
    val viewCountText: String? = null,
    val channelAvatarUrl: String? = null,
    val channelId: String? = null,
    val subscriberCountText: String? = null,
    val likeCountText: String? = null
) {
    val watchUrl: String?
        get() = youtubeVideoId?.let { "https://www.youtube.com/watch?v=$it" } ?: previewVideoUrl

    val bestThumbnailUrl: String?
        get() = thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
}

data class YouTubeChannelDetails(
    val channelId: String,
    val title: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCountText: String? = null,
    val description: String = "",
    val videos: List<VideoItem> = emptyList(),
    val isSubscribed: Boolean = false
)

data class AudiobookItem(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val description: String,
    val artworkUrl: String?,
    val previewAudioUrl: String?,
    val releaseYear: Int?
)

data class VaultItem(
    val id: String,
    val title: String,
    val creator: String,
    val type: MediaType,
    val thumbnailUrl: String? = null,
    val streamUrl: String? = null,
    val youtubeVideoId: String? = null,
    val localFilePath: String? = null,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadProgress: Int = 0,
    val notes: String = "",
    val isFavorite: Boolean = false,
    val updatedAtMillis: Long = 0L
)

data class DropboxConfig(
    val accessToken: String = "",
    val folderPath: String = "",
    val sharedFolderUrl: String = ""
) {
    val isConfigured: Boolean
        get() = accessToken.isNotBlank() || sharedFolderUrl.isNotBlank()
}

data class DropboxTrack(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val streamUrl: String?,
    val localFilePath: String?,
    val dropboxPath: String?,
    val sizeBytes: Long,
    val addedAtMillis: Long
) {
    val playableSource: String?
        get() = localFilePath?.takeIf { it.isNotBlank() } ?: streamUrl
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlayableTrack(
    val id: String,
    val title: String,
    val artist: String,
    val sourceLabel: String = "Music",
    val artworkUrl: String? = null,
    val streamOrLocalUri: String? = null,
    val dropboxPath: String? = null,
    val isDropbox: Boolean = false,
    val songId: Long? = null
)

data class PlayerState(
    val currentTrack: PlayableTrack? = null,
    val queue: List<PlayableTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Long? = null,
    val errorMessage: String? = null
)

data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val trackCount: Int = 0,
    val coverUrl: String? = null,
    val createdAtMillis: Long = 0L
)

data class PlaylistWithTracks(
    val playlist: Playlist,
    val tracks: List<PlayableTrack>
)
