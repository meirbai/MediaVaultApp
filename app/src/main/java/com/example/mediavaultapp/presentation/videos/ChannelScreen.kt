@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.videos

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.theme.Spacing

@Composable
fun ChannelRoute(
    onBack: () -> Unit,
    onPlayVideo: (String) -> Unit,
    viewModel: ChannelViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ChannelScreen(
        uiState = uiState,
        onBack = onBack,
        onPlayVideo = onPlayVideo,
        onToggleSubscribe = viewModel::onToggleSubscribe,
        onDownloadVideo = viewModel::onDownloadVideo,
        onRetry = viewModel::onRetry,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun ChannelScreen(
    uiState: ChannelUiState,
    onBack: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onToggleSubscribe: () -> Unit,
    onDownloadVideo: (VideoItem, Boolean) -> Unit,
    onRetry: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var bioExpanded by rememberSaveable { mutableStateOf(false) }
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = uiState.channel?.title ?: "Channel", onBack = onBack)
        }
    ) { padding ->
        when {
            uiState.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            uiState.error != null -> ErrorState(
                message = uiState.error,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            else -> {
                val ch = uiState.channel ?: return@Scaffold
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = Spacing.large)
                ) {
                    item(key = "channel_header") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!ch.bannerUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ch.bannerUrl,
                                    contentDescription = "${ch.title} banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Spacing.large),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ChannelAvatar(
                                    name = ch.title,
                                    avatarUrl = ch.avatarUrl,
                                    sizeDp = 76
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                val subLine = listOfNotNull(
                                    ch.subscriberCountText,
                                    "${ch.videos.size} videos"
                                ).joinToString(" • ")
                                Text(
                                    text = subLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (ch.description.isNotBlank()) {
                                    Spacer(Modifier.height(Spacing.small))
                                    Text(
                                        text = ch.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = if (bioExpanded) 12 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .animateContentSize()
                                            .clickable { bioExpanded = !bioExpanded }
                                    )
                                }
                                Spacer(Modifier.height(Spacing.medium))
                                if (uiState.isSubscribed) {
                                    FilledTonalButton(
                                        onClick = onToggleSubscribe,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.fillMaxWidth(0.65f).heightIn(min = 42.dp)
                                    ) {
                                        Text("Subscribed")
                                    }
                                } else {
                                    Button(
                                        onClick = onToggleSubscribe,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.fillMaxWidth(0.65f).heightIn(min = 42.dp)
                                    ) {
                                        Text("Subscribe")
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Videos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.medium, vertical = 12.dp)
                            )
                        }
                    }

                    items(ch.videos, key = { it.id }) { video ->
                        val statusPair = uiState.vaultStatuses[video.id]
                        ChannelVideoCard(
                            video = video,
                            downloadStatus = statusPair?.first,
                            downloadProgress = statusPair?.second ?: 0,
                            onPlay = { video.youtubeVideoId?.let(onPlayVideo) },
                            onDownload = { pendingDownloadVideo = video }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelVideoCard(
    video: VideoItem,
    downloadStatus: DownloadStatus?,
    downloadProgress: Int,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    val placeholder = painterResource(R.drawable.video_img)
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = 6.dp)
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = video.bestThumbnailUrl,
                    placeholder = placeholder,
                    error = placeholder,
                    fallback = placeholder,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                video.durationText?.let { dur ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = dur,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val meta = listOfNotNull(video.viewCountText, video.publishedAt).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            when (downloadStatus) {
                DownloadStatus.DOWNLOADING -> {
                    Box(
                        modifier = Modifier.size(40.dp),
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
                    IconButton(onClick = onDownload) {
                        Icon(
                            imageVector = Icons.Default.DownloadDone,
                            contentDescription = "Downloaded",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                else -> {
                    IconButton(onClick = onDownload) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download video"
                        )
                    }
                }
            }
        }
    }
}
