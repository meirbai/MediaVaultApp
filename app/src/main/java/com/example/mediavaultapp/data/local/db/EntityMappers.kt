package com.example.mediavaultapp.data.local.db

import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.DropboxTrack
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.model.YouTubeChannelDetails

fun CachedSongEntity.toDomain() = Song(
    id = id,
    title = title,
    artist = artist,
    genre = genre,
    releaseYear = releaseYear,
    artworkUrl = artworkUrl,
    previewUrl = previewUrl
)

fun Song.toCachedEntity(queryKey: String, now: Long) = CachedSongEntity(
    id = id,
    queryKey = queryKey,
    title = title,
    artist = artist,
    genre = genre,
    releaseYear = releaseYear,
    artworkUrl = artworkUrl,
    previewUrl = previewUrl,
    cachedAtMillis = now
)

fun FavoriteSongEntity.toDomain() = Song(
    id = id,
    title = title,
    artist = artist,
    genre = genre,
    releaseYear = releaseYear,
    artworkUrl = artworkUrl,
    previewUrl = previewUrl
)

fun Song.toFavoriteEntity() = FavoriteSongEntity(
    id = id,
    title = title,
    artist = artist,
    genre = genre,
    releaseYear = releaseYear,
    artworkUrl = artworkUrl,
    previewUrl = previewUrl
)

fun CachedVideoEntity.toDomain() = VideoItem(
    id = id,
    youtubeVideoId = youtubeVideoId,
    title = title,
    channelTitle = channelTitle,
    description = description,
    thumbnailUrl = thumbnailUrl,
    publishedAt = publishedAt,
    previewVideoUrl = previewVideoUrl,
    isYouTube = isYouTube,
    durationText = durationText,
    viewCountText = viewCountText,
    channelAvatarUrl = channelAvatarUrl,
    channelId = channelId,
    subscriberCountText = subscriberCountText,
    likeCountText = likeCountText
)

fun VideoItem.toCachedEntity(queryKey: String, now: Long) = CachedVideoEntity(
    id = id,
    queryKey = queryKey,
    youtubeVideoId = youtubeVideoId,
    title = title,
    channelTitle = channelTitle,
    description = description,
    thumbnailUrl = thumbnailUrl,
    publishedAt = publishedAt,
    previewVideoUrl = previewVideoUrl,
    isYouTube = isYouTube,
    durationText = durationText,
    viewCountText = viewCountText,
    channelAvatarUrl = channelAvatarUrl,
    channelId = channelId,
    subscriberCountText = subscriberCountText,
    likeCountText = likeCountText,
    cachedAtMillis = now
)

fun SubscribedChannelEntity.toDomain() = YouTubeChannelDetails(
    channelId = channelId,
    title = title,
    avatarUrl = avatarUrl,
    subscriberCountText = subscriberCountText,
    isSubscribed = true
)

fun CachedAudiobookEntity.toDomain() = AudiobookItem(
    id = id,
    title = title,
    author = author,
    genre = genre,
    description = description,
    artworkUrl = artworkUrl,
    previewAudioUrl = previewAudioUrl,
    releaseYear = releaseYear
)

fun AudiobookItem.toCachedEntity(queryKey: String, now: Long) = CachedAudiobookEntity(
    id = id,
    queryKey = queryKey,
    title = title,
    author = author,
    genre = genre,
    description = description,
    artworkUrl = artworkUrl,
    previewAudioUrl = previewAudioUrl,
    releaseYear = releaseYear,
    cachedAtMillis = now
)

private val audioExtensions = setOf("m4a", "mp3", "aac", "flac", "ogg", "wav", "opus")

fun VaultItemEntity.toDomain() = VaultItem(
    id = id,
    title = title,
    creator = creator,
    // Earlier downloads retained the source video's type even when only audio was saved.
    type = if (type == MediaType.VIDEO.name &&
        localFilePath?.substringAfterLast('.')?.lowercase() in audioExtensions
    ) MediaType.MUSIC else MediaType.entries.firstOrNull { it.name == type } ?: MediaType.VIDEO,
    thumbnailUrl = thumbnailUrl,
    streamUrl = streamUrl,
    youtubeVideoId = youtubeVideoId,
    localFilePath = localFilePath,
    downloadStatus = DownloadStatus.entries.firstOrNull { it.name == downloadStatus }
        ?: DownloadStatus.NOT_DOWNLOADED,
    downloadProgress = downloadProgress,
    notes = notes,
    isFavorite = isFavorite,
    updatedAtMillis = updatedAtMillis
)

fun VaultItem.toEntity() = VaultItemEntity(
    id = id,
    title = title,
    creator = creator,
    type = type.name,
    thumbnailUrl = thumbnailUrl,
    streamUrl = streamUrl,
    youtubeVideoId = youtubeVideoId,
    localFilePath = localFilePath,
    downloadStatus = downloadStatus.name,
    downloadProgress = downloadProgress,
    notes = notes,
    isFavorite = isFavorite,
    updatedAtMillis = updatedAtMillis
)

fun DropboxTrackEntity.toDomain() = DropboxTrack(
    id = id,
    title = title,
    artist = artist,
    fileName = fileName,
    streamUrl = streamUrl,
    localFilePath = localFilePath,
    dropboxPath = dropboxPath,
    sizeBytes = sizeBytes,
    addedAtMillis = addedAtMillis
)

fun DropboxTrack.toPlayableTrack() = PlayableTrack(
    id = id,
    title = title,
    artist = artist,
    sourceLabel = "Dropbox Cloud",
    artworkUrl = null,
    streamOrLocalUri = playableSource,
    dropboxPath = dropboxPath,
    isDropbox = true,
    songId = null
)

fun Song.toPlayableTrack() = PlayableTrack(
    id = "song_$id",
    title = title,
    artist = artist,
    sourceLabel = genre,
    artworkUrl = artworkUrl,
    streamOrLocalUri = previewUrl,
    dropboxPath = null,
    isDropbox = false,
    songId = id
)

fun PlaylistEntity.toDomain(trackCount: Int, fallbackCover: String? = null) = Playlist(
    id = id,
    name = name,
    description = description,
    trackCount = trackCount,
    coverUrl = coverUrl ?: fallbackCover,
    createdAtMillis = createdAtMillis
)

fun PlaylistTrackEntity.toDomain() = PlayableTrack(
    id = trackId,
    title = title,
    artist = artist,
    sourceLabel = sourceLabel,
    artworkUrl = artworkUrl,
    streamOrLocalUri = streamOrLocalUri,
    dropboxPath = dropboxPath,
    isDropbox = isDropbox,
    songId = songId
)

fun PlayableTrack.toPlaylistTrackEntity(playlistId: String, now: Long) = PlaylistTrackEntity(
    playlistId = playlistId,
    trackId = id,
    title = title,
    artist = artist,
    sourceLabel = sourceLabel,
    artworkUrl = artworkUrl,
    streamOrLocalUri = streamOrLocalUri,
    dropboxPath = dropboxPath,
    isDropbox = isDropbox,
    songId = songId,
    addedAtMillis = now
)
