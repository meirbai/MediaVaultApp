@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.mediavaultapp.presentation.ImportPlaylistDialog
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.data.local.db.VideoPlaylist
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.Playlist
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.CoverArt
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.music.CreatePlaylistDialog
import com.example.mediavaultapp.presentation.music.PlaylistEditorialCard
import com.example.mediavaultapp.presentation.player.AddToPlaylistBottomSheet
import com.example.mediavaultapp.presentation.theme.Spacing
import com.example.mediavaultapp.presentation.videos.PlaylistVideo
import com.example.mediavaultapp.presentation.videos.VideoPlaylistPicker
import com.example.mediavaultapp.presentation.videos.VideoPlaylistsScreen
import com.example.mediavaultapp.presentation.videos.VideoPlaylistsViewModel
import java.io.File

private enum class VaultSection(val label: String) {
    LOUNGE("All"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    BOOKS("Books"),
    PLAYLISTS("Playlists")
}

@Composable
fun VaultRoute(
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (List<String>) -> Unit,
    onPlayVideoItem: (VaultItem) -> Unit,
    onOpenFullAudioPlayer: () -> Unit,
    onCustomizeItem: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    viewModel: VaultViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val videoPlaylistModel: VideoPlaylistsViewModel = hiltViewModel()
    val videoPlaylists by videoPlaylistModel.playlists.collectAsStateWithLifecycle()
    val musicPlaylists by viewModel.musicPlaylists.collectAsStateWithLifecycle()

    var selectedVideoPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var fullVideoPlaylistsOpen by rememberSaveable { mutableStateOf(false) }
    var creatingMusicPlaylist by rememberSaveable { mutableStateOf(false) }
    var creatingVideoPlaylist by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteMusicPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteVideoPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    var songForPlaylist by remember { mutableStateOf<PlayableTrack?>(null) }
    var videoForPlaylist by remember { mutableStateOf<PlaylistVideo?>(null) }

    // Ensure VaultViewModel loads all types so Lounge shelves & tabs partition cleanly
    LaunchedEffect(Unit) {
        viewModel.onSelectType(null)
    }

    if (fullVideoPlaylistsOpen) {
        BackHandler { fullVideoPlaylistsOpen = false }
        VideoPlaylistsScreen(
            playlists = videoPlaylists,
            onBack = { fullVideoPlaylistsOpen = false },
            onCreate = { videoPlaylistModel.createPlaylist(it, null) },
            onDelete = videoPlaylistModel::deletePlaylist,
            onRemove = videoPlaylistModel::removeFromPlaylist,
            onPlay = onPlayPlaylist,
            initialPlaylistId = selectedVideoPlaylist,
            fromVault = true, status = videoPlaylistModel.status.collectAsStateWithLifecycle().value, reload = videoPlaylistModel::reload
        )
        return
    }

    if (creatingMusicPlaylist) {
        CreatePlaylistDialog(
            onDismiss = { creatingMusicPlaylist = false },
            onCreate = { name, desc ->
                viewModel.createMusicPlaylist(name, desc, null)
                creatingMusicPlaylist = false
            }
        )
    }

    if (creatingVideoPlaylist) {
        VideoPlaylistPicker(
            playlists = emptyList(),
            videoId = null,
            onCreate = {
                videoPlaylistModel.createPlaylist(it, null)
                creatingVideoPlaylist = false
            },
            onAdd = {},
            onDismiss = { creatingVideoPlaylist = false }
        )
    }

    musicPlaylists.find { it.id == pendingDeleteMusicPlaylistId }?.let { pl ->
        ConfirmActionDialog(
            title = "Delete music playlist?",
            message = "Delete “${pl.name}”? Your saved songs won't be removed.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteMusicPlaylist(pl.id)
                pendingDeleteMusicPlaylistId = null
            },
            onDismiss = { pendingDeleteMusicPlaylistId = null }
        )
    }

