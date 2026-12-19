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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.VideoItem
import com.example.mediavaultapp.presentation.theme.Spacing
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

@Stable
class VideoPlaybackBridge {
    var togglePlayPause: () -> Unit = {}
    var pause: () -> Unit = {}
    var stopAll: () -> Unit = {}
}

@Composable
fun GlobalVideoPlayerOverlay(
    uiState: GlobalVideoUiState,
    playbackBridge: VideoPlaybackBridge,
    hasActiveAudioSession: Boolean,
    shouldPauseForMusic: Boolean,
    onSwitchToAudioPlayer: () -> Unit,
    onMinimize: () -> Unit,
    onVideoEnded: () -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onToggleSubscribe: () -> Unit,
    onSaveToVault: () -> Unit,
    onDownloadVideo: (Boolean) -> Unit,
    onToggleOfflineMode: () -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onEmbedError: () -> Unit,
    onCustomizeVaultItem: ((String) -> Unit)? = null
) {
    if (!uiState.hasActiveVideo) {
        LaunchedEffect(Unit) {
            playbackBridge.togglePlayPause = {}
            playbackBridge.pause = {}
            playbackBridge.stopAll = {}
        }
        return
    }

    val activeVideoId = uiState.activeVideoId
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeYtPlayer by remember { mutableStateOf<YouTubePlayer?>(null) }
    val offline by rememberUpdatedState(uiState.useOfflinePlayer)
    var streamState by remember { mutableStateOf<PlayerConstants.PlayerState?>(null) }
    var stalled by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(activeVideoId, offline, streamState, retry, uiState.playlistRestart) {
        stalled = false
        if (!offline && activeVideoId != null &&
            (streamState == null || streamState == PlayerConstants.PlayerState.BUFFERING ||
                streamState == PlayerConstants.PlayerState.UNSTARTED)
        ) {
            delay(15000)
            stalled = true
        }
    }
    var youTubePlayerViewRef by remember { mutableStateOf<YouTubePlayerView?>(null) }
    val offlineController = remember { OfflineVideoController() }

    var showDownloadFormatDialog by rememberSaveable { mutableStateOf(false) }
    var descriptionExpanded by rememberSaveable(activeVideoId ?: uiState.localVaultItemId) { mutableStateOf(false) }
    var iframeFullscreenView by remember { mutableStateOf<View?>(null) }
    var exitIframeFullscreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isManualLandscapeFullscreen by rememberSaveable { mutableStateOf(false) }

    val isAnyFullscreen = uiState.isExpanded && (iframeFullscreenView != null || isManualLandscapeFullscreen)

    // Wire the unified playback bridge so UnifiedMiniPlayerBar controls BOTH offline MP4 & online YouTube!
    LaunchedEffect(uiState.useOfflinePlayer, uiState.isPlaying, activeYtPlayer) {
        playbackBridge.togglePlayPause = {
            if (uiState.useOfflinePlayer) {
                offlineController.togglePlayPause()
                onPlaybackStateChanged(offlineController.isPlaying)
            } else {
                if (uiState.isPlaying) activeYtPlayer?.pause() else activeYtPlayer?.play()
            }
        }
        playbackBridge.pause = {
            if (uiState.useOfflinePlayer) {
                offlineController.pause()
                onPlaybackStateChanged(false)
            } else {
                activeYtPlayer?.pause()
            }
        }
        playbackBridge.stopAll = {
            offlineController.stopAndRelease()
            activeYtPlayer?.pause()
        }
    }

    // Pause YouTube if switching to Offline MP4, or pause Offline MP4 if switching to YouTube
    LaunchedEffect(uiState.useOfflinePlayer) {
        if (uiState.useOfflinePlayer) {
            activeYtPlayer?.pause()
        } else {
            offlineController.pause()
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            offlineController.stopAndRelease()
            youTubePlayerViewRef?.let { view ->
                lifecycleOwner.lifecycle.removeObserver(view)
                view.release()
            }
            youTubePlayerViewRef = null
            activeYtPlayer = null
        }
    }

    LaunchedEffect(activeVideoId, activeYtPlayer, offline, uiState.playlistRestart, retry) {
        if (!offline && !activeVideoId.isNullOrBlank()) {
            streamState = null
            activeYtPlayer?.loadVideo(activeVideoId, 0f)
        }
    }

    LaunchedEffect(shouldPauseForMusic) {
        if (shouldPauseForMusic) {
            playbackBridge.pause()
        }
    }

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

    BackHandler(enabled = uiState.isExpanded) {
        when {
            iframeFullscreenView != null -> {
                exitIframeFullscreen?.invoke()
                iframeFullscreenView = null
            }
            isManualLandscapeFullscreen -> {
                isManualLandscapeFullscreen = false
            }
            else -> onMinimize()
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

    // Reusable persistent player surface (kept alive in both Expanded & 1dp Minimized host)
    val livePlayerSurface: @Composable (Modifier, Boolean) -> Unit = { mod, showControls ->
        Box(modifier = mod.background(Color.Black)) {
            if (uiState.useOfflinePlayer && uiState.localOfflineFilePath != null) {
                OfflineMp4VideoPlayer(
                    filePath = uiState.localOfflineFilePath,
                    controller = offlineController,
                    isFullscreen = isManualLandscapeFullscreen,
                    showOverlayControls = showControls,
                    onToggleFullscreen = { isManualLandscapeFullscreen = !isManualLandscapeFullscreen },
                    onCompletion = onVideoEnded,
                    onPlayingStateChange = onPlaybackStateChanged,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!activeVideoId.isNullOrBlank()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val existing = youTubePlayerViewRef
                        if (existing != null) {
                            (existing.parent as? ViewGroup)?.removeView(existing)
                            existing
                        } else {
                            YouTubePlayerView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                enableAutomaticInitialization = false
                                youTubePlayerViewRef = this
                                lifecycleOwner.lifecycle.addObserver(this)

                                addFullscreenListener(object : FullscreenListener {
                                    override fun onEnterFullscreen(
                                        fullscreenView: View,
                                        exitFullscreen: () -> Unit
                                    ) {
                                        iframeFullscreenView = fullscreenView
                                        exitIframeFullscreen = exitFullscreen
                                    }

                                    override fun onExitFullscreen() {
                                        iframeFullscreenView = null
                                        exitIframeFullscreen = null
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
                                            activeYtPlayer = youTubePlayer
                                        }

                                        override fun onStateChange(
                                            youTubePlayer: YouTubePlayer,
                                            state: PlayerConstants.PlayerState
                                        ) {
                                            if (!offline) {
                                                streamState = state
                                                if (state == PlayerConstants.PlayerState.ENDED) onVideoEnded()
                                                onPlaybackStateChanged(state == PlayerConstants.PlayerState.PLAYING)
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
                    }
                )
            }
        }
    }

    if (uiState.isExpanded) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isAnyFullscreen) Modifier else Modifier.statusBarsPadding())
            ) {
                if (!isAnyFullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onMinimize) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Minimize video",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = if (uiState.useOfflinePlayer) "Offline Video" else "YouTube Player",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (hasActiveAudioSession) {
                                Surface(
                                    onClick = onSwitchToAudioPlayer,
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Audio",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { isManualLandscapeFullscreen = true }) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen")
                            }
                        }
                    }
                }

                val playerMod = if (isManualLandscapeFullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                }

                Box(modifier = playerMod) {
                    livePlayerSurface(Modifier.fillMaxSize(), true)
                    if (isManualLandscapeFullscreen && !uiState.useOfflinePlayer) {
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
                        item(key = "video_meta") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Spacing.medium)
                            ) {
                                AnimatedVisibility(visible = (uiState.embedRestricted || stalled) && !offline) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = Spacing.medium)
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.medium)) {
                                            Text(
                                                text = if (uiState.embedRestricted) "This video can’t play in the embedded player."
                                                else "YouTube is taking longer than usual to respond.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(Modifier.height(Spacing.small))
                                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                                                if (!uiState.embedRestricted) {
                                                    Button(onClick = { retry++ }) { Text("Retry") }
                                                }
                                                if (!activeVideoId.isNullOrBlank()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            val url = "https://www.youtube.com/watch?v=$activeVideoId"
                                                            runCatching {
                                                                activeYtPlayer?.pause()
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
                                                if (channelKey.isNotBlank() && !activeVideoId.isNullOrBlank()) {
                                                    onMinimize()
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
                                    if (!activeVideoId.isNullOrBlank()) {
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
                                            if (uiState.localOfflineFilePath?.endsWith(".mp4", ignoreCase = true) == true &&
                                                !activeVideoId.isNullOrBlank()
                                            ) {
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
                                                    onClick = { if (!activeVideoId.isNullOrBlank()) showDownloadFormatDialog = true }
                                                )
                                            }
                                        }
                                        else -> {
                                            if (!activeVideoId.isNullOrBlank()) {
                                                VideoActionPill(
                                                    label = if (uiState.downloadStatus == DownloadStatus.FAILED) "Retry" else "Download",
                                                    icon = Icons.Default.Download,
                                                    onClick = { showDownloadFormatDialog = true }
                                                )
                                            }
                                        }
                                    }

                                    if (!activeVideoId.isNullOrBlank()) {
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
                                                    putExtra(Intent.EXTRA_TEXT, "https://youtu.be/$activeVideoId")
                                                }
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(shareIntent, "Share video"))
                                                }
                                            }
                                        )
                                    }

                                    val customizableId = uiState.localVaultItemId?.takeIf { uiState.isSavedInVault }
                                    if (customizableId != null && onCustomizeVaultItem != null) {
                                        VideoActionPill(
                                            label = "Customize",
                                            icon = Icons.Default.Tune,
                                            onClick = {
                                                onMinimize()
                                                onCustomizeVaultItem(customizableId)
                                            }
                                        )
                                    }
                                }

                                if (uiState.downloadStatus == DownloadStatus.DOWNLOADING) {
                                    Spacer(Modifier.height(Spacing.small))
                                    LinearProgressIndicator(
                                        progress = { (uiState.downloadProgress / 100f).coerceIn(0.05f, 1f) },
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                    )
                                }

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
                            OverlayRelatedVideoRow(
                                video = related,
                                onClick = { onSelectRelated(related) },
                                onChannelClick = {
                                    val chKey = related.channelId ?: related.channelTitle
                                    if (chKey.isNotBlank()) {
                                        onMinimize()
                                        onOpenChannel(chKey, related.channelTitle)
                                    }
                                }
                            )
                        }
                    }
                }
            }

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
    } else {
        // Keep the live player surface mounted at 1dp (effectively invisible at 0.01 alpha so Android
        // keeps the SurfaceView/WebView active without dropping frames or resetting timestamps),
        // while UnifiedMiniPlayerBar renders a crisp, clean HD thumbnail with zero squished HTML icons!
        Box(
            modifier = Modifier
                .size(1.dp)
                .alpha(0.01f)
        ) {
            livePlayerSurface(Modifier.fillMaxSize(), false)
        }
    }
}

@Composable
private fun OverlayRelatedVideoRow(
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

@Composable
internal fun VideoActionPill(
    label: String,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bgColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leading != null) {
            leading()
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = fgColor,
            maxLines = 1
        )
    }
}

private fun Context.findOwnerActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
