@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.detail

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.CoverArt
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.theme.Dimens
import com.example.mediavaultapp.presentation.theme.Spacing

@Composable
fun DetailRoute(
    onBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DetailScreen(
        uiState = uiState,
        onBack = onBack,
        onToggleFavorite = viewModel::onToggleFavorite,
        onDownloadToVault = viewModel::onDownloadToVault,
        onRetry = viewModel::onRetry,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun DetailScreen(
    uiState: DetailUiState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadToVault: () -> Unit = {},
    onRetry: () -> Unit = {},
    onClearSnackbar: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var isPlayingPreview by remember { mutableStateOf(false) }
    val mediaPlayer = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AppTopBar(title = "Now Playing", onBack = onBack) }
    ) { padding ->
        val song = uiState.song
        when {
            uiState.isLoading -> LoadingState(modifier = Modifier.padding(padding))

            song == null && uiState.error != null -> ErrorState(
                message = uiState.error,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )

            song == null -> EmptyState(
                title = "Song not found",
                message = "We couldn't find that song.",
                modifier = Modifier.padding(padding)
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.large),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.small)
            ) {
                CoverArt(
                    size = Dimens.detailImage,
                    contentDescription = "Album artwork for ${song.title}",
                    artworkUrl = song.artworkUrl,
                    cornerRadius = 20.dp
                )
                Spacer(modifier = Modifier.height(Spacing.small))
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    AssistChip(onClick = {}, label = { Text(song.genre) })
                    song.releaseYear?.let { year ->
                        AssistChip(onClick = {}, label = { Text(year.toString()) })
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.small))

                if (!song.previewUrl.isNullOrBlank()) {
                    Button(
                        onClick = {
                            if (isPlayingPreview) {
                                runCatching { mediaPlayer.pause() }
                                isPlayingPreview = false
                            } else {
                                runCatching {
                                    mediaPlayer.reset()
                                    mediaPlayer.setDataSource(song.previewUrl)
                                    mediaPlayer.setOnPreparedListener {
                                        it.start()
                                        isPlayingPreview = true
                                    }
                                    mediaPlayer.setOnCompletionListener { isPlayingPreview = false }
                                    mediaPlayer.prepareAsync()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlayingPreview) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(Spacing.small))
                        Text(if (isPlayingPreview) "Pause Preview" else "Play Preview")
                    }
                }

                FilledTonalButton(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(Spacing.small))
                    Text(if (uiState.isFavorite) "Remove from favorites" else "Add to favorites")
                }

                OutlinedButton(
                    onClick = onDownloadToVault,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(Spacing.small))
                    Text("Download to Vault")
                }
            }
        }
    }
}
