package com.example.mediavaultapp.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedSongDao {
    @Query("SELECT * FROM cached_songs WHERE queryKey = :queryKey ORDER BY cachedAtMillis DESC")
    suspend fun getByQuery(queryKey: String): List<CachedSongEntity>

    @Query("SELECT * FROM cached_songs ORDER BY cachedAtMillis DESC LIMIT 25")
    suspend fun getRecent(): List<CachedSongEntity>

    @Query("SELECT * FROM cached_songs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CachedSongEntity?

    @Query("SELECT * FROM cached_songs ORDER BY cachedAtMillis DESC")
    fun observeAll(): Flow<List<CachedSongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedSongEntity>)

    @Query("DELETE FROM cached_songs WHERE queryKey = :queryKey")
    suspend fun deleteByQuery(queryKey: String)
}

@Dao
interface FavoriteSongDao {
    @Query("SELECT * FROM favorite_songs")
    fun observeFavorites(): Flow<List<FavoriteSongEntity>>

    @Query("SELECT * FROM favorite_songs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FavoriteSongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FavoriteSongEntity)

    @Query("DELETE FROM favorite_songs WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CachedVideoDao {
    @Query("SELECT * FROM cached_videos WHERE queryKey = :queryKey ORDER BY cachedAtMillis ASC")
    suspend fun getByQuery(queryKey: String): List<CachedVideoEntity>

    @Query("SELECT * FROM cached_videos WHERE youtubeVideoId = :youtubeVideoId LIMIT 1")
    suspend fun getByYouTubeId(youtubeVideoId: String): CachedVideoEntity?

    @Query("SELECT * FROM cached_videos ORDER BY cachedAtMillis DESC LIMIT 25")
    suspend fun getRecent(): List<CachedVideoEntity>

    @Query("SELECT * FROM cached_videos ORDER BY cachedAtMillis DESC")
    fun observeAll(): Flow<List<CachedVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedVideoEntity>)

    @Query("DELETE FROM cached_videos WHERE queryKey = :queryKey")
    suspend fun deleteByQuery(queryKey: String)
}

@Dao
interface SubscribedChannelDao {
    @Query("SELECT * FROM subscribed_channels ORDER BY subscribedAtMillis DESC")
    fun observeAll(): Flow<List<SubscribedChannelEntity>>

    @Query("SELECT * FROM subscribed_channels WHERE channelId = :channelId LIMIT 1")
    suspend fun getById(channelId: String): SubscribedChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubscribedChannelEntity)

    @Query("DELETE FROM subscribed_channels WHERE channelId = :channelId")
    suspend fun deleteById(channelId: String)
}

@Dao
interface CachedAudiobookDao {
    @Query("SELECT * FROM cached_audiobooks WHERE queryKey = :queryKey ORDER BY cachedAtMillis DESC")
    suspend fun getByQuery(queryKey: String): List<CachedAudiobookEntity>

    @Query("SELECT * FROM cached_audiobooks ORDER BY cachedAtMillis DESC LIMIT 25")
    suspend fun getRecent(): List<CachedAudiobookEntity>

    @Query("SELECT * FROM cached_audiobooks ORDER BY cachedAtMillis DESC")
    fun observeAll(): Flow<List<CachedAudiobookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedAudiobookEntity>)

    @Query("DELETE FROM cached_audiobooks WHERE queryKey = :queryKey")
    suspend fun deleteByQuery(queryKey: String)
}

@Dao
interface VaultItemDao {
    @Query("SELECT * FROM vault_items ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<VaultItemEntity?>

    @Query("SELECT * FROM vault_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VaultItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<VaultItemEntity>)

    @Query(
        "UPDATE vault_items SET title = :title, creator = :creator, notes = :notes, " +
            "isFavorite = :isFavorite, updatedAtMillis = :updatedAtMillis WHERE id = :id"
    )
    suspend fun updateMetadata(
        id: String,
        title: String,
        creator: String,
        notes: String,
        isFavorite: Boolean,
        updatedAtMillis: Long
    )

    @Query(
        "UPDATE vault_items SET downloadStatus = :status, downloadProgress = :progress, " +
            "localFilePath = :localFilePath, updatedAtMillis = :updatedAtMillis WHERE id = :id"
    )
    suspend fun updateDownloadState(
        id: String,
        status: String,
        progress: Int,
        localFilePath: String?,
        updatedAtMillis: Long
    )

    @Query("UPDATE vault_items SET downloadProgress = :progress WHERE id = :id")
    suspend fun updateDownloadProgress(id: String, progress: Int)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vault_items")
    suspend fun deleteAll()
}

@Dao
interface DropboxTrackDao {
    @Query("SELECT * FROM dropbox_tracks ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<DropboxTrackEntity>>

    @Query("SELECT * FROM dropbox_tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DropboxTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DropboxTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DropboxTrackEntity>)

    @Transaction
    suspend fun saveSync(tracks: List<DropboxTrackEntity>, replaceFolder: Boolean) {
        if (replaceFolder) deleteAllFolderSynced()
        upsertAll(tracks)
    }

    @Query("UPDATE dropbox_tracks SET streamUrl = :streamUrl WHERE id = :id")
    suspend fun updateStreamUrl(id: String, streamUrl: String)

    @Query("DELETE FROM dropbox_tracks WHERE isManualLink = 0")
    suspend fun deleteAllFolderSynced()

    @Query("DELETE FROM dropbox_tracks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMillis DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylistById(playlistId: String): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlist_tracks ORDER BY addedAtMillis ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMillis ASC")
    fun observeTracksForPlaylist(playlistId: String): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylistInfo(playlistId: String, name: String, description: String)

    @Query("UPDATE playlists SET coverUrl = :coverUrl WHERE id = :playlistId AND coverUrl IS NULL")
    suspend fun setCoverIfEmpty(playlistId: String, coverUrl: String?)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteTracksForPlaylist(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistTrack(track: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)
}
