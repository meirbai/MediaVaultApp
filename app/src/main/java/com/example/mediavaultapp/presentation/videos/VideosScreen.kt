@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.videos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.data.remote.extractYouTubeVideoId
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.SearchField
import com.example.mediavaultapp.presentation.theme.Spacing

private val VIDEO_TOPICS = listOf("Lofi Mix", "Kotlin Compose", "Music Videos", "Tech Review", "Nature 4K", "Podcast")

@Composable
fun VideosRoute(
    onBack: () -> Unit,
    onPlayYouTubeVideo: (String) -> Unit,
    onPlayPlaylist: (List<String>) -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onOpenVaultItem: (String) -> Unit,
    viewModel: VideosViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val playlistModel: VideoPlaylistsViewModel = hiltViewModel()
    val playlists by playlistModel.playlists.collectAsStateWithLifecycle()
    var browsing by rememberSaveable { mutableStateOf(false) }
    var target by remember { mutableStateOf<VideoItem?>(null) }
    if (browsing) {
        VideoPlaylistsScreen(playlists, { browsing = false }, { playlistModel.createPlaylist(it, null) },
            playlistModel::deletePlaylist, playlistModel::removeFromPlaylist, onPlayPlaylist, status = playlistModel.status.collectAsStateWithLifecycle().value, reload = playlistModel::reload)
        return
    }
    target?.let { video ->
        val entry = PlaylistVideo(requireNotNull(video.youtubeVideoId), video.title)
        VideoPlaylistPicker(playlists, entry.id,
            onCreate = { playlistModel.createPlaylist(it, entry); target = null },
            onAdd = { playlistModel.addToPlaylist(it, entry); target = null },
            onDismiss = { target = null })
    }
    VideosScreen(
        onOpenPlaylists = { browsing = true },
        onAddToPlaylist = { target = it },
        uiState = uiState,
        onBack = onBack,
        onSearchChange = viewModel::onSearchChange,
        onSearchSubmit = viewModel::onSearchSubmit,
        onClearSearch = viewModel::onClearSearch,
        onTopicClick = viewModel::onTopicClick,
        onRetry = viewModel::onRetry,
        onPlayVideo = { video ->
            video.youtubeVideoId?.let(onPlayYouTubeVideo)
        },
        onOpenChannel = onOpenChannel,
        onSaveVideo = viewModel::onSaveVideo,
        onDownloadVideo = viewModel::onDownloadVideo,
        onOpenVaultItem = onOpenVaultItem,
        onAddYouTubeUrl = { url, onDone ->
            val extractedId = extractYouTubeVideoId(url)
            viewModel.onAddYouTubeUrl(url) {
                onDone()
                if (!extractedId.isNullOrBlank()) {
                    onPlayYouTubeVideo(extractedId)
                }
            }
        },
        onClearUrlError = viewModel::onClearUrlError,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun VideosScreen(
    onOpenPlaylists: () -> Unit,
    onAddToPlaylist: (VideoItem) -> Unit,
    uiState: VideosUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onTopicClick: (String) -> Unit,
    onRetry: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onSaveVideo: (VideoItem) -> Unit,
    onDownloadVideo: (VideoItem, Boolean) -> Unit,
    onOpenVaultItem: (String) -> Unit,
    onAddYouTubeUrl: (String, () -> Unit) -> Unit,
    onClearUrlError: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddUrlDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardUrlConfirm by rememberSaveable { mutableStateOf(false) }
    var youtubeUrlInput by rememberSaveable { mutableStateOf("") }
    var pendingDownloadVideo by remember { mutableStateOf<VideoItem?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    pendingDownloadVideo?.let { target ->
        YouTubeDownloadDialog(
            videoTitle = target.title,
            onDismiss = { pendingDownloadVideo = null },
            onSelectVideoMp4 = {
                onDownloadVideo(target, false)
                pendingDownloadVideo = null
            },
            onSelectAudioM4a = {
                onDownloadVideo(target, true)
                pendingDownloadVideo = null
            }
        )
    }

    fun requestCloseUrlDialog() {
        if (uiState.isResolvingUrl) return
        if (youtubeUrlInput.isNotBlank()) {
            showDiscardUrlConfirm = true
        } else {
            showAddUrlDialog = false
            onClearUrlError()
        }
    }

    if (showDiscardUrlConfirm) {
        ConfirmActionDialog(
            title = "Discard link?",
            message = "You haven't opened this YouTube link yet. Are you sure you want to close?",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            isDestructive = true,
            onConfirm = {
                showDiscardUrlConfirm = false
                youtubeUrlInput = ""
                showAddUrlDialog = false
                onClearUrlError()
            },
            onDismiss = { showDiscardUrlConfirm = false }
        )
    }

    if (showAddUrlDialog) {
        AlertDialog(
            onDismissRequest = ::requestCloseUrlDialog,
            title = { Text("Open YouTube link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    Text(
                        "The video will also be saved to My Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = youtubeUrlInput,
                        onValueChange = {
                            youtubeUrlInput = it
                            onClearUrlError()
                        },
                        label = { Text("YouTube URL") },
                        placeholder = { Text("https://youtu.be/...") },
                        isError = uiState.urlError != null,
                        supportingText = uiState.urlError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isResolvingUrl,
                    onClick = {
                        onAddYouTubeUrl(youtubeUrlInput) {
                            youtubeUrlInput = ""
                            showAddUrlDialog = false
                        }
                    }
                ) {
                    if (uiState.isResolvingUrl) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Play & Save")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isResolvingUrl,
                    onClick = ::requestCloseUrlDialog
                ) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "YouTube", onBack = onBack) {
                IconButton(onClick = { showAddUrlDialog = true }) {
                    Icon(Icons.Default.AddLink, contentDescription = "Paste YouTube link")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SearchField(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                onSearch = onSearchSubmit,
                onClear = onClearSearch,
                placeholder = "Search YouTube videos or channels",
                modifier = Modifier.padding(top = Spacing.xs)
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Spacing.medium, vertical = Spacing.small),
                horizontalArrangement = Arrangement.spacedBy(Spacing.small)
            ) {
                item(key = "playlists") {
                    AssistChip(onClick = onOpenPlaylists, label = { Text("Video playlists") })
                }
                item(key = "paste_link") {
                    AssistChip(
                        onClick = { showAddUrlDialog = true },
                        leadingIcon = {
                            Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("Paste Link") }
                    )
                }
                items(VIDEO_TOPICS, key = { it }) { topic ->
                    FilterChip(
                        selected = uiState.activeTopic == topic,
                        onClick = { onTopicClick(topic) },
                        label = { Text(topic) }
                    )
                }
            }

            if (uiState.subscribedChannels.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = Spacing.medium, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(uiState.subscribedChannels, key = { it.channelId }) { ch ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenChannel(ch.channelId, ch.title) }
                                .padding(vertical = 4.dp)
                        ) {
                            ChannelAvatar(name = ch.title, avatarUrl = ch.avatarUrl, sizeDp = 44)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ch.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            when (val state = uiState.loadState) {
                VideoLoadState.Loading -> LoadingState()
                is VideoLoadState.Error -> ErrorState(message = state.message, onRetry = onRetry)
                is VideoLoadState.Success -> {
                    AnimatedVisibility(visible = state.isFromCache) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.medium, vertical = Spacing.xs)
                        ) {
                            Text(
                                text = stringResource(R.string.offline_cache_banner),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)
                            )
                        }
                    }
                    if (state.items.isEmpty()) {
                        EmptyState(
                            icon = Icons.Default.VideoLibrary,
                            title = "No videos found",
                            message = "Try a different keyword or paste any YouTube link directly.",
                            actionLabel = "Paste YouTube URL",
                            onAction = { showAddUrlDialog = true }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = Spacing.medium,
                                end = Spacing.medium,
                                top = Spacing.xs,
                                bottom = Spacing.large
                            ),
                            verticalArrangement = Arrangement.spacedBy(Spacing.medium)
                        ) {
                            items(state.items, key = { it.id }) { video ->
                                val statusPair = uiState.vaultStatuses[video.id]
                                YouTubeFeedCard(
                                    video = video,
                                    downloadStatus = statusPair?.first,
                                    downloadProgress = statusPair?.second ?: 0,
                                    onPlay = { onPlayVideo(video) },
                                    onChannelClick = {
                                        val chKey = video.channelId ?: video.channelTitle
                                        if (chKey.isNotBlank()) {
                                            onOpenChannel(chKey, video.channelTitle)
                                        }
                                    },
                                    onDownloadClick = { pendingDownloadVideo = video },
                                    onAddToPlaylist = { onAddToPlaylist(video) },
                                    onSave = { onSaveVideo(video) },
                                    onOpenInVault = { onOpenVaultItem(video.id) }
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
private fun YouTubeFeedCard(
    video: VideoItem,
    downloadStatus: DownloadStatus?,
    downloadProgress: Int,
    onPlay: () -> Unit,
    onChannelClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSave: () -> Unit,
    onOpenInVault: () -> Unit
) {
    val placeholder = painterResource(R.drawable.video_img)
    val isSaved = downloadStatus != null

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = video.bestThumbnailUrl,
                    placeholder = placeholder,
                    error = placeholder,
                    fallback = placeholder,
                    contentDescription = "Thumbnail for ${video.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                video.durationText?.let { duration ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onChannelClick)
                ) {
                    ChannelAvatar(
                        name = video.channelTitle,
                        avatarUrl = video.channelAvatarUrl,
                        sizeDp = 40
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = video.channelTitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClick = onChannelClick)
                    )
                    val metaParts = listOfNotNull(video.viewCountText, video.publishedAt)
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onAddToPlaylist, enabled = video.youtubeVideoId != null) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add to playlist")
                }
                Spacer(Modifier.weight(1f))
                when (downloadStatus) {
                    DownloadStatus.DOWNLOADING -> {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { (downloadProgress / 100f).coerceIn(0.08f, 1f) },
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    DownloadStatus.DOWNLOADED -> {
                        IconButton(
                            onClick = onOpenInVault,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DownloadDone,
                                contentDescription = "Downloaded offline",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    else -> {
                        IconButton(
                            onClick = onDownloadClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Download video",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                IconButton(
                    onClick = if (isSaved) onOpenInVault else onSave,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                        contentDescription = if (isSaved) "Saved in Vault" else "Save to Vault",
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
