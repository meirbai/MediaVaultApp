package com.example.mediavaultapp.di

import com.example.mediavaultapp.data.repository.AudiobookRepositoryImpl
import com.example.mediavaultapp.data.repository.AuthRepositoryImpl
import com.example.mediavaultapp.data.repository.DropboxMusicRepositoryImpl
import com.example.mediavaultapp.data.repository.PlayerRepositoryImpl
import com.example.mediavaultapp.data.repository.PlaylistRepositoryImpl
import com.example.mediavaultapp.data.repository.SettingsRepositoryImpl
import com.example.mediavaultapp.data.repository.SongRepositoryImpl
import com.example.mediavaultapp.data.repository.VaultRepositoryImpl
import com.example.mediavaultapp.data.repository.VideoRepositoryImpl
import com.example.mediavaultapp.domain.repository.AudiobookRepository
import com.example.mediavaultapp.domain.repository.AuthRepository
import com.example.mediavaultapp.domain.repository.DropboxMusicRepository
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import com.example.mediavaultapp.domain.repository.SettingsRepository
import com.example.mediavaultapp.domain.repository.SongRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.repository.VideoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    abstract fun songs(impl: SongRepositoryImpl): SongRepository

    @Binds @Singleton
    abstract fun settings(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds @Singleton
    abstract fun auth(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    abstract fun videos(impl: VideoRepositoryImpl): VideoRepository

    @Binds
    abstract fun audiobooks(impl: AudiobookRepositoryImpl): AudiobookRepository

    @Binds
    abstract fun vault(impl: VaultRepositoryImpl): VaultRepository

    @Binds
    abstract fun dropboxMusic(impl: DropboxMusicRepositoryImpl): DropboxMusicRepository

    @Binds @Singleton
    abstract fun player(impl: PlayerRepositoryImpl): PlayerRepository

    @Binds
    abstract fun playlists(impl: PlaylistRepositoryImpl): PlaylistRepository
}
