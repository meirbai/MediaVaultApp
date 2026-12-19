package com.example.mediavaultapp.presentation.music

import kotlinx.coroutines.flow.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.db.toPlayableTrack
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.PlaylistRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.repository.VideoRepository
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MusicStudioTab(val label: String) {
    YT_MUSIC("YouTube Music"),
    PLAYLISTS("Playlists"),
}

data class YtMusicTrackItem(
    val videoId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationText: String?,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadProgress: Int = 0
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "yt_$videoId",
        title = title,
        artist = artist,
        sourceLabel = "YT Music",
        artworkUrl = artworkUrl,
        streamOrLocalUri = "ytmusic://$videoId"
    )
}

val YT_MUSIC_MOODS: List<Pair<String, String>> = listOf(
    "Trending" to "top hit songs official audio",
    "Lo-Fi" to "lofi chill beats to study relax official audio",
    "Pop" to "pop hits songs official audio",
    "Hip-Hop" to "hip hop rap hits official audio",
    "Chill" to "chill rnb indie songs official audio",
    "Rock" to "classic modern rock hits official audio",
    "Electronic" to "electronic synthwave house official audio",
    "Classical" to "classical piano essentials audio"
)

data class MusicStudioUiState(
    val activeTab: MusicStudioTab = MusicStudioTab.YT_MUSIC,
    val ytSearchQuery: String = "",
    val selectedMood: String = YT_MUSIC_MOODS.first().first,
    val ytTracks: List<YtMusicTrackItem> = emptyList(),
    val isLoadingYtMusic: Boolean = false,
    val ytMusicError: String? = null,
    val playlistsLoading: Boolean = true,
    val playlistsFailed: Boolean = false,
    val playlists: List<Playlist> = emptyList(),
    val activeTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val snackbarMessage: String? = null
)

private data class StudioLocalState(
    val activeTab: MusicStudioTab = MusicStudioTab.YT_MUSIC,
    val ytSearchQuery: String = "",
    val selectedMood: String = YT_MUSIC_MOODS.first().first,
    val rawYtVideos: List<VideoItem> = emptyList(),
    val isLoadingYtMusic: Boolean = false,
    val ytMusicError: String? = null,
    val snackbarMessage: String? = null
)

