@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.domain.model.Song
import com.example.mediavaultapp.domain.usecase.ALL_GENRES
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.GenreChip
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.SearchField
import com.example.mediavaultapp.presentation.SongRow
import com.example.mediavaultapp.presentation.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun LibraryRoute(
    onBack: () -> Unit,
    onSongClick: (Long) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        uiState = uiState,
        onBack = onBack,
        onSearchChange = viewModel::onSearchChange,
        onSearchSubmit = viewModel::onSearchSubmit,
        onGenreSelected = viewModel::onGenreSelected,
        onFavoritesOnlyChange = viewModel::onFavoritesOnlyChange,
        onToggleFavorite = viewModel::onToggleFavorite,
        onSongClick = onSongClick,
        onRetry = viewModel::onRetry
    )
}

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onGenreSelected: (String) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onSongClick: (Long) -> Unit,
    onRetry: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "Music", onBack = onBack) {
                if (uiState.load is SongLoadState.Success) {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh songs")
                    }
                }
                IconToggleButton(
                    checked = uiState.favoritesOnly,
                    onCheckedChange = onFavoritesOnlyChange,
                    modifier = Modifier
                        .padding(end = Spacing.xs)
                        .semantics { contentDescription = "Show favorites only" }
                ) {
                    Icon(
                        imageVector = if (uiState.favoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (uiState.favoritesOnly) "Show all songs" else "Show favorites only",
                        tint = if (uiState.favoritesOnly) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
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
                placeholder = "Search songs or artists",
                modifier = Modifier.padding(top = Spacing.small)
            )
            when (val state = uiState.load) {
                SongLoadState.Loading -> LoadingState()
                is SongLoadState.Error -> ErrorState(message = state.message, onRetry = onRetry)
                is SongLoadState.Success -> {
                    val songs = uiState.visibleSongs
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.small),
                        contentPadding = PaddingValues(horizontal = Spacing.medium),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                    ) {
                        items(listOf(ALL_GENRES) + state.items.map { it.genre }.distinct(), key = { it }) { genre ->
                            GenreChip(
                                label = genre,
                                selected = genre == uiState.selectedGenre,
                                onClick = { onGenreSelected(genre) }
                            )
                        }
                    }

                    if (songs.isEmpty()) {
                        EmptyState(
                            icon = Icons.Default.LibraryMusic,
                            title = "No songs found",
                            message = if (state.items.isEmpty()) {
                                "Try searching for another artist or track."
                            } else {
                                "No songs match your current genre or favorite filters."
                            }
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(songs, key = { it.id }) { song ->
                                val isFav = song.id in uiState.favoriteIds
                                SongRow(
                                    song = song,
                                    isFavorite = isFav,
                                    onToggleFavorite = {
                                        onToggleFavorite(song)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val msg = if (isFav) "Removed \"${song.title}\" from favorites"
                                            else "Added \"${song.title}\" to favorites"
                                            val result = snackbarHostState.showSnackbar(
                                                message = msg,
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
        }
    }
}
