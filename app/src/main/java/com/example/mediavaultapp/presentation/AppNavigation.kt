package com.example.mediavaultapp.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.presentation.audiobooks.AudiobooksRoute
import com.example.mediavaultapp.presentation.auth.AuthRoute
import com.example.mediavaultapp.presentation.detail.DetailRoute
import com.example.mediavaultapp.presentation.favorites.FavoritesRoute
import com.example.mediavaultapp.presentation.home.HomeRoute
import com.example.mediavaultapp.presentation.list.LibraryRoute
import com.example.mediavaultapp.presentation.music.MusicStudioRoute
import com.example.mediavaultapp.presentation.music.PlaylistDetailRoute
import com.example.mediavaultapp.presentation.player.ActiveMediaSlot
import com.example.mediavaultapp.presentation.player.AudioPlayerViewModel
import com.example.mediavaultapp.presentation.player.FullScreenAudioPlayerOverlay
import com.example.mediavaultapp.presentation.player.UnifiedMiniPlayerBar
import com.example.mediavaultapp.presentation.settings.SettingsRoute
import com.example.mediavaultapp.presentation.vault.VaultDetailRoute
import com.example.mediavaultapp.presentation.vault.VaultRoute
import com.example.mediavaultapp.presentation.videos.ChannelRoute
import com.example.mediavaultapp.presentation.videos.GlobalVideoPlayerOverlay
import com.example.mediavaultapp.presentation.videos.GlobalVideoPlayerViewModel
import com.example.mediavaultapp.presentation.videos.VideoPlaybackBridge
import com.example.mediavaultapp.presentation.videos.VideoPlayerRoute
import com.example.mediavaultapp.presentation.videos.VideosRoute

private val TOP_LEVEL_ROUTES = setOf(Routes.HOME, Routes.VAULT)

