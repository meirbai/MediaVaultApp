@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.player

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.RepeatMode
import com.example.mediavaultapp.presentation.components.MediaSeekBar
import com.example.mediavaultapp.presentation.theme.Spacing

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val SLEEP_OPTIONS = listOf(null to "Off", 5 to "5 min", 15 to "15 min", 30 to "30 min", 60 to "60 min")

@Composable
fun FullScreenAudioPlayerOverlay(
    uiState: AudioPlayerUiState,
    hasActiveVideoSession: Boolean = false,
    onSwitchToVideoPlayer: () -> Unit = {},
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onSeekBy: (Int) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onAddCurrentToPlaylist: (Playlist) -> Unit,
    onCreatePlaylistWithCurrent: (String) -> Unit,
    onDownloadCurrent: () -> Unit
) {
    AnimatedVisibility(
        visible = uiState.isFullPlayerOpen && uiState.player.currentTrack != null,
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it })
    ) {
        val player = uiState.player
        val track = player.currentTrack ?: return@AnimatedVisibility

        BackHandler(onBack = onCollapse)
        var showQueueSheet by rememberSaveable { mutableStateOf(false) }
        var showPlaylistSheet by rememberSaveable { mutableStateOf(false) }
        var showSpeedDialog by rememberSaveable { mutableStateOf(false) }
        var showSleepDialog by rememberSaveable { mutableStateOf(false) }

        var isDragging by remember { mutableStateOf(false) }
        var dragFraction by remember { mutableFloatStateOf(0f) }

        val liveFraction = if (player.durationMs > 0) {
            (player.positionMs.toFloat() / player.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val effectiveFraction = if (isDragging) dragFraction else liveFraction

        val artScale by animateFloatAsState(
            targetValue = if (player.isPlaying) 1.0f else 0.88f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "artwork_scale"
        )

        if (showQueueSheet) {
            QueueBottomSheet(
                queue = player.queue,
                currentIndex = player.currentIndex,
                onSelectTrack = { idx -> onJumpToQueueIndex(idx) },
                onRemoveTrack = { idx -> onRemoveFromQueue(idx) },
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showPlaylistSheet) {
            AddToPlaylistBottomSheet(
                track = track,
                playlists = uiState.playlists,
                onSelectPlaylist = { pl ->
                    onAddCurrentToPlaylist(pl)
                    showPlaylistSheet = false
                },
                onCreateNewPlaylist = { name ->
                    onCreatePlaylistWithCurrent(name)
                    showPlaylistSheet = false
                },
                onDismiss = { showPlaylistSheet = false }
            )
        }

        if (showSpeedDialog) {
            AlertDialog(
                onDismissRequest = { showSpeedDialog = false },
                title = { Text("Playback Speed") },
                text = {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SPEED_OPTIONS.forEach { spd ->
                            FilterChip(
                                selected = player.playbackSpeed == spd,
                                onClick = {
                                    onSetSpeed(spd)
                                    showSpeedDialog = false
                                },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSpeedDialog = false }) { Text("Done") }
                }
            )
        }

        if (showSleepDialog) {
            AlertDialog(
                onDismissRequest = { showSleepDialog = false },
                title = { Text("Sleep Timer") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SLEEP_OPTIONS.forEach { (mins, label) ->
                            TextButton(
                                onClick = {
                                    onSetSleepTimer(mins)
                                    showSleepDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(label, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSleepDialog = false }) { Text("Close") }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF281852),
                            Color(0xFF121728),
                            Color(0xFF090C15)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PLAYING FROM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                        Text(
                            text = track.sourceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasActiveVideoSession) {
                            Surface(
                                onClick = onSwitchToVideoPlayer,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircleFilled,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Video",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showQueueSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = "Open queue",
                                tint = Color.White
                            )
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))

                // Animated Album Artwork
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    shadowElevation = 22.dp,
                    modifier = Modifier
                        .size(280.dp)
                        .scale(artScale)
                ) {
                    if (!track.artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF6D28D9),
                                            Color(0xFF2563EB),
                                            Color(0xFF0EA5E9)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (player.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(96.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(32.dp))

                // Title, Artist & Quick Add-to-Playlist Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showPlaylistSheet = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Spotify-style thin rounded scrub bar with circular dot thumb
                MediaSeekBar(
                    progress = effectiveFraction,
                    onProgressChanged = { frac ->
                        isDragging = true
                        dragFraction = frac
                    },
                    onProgressChangeFinished = { finalFrac ->
                        if (player.durationMs > 0) {
                            onSeekTo((finalFrac * player.durationMs).toInt())
                        }
                        isDragging = false
                    },
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                    thumbColor = Color.White,
                    trackHeight = 4.dp,
                    activeTrackHeight = 6.dp,
                    thumbRadius = 6.dp,
                    activeThumbRadius = 8.5.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                val displayPos = if (isDragging) (dragFraction * player.durationMs).toInt() else player.positionMs
                val remaining = (player.durationMs - displayPos).coerceAtLeast(0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatClock(displayPos),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                    Text(
                        text = if (player.durationMs > 0) "-${formatClock(remaining)}" else "0:00",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Full Transport Controls (Shuffle, Prev, -10s, Play/Pause, +10s, Next, Repeat)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Toggle shuffle",
                                tint = if (player.shuffleEnabled) Color(0xFFA78BFA) else Color.White.copy(alpha = 0.65f)
                            )
                        }
                        if (player.shuffleEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFA78BFA))
                            )
                        }
                    }

                    IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(onClick = { onSeekBy(-10_000) }, modifier = Modifier.size(42.dp)) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 10.dp,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (player.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp,
                                    color = Color(0xFF1E1048)
                                )
                            } else {
                                Icon(
                                    imageVector = if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (player.isPlaying) "Pause" else "Play",
                                    tint = Color(0xFF121728),
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    IconButton(onClick = { onSeekBy(10_000) }, modifier = Modifier.size(42.dp)) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = onCycleRepeat) {
                            val icon = if (player.repeatMode == RepeatMode.ONE) {
                                Icons.Default.RepeatOne
                            } else {
                                Icons.Default.Repeat
                            }
                            val active = player.repeatMode != RepeatMode.OFF
                            Icon(
                                imageVector = icon,
                                contentDescription = "Repeat mode",
                                tint = if (active) Color(0xFFA78BFA) else Color.White.copy(alpha = 0.65f)
                            )
                        }
                        if (player.repeatMode != RepeatMode.OFF) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFA78BFA))
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Bottom Utility Actions Row (Speed, Sleep Timer, Download, Queue)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlayerUtilityChip(
                        icon = Icons.Default.Speed,
                        label = "${player.playbackSpeed}x",
                        isActive = player.playbackSpeed != 1.0f,
                        onClick = { showSpeedDialog = true }
                    )
                    val sleepLabel = player.sleepTimerRemainingSec?.let { sec ->
                        "${(sec + 59) / 60}m"
                    } ?: "Sleep"
                    PlayerUtilityChip(
                        icon = Icons.Default.Bedtime,
                        label = sleepLabel,
                        isActive = player.sleepTimerRemainingSec != null,
                        onClick = { showSleepDialog = true }
                    )
                    PlayerUtilityChip(
                        icon = Icons.Default.Download,
                        label = "Offline",
                        isActive = false,
                        onClick = onDownloadCurrent
                    )
                    PlayerUtilityChip(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "Queue (${player.queue.size})",
                        isActive = false,
                        onClick = { showQueueSheet = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerUtilityChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isActive) Color(0xFFA78BFA).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.10f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) Color(0xFFD8B4FE) else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) Color(0xFFD8B4FE) else Color.White.copy(alpha = 0.90f)
            )
        }
    }
}

