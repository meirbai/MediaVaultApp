package com.example.mediavaultapp.data.local.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "video_playlists")
data class VideoPlaylistEntity(@PrimaryKey val id: String, val name: String)

@Entity(
    tableName = "video_playlist_entries",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [ForeignKey(
        entity = VideoPlaylistEntity::class, parentColumns = ["id"],
        childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE
    )]
)
data class VideoPlaylistEntry(val playlistId: String, val videoId: String, val title: String, val addedAt: Long)

data class VideoPlaylist(
    @Embedded val playlist: VideoPlaylistEntity,
    @Relation(parentColumn = "id", entityColumn = "playlistId")
    val entries: List<VideoPlaylistEntry>
) {
    val orderedEntries get() = entries.sortedWith(compareBy({ it.addedAt }, { it.videoId }))
}

@Dao
interface VideoPlaylistDao {
    @Transaction
    @Query("SELECT * FROM video_playlists ORDER BY name COLLATE NOCASE, id")
    fun observe(): Flow<List<VideoPlaylist>>

    @Insert
    suspend fun insert(playlist: VideoPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(entry: VideoPlaylistEntry)

    @Transaction
    suspend fun create(playlist: VideoPlaylistEntity, firstEntry: VideoPlaylistEntry?) {
        insert(playlist)
        if (firstEntry != null) add(firstEntry)
    }

    @Query("DELETE FROM video_playlist_entries WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun remove(playlistId: String, videoId: String)

    @Query("DELETE FROM video_playlists WHERE id = :id")
    suspend fun delete(id: String)
}
