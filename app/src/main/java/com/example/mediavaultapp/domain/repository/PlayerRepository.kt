package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.PlayerState
import kotlinx.coroutines.flow.StateFlow

interface PlayerRepository {
    val playerState: StateFlow<PlayerState>
    fun playTrack(track: PlayableTrack, queue: List<PlayableTrack> = listOf(track))
    fun togglePlayPause()
    fun seekTo(positionMs: Int)
    fun seekBy(deltaMs: Int)
    fun skipNext()
    fun skipPrevious()
    fun toggleShuffle()
    fun cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float)
    fun addToQueue(track: PlayableTrack, playNext: Boolean = false)
    fun removeFromQueue(index: Int)
    fun jumpToQueueIndex(index: Int)
    fun setSleepTimerMinutes(minutes: Int?)
    fun clearError()
    fun dismissPlayer()
}
