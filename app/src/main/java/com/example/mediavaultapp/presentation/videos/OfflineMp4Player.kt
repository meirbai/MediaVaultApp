package com.example.mediavaultapp.presentation.videos

import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.mediavaultapp.presentation.components.MediaSeekBar
import kotlinx.coroutines.delay

@Stable
class OfflineVideoController {
    internal var videoView: VideoView? = null
    internal var loadedPath: String? = null
    internal var isPrepared: Boolean = false
    internal var wantToPlay: Boolean = true

    var isPlaying by mutableStateOf(false)
        internal set
    var positionMs by mutableIntStateOf(0)
        internal set
    var durationMs by mutableIntStateOf(0)
        internal set

    fun play() {
        wantToPlay = true
        val vv = videoView ?: return
        runCatching {
            if (isPrepared) {
                if (durationMs > 0 && positionMs >= durationMs - 200) {
                    vv.seekTo(0)
                    positionMs = 0
                }
                vv.start()
            }
            isPlaying = true
        }
    }

    fun pause() {
        wantToPlay = false
        val vv = videoView
        runCatching {
            if (vv != null && vv.isPlaying) {
                positionMs = vv.currentPosition.coerceAtLeast(0)
                vv.pause()
            }
        }
        isPlaying = false
    }

    fun togglePlayPause() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(ms: Int) {
        val vv = videoView ?: return
        val clamped = ms.coerceIn(0, durationMs.coerceAtLeast(0))
        runCatching {
            vv.seekTo(clamped)
            positionMs = clamped
        }
    }

    fun seekBy(deltaMs: Int) {
        seekTo(positionMs + deltaMs)
    }

    fun stopAndRelease() {
        runCatching {
            videoView?.stopPlayback()
        }
        videoView = null
        loadedPath = null
        isPrepared = false
        wantToPlay = true
        isPlaying = false
        positionMs = 0
        durationMs = 0
    }
}

@Composable
fun OfflineMp4VideoPlayer(
    filePath: String,
    controller: OfflineVideoController = remember { OfflineVideoController() },
    isFullscreen: Boolean = false,
    showOverlayControls: Boolean = true,
    onToggleFullscreen: (() -> Unit)? = null,
    onCompletion: () -> Unit = {},
    onPlayingStateChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(controller.isPlaying) {
        onPlayingStateChange(controller.isPlaying)
        while (controller.isPlaying) {
            runCatching {
                val vv = controller.videoView
                if (vv != null) {
                    if (!isDragging) {
                        controller.positionMs = vv.currentPosition.coerceAtLeast(0)
                    }
                    if (vv.duration > 0) {
                        controller.durationMs = vv.duration
                    }
                }
            }
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, controller.isPlaying) {
        if (controlsVisible && controller.isPlaying && !isDragging) {
            delay(3_000L)
            controlsVisible = false
        }
    }

    val liveFraction = if (controller.durationMs > 0) {
        (controller.positionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val sliderVal = if (isDragging) dragFraction else liveFraction

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = showOverlayControls
            ) { controlsVisible = !controlsVisible },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val existing = controller.videoView
                if (existing != null && controller.loadedPath == filePath) {
                    (existing.parent as? android.view.ViewGroup)?.removeView(existing)
                    controller.isPrepared = false
                    existing
                } else {
                    VideoView(ctx).apply {
                        controller.videoView = this
                        controller.loadedPath = filePath
                        controller.isPrepared = false
                        controller.wantToPlay = true
                        setVideoPath(filePath)
                        setOnPreparedListener { mp ->
                            controller.isPrepared = true
                            controller.durationMs = mp.duration.coerceAtLeast(0)
                            if (controller.positionMs > 0) {
                                seekTo(controller.positionMs)
                            }
                            if (controller.wantToPlay) {
                                start()
                                controller.isPlaying = true
                            } else {
                                pause()
                                controller.isPlaying = false
                            }
                        }
                        setOnCompletionListener {
                            controller.wantToPlay = false
                            controller.isPlaying = false
                            onCompletion()
                            controller.positionMs = controller.durationMs
                            controlsVisible = true
                        }
                        setOnErrorListener { _, _, _ ->
                            controller.isPrepared = false
                            controller.wantToPlay = false
                            controller.isPlaying = false
                            true
                        }
                    }
                }
            },
            update = { vv ->
                if (controller.loadedPath != filePath) {
                    controller.loadedPath = filePath
                    controller.isPrepared = false
                    controller.wantToPlay = true
                    controller.positionMs = 0
                    controller.durationMs = 0
                    vv.setVideoPath(filePath)
                }
            }
        )

        if (showOverlayControls) {
            AnimatedVisibility(
                visible = controlsVisible || !controller.isPlaying,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                ) {
                    // Center transport controls (-10s, Play/Pause, +10s)
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { controller.seekBy(-10_000) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Surface(
                            onClick = { controller.togglePlayPause() },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.60f),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (controller.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { controller.seekBy(10_000) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    // Bottom seekbar + timestamp + fullscreen button
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val displayPos = if (isDragging) {
                                (dragFraction * controller.durationMs).toInt()
                            } else {
                                controller.positionMs
                            }
                            Text(
                                text = "${formatVideoClock(displayPos)} / ${formatVideoClock(controller.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            if (onToggleFullscreen != null) {
                                IconButton(
                                    onClick = onToggleFullscreen,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        MediaSeekBar(
                            progress = sliderVal,
                            onProgressChanged = { frac ->
                                isDragging = true
                                dragFraction = frac
                            },
                            onProgressChangeFinished = { finalFrac ->
                                if (controller.durationMs > 0) {
                                    controller.seekTo((finalFrac * controller.durationMs).toInt())
                                }
                                isDragging = false
                            },
                            activeTrackColor = Color(0xFFFF0033),
                            inactiveTrackColor = Color.White.copy(alpha = 0.30f),
                            thumbColor = Color(0xFFFF0033),
                            trackHeight = 3.dp,
                            activeTrackHeight = 5.dp,
                            thumbRadius = 5.5.dp,
                            activeThumbRadius = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun formatVideoClock(ms: Int): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}
