package com.example.mediavaultapp.di

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.mediavaultapp.data.local.db.VideoPlaylistDao
import androidx.room.Room
import com.example.mediavaultapp.data.local.db.CachedAudiobookDao
import com.example.mediavaultapp.data.local.db.CachedSongDao
import com.example.mediavaultapp.data.local.db.CachedVideoDao
import com.example.mediavaultapp.data.local.db.DropboxTrackDao
import com.example.mediavaultapp.data.local.db.FavoriteSongDao
import com.example.mediavaultapp.data.local.db.MediaVaultDatabase
import com.example.mediavaultapp.data.local.db.PlaylistDao
import com.example.mediavaultapp.data.local.db.SubscribedChannelDao
import com.example.mediavaultapp.data.local.db.VaultItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    fun database(accounts: AccountDatabases): MediaVaultDatabase = accounts.current().db

    internal fun open(context: Context, name: String): MediaVaultDatabase =
        Room.databaseBuilder(
            context,
            MediaVaultDatabase::class.java,
            name
        ).addMigrations(object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE video_playlists (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                db.execSQL("""CREATE TABLE video_playlist_entries (
                    playlistId TEXT NOT NULL, videoId TEXT NOT NULL, title TEXT NOT NULL, addedAt INTEGER NOT NULL,
                    PRIMARY KEY (playlistId, videoId),
                    FOREIGN KEY (playlistId) REFERENCES video_playlists(id) ON DELETE CASCADE
                )""")
            }
        }).fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides
    fun cachedSongDao(db: MediaVaultDatabase): CachedSongDao = db.cachedSongDao()

    @Provides
    fun favoriteSongDao(db: MediaVaultDatabase): FavoriteSongDao = db.favoriteSongDao()

    @Provides
    fun cachedVideoDao(db: MediaVaultDatabase): CachedVideoDao = db.cachedVideoDao()

    @Provides
    fun subscribedChannelDao(db: MediaVaultDatabase): SubscribedChannelDao = db.subscribedChannelDao()

    @Provides
    fun cachedAudiobookDao(db: MediaVaultDatabase): CachedAudiobookDao = db.cachedAudiobookDao()

    @Provides
    fun vaultItemDao(db: MediaVaultDatabase): VaultItemDao = db.vaultItemDao()

    @Provides
    fun dropboxTrackDao(db: MediaVaultDatabase): DropboxTrackDao = db.dropboxTrackDao()

    @Provides
    fun videoPlaylistDao(db: MediaVaultDatabase): VideoPlaylistDao = db.videoPlaylistDao()

    @Provides
    fun playlistDao(db: MediaVaultDatabase): PlaylistDao = db.playlistDao()
}
