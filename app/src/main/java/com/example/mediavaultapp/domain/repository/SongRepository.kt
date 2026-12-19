package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.Song
import kotlinx.coroutines.flow.Flow

const val DEFAULT_SONG_QUERY = "beatles"
//R4 interface
interface SongRepository {
    suspend fun getItems(query: String = DEFAULT_SONG_QUERY): List<Song>
    suspend fun getSong(id: Long): Song?
    fun observeFavorites(): Flow<List<Song>>
    fun toggleFavorite(song: Song)
}
