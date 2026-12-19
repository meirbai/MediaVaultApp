@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.data.local.db.toPlayableTrack
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.CoverArt
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.SearchField
import com.example.mediavaultapp.presentation.player.AddToPlaylistBottomSheet
import com.example.mediavaultapp.presentation.theme.Spacing
import kotlin.math.abs

private val PLAYLIST_GRADIENTS: List<List<Color>> = listOf(
    listOf(Color(0xFF4F46E5), Color(0xFF9333EA)),
    listOf(Color(0xFF0F766E), Color(0xFF14B8A6)),
    listOf(Color(0xFFB45309), Color(0xFFF97316)),
    listOf(Color(0xFFBE123C), Color(0xFFFB7185)),
    listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8)),
    listOf(Color(0xFF6D28D9), Color(0xFFEC4899))
)

internal fun playlistGradientFor(id: String): List<Color> =
    PLAYLIST_GRADIENTS[abs(id.hashCode()) % PLAYLIST_GRADIENTS.size]

@Composable
fun MusicStudioRoute(
    onBack: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onSongDetailClick: (Long) -> Unit = {},
    viewModel: MusicStudioViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MusicStudioScreen(
        uiState = uiState,
        onBack = onBack,
        onSelectTab = viewModel::onSelectTab,
        onYtQueryChange = viewModel::onYtQueryChange,
        onYtSearchSubmit = viewModel::onYtSearchSubmit,
        onSelectMood = viewModel::onSelectMood,
        onRetryYtMusic = viewModel::onRetryYtMusic,
        onPlayYtMusicTrack = viewModel::onPlayYtMusicTrack,
        onPlayAllYtMusic = viewModel::onPlayAllYtMusic,
        onDownloadYtMusicTrack = viewModel::onDownloadYtMusicTrack,
        onCreatePlaylist = viewModel::onCreatePlaylist,
        onAddTrackToPlaylist = viewModel::onAddTrackToPlaylist,
        onDeletePlaylist = viewModel::onDeletePlaylist,
        onOpenPlaylist = onOpenPlaylist,
        onQueueTrack = viewModel::onQueueTrack,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun MusicStudioScreen(
    uiState: MusicStudioUiState,
    onBack: () -> Unit,
    onSelectTab: (MusicStudioTab) -> Unit,
    onYtQueryChange: (String) -> Unit,
    onYtSearchSubmit: () -> Unit,
    onSelectMood: (String) -> Unit,
    onRetryYtMusic: () -> Unit,
    onPlayYtMusicTrack: (YtMusicTrackItem) -> Unit,
    onPlayAllYtMusic: (Boolean) -> Unit,
    onDownloadYtMusicTrack: (YtMusicTrackItem) -> Unit,
    onCreatePlaylist: (String, String, PlayableTrack?) -> Unit,
    onAddTrackToPlaylist: (Playlist, PlayableTrack) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onQueueTrack: (PlayableTrack, Boolean) -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var trackForPlaylistSheet by remember { mutableStateOf<PlayableTrack?>(null) }

    var pendingDeletePlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDeletePlaylist = uiState.playlists.firstOrNull { it.id == pendingDeletePlaylistId }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (pendingDeletePlaylist != null) {
        ConfirmActionDialog(
            title = "Delete playlist?",
            message = "Delete \"${pendingDeletePlaylist.name}\"? Your saved songs won't be deleted.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                onDeletePlaylist(pendingDeletePlaylist)
                pendingDeletePlaylistId = null
            },
            onDismiss = { pendingDeletePlaylistId = null }
        )
    }

    trackForPlaylistSheet?.let { targetTrack ->
        AddToPlaylistBottomSheet(
            track = targetTrack,
            playlists = uiState.playlists,
            onSelectPlaylist = { pl ->
                onAddTrackToPlaylist(pl, targetTrack)
                trackForPlaylistSheet = null
            },
            onCreateNewPlaylist = { name ->
                onCreatePlaylist(name, "", targetTrack)
                trackForPlaylistSheet = null
            },
            onDismiss = { trackForPlaylistSheet = null }
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name, desc ->
                onCreatePlaylist(name, desc, null)
                showCreatePlaylistDialog = false
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "Music Studio", onBack = onBack) {
                if (uiState.activeTab == MusicStudioTab.PLAYLISTS) {
                    IconButton(onClick = { showCreatePlaylistDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Create new playlist")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = uiState.activeTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                MusicStudioTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (uiState.activeTab == tab) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            when (uiState.activeTab) {
                MusicStudioTab.YT_MUSIC -> YtMusicStreamingTab(
                    uiState = uiState,
                    onQueryChange = onYtQueryChange,
                    onSearchSubmit = onYtSearchSubmit,
                    onSelectMood = onSelectMood,
                    onRetry = onRetryYtMusic,
                    onPlayTrack = onPlayYtMusicTrack,
                    onPlayAll = onPlayAllYtMusic,
                    onDownloadTrack = onDownloadYtMusicTrack,
                    onAddToPlaylist = { trackForPlaylistSheet = it.toPlayableTrack() },
                    onQueueTrack = { yt, next -> onQueueTrack(yt.toPlayableTrack(), next) }
                )

                MusicStudioTab.PLAYLISTS -> if (uiState.playlistsLoading) {
                    com.example.mediavaultapp.presentation.LoadingState()
                } else if (uiState.playlistsFailed) {
                    com.example.mediavaultapp.presentation.ErrorState("Could not load playlists", {
                        onSelectTab(MusicStudioTab.PLAYLISTS)
                    })
                } else PlaylistsTab(
                    playlists = uiState.playlists,
                    onOpenPlaylist = onOpenPlaylist,
                    onCreateClick = { showCreatePlaylistDialog = true },
                    onRequestDelete = { pendingDeletePlaylistId = it.id }
                )

            }
        }
    }
}

@Composable
private fun YtMusicStreamingTab(
    uiState: MusicStudioUiState,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectMood: (String) -> Unit,
    onRetry: () -> Unit,
    onPlayTrack: (YtMusicTrackItem) -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onDownloadTrack: (YtMusicTrackItem) -> Unit,
    onAddToPlaylist: (YtMusicTrackItem) -> Unit,
    onQueueTrack: (YtMusicTrackItem, Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SearchField(
            query = uiState.ytSearchQuery,
            onQueryChange = onQueryChange,
            onSearch = onSearchSubmit,
            onClear = onSearchSubmit,
            placeholder = "Search songs, artists or albums",
            modifier = Modifier.padding(top = Spacing.small, bottom = 6.dp)
        )

        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            var moodsOpen by remember { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { moodsOpen = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(uiState.selectedMood.ifBlank { "Results" }, style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Default.KeyboardArrowDown, "Choose category")
                }
                DropdownMenu(moodsOpen, onDismissRequest = { moodsOpen = false }) {
                    YT_MUSIC_MOODS.forEach { (label, _) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = { moodsOpen = false; onSelectMood(label) }
                        )
                    }
                }
            }
            val enabled = uiState.ytTracks.isNotEmpty() && !uiState.isLoadingYtMusic
            IconButton(onClick = { onPlayAll(true) }, enabled = enabled) {
                Icon(Icons.Default.Shuffle, "Shuffle")
            }
            Button(onClick = { onPlayAll(false) }, enabled = enabled,
                contentPadding = PaddingValues(horizontal = 16.dp)) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                Text("Play mix")
            }
        }

        when {
            uiState.isLoadingYtMusic -> LoadingState()
            uiState.ytMusicError != null && uiState.ytTracks.isEmpty() -> ErrorState(
                message = uiState.ytMusicError,
                onRetry = onRetry
            )
            uiState.ytTracks.isEmpty() -> EmptyState(
                icon = Icons.Default.MusicNote,
                title = "No songs found",
                message = "Try searching another artist, track, or mood."
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)
            ) {
                items(uiState.ytTracks, key = { it.videoId }) { track ->
                    val isCurrent = uiState.activeTrackId == "yt_${track.videoId}"
                    YtMusicTrackRow(
                        track = track,
                        isCurrent = isCurrent,
                        isBuffering = isCurrent && uiState.isBuffering,
                        onPlay = { onPlayTrack(track) },
                        onDownload = { onDownloadTrack(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onPlayNext = { onQueueTrack(track, true) },
                        onAddToQueue = { onQueueTrack(track, false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun YtMusicTrackRow(
    track: YtMusicTrackItem,
    isCurrent: Boolean,
    isBuffering: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val rowBg = if (isCurrent) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onPlay)
            .padding(horizontal = Spacing.medium, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            CoverArt(
                size = 52.dp,
                contentDescription = track.title,
                artworkUrl = track.artworkUrl,
                cornerRadius = 11.dp
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.Black.copy(alpha = 0.48f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = listOfNotNull(
                track.artist,
                track.durationText?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Working 1-tap Offline Download button with live progress & completion state
        when (track.downloadStatus) {
            DownloadStatus.DOWNLOADING -> {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
            DownloadStatus.DOWNLOADED -> {
                IconButton(
                    onClick = onPlay,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = "Downloaded offline",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            else -> {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download ${track.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Add to Playlist") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                    onClick = { menuOpen = false; onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    onClick = { menuOpen = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    onClick = { menuOpen = false; onAddToQueue() }
                )
                if (track.downloadStatus != DownloadStatus.DOWNLOADED &&
                    track.downloadStatus != DownloadStatus.DOWNLOADING
                ) {
                    DropdownMenuItem(
                        text = { Text("Download Offline (.m4a)") },
                        leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                        onClick = { menuOpen = false; onDownload() }
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaylistsTab(
    playlists: List<Playlist>,
    onOpenPlaylist: (String) -> Unit,
    onCreateClick: () -> Unit,
    onRequestDelete: (Playlist) -> Unit
) {
    if (playlists.isEmpty()) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            title = "Create your first playlist",
            message = "Add songs from YouTube Music or My Vault.",
            actionLabel = "New Playlist",
            onAction = onCreateClick,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.medium,
                end = Spacing.medium,
                top = Spacing.medium,
                bottom = 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "create_playlist_banner", span = { GridItemSpan(2) }) {
                Surface(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Playlist",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${playlists.size} ${if (playlists.size == 1) "collection" else "collections"} in your library",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(playlists, key = { it.id }) { playlist ->
                PlaylistEditorialCard(
                    playlist = playlist,
                    onClick = { onOpenPlaylist(playlist.id) },
                    onDelete = { onRequestDelete(playlist) }
                )
            }
        }
    }
}

@Composable
internal fun PlaylistEditorialCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    val gradient = remember(playlist.id) { playlistGradientFor(playlist.id) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(gradient))
        ) {
            if (!playlist.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.coverUrl,
                    contentDescription = playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier
                        .size(68.dp)
                        .align(Alignment.Center)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.68f)
                        )
                    )
            )

            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF171422),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (onDelete == null) "Music playlist" else playlist.description.ifBlank { "Music playlist" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDelete != null) {
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Playlist options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Open Playlist") },
                            onClick = { menuOpen = false; onClick() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Playlist", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }

    val close = com.example.mediavaultapp.presentation.guardedDismiss(name.isNotEmpty() || description.isNotEmpty(), onDismiss)
    AlertDialog(
        onDismissRequest = close,
        title = { Text("New Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = null },
                    label = { Text("Playlist Name *") },
                    placeholder = { Text("Late Night Coding") },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    placeholder = { Text("Chill mixes & favorites") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    nameError = "Playlist name is required"
                } else {
                    onCreate(name, description)
                }
            }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = close) { Text("Cancel") }
        }
    )
}
