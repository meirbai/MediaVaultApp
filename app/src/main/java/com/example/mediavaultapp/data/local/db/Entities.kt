package com.example.mediavaultapp.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_songs")
data class CachedSongEntity(
    @PrimaryKey val id: Long,
    val queryKey: String,
    val title: String,
    val artist: String,
    val genre: String,
    val releaseYear: Int?,
    val artworkUrl: String?,
    val previewUrl: String?,
    val cachedAtMillis: Long
)

@Entity(tableName = "favorite_songs")
data class FavoriteSongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val genre: String,
    val releaseYear: Int?,
    val artworkUrl: String?,
    val previewUrl: String?
)

@Entity(tableName = "cached_videos")
data class CachedVideoEntity(
    @PrimaryKey val id: String,
    val queryKey: String,
    val youtubeVideoId: String?,
    val title: String,
    val channelTitle: String,
    val description: String,
    val thumbnailUrl: String?,
    val publishedAt: String?,
    val previewVideoUrl: String?,
    val isYouTube: Boolean,
    val durationText: String?,
    val viewCountText: String?,
    val channelAvatarUrl: String?,
    val channelId: String?,
    val subscriberCountText: String?,
    val likeCountText: String?,
    val cachedAtMillis: Long
)

@Entity(tableName = "subscribed_channels")
data class SubscribedChannelEntity(
    @PrimaryKey val channelId: String,
    val title: String,
    val avatarUrl: String?,
    val subscriberCountText: String?,
    val subscribedAtMillis: Long
)

@Entity(tableName = "cached_audiobooks")
data class CachedAudiobookEntity(
    @PrimaryKey val id: String,
    val queryKey: String,
    val title: String,
    val author: String,
    val genre: String,
    val description: String,
    val artworkUrl: String?,
    val previewAudioUrl: String?,
    val releaseYear: Int?,
    val cachedAtMillis: Long
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val creator: String,
    val type: String,
    val thumbnailUrl: String?,
    val streamUrl: String?,
    val youtubeVideoId: String?,
    val localFilePath: String?,
    val downloadStatus: String,
    val downloadProgress: Int,
    val notes: String,
    val isFavorite: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "dropbox_tracks")
data class DropboxTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val streamUrl: String?,
    val localFilePath: String?,
    val dropboxPath: String?,
    val sizeBytes: Long,
    val isManualLink: Boolean,
    val addedAtMillis: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val coverUrl: String?,
    val createdAtMillis: Long
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val artworkUrl: String?,
    val streamOrLocalUri: String?,
    val dropboxPath: String?,
    val isDropbox: Boolean,
    val songId: Long?,
    val addedAtMillis: Long
)