@HiltViewModel
class MusicStudioViewModel @Inject constructor(
    private val videoRepository: VideoRepository,
    vaultRepository: VaultRepository,
    private val playerRepository: PlayerRepository,
    private val playlistRepository: PlaylistRepository,
    private val downloadVaultItem: DownloadVaultItemUseCase
) : ViewModel() {

    private val _local = MutableStateFlow(StudioLocalState())
    private var searchJob: Job? = null
    private var lastSubmittedYtQuery: String = YT_MUSIC_MOODS.first().second

    private val reload = MutableStateFlow(0)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val collections = reload.flatMapLatest {
        playlistRepository.observePlaylists()
            .map { Result.success(it) }
            .catch { emit(Result.failure(it)) }
    }

    val uiState: StateFlow<MusicStudioUiState> = combine(
        _local,
        collections,
        combine(vaultRepository.observeItems(), playerRepository.playerState) { v, p -> v to p }
    ) { local, playlists, (vaultItems, player) ->
        val vaultByYtId = vaultItems.associateBy { item ->
            item.youtubeVideoId ?: item.id.removePrefix("yt_")
        }
        val mappedYtTracks = local.rawYtVideos.mapNotNull { video ->
            val vid = video.youtubeVideoId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val vaultMatch = vaultByYtId[vid]
            YtMusicTrackItem(
                videoId = vid,
                title = cleanMusicTitle(video.title),
                artist = cleanMusicArtist(video.channelTitle),
                artworkUrl = video.bestThumbnailUrl,
                durationText = video.durationText,
                downloadStatus = vaultMatch?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED,
                downloadProgress = vaultMatch?.downloadProgress ?: 0
            )
        }

        MusicStudioUiState(
            activeTab = local.activeTab,
            ytSearchQuery = local.ytSearchQuery,
            selectedMood = local.selectedMood,
            ytTracks = mappedYtTracks,
            isLoadingYtMusic = local.isLoadingYtMusic,
            ytMusicError = local.ytMusicError,
            playlistsLoading = false,
            playlistsFailed = playlists.isFailure,
            playlists = playlists.getOrNull().orEmpty(),
            activeTrackId = player.currentTrack?.id,
            isPlaying = player.isPlaying,
            isBuffering = player.isBuffering,
            snackbarMessage = local.snackbarMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicStudioUiState())

    init {
        fetchYtMusic(lastSubmittedYtQuery)
    }

    fun onSelectTab(tab: MusicStudioTab) {
        if (tab == MusicStudioTab.PLAYLISTS && uiState.value.playlistsFailed) reload.update { it + 1 }
        _local.update { it.copy(activeTab = tab) }
    }

    fun onYtQueryChange(query: String) {
        _local.update { it.copy(ytSearchQuery = query) }
    }

    fun onYtSearchSubmit() {
        val raw = _local.value.ytSearchQuery.trim()
        if (raw.isEmpty()) {
            val moodPair = YT_MUSIC_MOODS.first()
            _local.update { it.copy(selectedMood = moodPair.first) }
            lastSubmittedYtQuery = moodPair.second
            fetchYtMusic(lastSubmittedYtQuery)
            return
        }
        val queryWithAudioHint = if (raw.contains("audio", ignoreCase = true) ||
            raw.contains("song", ignoreCase = true) ||
            raw.contains("mix", ignoreCase = true)
        ) raw else "$raw official audio"
        _local.update { it.copy(selectedMood = "") }
        lastSubmittedYtQuery = queryWithAudioHint
        fetchYtMusic(lastSubmittedYtQuery)
    }

    fun onSelectMood(moodLabel: String) {
        val query = YT_MUSIC_MOODS.firstOrNull { it.first == moodLabel }?.second ?: "$moodLabel official audio"
        _local.update { it.copy(selectedMood = moodLabel, ytSearchQuery = "") }
        lastSubmittedYtQuery = query
        fetchYtMusic(lastSubmittedYtQuery)
    }

    fun onRetryYtMusic() {
        fetchYtMusic(lastSubmittedYtQuery)
    }

    private fun fetchYtMusic(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _local.update { it.copy(isLoadingYtMusic = true, ytMusicError = null) }
            try {
                val result = videoRepository.searchVideos(query)
                _local.update {
                    it.copy(
                        isLoadingYtMusic = false,
                        rawYtVideos = result.items,
                        ytMusicError = if (result.items.isEmpty()) "No songs found. Try another search." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _local.update {
                    it.copy(
                        isLoadingYtMusic = false,
                        ytMusicError = "Could not reach YouTube Music. Check your internet connection."
                    )
                }
            }
        }
    }

    fun onPlayYtMusicTrack(track: YtMusicTrackItem) {
        val queue = uiState.value.ytTracks.map { it.toPlayableTrack() }
        playerRepository.playTrack(track.toPlayableTrack(), queue)
    }

    fun onPlayAllYtMusic(shuffle: Boolean) {
        val list = uiState.value.ytTracks.map { it.toPlayableTrack() }
        if (list.isEmpty()) return
        val ordered = if (shuffle) list.shuffled() else list
        if (shuffle != playerRepository.playerState.value.shuffleEnabled) {
            playerRepository.toggleShuffle()
        }
        playerRepository.playTrack(ordered.first(), ordered)
    }

    fun onDownloadYtMusicTrack(track: YtMusicTrackItem) {
        if (track.downloadStatus == DownloadStatus.DOWNLOADING) return
        viewModelScope.launch {
            val vaultItem = VaultItem(
                id = "yt_${track.videoId}",
                title = track.title,
                creator = track.artist,
                type = MediaType.MUSIC,
                thumbnailUrl = track.artworkUrl,
                youtubeVideoId = track.videoId,
                notes = "Downloaded from YT Music"
            )
            downloadVaultItem(vaultItem, audioOnly = true)
                .onSuccess {
                    _local.update {
                        it.copy(snackbarMessage = "Downloading \"${track.title}\" (.m4a) to Vault...")
                    }
                }
                .onFailure { err ->
                    _local.update {
                        it.copy(snackbarMessage = err.localizedMessage ?: "Download failed")
                    }
                }
        }
    }

    fun onQueueTrack(track: PlayableTrack, playNext: Boolean) {
        playerRepository.addToQueue(track, playNext = playNext)
        val msg = if (playNext) "Playing \"${track.title}\" next" else "Added \"${track.title}\" to queue"
        _local.update { it.copy(snackbarMessage = msg) }
    }

    fun onCreatePlaylist(name: String, description: String, initialTrack: PlayableTrack? = null) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name, description)
                .onSuccess { created ->
                    if (initialTrack != null) {
                        playlistRepository.addTrackToPlaylist(created.id, initialTrack)
                        _local.update { it.copy(snackbarMessage = "Created \"${created.name}\" & added song") }
                    } else {
                        _local.update { it.copy(snackbarMessage = "Created playlist \"${created.name}\"") }
                    }
                }
                .onFailure { err ->
                    _local.update { it.copy(snackbarMessage = err.localizedMessage ?: "Failed to create playlist") }
                }
        }
    }

    fun onAddTrackToPlaylist(playlist: Playlist, track: PlayableTrack) {
        viewModelScope.launch {
            playlistRepository.addTrackToPlaylist(playlist.id, track)
                .onSuccess {
                    _local.update { it.copy(snackbarMessage = "Added \"${track.title}\" to ${playlist.name}") }
                }
        }
    }

    fun onDeletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlist.id)
                .onSuccess {
                    _local.update { it.copy(snackbarMessage = "Deleted playlist \"${playlist.name}\"") }
                }
        }
    }

    fun onClearSnackbar() {
        _local.update { it.copy(snackbarMessage = null) }
    }

    private fun cleanMusicArtist(rawChannel: String): String =
        rawChannel
            .removeSuffix(" - Topic")
            .removeSuffix("VEVO")
            .trim()
            .ifBlank { "YT Music" }

    private fun cleanMusicTitle(rawTitle: String): String =
        rawTitle
            .replace(Regex("\\s*\\((Official Audio|Official Lyric Video|Official Music Video|Audio|Lyrics)\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\[(Official Audio|Official Video|Lyrics|HD|4K)]", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { rawTitle }
}