    videoPlaylists.find { it.playlist.id == pendingDeleteVideoPlaylistId }?.let { pl ->
        ConfirmActionDialog(
            title = "Delete video playlist?",
            message = "Delete “${pl.playlist.name}”? Your saved videos won't be removed.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                videoPlaylistModel.deletePlaylist(pl.playlist.id)
                pendingDeleteVideoPlaylistId = null
            },
            onDismiss = { pendingDeleteVideoPlaylistId = null }
        )
    }

    songForPlaylist?.let { track ->
        AddToPlaylistBottomSheet(
            track = track,
            playlists = musicPlaylists,
            onSelectPlaylist = {
                viewModel.addMusic(it.id, track)
                songForPlaylist = null
            },
            onCreateNewPlaylist = {
                viewModel.createMusicPlaylist(it, "", track)
                songForPlaylist = null
            },
            onDismiss = { songForPlaylist = null }
        )
    }

    videoForPlaylist?.let { entry ->
        VideoPlaylistPicker(
            playlists = videoPlaylists,
            videoId = entry.id,
            onCreate = {
                videoPlaylistModel.createPlaylist(it, entry)
                viewModel.notifyUser("Created \"$it\" & added video")
                videoForPlaylist = null
            },
            onAdd = {
                videoPlaylistModel.addToPlaylist(it, entry)
                viewModel.notifyUser("Added to video playlist")
                videoForPlaylist = null
            },
            onDismiss = { videoForPlaylist = null }
        )
    }

    VaultLoungeScreen(
        uiState = uiState,
        musicPlaylists = musicPlaylists,
        videoPlaylists = videoPlaylists,
        onItemPlay = { item ->
            if (item.type == MediaType.VIDEO) {
                val hasLocal = item.localFilePath?.let { File(it).exists() } == true
                if (hasLocal || !item.youtubeVideoId.isNullOrBlank() || !item.streamUrl.isNullOrBlank()) {
                    onPlayVideoItem(item)
                } else {
                    onCustomizeItem(item.id)
                }
            } else {
                if (viewModel.onPlayAudioItem(item)) {
                    onOpenFullAudioPlayer()
                }
            }
        },
        onPlayAllVaultMusic = { shuffle ->
            if (viewModel.onPlayAllVaultMusic(shuffle)) {
                onOpenFullAudioPlayer()
            }
        },
        onAddToPlaylist = { item ->
            when (item.type) {
                MediaType.MUSIC -> {
                    val track = item.audioTrack()
                    if (track != null) songForPlaylist = track
                    else viewModel.notifyUser("Download this song or attach a stream first.")
                }
                MediaType.VIDEO -> {
                    val ytId = item.youtubeVideoId?.takeIf { it.isNotBlank() }
                    val file = item.localFilePath?.let { File(it) }
                    if (ytId != null || (file != null && file.isFile && file.extension.lowercase() in setOf("mp4", "m4v"))) {
                        videoForPlaylist = PlaylistVideo(ytId ?: "vault:${item.id}", item.title)
                    } else {
                        viewModel.notifyUser("Download this video first.")
                    }
                }
                MediaType.AUDIOBOOK -> Unit
            }
        },
        onOpenMusicPlaylist = onOpenPlaylist,
        onOpenAllVideoPlaylists = { selectedVideoPlaylist = it; fullVideoPlaylistsOpen = true },
        onPlayVideoPlaylist = onPlayPlaylist,
        onCreateMusicPlaylist = { creatingMusicPlaylist = true },
        onCreateVideoPlaylist = { creatingVideoPlaylist = true },
        onDeleteMusicPlaylist = { pendingDeleteMusicPlaylistId = it.id },
        onDeleteVideoPlaylist = { pendingDeleteVideoPlaylistId = it.playlist.id },
        onCustomizeItem = onCustomizeItem,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onToggleDownloadedOnly = viewModel::onToggleDownloadedOnly,
        onToggleSortOrder = viewModel::onToggleSortOrder,
        onSyncCloud = viewModel::onSyncCloud,
        onCreateItem = viewModel::onCreateItem,
        onDownloadItem = viewModel::onDownloadItem,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
private fun VaultLoungeScreen(
    uiState: VaultUiState,
    musicPlaylists: List<Playlist>,
    videoPlaylists: List<VideoPlaylist>,
    onItemPlay: (VaultItem) -> Unit,
    onPlayAllVaultMusic: (Boolean) -> Unit,
    onAddToPlaylist: (VaultItem) -> Unit,
    onOpenMusicPlaylist: (String) -> Unit,
    onOpenAllVideoPlaylists: (String?) -> Unit,
    onPlayVideoPlaylist: (List<String>) -> Unit,
    onCreateMusicPlaylist: () -> Unit,
    onCreateVideoPlaylist: () -> Unit,
    onDeleteMusicPlaylist: (Playlist) -> Unit,
    onDeleteVideoPlaylist: (VideoPlaylist) -> Unit,
    onCustomizeItem: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleDownloadedOnly: () -> Unit,
    onToggleSortOrder: () -> Unit,
    onSyncCloud: () -> Unit,
    onCreateItem: (String, String, MediaType, String, String) -> Unit,
    onDownloadItem: (VaultItem) -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var activeSectionName by rememberSaveable { mutableStateOf(VaultSection.LOUNGE.name) }
    val activeSection = VaultSection.entries.firstOrNull { it.name == activeSectionName } ?: VaultSection.LOUNGE

    val query = uiState.searchQuery.trim()
    val matchingMusic = musicPlaylists.filter { it.name.contains(query, ignoreCase = true) }
    val matchingVideos = videoPlaylists.filter { it.playlist.name.contains(query, ignoreCase = true) }
    val videos = remember(uiState.items) { uiState.items.filter { it.type == MediaType.VIDEO } }
    val songs = remember(uiState.items) { uiState.items.filter { it.type == MediaType.MUSIC } }
    val books = remember(uiState.items) { uiState.items.filter { it.type == MediaType.AUDIOBOOK } }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (showCreateDialog) {
        CreateVaultItemDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, creator, type, url, notes ->
                onCreateItem(title, creator, type, url, notes)
                showCreateDialog = false
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "My Vault") {
                if (activeSection != VaultSection.PLAYLISTS) {
                    var filters by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { filters = true }) {
                            Icon(Icons.Default.Tune, "Filter and sort",
                                tint = if (uiState.downloadedOnly) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface)
                        }
                        DropdownMenu(filters, onDismissRequest = { filters = false }) {
                            DropdownMenuItem(
                                text = { Text(if (uiState.downloadedOnly) "Show all media" else "Offline only") },
                                onClick = { onToggleDownloadedOnly(); filters = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort · ${uiState.sortOrder.label}") },
                                onClick = { onToggleSortOrder(); filters = false }
                            )
                        }
                    }
                }
                IconButton(onClick = onSyncCloud, enabled = !uiState.isSyncing) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudSync, contentDescription = "Sync with cloud")
                    }
                }
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add media to Vault")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Minimal rounded search pill
            VaultSearchPill(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.medium, vertical = 4.dp)
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VaultSection.entries.forEach { section ->
                    val selected = activeSection == section
                    Box(
                        modifier = Modifier.weight(if (section == VaultSection.PLAYLISTS) 1.35f else 1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { activeSectionName = section.name }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(section.label, style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (uiState.loading) com.example.mediavaultapp.presentation.LoadingState()
            else if (uiState.error != null) {
                ErrorState(message = uiState.error, onRetry = onSyncCloud)
            } else {
                when (activeSection) {
                    VaultSection.LOUNGE -> LoungeOverviewContent(
                        allItems = uiState.items,
                        videos = videos,
                        songs = songs,
                        books = books,
                        musicPlaylists = matchingMusic,
                        videoPlaylists = matchingVideos,
                        isFiltered = uiState.downloadedOnly || uiState.searchQuery.isNotBlank(),
                        onItemPlay = onItemPlay,
                        onPlayAllVaultMusic = onPlayAllVaultMusic,
                        onAddToPlaylist = onAddToPlaylist,
                        onDownloadItem = onDownloadItem,
                        onCustomizeItem = onCustomizeItem,
                        onOpenSection = { activeSectionName = it.name },
                        onOpenMusicPlaylist = onOpenMusicPlaylist,
                        onOpenAllVideoPlaylists = onOpenAllVideoPlaylists,
                        onPlayVideoPlaylist = onPlayVideoPlaylist,
                        onClearFilters = {
                            onSearchQueryChange("")
                            if (uiState.downloadedOnly) onToggleDownloadedOnly()
                        },
                        onAddFirstItem = { showCreateDialog = true }
                    )

                    VaultSection.VIDEOS -> CinemaVideosGallery(
                        videos = videos,
                        onPlay = onItemPlay,
                        onAddToPlaylist = onAddToPlaylist,
                        onDownload = onDownloadItem,
                        onCustomize = onCustomizeItem,
                        onOpenWatchlists = { onOpenAllVideoPlaylists(null) }
                    )

                    VaultSection.MUSIC -> MusicCollectionLounge(
                        songs = songs,
                        onPlay = onItemPlay,
                        onPlayAll = onPlayAllVaultMusic,
                        onAddToPlaylist = onAddToPlaylist,
                        onDownload = onDownloadItem,
                        onCustomize = onCustomizeItem
                    )

                    VaultSection.BOOKS -> AudiobooksShelfView(
                        books = books,
                        onPlay = onItemPlay,
                        onDownload = onDownloadItem,
                        onCustomize = onCustomizeItem
                    )

                    VaultSection.PLAYLISTS -> UnifiedVaultPlaylistsHub(
                        musicPlaylists = matchingMusic,
                        videoPlaylists = matchingVideos,
                        onOpenMusicPlaylist = onOpenMusicPlaylist,
                        onCreateMusicPlaylist = onCreateMusicPlaylist,
                        onDeleteMusicPlaylist = onDeleteMusicPlaylist,
                        onOpenAllVideoPlaylists = onOpenAllVideoPlaylists,
                        onPlayVideoPlaylist = onPlayVideoPlaylist,
                        onCreateVideoPlaylist = onCreateVideoPlaylist,
                        onDeleteVideoPlaylist = onDeleteVideoPlaylist
                    )
                }
            }
        }
    }
}

@Composable
private fun LoungeOverviewContent(
    allItems: List<VaultItem>,
    videos: List<VaultItem>,
    songs: List<VaultItem>,
    books: List<VaultItem>,
    musicPlaylists: List<Playlist>,
    videoPlaylists: List<VideoPlaylist>,
    isFiltered: Boolean,
    onItemPlay: (VaultItem) -> Unit,
    onPlayAllVaultMusic: (Boolean) -> Unit,
    onAddToPlaylist: (VaultItem) -> Unit,
    onDownloadItem: (VaultItem) -> Unit,
    onCustomizeItem: (String) -> Unit,
    onOpenSection: (VaultSection) -> Unit,
    onOpenMusicPlaylist: (String) -> Unit,
    onOpenAllVideoPlaylists: (String?) -> Unit,
    onPlayVideoPlaylist: (List<String>) -> Unit,
    onClearFilters: () -> Unit,
    onAddFirstItem: () -> Unit
) {
    if (allItems.isEmpty() && musicPlaylists.isEmpty() && videoPlaylists.isEmpty()) {
        EmptyState(
            icon = Icons.Default.VideoLibrary,
            title = if (isFiltered) "No matching media" else "Your personal media lounge",
            message = if (isFiltered) {
                "Clear your search or Offline filter to see everything in your Vault."
            } else {
                "Download YouTube videos, YT Music songs, or audiobooks to watch and listen in one ordered space."
            },
            actionLabel = if (isFiltered) "Show All" else "Add Media",
            onAction = if (isFiltered) onClearFilters else onAddFirstItem,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    val spotlight = remember(allItems) {
        allItems.firstOrNull { it.isFavorite && it.downloadStatus == DownloadStatus.DOWNLOADED }
            ?: allItems.firstOrNull { it.downloadStatus == DownloadStatus.DOWNLOADED }
            ?: allItems.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. Featured Spotlight Hero Card
        if (spotlight != null && !isFiltered) {
            item(key = "spotlight_${spotlight.id}") {
                SpotlightMediaBanner(
                    item = spotlight,
                    onPlay = { onItemPlay(spotlight) },
                    modifier = Modifier.padding(horizontal = Spacing.medium)
                )
            }
        }

        // 2. Playlists Shelf (Music & Video Collections together)
        if (musicPlaylists.isNotEmpty() || videoPlaylists.isNotEmpty()) {
            item(key = "lounge_playlists_shelf") {
                Column {
                    LoungeSectionHeader(
                        title = "Playlists",
                        subtitle = "${musicPlaylists.size} music · ${videoPlaylists.size} video",
                        actionLabel = "See all",
                        onAction = { onOpenSection(VaultSection.PLAYLISTS) }
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val tileWidth = ((maxWidth - Spacing.medium * 2 - 12.dp) / 2).coerceIn(128.dp, 208.dp)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = Spacing.medium),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(videoPlaylists, key = { "vp_${it.playlist.id}" }) { vp ->
                                CompactVideoPlaylistTile(
                                    playlist = vp,
                                    modifier = Modifier.width(tileWidth),
                                    onClick = { onOpenAllVideoPlaylists(vp.playlist.id) },
                                    onPlay = {
                                        val ids = vp.orderedEntries.map { it.videoId }
                                        if (ids.isNotEmpty()) onPlayVideoPlaylist(ids) else onOpenAllVideoPlaylists(vp.playlist.id)
                                    }
                                )
                            }
                            items(musicPlaylists, key = { "mp_${it.id}" }) { mp ->
                                Box(modifier = Modifier.width(tileWidth)) {
                                    PlaylistEditorialCard(
                                        playlist = mp,
                                        onClick = { onOpenMusicPlaylist(mp.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Cinema Shelf (16:9 Widescreen Video Carousel)
        if (videos.isNotEmpty()) {
            item(key = "lounge_cinema_shelf") {
                Column {
                    LoungeSectionHeader(
                        title = "Videos",
                        subtitle = "${videos.size} ${if (videos.size == 1) "video" else "videos"}",
                        actionLabel = if (videos.size > 2) "See all" else null,
                        onAction = { onOpenSection(VaultSection.VIDEOS) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Spacing.medium),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(videos, key = { it.id }) { video ->
                            WidescreenCarouselVideoCard(
                                item = video,
                                onPlay = { onItemPlay(video) },
                                onAddToPlaylist = { onAddToPlaylist(video) },
                                onDownload = { onDownloadItem(video) },
                                onCustomize = { onCustomizeItem(video.id) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Music Lounge Section (Ordered grouped card with Play All & Shuffle)
        if (songs.isNotEmpty()) {
            item(key = "lounge_music_section") {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.medium, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved Music",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${songs.size} ${if (songs.size == 1) "track" else "tracks"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onPlayAllVaultMusic(true) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { onPlayAllVaultMusic(false) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.medium)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            songs.take(5).forEach { song ->
                                CleanAudioLoungeRow(
                                    item = song,
                                    showPlaylistOption = true,
                                    onPlay = { onItemPlay(song) },
                                    onAddToPlaylist = { onAddToPlaylist(song) },
                                    onDownload = { onDownloadItem(song) },
                                    onCustomize = { onCustomizeItem(song.id) }
                                )
                            }
                            if (songs.size > 5) {
                                TextButton(
                                    onClick = { onOpenSection(VaultSection.MUSIC) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                ) {
                                    Text("View all ${songs.size} songs")
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Audiobooks Shelf
        if (books.isNotEmpty()) {
            item(key = "lounge_books_section") {
                Column {
                    LoungeSectionHeader(
                        title = "Audiobooks",
                        subtitle = "${books.size} ${if (books.size == 1) "book" else "books"}",
                        actionLabel = if (books.size > 4) "See all" else null,
                        onAction = { onOpenSection(VaultSection.BOOKS) }
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.medium)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            books.take(4).forEach { book ->
                                CleanAudioLoungeRow(
                                    item = book,
                                    showPlaylistOption = false,
                                    onPlay = { onItemPlay(book) },
                                    onAddToPlaylist = {},
                                    onDownload = { onDownloadItem(book) },
                                    onCustomize = { onCustomizeItem(book.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightMediaBanner(
    item: VaultItem,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val placeholder = painterResource(
        if (item.type == MediaType.VIDEO) R.drawable.video_img else R.drawable.abbeyroad_placeholder
    )
    val artUrl = item.thumbnailUrl
        ?: item.youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    val isOffline = item.downloadStatus == DownloadStatus.DOWNLOADED ||
        item.localFilePath?.let { File(it).exists() } == true

    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF1B1730),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = artUrl,
                placeholder = placeholder,
                error = placeholder,
                fallback = placeholder,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.25f),
                            0.45f to Color.Black.copy(alpha = 0.52f),
                            1f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isOffline) "Ready Offline · ${item.type.label}" else "Featured · ${item.type.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.creator,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF171422)
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LoungeSectionHeader(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
                Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun CompactVideoPlaylistTile(
    modifier: Modifier,
    playlist: VideoPlaylist,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val placeholder = painterResource(R.drawable.video_img)
    val leadId = playlist.orderedEntries.firstOrNull()?.videoId
    val count = playlist.entries.size

    Column(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF211C49))
        ) {
            if (leadId != null && !leadId.startsWith("vault:")) {
                AsyncImage(
                    model = "https://i.ytimg.com/vi/$leadId/hqdefault.jpg",
                    placeholder = placeholder,
                    error = placeholder,
                    fallback = placeholder,
                    contentDescription = playlist.playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.VideoLibrary,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.Center)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.68f)
                        )
                    )
            )
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = if (count == 1) "1 video" else "$count videos",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play video playlist",
                    tint = Color(0xFF171422),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = playlist.playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Video playlist",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDelete != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.MoreVert, "Playlist options", modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(text = { Text("Open playlist") }, onClick = { open = false; onClick() })
                        DropdownMenuItem(
                            text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                            onClick = { open = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidescreenCarouselVideoCard(
    item: VaultItem,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onCustomize: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val placeholder = painterResource(R.drawable.video_img)
    val thumbUrl = item.thumbnailUrl
        ?: item.youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    val localFile = remember(item.localFilePath) {
        item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
    }
    val isOffline = localFile != null || item.downloadStatus == DownloadStatus.DOWNLOADED

    Column(
        modifier = Modifier
            .width(226.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = thumbUrl,
                placeholder = placeholder,
                error = placeholder,
                fallback = placeholder,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = when {
                        item.downloadStatus == DownloadStatus.DOWNLOADING -> "${item.downloadProgress}%"
                        isOffline -> "Offline MP4"
                        else -> "Cloud"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.creator,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Video options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                VaultCardOverflowMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    showPlaylistOption = true,
                    showDownloadOption = !isOffline && item.downloadStatus != DownloadStatus.DOWNLOADING,
                    onAddToPlaylist = onAddToPlaylist,
                    onDownload = onDownload,
                    onCustomize = onCustomize
                )
            }
        }
    }
}

@Composable
private fun CinemaVideosGallery(
    videos: List<VaultItem>,
    onPlay: (VaultItem) -> Unit,
    onAddToPlaylist: (VaultItem) -> Unit,
    onDownload: (VaultItem) -> Unit,
    onCustomize: (String) -> Unit,
    onOpenWatchlists: () -> Unit
) {
    if (videos.isEmpty()) {
        EmptyState(
            icon = Icons.Default.VideoLibrary,
            title = "No saved videos yet",
            message = "Download YouTube videos to watch them offline in My Vault.",
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    val placeholder = painterResource(R.drawable.video_img)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.medium,
            end = Spacing.medium,
            top = 6.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "watchlists_shortcut") {
            Surface(
                onClick = onOpenWatchlists,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Video playlists",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(videos, key = { it.id }) { item ->
            var menuOpen by remember { mutableStateOf(false) }
            val thumbUrl = item.thumbnailUrl
                ?: item.youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            val localFile = remember(item.localFilePath) {
                item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
            }
            val isOffline = localFile != null || item.downloadStatus == DownloadStatus.DOWNLOADED

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onPlay(item) }
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = thumbUrl,
                            placeholder = placeholder,
                            error = placeholder,
                            fallback = placeholder,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = when {
                                    item.downloadStatus == DownloadStatus.DOWNLOADING ->
                                        "Downloading ${item.downloadProgress}%"
                                    isOffline -> "Offline MP4"
                                    else -> "Cloud Saved"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.isFavorite) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "Favorite",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.creator,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Options")
                            }
                            VaultCardOverflowMenu(
                                expanded = menuOpen,
                                onDismiss = { menuOpen = false },
                                showPlaylistOption = true,
                                showDownloadOption = !isOffline && item.downloadStatus != DownloadStatus.DOWNLOADING,
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onDownload = { onDownload(item) },
                                onCustomize = { onCustomize(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicCollectionLounge(
    songs: List<VaultItem>,
    onPlay: (VaultItem) -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onAddToPlaylist: (VaultItem) -> Unit,
    onDownload: (VaultItem) -> Unit,
    onCustomize: (String) -> Unit
) {
    if (songs.isEmpty()) {
        EmptyState(
            icon = Icons.Default.MusicNote,
            title = "No saved music yet",
            message = "Download full tracks from YT Music in Music Studio to listen offline anytime.",
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)
    ) {
        item(key = "vault_music_actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.medium, vertical = 8.dp)
            ) {
                Button(
                    onClick = { onPlayAll(false) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play All (${songs.size})")
                }
                FilledTonalButton(
                    onClick = { onPlayAll(true) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }

        items(songs, key = { it.id }) { song ->
            CleanAudioLoungeRow(
                item = song,
                showPlaylistOption = true,
                onPlay = { onPlay(song) },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onDownload = { onDownload(song) },
                onCustomize = { onCustomize(song.id) }
            )
        }
    }
}

@Composable
private fun AudiobooksShelfView(
    books: List<VaultItem>,
    onPlay: (VaultItem) -> Unit,
    onDownload: (VaultItem) -> Unit,
    onCustomize: (String) -> Unit
) {
    if (books.isEmpty()) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            title = "No saved audiobooks yet",
            message = "Download audiobooks from Home → Audiobooks for uninterrupted offline listening.",
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.medium,
            end = Spacing.medium,
            top = 6.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(books, key = { it.id }) { book ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                CleanAudioLoungeRow(
                    item = book,
                    showPlaylistOption = false,
                    onPlay = { onPlay(book) },
                    onAddToPlaylist = {},
                    onDownload = { onDownload(book) },
                    onCustomize = { onCustomize(book.id) }
                )
            }
        }
    }
}

@Composable
private fun UnifiedVaultPlaylistsHub(
    musicPlaylists: List<Playlist>,
    videoPlaylists: List<VideoPlaylist>,
    onOpenMusicPlaylist: (String) -> Unit,
    onCreateMusicPlaylist: () -> Unit,
    onDeleteMusicPlaylist: (Playlist) -> Unit,
    onOpenAllVideoPlaylists: (String?) -> Unit,
    onPlayVideoPlaylist: (List<String>) -> Unit,
    onCreateVideoPlaylist: () -> Unit,
    onDeleteVideoPlaylist: (VideoPlaylist) -> Unit
) {
    var importing by rememberSaveable { mutableStateOf(false) }
    if (importing) ImportPlaylistDialog { importing = false }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.medium,
            end = Spacing.medium,
            top = 8.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "import_playlist") {
            FilledTonalButton(onClick = { importing = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Import playlist link")
            }
        }
        item(key = "hub_music_playlists_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Music playlists",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onCreateMusicPlaylist,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (musicPlaylists.isEmpty()) {
            item(key = "hub_music_empty") {
                Surface(
                    onClick = onCreateMusicPlaylist,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No music playlists yet — tap to create your first music collection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.medium)
                    )
                }
            }
        } else {
            items(musicPlaylists.chunked(2), key = { row -> "mp_row_${row.first().id}" }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { pl ->
                        Box(modifier = Modifier.weight(1f)) {
                            PlaylistEditorialCard(
                                playlist = pl,
                                onClick = { onOpenMusicPlaylist(pl.id) },
                                onDelete = { onDeleteMusicPlaylist(pl) }
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Video playlists section
        item(key = "hub_video_playlists_header") {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.VideoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Video playlists",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onCreateVideoPlaylist,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (videoPlaylists.isEmpty()) {
            item(key = "hub_video_empty") {
                Surface(
                    onClick = onCreateVideoPlaylist,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Create your first video playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.medium)
                    )
                }
            }
        } else {
            items(videoPlaylists.chunked(2), key = { "vp_hub_${it.first().playlist.id}" }) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pair.forEach { vp ->
                        CompactVideoPlaylistTile(
                            modifier = Modifier.weight(1f),
                            playlist = vp,
                            onClick = { onOpenAllVideoPlaylists(vp.playlist.id) },
                            onPlay = {
                                val ids = vp.orderedEntries.map { it.videoId }
                                if (ids.isEmpty()) onOpenAllVideoPlaylists(vp.playlist.id) else onPlayVideoPlaylist(ids)
                            },
                            onDelete = { onDeleteVideoPlaylist(vp) }
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CleanAudioLoungeRow(
    item: VaultItem,
    showPlaylistOption: Boolean,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onCustomize: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val localFile = remember(item.localFilePath) {
        item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
    }
    val isOffline = localFile != null || item.downloadStatus == DownloadStatus.DOWNLOADED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            CoverArt(
                size = 54.dp,
                contentDescription = item.title,
                artworkUrl = item.thumbnailUrl,
                cornerRadius = 12.dp
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorite",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isOffline) Icons.Default.DownloadDone else Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = if (isOffline) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = buildString {
                        append(item.creator)
                        if (item.downloadStatus == DownloadStatus.DOWNLOADING) {
                            append(" · ${item.downloadProgress}%")
                        } else if (isOffline) {
                            append(" · Offline")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.downloadStatus == DownloadStatus.DOWNLOADING) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(18.dp),
                strokeWidth = 2.dp
            )
        }

        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options for ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VaultCardOverflowMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                showPlaylistOption = showPlaylistOption,
                showDownloadOption = !isOffline && item.downloadStatus != DownloadStatus.DOWNLOADING,
                onAddToPlaylist = onAddToPlaylist,
                onDownload = onDownload,
                onCustomize = onCustomize
            )
        }
    }
}

@Composable
private fun VaultCardOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    showPlaylistOption: Boolean,
    showDownloadOption: Boolean,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onCustomize: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (showPlaylistOption) {
            DropdownMenuItem(
                text = { Text("Add to Playlist") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                onClick = { onDismiss(); onAddToPlaylist() }
            )
        }
        if (showDownloadOption) {
            DropdownMenuItem(
                text = { Text("Download Offline") },
                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                onClick = { onDismiss(); onDownload() }
            )
        }
        DropdownMenuItem(
            text = { Text("Customize & Edit") },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
            onClick = { onDismiss(); onCustomize() }
        )
    }
}

@Composable
private fun VaultSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(46.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search your vault",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun CreateVaultItemDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, MediaType, String, String) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var creator by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var selectedTypeName by rememberSaveable { mutableStateOf(MediaType.VIDEO.name) }
    var titleError by rememberSaveable { mutableStateOf<String?>(null) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val selectedType = MediaType.entries.firstOrNull { it.name == selectedTypeName } ?: MediaType.VIDEO
    val hasUnsavedChanges = title.isNotBlank() || creator.isNotBlank() || url.isNotBlank() || notes.isNotBlank()

    fun requestDismiss() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    if (showDiscardConfirm) {
        ConfirmActionDialog(
            title = "Discard unsaved item?",
            message = "You have unsaved details in this form. Are you sure you want to leave?",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            isDestructive = true,
            onConfirm = {
                showDiscardConfirm = false
                onDismiss()
            },
            onDismiss = { showDiscardConfirm = false }
        )
    }

    AlertDialog(
        onDismissRequest = ::requestDismiss,
        title = { Text("Add to Vault") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.small)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    MediaType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedTypeName = type.name },
                            label = { Text(type.label) },
                            leadingIcon = if (selectedType == type) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; titleError = null },
                    label = { Text("Title *") },
                    isError = titleError != null,
                    supportingText = titleError?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creator,
                    onValueChange = { creator = it },
                    label = { Text("Author / Channel") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream or YouTube URL (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    titleError = "Title is required"
                } else {
                    onSave(title, creator, selectedType, url, notes)
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = ::requestDismiss) { Text("Cancel") }
        }
    )
}
