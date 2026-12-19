@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.music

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.mediavaultapp.presentation.SharePlaylistButton
import com.example.mediavaultapp.presentation.SharedItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.player.TrackArtworkTile
import com.example.mediavaultapp.presentation.theme.Spacing

@Composable
fun PlaylistDetailRoute(
    onBack: () -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    PlaylistDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onPlayAll = viewModel::onPlayAll,
        onPlayTrack = viewModel::onPlayTrack,
        onAddTrack = viewModel::onAddTrack,
        onRemoveTrack = viewModel::onRemoveTrack,
        onRename = viewModel::onRename,
        onDeletePlaylist = viewModel::onDeletePlaylist,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun PlaylistDetailScreen(
    uiState: PlaylistDetailUiState,
    onBack: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayTrack: (PlayableTrack) -> Unit,
    onAddTrack: (PlayableTrack) -> Unit,
    onRemoveTrack: (PlayableTrack) -> Unit,
    onRename: (String, String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showAddTracksSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    val data = uiState.data

    if (showDeleteConfirm && data != null) {
        ConfirmActionDialog(
            title = "Delete playlist?",
            message = "Delete \"${data.playlist.name}\"? Your original saved songs will not be deleted.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeletePlaylist()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showEditDialog && data != null) {
        var name by rememberSaveable(data.playlist.id) { mutableStateOf(data.playlist.name) }
        var desc by rememberSaveable(data.playlist.id) { mutableStateOf(data.playlist.description) }
        var nameErr by rememberSaveable(data.playlist.id) { mutableStateOf<String?>(null) }

        val close = com.example.mediavaultapp.presentation.guardedDismiss(name != data.playlist.name || desc != data.playlist.description) { showEditDialog = false }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Edit Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameErr = null },
                        label = { Text("Playlist Name *") },
                        isError = nameErr != null,
                        supportingText = nameErr?.let { err -> { Text(err) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) {
                        nameErr = "Name is required"
                    } else {
                        onRename(name, desc)
                        showEditDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = close) { Text("Cancel") }
            }
        )
    }

    if (showAddTracksSheet) {
        ModalBottomSheet(onDismissRequest = { showAddTracksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.medium)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Add Songs to Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Choose from your saved Vault music, or add any track directly from YT Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.medium))
                if (uiState.availableTracksToAdd.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tip: Open YT Music in Music Studio and tap ⋮ → Add to Playlist on any song, or download music to your Vault.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(Spacing.medium)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 400.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(uiState.availableTracksToAdd, key = { it.id }) { candidate ->
                            Surface(
                                onClick = { onAddTrack(candidate) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtworkTile(
                                        artworkUrl = candidate.artworkUrl,
                                        sizeDp = 44,
                                        cornerDp = 10,
                                        isPlaying = false
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${candidate.artist} • ${candidate.sourceLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add ${candidate.title}",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "", onBack = onBack) {
                if (data != null) {
                    SharePlaylistButton(data.playlist.name, true, data.tracks.map { track ->
                        val id = track.streamOrLocalUri?.takeIf { it.startsWith("ytmusic://") }
                            ?.removePrefix("ytmusic://") ?: track.id.takeIf { it.startsWith("yt_") }?.removePrefix("yt_")
                        SharedItem(id.orEmpty(), track.title, track.artist)
                    })
                    IconButton(onClick = { showAddTracksSheet = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add songs")
                    }
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit playlist")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete playlist",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    ) { padding ->
        when {
            uiState.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            data == null -> EmptyState(
                title = "Playlist not found",
                message = "This playlist may have been deleted.",
                modifier = Modifier.padding(padding)
            )
            else -> {
                val gradient = remember(data.playlist.id) { playlistGradientFor(data.playlist.id) }
                val bgColor = MaterialTheme.colorScheme.background

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item(key = "hero_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            gradient.first().copy(alpha = 0.24f),
                                            bgColor
                                        )
                                    )
                                )
                                .padding(horizontal = Spacing.large, vertical = Spacing.medium)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    shadowElevation = 16.dp,
                                    modifier = Modifier.size(176.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.linearGradient(gradient)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val coverUrl = data.playlist.coverUrl
                                            ?: data.tracks.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
                                        if (!coverUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = coverUrl,
                                                contentDescription = data.playlist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(72.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(18.dp))

                                Text(
                                    text = data.playlist.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (data.playlist.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = data.playlist.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${data.tracks.size} ${if (data.tracks.size == 1) "song" else "songs"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(Modifier.height(18.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { onPlayAll(false) },
                                        enabled = data.tracks.isNotEmpty(),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 46.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play")
                                    }
                                    FilledTonalButton(
                                        onClick = { onPlayAll(true) },
                                        enabled = data.tracks.isNotEmpty(),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 46.dp)
                                    ) {
                                        Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Shuffle")
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = Spacing.medium)
                        )
                    }

                    if (data.tracks.isEmpty()) {
                        item(key = "empty_tracks") {
                            EmptyState(
                                icon = Icons.AutoMirrored.Filled.QueueMusic,
                                title = "No songs in this playlist yet",
                                message = "Add tracks from YouTube Music or My Vault.",
                                actionLabel = "Add Songs",
                                onAction = { showAddTracksSheet = true }
                            )
                        }
                    } else {
                        itemsIndexed(data.tracks, key = { _, t -> t.id }) { index, track ->
                            val isActive = uiState.activeTrackId == track.id
                            val rowBg = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            } else {
                                Color.Transparent
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable { onPlayTrack(track) }
                                    .padding(horizontal = Spacing.medium, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.width(24.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = "Playing",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = (index + 1).toString().padStart(2, '0'),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(Modifier.width(6.dp))

                                TrackArtworkTile(
                                    artworkUrl = track.artworkUrl,
                                    sizeDp = 48,
                                    cornerDp = 11,
                                    isPlaying = isActive
                                )

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.sourceLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = com.example.mediavaultapp.presentation.confirmRemoval { onRemoveTrack(track) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove from playlist",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
