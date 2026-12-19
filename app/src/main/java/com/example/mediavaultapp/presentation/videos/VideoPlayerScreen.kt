@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.videos

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.theme.Spacing
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

@Composable
fun VideoPlayerRoute(
    onBack: () -> Unit,
    onOpenChannel: (String, String) -> Unit,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    VideoPlayerScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenChannel = onOpenChannel,
        onToggleSubscribe = viewModel::onToggleSubscribe,
        onSaveToVault = viewModel::onSaveToVault,
        onDownloadVideo = viewModel::onDownloadVideo,
        onToggleOfflineMode = viewModel::onToggleOfflineMode,
        onSelectRelated = viewModel::onSelectRelatedVideo,
        onEmbedError = viewModel::onEmbedError,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun VideoPlayerScreen(
    uiState: VideoPlayerUiState,
    onBack: () -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onToggleSubscribe: () -> Unit,
    onSaveToVault: () -> Unit,
    onDownloadVideo: (Boolean) -> Unit,
    onToggleOfflineMode: () -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onEmbedError: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val snackbarHostState = remember { SnackbarHostState() }

    var showDownloadFormatDialog by rememberSaveable { mutableStateOf(false) }
    var descriptionExpanded by rememberSaveable(uiState.activeVideoId) { mutableStateOf(false) }
    var iframeFullscreenView by remember { mutableStateOf<View?>(null) }
    var exitIframeFullscreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isManualLandscapeFullscreen by rememberSaveable { mutableStateOf(false) }

    val isAnyFullscreen = iframeFullscreenView != null || isManualLandscapeFullscreen

    DisposableEffect(isAnyFullscreen) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isAnyFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && isAnyFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val window = activity.window
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = isAnyFullscreen) {
        if (iframeFullscreenView != null) {
            exitIframeFullscreen?.invoke()
            iframeFullscreenView = null
        } else {
            isManualLandscapeFullscreen = false
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (showDownloadFormatDialog) {
        YouTubeDownloadDialog(
            videoTitle = uiState.video?.title ?: "YouTube Video",
            onDismiss = { showDownloadFormatDialog = false },
            onSelectVideoMp4 = {
                showDownloadFormatDialog = false
                onDownloadVideo(false)
            },
            onSelectAudioM4a = {
                showDownloadFormatDialog = false
                onDownloadVideo(true)
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isAnyFullscreen) {
                    AppTopBar(title = "YouTube Player", onBack = onBack) {
                        IconButton(onClick = { isManualLandscapeFullscreen = true }) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Enter fullscreen")
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isAnyFullscreen) Modifier else Modifier.padding(padding))
            ) {
                val playerModifier = if (isManualLandscapeFullscreen) {
                    Modifier.fillMaxSize().background(Color.Black)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
                }

                Box(modifier = playerModifier) {
                    if (uiState.useOfflinePlayer && uiState.localOfflineFilePath != null) {
                        OfflineMp4VideoPlayer(
                            filePath = uiState.localOfflineFilePath,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (uiState.activeVideoId.isNotBlank()) {
                        InAppYouTubePlayer(
                            videoId = uiState.activeVideoId,
                            onEmbedError = onEmbedError,
                            onEnterFullscreen = { view, exitFn ->
                                iframeFullscreenView = view
                                exitIframeFullscreen = exitFn
                            },
                            onExitFullscreen = {
                                iframeFullscreenView = null
                                exitIframeFullscreen = null
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (isManualLandscapeFullscreen) {
                        Surface(
                            onClick = { isManualLandscapeFullscreen = false },
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FullscreenExit,
                                    contentDescription = "Exit fullscreen",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                if (!isManualLandscapeFullscreen) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = Spacing.large)
                    ) {
                        item(key = "details") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Spacing.medium)
                            ) {
                                AnimatedVisibility(visible = uiState.embedRestricted) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = Spacing.medium)
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.medium)) {
                                            Text(
                                                text = "The uploader restricted embedded WebView playback for this video. You can download the MP4 below or open it in YouTube.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(Modifier.height(Spacing.small))
                                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                                                Button(onClick = { showDownloadFormatDialog = true }) {
                                                    Icon(Icons.Default.Download, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Download MP4")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        val url = "https://www.youtube.com/watch?v=${uiState.activeVideoId}"
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                        }
                                                    }
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("YouTube")
                                                }
                                            }
                                        }
                                    }
                                }

                                val title = uiState.video?.title ?: "Loading video..."
                                val channel = uiState.video?.channelTitle ?: "YouTube"
                                val channelKey = uiState.video?.channelId ?: channel

                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(12.dp))

                                // Interactive Channel Row + Subscribe Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (channelKey.isNotBlank()) {
                                                    onOpenChannel(channelKey, channel)
                                                }
                                            }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        ChannelAvatar(
                                            name = channel,
                                            avatarUrl = uiState.video?.channelAvatarUrl,
                                            sizeDp = 42
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = channel,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = uiState.video?.subscriberCountText ?: "Tap to view channel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(Spacing.small))
                                    if (uiState.isChannelSubscribed) {
                                        FilledTonalButton(
                                            onClick = onToggleSubscribe,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.heightIn(min = 38.dp)
                                        ) {
                                            Text("Subscribed")
                                        }
                                    } else {
                                        Button(
                                            onClick = onToggleSubscribe,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.heightIn(min = 38.dp)
                                        ) {
                                            Text("Subscribe")
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                // Clean single-row uniform YouTube-style action pill bar
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (uiState.downloadStatus) {
                                        DownloadStatus.DOWNLOADING -> {
                                            VideoActionPill(
                                                label = "${uiState.downloadProgress}%",
                                                highlighted = true,
                                                leading = {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                },
                                                onClick = {}
                                            )
                                        }
                                        DownloadStatus.DOWNLOADED -> {
                                            if (uiState.localOfflineFilePath?.endsWith(".mp4") == true) {
                                                VideoActionPill(
                                                    label = if (uiState.useOfflinePlayer) "Go Online" else "Offline MP4",
                                                    icon = Icons.Default.OfflinePin,
                                                    highlighted = uiState.useOfflinePlayer,
                                                    onClick = onToggleOfflineMode
                                                )
                                            } else {
                                                VideoActionPill(
                                                    label = "Offline",
                                                    icon = Icons.Default.DownloadDone,
                                                    highlighted = true,
                                                    onClick = { showDownloadFormatDialog = true }
                                                )
                                            }
                                        }
                                        else -> {
                                            VideoActionPill(
                                                label = "Download",
                                                icon = Icons.Default.Download,
                                                onClick = { showDownloadFormatDialog = true }
                                            )
                                        }
                                    }

                                    VideoActionPill(
                                        label = if (uiState.isSavedInVault) "Saved" else "Save",
                                        icon = if (uiState.isSavedInVault) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                                        highlighted = uiState.isSavedInVault,
                                        onClick = { if (!uiState.isSavedInVault) onSaveToVault() }
                                    )

                                    VideoActionPill(
                                        label = "Share",
                                        icon = Icons.Default.Share,
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${uiState.activeVideoId}")
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(shareIntent, "Share video"))
                                            }
                                        }
                                    )
                                }

                                if (uiState.downloadStatus == DownloadStatus.DOWNLOADING) {
                                    Spacer(Modifier.height(Spacing.small))
                                    LinearProgressIndicator(
                                        progress = { (uiState.downloadProgress / 100f).coerceIn(0.05f, 1f) },
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                    )
                                }

                                // Expandable YouTube Description Box
                                Spacer(Modifier.height(Spacing.medium))
                                val metaLine = listOfNotNull(
                                    uiState.video?.viewCountText,
                                    uiState.video?.publishedAt
                                ).joinToString("  •  ")
                                val descText = uiState.video?.description.orEmpty()

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { descriptionExpanded = !descriptionExpanded }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        if (metaLine.isNotBlank()) {
                                            Text(
                                                text = metaLine,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        Text(
                                            text = descText.ifBlank { "No description provided for this video." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (descText.length > 110) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = if (descriptionExpanded) "Show less" else "...more",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                if (uiState.relatedVideos.isNotEmpty()) {
                                    Spacer(Modifier.height(Spacing.large))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(Spacing.medium))
                                    Text(
                                        text = "Up Next",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        items(uiState.relatedVideos, key = { it.id }) { related ->
                            RelatedVideoRow(
                                video = related,
                                onClick = { onSelectRelated(related) },
                                onChannelClick = {
                                    val chKey = related.channelId ?: related.channelTitle
                                    if (chKey.isNotBlank()) onOpenChannel(chKey, related.channelTitle)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Native YouTube IFrame Fullscreen Container Overlay
        val fsView = iframeFullscreenView
        if (fsView != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    if (fsView.parent !== container) {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        container.removeAllViews()
                        container.addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun YouTubeDownloadDialog(
    videoTitle: String,
    onDismiss: () -> Unit,
    onSelectVideoMp4: () -> Unit,
    onSelectAudioM4a: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download from YouTube") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Text(
                    text = videoTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(Spacing.xs))
                Button(
                    onClick = onSelectVideoMp4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null)
                    Spacer(Modifier.width(Spacing.small))
                    Text("Video (MP4 • Offline Watch)")
                }
                FilledTonalButton(
                    onClick = onSelectAudioM4a,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(Modifier.width(Spacing.small))
                    Text("Audio Only (M4A • Music/Podcast)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun InAppYouTubePlayer(
    videoId: String,
    onEmbedError: () -> Unit,
    onEnterFullscreen: (View, () -> Unit) -> Unit = { _, _ -> },
    onExitFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var playerInstance by remember { mutableStateOf<YouTubePlayer?>(null) }
    var loadedId by remember { mutableStateOf("") }
    var playerViewRef by remember { mutableStateOf<YouTubePlayerView?>(null) }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            playerViewRef?.let { view ->
                lifecycleOwner.lifecycle.removeObserver(view)
                view.release()
            }
        }
    }

    LaunchedEffect(videoId, playerInstance) {
        val player = playerInstance
        if (player != null && videoId.isNotBlank() && loadedId != videoId) {
            loadedId = videoId
            player.loadVideo(videoId, 0f)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                enableAutomaticInitialization = false
                playerViewRef = this
                lifecycleOwner.lifecycle.addObserver(this)

                addFullscreenListener(object : FullscreenListener {
                    override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) {
                        onEnterFullscreen(fullscreenView, exitFullscreen)
                    }

                    override fun onExitFullscreen() {
                        onExitFullscreen()
                    }
                })

                val options = IFramePlayerOptions.Builder(ctx)
                    .controls(1)
                    .rel(0)
                    .fullscreen(1)
                    .build()

                initialize(
                    object : AbstractYouTubePlayerListener() {
                        override fun onReady(youTubePlayer: YouTubePlayer) {
                            playerInstance = youTubePlayer
                            if (videoId.isNotBlank()) {
                                loadedId = videoId
                                youTubePlayer.loadVideo(videoId, 0f)
                            }
                        }

                        override fun onError(
                            youTubePlayer: YouTubePlayer,
                            error: PlayerConstants.PlayerError
                        ) {
                            if (error == PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER) {
                                onEmbedError()
                            }
                        }
                    },
                    options
                )
            }
        }
    )
}

@Composable
fun ChannelAvatar(
    name: String,
    avatarUrl: String?,
    sizeDp: Int = 36
) {
    if (!avatarUrl.isNullOrBlank()) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
    } else {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = name.firstOrNull()?.uppercase() ?: "Y",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun RelatedVideoRow(
    video: VideoItem,
    onClick: () -> Unit,
    onChannelClick: () -> Unit
) {
    val placeholder = painterResource(R.drawable.video_img)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(152.dp)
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
                        .padding(6.dp)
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
        Spacer(Modifier.width(Spacing.medium))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = video.channelTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onChannelClick)
            )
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
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