@Composable
fun AppNavigation(
    isSignedIn: Boolean,
    mainViewModel: MainViewModel
) {
    val lightBackground = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() > 0.5f
    if (!isSignedIn) {
        SystemBarAppearance(lightBackground)
        AuthRoute()
        return
    }

    val navController = rememberNavController()
    val audioPlayerViewModel: AudioPlayerViewModel = hiltViewModel()
    val videoPlayerViewModel: GlobalVideoPlayerViewModel = hiltViewModel()

    val audioUiState by audioPlayerViewModel.uiState.collectAsStateWithLifecycle()
    val videoUiState by videoPlayerViewModel.uiState.collectAsStateWithLifecycle()

    SystemBarAppearance(lightBackground && !audioUiState.isFullPlayerOpen)

    val videoPlaybackBridge = remember { VideoPlaybackBridge() }
    var activeMediaSlot by rememberSaveable { mutableStateOf(ActiveMediaSlot.AUDIO) }

    LaunchedEffect(videoUiState.activeVideoId, videoUiState.localVaultItemId, videoUiState.isExpanded) {
        if (videoUiState.hasActiveVideo && videoUiState.isExpanded) {
            activeMediaSlot = ActiveMediaSlot.VIDEO
        }
    }
    LaunchedEffect(audioUiState.player.currentTrack?.id, audioUiState.isFullPlayerOpen) {
        if (audioUiState.player.currentTrack != null && audioUiState.isFullPlayerOpen) {
            activeMediaSlot = ActiveMediaSlot.AUDIO
        }
    }
    LaunchedEffect(audioUiState.player.isPlaying) {
        if (audioUiState.player.isPlaying) {
            activeMediaSlot = ActiveMediaSlot.AUDIO
        }
    }
    LaunchedEffect(videoUiState.isPlaying) {
        if (videoUiState.isPlaying) {
            activeMediaSlot = ActiveMediaSlot.VIDEO
            if (audioUiState.player.isPlaying) {
                audioPlayerViewModel.onTogglePlayPause()
            }
        }
    }

    val openYouTubeClean: (String) -> Unit = { ytId ->
        if (audioUiState.player.isPlaying) audioPlayerViewModel.onTogglePlayPause()
        activeMediaSlot = ActiveMediaSlot.VIDEO
        videoPlayerViewModel.openVideo(ytId)
    }
    val openVaultVideoClean: (VaultItem) -> Unit = { item ->
        if (audioUiState.player.isPlaying) audioPlayerViewModel.onTogglePlayPause()
        activeMediaSlot = ActiveMediaSlot.VIDEO
        videoPlayerViewModel.openVaultVideo(item)
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute != null && currentRoute != Routes.HOME) {
            mainViewModel.onVisitedNonHomeScreen()
        }
    }
    val showBottomBar = currentRoute in TOP_LEVEL_ROUTES
    val showUnifiedMiniBar = (audioUiState.player.currentTrack != null || videoUiState.hasActiveVideo) &&
        !videoUiState.isExpanded &&
        !audioUiState.isFullPlayerOpen

    val globalSnackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(audioUiState.snackbarMessage) {
        audioUiState.snackbarMessage?.let { msg ->
            globalSnackbarHost.showSnackbar(msg)
            audioPlayerViewModel.onClearSnackbar()
        }
    }
    LaunchedEffect(videoUiState.snackbarMessage) {
        videoUiState.snackbarMessage?.let { msg ->
            globalSnackbarHost.showSnackbar(msg)
            videoPlayerViewModel.onClearSnackbar()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(globalSnackbarHost) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column(
                    modifier = if (!showBottomBar) Modifier.navigationBarsPadding() else Modifier
                ) {
                    if (showUnifiedMiniBar) {
                        UnifiedMiniPlayerBar(
                            activeSlot = activeMediaSlot,
                            audioState = audioUiState.player,
                            videoState = videoUiState,
                            onSelectSlot = { slot -> activeMediaSlot = slot },
                            onExpandAudio = {
                                activeMediaSlot = ActiveMediaSlot.AUDIO
                                audioPlayerViewModel.openFullPlayer()
                            },
                            onToggleAudioPlayPause = {
                                if (!audioUiState.player.isPlaying && videoUiState.isPlaying) {
                                    videoPlaybackBridge.pause()
                                }
                                activeMediaSlot = ActiveMediaSlot.AUDIO
                                audioPlayerViewModel.onTogglePlayPause()
                            },
                            onSkipAudioNext = {
                                activeMediaSlot = ActiveMediaSlot.AUDIO
                                audioPlayerViewModel.onSkipNext()
                            },
                            onDismissAudio = audioPlayerViewModel::onDismissPlayer,
                            onExpandVideo = {
                                activeMediaSlot = ActiveMediaSlot.VIDEO
                                videoPlayerViewModel.expandVideo()
                            },
                            onToggleVideoPlayPause = {
                                if (!videoUiState.isPlaying && audioUiState.player.isPlaying) {
                                    audioPlayerViewModel.onTogglePlayPause()
                                }
                                activeMediaSlot = ActiveMediaSlot.VIDEO
                                videoPlaybackBridge.togglePlayPause()
                            },
                            onDismissVideo = {
                                videoPlaybackBridge.stopAll()
                                videoPlayerViewModel.closeVideo()
                            }
                        )
                    }
                    if (showBottomBar) {
                        BottomNavBar(navController)
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
            ) {
                composable(Routes.HOME) {
                    HomeRoute(
                        onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenMusic = { navController.navigate(Routes.MUSIC) },
                        onOpenAudiobooks = { navController.navigate(Routes.AUDIOBOOKS) },
                        onOpenVideos = { navController.navigate(Routes.VIDEOS) },
                        onOpenVault = {
                            navController.navigate(Routes.VAULT) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onPlayVaultVideo = openVaultVideoClean,
                        onPlayVaultAudio = { item ->
                            if (videoUiState.isPlaying) videoPlaybackBridge.pause()
                            activeMediaSlot = ActiveMediaSlot.AUDIO
                            audioPlayerViewModel.playVaultAudioItem(item)
                        }
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsRoute(
                        onBack = { navController.popBackStack() },
                        onCustomizeVaultItem = { id -> navController.navigate(Routes.vaultDetail(id)) }
                    )
                }
                composable(Routes.FAVORITES) {
                    FavoritesRoute(
                        onBack = { navController.popBackStack() },
                        onSongClick = { navController.navigate(Routes.detail(it)) },
                        onExploreMusic = { navController.navigate(Routes.MUSIC) }
                    )
                }
                composable(Routes.MUSIC) {
                    MusicStudioRoute(
                        onBack = { navController.popBackStack() },
                        onOpenPlaylist = { plId -> navController.navigate(Routes.playlistDetail(plId)) },
                        onSongDetailClick = { songId -> navController.navigate(Routes.detail(songId)) },
                    )
                }
                composable(
                    route = Routes.PLAYLIST_DETAIL,
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                ) {
                    PlaylistDetailRoute(onBack = { navController.popBackStack() })
                }
                composable(Routes.LIBRARY) {
                    LibraryRoute(
                        onBack = { navController.popBackStack() },
                        onSongClick = { songId -> navController.navigate(Routes.detail(songId)) }
                    )
                }
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("songId") { type = NavType.LongType })
                ) {
                    DetailRoute(onBack = { navController.popBackStack() })
                }
                composable(Routes.VIDEOS) {
                    VideosRoute(
                        onBack = { navController.popBackStack() },
                        onPlayYouTubeVideo = openYouTubeClean,
                        onPlayPlaylist = { ids ->
                            activeMediaSlot = ActiveMediaSlot.VIDEO
                            videoPlayerViewModel.playPlaylist(ids)
                        },
                        onOpenChannel = { chId, chName -> navController.navigate(Routes.channel(chId, chName)) },
                        onOpenVaultItem = { id -> navController.navigate(Routes.vaultDetail(id)) }
                    )
                }
                composable(
                    route = Routes.VIDEO_PLAYER,
                    arguments = listOf(navArgument("videoId") { type = NavType.StringType })
                ) {
                    VideoPlayerRoute(
                        onBack = { navController.popBackStack() },
                        onOpenChannel = { chId, chName -> navController.navigate(Routes.channel(chId, chName)) }
                    )
                }
                composable(
                    route = Routes.CHANNEL,
                    arguments = listOf(
                        navArgument("channelId") { type = NavType.StringType },
                        navArgument("channelName") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) {
                    ChannelRoute(
                        onBack = { navController.popBackStack() },
                        onPlayVideo = openYouTubeClean
                    )
                }
                composable(Routes.AUDIOBOOKS) {
                    AudiobooksRoute(
                        onBack = { navController.popBackStack() },
                        onOpenVaultItem = { id -> navController.navigate(Routes.vaultDetail(id)) },
                        onOpenFullAudioPlayer = {
                            if (videoUiState.isPlaying) videoPlaybackBridge.pause()
                            activeMediaSlot = ActiveMediaSlot.AUDIO
                            audioPlayerViewModel.openFullPlayer()
                        }
                    )
                }
                composable(Routes.VAULT) {
                    VaultRoute(
                        onOpenPlaylist = { navController.navigate(Routes.playlistDetail(it)) },
                        onPlayPlaylist = { ids ->
                            activeMediaSlot = ActiveMediaSlot.VIDEO
                            videoPlayerViewModel.playPlaylist(ids)
                        },
                        onPlayVideoItem = openVaultVideoClean,
                        onOpenFullAudioPlayer = {
                            if (videoUiState.isPlaying) videoPlaybackBridge.pause()
                            activeMediaSlot = ActiveMediaSlot.AUDIO
                            audioPlayerViewModel.openFullPlayer()
                        },
                        onCustomizeItem = { itemId -> navController.navigate(Routes.vaultDetail(itemId)) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }
                composable(
                    route = Routes.VAULT_DETAIL,
                    arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                ) {
                    VaultDetailRoute(
                        onBack = { navController.popBackStack() },
                        onPlayVaultVideo = openVaultVideoClean,
                        onOpenFullAudioPlayer = {
                            if (videoUiState.isPlaying) videoPlaybackBridge.pause()
                            activeMediaSlot = ActiveMediaSlot.AUDIO
                            audioPlayerViewModel.openFullPlayer()
                        }
                    )
                }
            }
        }

        // Persistent Unified Video Player (YouTube + Offline MP4; stays alive invisibly when minimized)
        GlobalVideoPlayerOverlay(
            uiState = videoUiState,
            playbackBridge = videoPlaybackBridge,
            hasActiveAudioSession = audioUiState.player.currentTrack != null,
            shouldPauseForMusic = audioUiState.player.isPlaying,
            onSwitchToAudioPlayer = {
                videoPlaybackBridge.pause()
                videoPlayerViewModel.minimizeVideo()
                activeMediaSlot = ActiveMediaSlot.AUDIO
                audioPlayerViewModel.openFullPlayer()
            },
            onMinimize = videoPlayerViewModel::minimizeVideo,
            onVideoEnded = videoPlayerViewModel::onVideoEnded,
            onPlaybackStateChanged = videoPlayerViewModel::onPlaybackStateChanged,
            onOpenChannel = { chId, chName -> navController.navigate(Routes.channel(chId, chName)) },
            onToggleSubscribe = videoPlayerViewModel::onToggleSubscribe,
            onSaveToVault = videoPlayerViewModel::onSaveToVault,
            onDownloadVideo = videoPlayerViewModel::onDownloadVideo,
            onToggleOfflineMode = videoPlayerViewModel::onToggleOfflineMode,
            onSelectRelated = videoPlayerViewModel::onSelectRelatedVideo,
            onEmbedError = videoPlayerViewModel::onEmbedError,
            onCustomizeVaultItem = { id -> navController.navigate(Routes.vaultDetail(id)) }
        )

        // Full-Screen Audio & Audiobook Player Overlay (with 1-tap switch back to Video if active)
        FullScreenAudioPlayerOverlay(
            uiState = audioUiState,
            hasActiveVideoSession = videoUiState.hasActiveVideo,
            onSwitchToVideoPlayer = {
                if (audioUiState.player.isPlaying) audioPlayerViewModel.onTogglePlayPause()
                audioPlayerViewModel.closeFullPlayer()
                activeMediaSlot = ActiveMediaSlot.VIDEO
                videoPlayerViewModel.expandVideo()
            },
            onCollapse = audioPlayerViewModel::closeFullPlayer,
            onTogglePlayPause = audioPlayerViewModel::onTogglePlayPause,
            onSeekTo = audioPlayerViewModel::onSeekTo,
            onSeekBy = audioPlayerViewModel::onSeekBy,
            onSkipPrevious = audioPlayerViewModel::onSkipPrevious,
            onSkipNext = audioPlayerViewModel::onSkipNext,
            onToggleShuffle = audioPlayerViewModel::onToggleShuffle,
            onCycleRepeat = audioPlayerViewModel::onCycleRepeatMode,
            onSetSpeed = audioPlayerViewModel::onSetSpeed,
            onSetSleepTimer = audioPlayerViewModel::onSetSleepTimer,
            onJumpToQueueIndex = audioPlayerViewModel::onJumpToQueueIndex,
            onRemoveFromQueue = audioPlayerViewModel::onRemoveFromQueue,
            onAddCurrentToPlaylist = audioPlayerViewModel::onAddCurrentToPlaylist,
            onCreatePlaylistWithCurrent = { name ->
                audioPlayerViewModel.createPlaylistWithTrack(name, audioUiState.player.currentTrack)
            },
            onDownloadCurrent = audioPlayerViewModel::onDownloadCurrentToVault
        )
    }
}

@Composable
private fun SystemBarAppearance(lightBackground: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = lightBackground
        bars.isAppearanceLightNavigationBars = lightBackground
    }
}