@Composable
fun TrackArtworkTile(
    artworkUrl: String?,
    sizeDp: Int,
    cornerDp: Int,
    isPlaying: Boolean
) {
    if (!artworkUrl.isNullOrBlank()) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(cornerDp.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(cornerDp.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF6D28D9), Color(0xFF2563EB))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size((sizeDp / 2).dp)
            )
        }
    }
}

@Composable
private fun QueueBottomSheet(
    queue: List<PlayableTrack>,
    currentIndex: Int,
    onSelectTrack: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Up Next (${queue.size} tracks)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)
            )
            LazyColumn(
                contentPadding = PaddingValues(vertical = Spacing.xs),
                modifier = Modifier.heightIn(max = 420.dp)
            ) {
                itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { index, item ->
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else Color.Transparent
                            )
                            .clickable { onSelectTrack(index) }
                            .padding(horizontal = Spacing.medium, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtworkTile(
                            artworkUrl = item.artworkUrl,
                            sizeDp = 42,
                            cornerDp = 8,
                            isPlaying = isCurrent
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRemoveTrack(index) }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove from queue",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistBottomSheet(
    track: PlayableTrack,
    playlists: List<Playlist>,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateInline by rememberSaveable { mutableStateOf(playlists.isEmpty()) }
    var newName by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }

    val guard = com.example.mediavaultapp.presentation.guardedDismiss(newName.isNotEmpty(), onDismiss)
    val latest = androidx.compose.runtime.rememberUpdatedState(guard)
    val dirty = androidx.compose.runtime.rememberUpdatedState(newName.isNotEmpty())
    val sheet = androidx.compose.material3.rememberModalBottomSheetState(
        confirmValueChange = { target ->
            if (target == androidx.compose.material3.SheetValue.Hidden && dirty.value) {
                latest.value()
                false
            } else true
        }
    )
    ModalBottomSheet(sheetState = sheet, onDismissRequest = guard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.medium)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Add to Playlist",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${track.title} • ${track.artist}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Spacing.medium))

            if (showCreateInline) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; nameError = null },
                        label = { Text("New playlist name") },
                        isError = nameError != null,
                        supportingText = nameError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.isBlank()) {
                                nameError = "Enter a name"
                            } else {
                                onCreateNewPlaylist(newName.trim())
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)
                    ) {
                        Text("Create")
                    }
                }
                Spacer(Modifier.height(Spacing.small))
            } else {
                TextButton(onClick = { showCreateInline = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("New Playlist")
                }
            }

            if (playlists.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPlaylist(pl) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtworkTile(
                                artworkUrl = pl.coverUrl,
                                sizeDp = 44,
                                cornerDp = 10,
                                isPlaying = false
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${pl.trackCount} ${if (pl.trackCount == 1) "track" else "tracks"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatClock(ms: Int): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}
