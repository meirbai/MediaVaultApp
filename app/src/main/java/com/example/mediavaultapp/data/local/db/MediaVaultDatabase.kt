package com.example.mediavaultapp.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedSongEntity::class,
        FavoriteSongEntity::class,
        CachedVideoEntity::class,
        SubscribedChannelEntity::class,
        CachedAudiobookEntity::class,
        VaultItemEntity::class,
        DropboxTrackEntity::class,
        PlaylistEntity::class,
        VideoPlaylistEntity::class,
        VideoPlaylistEntry::class,
        PlaylistTrackEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class MediaVaultDatabase : RoomDatabase() {
    abstract fun cachedSongDao(): CachedSongDao
    abstract fun favoriteSongDao(): FavoriteSongDao
    abstract fun cachedVideoDao(): CachedVideoDao
    abstract fun subscribedChannelDao(): SubscribedChannelDao
    abstract fun cachedAudiobookDao(): CachedAudiobookDao
    abstract fun vaultItemDao(): VaultItemDao
    abstract fun dropboxTrackDao(): DropboxTrackDao
    abstract fun videoPlaylistDao(): VideoPlaylistDao
    abstract fun playlistDao(): PlaylistDao
}
