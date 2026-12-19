package com.example.mediavaultapp.data.repository

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import com.example.mediavaultapp.data.remote.YouTubeStreamExtractor
import com.example.mediavaultapp.domain.model.DropboxTrack
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.PlayerState
import com.example.mediavaultapp.domain.model.RepeatMode
import com.example.mediavaultapp.domain.repository.DropboxMusicRepository
import com.example.mediavaultapp.domain.repository.PlayerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Singleton
class PlayerRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dropboxRepository: DropboxMusicRepository,
    private val youTubeStreamExtractor: YouTubeStreamExtractor
) : PlayerRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerState())
    override val playerState: StateFlow<PlayerState> = _state.asStateFlow()

    private val mediaPlayer = MediaPlayer().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build()
        )
    }

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var prepareJob: Job? = null

    override fun playTrack(track: PlayableTrack, queue: List<PlayableTrack>) {
        val effectiveQueue = if (queue.isEmpty()) listOf(track) else queue
        val index = effectiveQueue.indexOfFirst { it.id == track.id }.let { if (it >= 0) it else 0 }
        _state.update {
            it.copy(
                currentTrack = effectiveQueue[index],
                queue = effectiveQueue,
                currentIndex = index,
                errorMessage = null
            )
        }
        startPlaybackForCurrent()
    }

    private fun startPlaybackForCurrent() {
        val track = _state.value.currentTrack ?: return
        prepareJob?.cancel()
        stopTicker()

        _state.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                positionMs = 0,
                durationMs = 0,
                errorMessage = null
            )
        }

        prepareJob = scope.launch {
            var requestHeaders: Map<String, String>? = null
            val ytVideoId = extractYtVideoId(track)

            val resolvedUri: String? = when {
                track.streamOrLocalUri?.startsWith("/") == true && File(track.streamOrLocalUri).exists() ->
                    track.streamOrLocalUri
                ytVideoId != null -> {
                    val downloadsDir = File(context.filesDir, "vault_downloads")
                    val localM4a = File(downloadsDir, "yt_${ytVideoId}.m4a")
                    val localMp4 = File(downloadsDir, "yt_${ytVideoId}.mp4")
                    when {
                        localM4a.isFile && localM4a.length() > 1024L -> localM4a.absolutePath
                        localMp4.isFile && localMp4.length() > 1024L -> localMp4.absolutePath
                        else -> {
                            val extracted = youTubeStreamExtractor
                                .extractDownloadableStream(ytVideoId, audioOnly = true)
                                .getOrNull()
                            if (extracted != null) {
                                requestHeaders = mapOf("User-Agent" to extracted.userAgent)
                                extracted.primaryUrl
                            } else {
                                null
                            }
                        }
                    }
                }
                track.isDropbox -> {
                    val dummy = DropboxTrack(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        fileName = track.title,
                        streamUrl = track.streamOrLocalUri,
                        localFilePath = track.streamOrLocalUri?.takeIf { it.startsWith("/") },
                        dropboxPath = track.dropboxPath,
                        sizeBytes = 0L,
                        addedAtMillis = 0L
                    )
                    dropboxRepository.resolvePlayableUrl(dummy).getOrNull() ?: track.streamOrLocalUri
                }
                else -> track.streamOrLocalUri
            }

            if (resolvedUri.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "No audio stream available for \"${track.title}\""
                    )
                }
                return@launch
            }

            runCatching {
                mediaPlayer.reset()
                if (resolvedUri.startsWith("/") || requestHeaders == null) {
                    mediaPlayer.setDataSource(resolvedUri)
                } else {
                    mediaPlayer.setDataSource(context, Uri.parse(resolvedUri), requestHeaders)
                }
                mediaPlayer.setOnPreparedListener { mp ->
                    val dur = mp.duration.coerceAtLeast(0)
                    applySpeedInternal(_state.value.playbackSpeed)
                    mp.start()
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            durationMs = dur,
                            positionMs = 0
                        )
                    }
                    startTicker()
                }
                mediaPlayer.setOnCompletionListener {
                    handleTrackCompleted()
                }
                mediaPlayer.setOnErrorListener { _, _, _ ->
                    stopTicker()
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = "Could not play \"${track.title}\". Check connection or sync again."
                        )
                    }
                    true
                }
                mediaPlayer.prepareAsync()
            }.onFailure {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Playback failed for \"${track.title}\""
                    )
                }
            }
        }
    }

    private fun handleTrackCompleted() {
        val current = _state.value
        when (current.repeatMode) {
            RepeatMode.ONE -> {
                seekTo(0)
                runCatching {
                    mediaPlayer.start()
                    _state.update { it.copy(isPlaying = true) }
                    startTicker()
                }
            }
            RepeatMode.ALL -> skipNextInternal(wrapAround = true)
            RepeatMode.OFF -> {
                if (current.shuffleEnabled && current.queue.size > 1) {
                    skipNextInternal(wrapAround = true)
                } else if (current.currentIndex + 1 < current.queue.size) {
                    skipNextInternal(wrapAround = false)
                } else {
                    stopTicker()
                    _state.update { it.copy(isPlaying = false, positionMs = 0) }
                }
            }
        }
    }

    override fun togglePlayPause() {
        val st = _state.value
        if (st.isBuffering || st.currentTrack == null) return
        if (st.isPlaying) {
            runCatching { mediaPlayer.pause() }
            stopTicker()
            _state.update { it.copy(isPlaying = false) }
        } else {
            val started = runCatching {
                if (st.durationMs > 0) {
                    mediaPlayer.start()
                    applySpeedInternal(st.playbackSpeed)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (started) {
                _state.update { it.copy(isPlaying = true) }
                startTicker()
            } else {
                startPlaybackForCurrent()
            }
        }
    }

    override fun seekTo(positionMs: Int) {
        val dur = _state.value.durationMs
        if (dur <= 0) return
        val clamped = positionMs.coerceIn(0, dur)
        runCatching { mediaPlayer.seekTo(clamped) }
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun seekBy(deltaMs: Int) {
        val st = _state.value
        if (st.durationMs <= 0) return
        seekTo(st.positionMs + deltaMs)
    }

    override fun skipNext() {
        skipNextInternal(wrapAround = true)
    }

    private fun skipNextInternal(wrapAround: Boolean) {
        val st = _state.value
        val q = st.queue
        if (q.isEmpty()) return

        val nextIdx = when {
            st.shuffleEnabled && q.size > 1 -> {
                var candidate = Random.nextInt(q.size)
                if (candidate == st.currentIndex) candidate = (candidate + 1) % q.size
                candidate
            }
            st.currentIndex + 1 < q.size -> st.currentIndex + 1
            wrapAround -> 0
            else -> return
        }

        _state.update {
            it.copy(
                currentIndex = nextIdx,
                currentTrack = q[nextIdx]
            )
        }
        startPlaybackForCurrent()
    }

    override fun skipPrevious() {
        val st = _state.value
        val q = st.queue
        if (q.isEmpty()) return
        // Standard Spotify/Apple Music rule: if >3 seconds into track, restart track
        if (st.positionMs > 3_500) {
            seekTo(0)
            return
        }
        val prevIdx = if (st.currentIndex - 1 >= 0) st.currentIndex - 1 else q.lastIndex
        _state.update {
            it.copy(
                currentIndex = prevIdx,
                currentTrack = q[prevIdx]
            )
        }
        startPlaybackForCurrent()
    }

    override fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    override fun cycleRepeatMode() {
        _state.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(playbackSpeed = clamped) }
        if (_state.value.isPlaying) {
            applySpeedInternal(clamped)
        }
    }

    private fun applySpeedInternal(speed: Float) {
        runCatching {
            val params: PlaybackParams = mediaPlayer.playbackParams.setSpeed(speed)
            mediaPlayer.playbackParams = params
        }
    }

    override fun addToQueue(track: PlayableTrack, playNext: Boolean) {
        _state.update { state ->
            if (state.currentTrack == null) {
                return@update state.copy(
                    currentTrack = track,
                    queue = listOf(track),
                    currentIndex = 0
                )
            }
            val mutable = state.queue.toMutableList()
            if (playNext && state.currentIndex in mutable.indices) {
                mutable.add(state.currentIndex + 1, track)
            } else {
                mutable.add(track)
            }
            state.copy(queue = mutable)
        }
        if (_state.value.queue.size == 1 && !_state.value.isPlaying && !_state.value.isBuffering) {
            startPlaybackForCurrent()
        }
    }

    override fun removeFromQueue(index: Int) {
        val st = _state.value
        if (index !in st.queue.indices) return
        if (st.queue.size == 1) {
            dismissPlayer()
            return
        }
        val newQueue = st.queue.toMutableList().apply { removeAt(index) }
        when {
            index < st.currentIndex -> {
                _state.update { it.copy(queue = newQueue, currentIndex = st.currentIndex - 1) }
            }
            index == st.currentIndex -> {
                val nextIdx = st.currentIndex.coerceAtMost(newQueue.lastIndex)
                _state.update {
                    it.copy(
                        queue = newQueue,
                        currentIndex = nextIdx,
                        currentTrack = newQueue[nextIdx]
                    )
                }
                startPlaybackForCurrent()
            }
            else -> {
                _state.update { it.copy(queue = newQueue) }
            }
        }
    }

    override fun jumpToQueueIndex(index: Int) {
        val st = _state.value
        if (index !in st.queue.indices) return
        _state.update {
            it.copy(
                currentIndex = index,
                currentTrack = st.queue[index]
            )
        }
        startPlaybackForCurrent()
    }

    override fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = null) }
            return
        }
        val totalSec = minutes * 60L
        _state.update { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var rem = totalSec
            while (rem > 0) {
                delay(1_000L)
                rem -= 1
                _state.update { it.copy(sleepTimerRemainingSec = rem) }
            }
            runCatching { if (mediaPlayer.isPlaying) mediaPlayer.pause() }
            stopTicker()
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingSec = null) }
        }
    }

    override fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    override fun dismissPlayer() {
        prepareJob?.cancel()
        stopTicker()
        sleepTimerJob?.cancel()
        runCatching {
            if (mediaPlayer.isPlaying) mediaPlayer.stop()
            mediaPlayer.reset()
        }
        _state.update { PlayerState() }
    }

    private fun startTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (true) {
                runCatching {
                    if (mediaPlayer.isPlaying) {
                        val pos = mediaPlayer.currentPosition.coerceAtLeast(0)
                        val dur = mediaPlayer.duration.coerceAtLeast(0)
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun extractYtVideoId(track: PlayableTrack): String? {
        val uri = track.streamOrLocalUri
        if (uri != null && uri.startsWith("ytmusic://")) {
            return uri.removePrefix("ytmusic://").trim().takeIf { it.isNotEmpty() }
        }
        if (track.id.startsWith("yt_") && track.id.length > 3) {
            return track.id.removePrefix("yt_").trim().takeIf { it.isNotEmpty() }
        }
        return null
    }
}
