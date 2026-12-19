package com.example.mediavaultapp.presentation.favorites

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.SongRow
import kotlinx.coroutines.launch

@Composable
fun FavoritesRoute(
    onBack: () -> Unit,
    onSongClick: (Long) -> Unit,
    onExploreMusic: () -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FavoritesScreen(
        uiState = uiState,
        onBack = onBack,
        onToggleFavorite = viewModel::toggleFavorite,
        onSongClick = onSongClick,
        onExploreMusic = onExploreMusic
    )
}

@Composable
fun FavoritesScreen(
    uiState: FavoritesUiState,
    onBack: () -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onSongClick: (Long) -> Unit,
    onExploreMusic: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AppTopBar(title = "Favorites", onBack = onBack) }
    ) { padding ->
        if (uiState.loading) com.example.mediavaultapp.presentation.LoadingState(modifier = Modifier.padding(padding))
        else if (uiState.songs.isEmpty()) {
            EmptyState(
                icon = Icons.Default.FavoriteBorder,
                title = "No favorite songs yet",
                message = uiState.error ?: "Tap the heart icon on any song to save it here.",
                actionLabel = "Explore Music",
                onAction = onExploreMusic,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(uiState.songs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isFavorite = true,
                        onToggleFavorite = {
                            onToggleFavorite(song)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = "Removed \"${song.title}\" from favorites",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onToggleFavorite(song)
                                }
                            }
                        },
                        onClick = { onSongClick(song.id) }
                    )
                }
            }
        }
    }
}
