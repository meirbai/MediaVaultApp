package com.example.mediavaultapp.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.PlayerState
import com.example.mediavaultapp.presentation.videos.GlobalVideoUiState

enum class ActiveMediaSlot {
    AUDIO,
    VIDEO
}

@Composable
fun UnifiedMiniPlayerBar(
    activeSlot: ActiveMediaSlot,
    audioState: PlayerState,
    videoState: GlobalVideoUiState,
    onSelectSlot: (ActiveMediaSlot) -> Unit,
    onExpandAudio: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onSkipAudioNext: () -> Unit,
    onDismissAudio: () -> Unit,
    onExpandVideo: () -> Unit,
    onToggleVideoPlayPause: () -> Unit,
    onDismissVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasAudio = audioState.currentTrack != null
    val hasVideo = videoState.hasActiveVideo
    if (!hasAudio && !hasVideo) return

    val effectiveSlot = when {
        activeSlot == ActiveMediaSlot.VIDEO && hasVideo -> ActiveMediaSlot.VIDEO
        activeSlot == ActiveMediaSlot.AUDIO && hasAudio -> ActiveMediaSlot.AUDIO
        hasVideo -> ActiveMediaSlot.VIDEO
        else -> ActiveMediaSlot.AUDIO
    }

    val bothActive = hasAudio && hasVideo

    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        shadowElevation = 3.dp,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Column {
            if (effectiveSlot == ActiveMediaSlot.VIDEO) {
                val placeholder = painterResource(R.drawable.video_img)
                val thumbUrl = videoState.video?.bestThumbnailUrl
                    ?: videoState.activeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bothActive) {
                        CompactLeftModeRail(
                            effectiveSlot = effectiveSlot,
                            onToggle = {
                                onSelectSlot(
                                    if (effectiveSlot == ActiveMediaSlot.VIDEO) ActiveMediaSlot.AUDIO
                                    else ActiveMediaSlot.VIDEO
                                )
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExpandVideo),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(78.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.Black)
                        ) {
                            AsyncImage(
                                model = thumbUrl,
                                placeholder = placeholder,
                                error = placeholder,
                                fallback = placeholder,
                                contentDescription = videoState.video?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(3.dp)
                            ) {
                                Text(
                                    text = if (videoState.useOfflinePlayer) "MP4" else "YT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = videoState.video?.title ?: "Video",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                videoState.video?.channelTitle?.takeIf { it.isNotBlank() },
                                if (videoState.useOfflinePlayer) "Offline" else "YouTube"
                            ).joinToString(" • ")
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleVideoPlayPause,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (videoState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (videoState.isPlaying) "Pause video" else "Play video"
                        )
                    }
                    IconButton(
                        onClick = onDismissVideo,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close video",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val track = audioState.currentTrack ?: return@Column
                val progress = if (audioState.durationMs > 0) {
                    (audioState.positionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bothActive) {
                        CompactLeftModeRail(
                            effectiveSlot = effectiveSlot,
                            onToggle = {
                                onSelectSlot(
                                    if (effectiveSlot == ActiveMediaSlot.VIDEO) ActiveMediaSlot.AUDIO
                                    else ActiveMediaSlot.VIDEO
                                )
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExpandAudio),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtworkTile(
                            artworkUrl = track.artworkUrl,
                            sizeDp = 44,
                            cornerDp = 10,
                            isPlaying = audioState.isPlaying
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} • ${track.sourceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onToggleAudioPlayPause, modifier = Modifier.size(38.dp)) {
                        if (audioState.isBuffering) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (audioState.isPlaying) "Pause" else "Play"
                            )
                        }
                    }
                    IconButton(onClick = onSkipAudioNext, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next track",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDismissAudio, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close audio player",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    trackColor = Color.Transparent
                )
            }
        }
    }
}

/**
 * Compact 26x44dp left-side vertical pill toggle when both Video and Audio sessions are open.
 * Keeps the mini-player bar a single sleek row with zero added height.
 */
@Composable
private fun CompactLeftModeRail(
    effectiveSlot: ActiveMediaSlot,
    onToggle: () -> Unit
) {
    val videoSelected = effectiveSlot == ActiveMediaSlot.VIDEO
    Column(
        modifier = Modifier
            .width(26.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onToggle)
            .padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (videoSelected) MaterialTheme.colorScheme.primary
                    else Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayCircleFilled,
                contentDescription = "Switch to Video",
                modifier = Modifier.size(13.dp),
                tint = if (videoSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (!videoSelected) MaterialTheme.colorScheme.primary
                    else Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = "Switch to Audio",
                modifier = Modifier.size(13.dp),
                tint = if (!videoSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
