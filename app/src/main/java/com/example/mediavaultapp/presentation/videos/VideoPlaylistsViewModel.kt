package com.example.mediavaultapp.presentation.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.example.mediavaultapp.data.local.db.VideoPlaylistDao
import com.example.mediavaultapp.data.local.db.VideoPlaylistEntity
import com.example.mediavaultapp.data.local.db.VideoPlaylistEntry
import java.util.UUID

internal data class PlaylistVideo(val id: String, val title: String) {
    fun toEntry(playlistId: String) = VideoPlaylistEntry(playlistId, id, title, System.currentTimeMillis())
}

@HiltViewModel
internal class VideoPlaylistsViewModel @Inject constructor(
    private val videoPlaylistDao: VideoPlaylistDao
) : ViewModel() {
    private val retry = MutableStateFlow(0)
    private val _status = MutableStateFlow("loading")
    val status = _status.asStateFlow()
    fun reload() { retry.update { it + 1 } }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val playlists = retry.flatMapLatest {
        videoPlaylistDao.observe()
            .onStart { _status.value = "loading" }
            .onEach { _status.value = "ready" }
            .catch { _status.value = "error"; emit(emptyList()) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun createPlaylist(name: String, video: PlaylistVideo?) {
        if (name.isBlank()) return
        val playlist = VideoPlaylistEntity(UUID.randomUUID().toString(), name.trim())
        viewModelScope.launch {
            videoPlaylistDao.create(playlist, video?.toEntry(playlist.id))
        }
    }

    fun addToPlaylist(id: String, video: PlaylistVideo) {
        val entry = video.toEntry(id)
        viewModelScope.launch { videoPlaylistDao.add(entry) }
    }

    fun removeFromPlaylist(id: String, videoId: String) {
        viewModelScope.launch { videoPlaylistDao.remove(id, videoId) }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch { videoPlaylistDao.delete(id) }
    }
}
