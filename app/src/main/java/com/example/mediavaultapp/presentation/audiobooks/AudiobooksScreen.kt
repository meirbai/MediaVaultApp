@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.audiobooks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.CoverArt
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.ErrorState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.SearchField
import com.example.mediavaultapp.presentation.theme.Spacing

private val AUDIOBOOK_TOPICS = listOf("Sherlock Holmes", "Sci-Fi", "History", "Classics", "Atomic Habits")

@Composable
fun AudiobooksRoute(
    onBack: () -> Unit,
    onOpenVaultItem: (String) -> Unit,
    onOpenFullAudioPlayer: () -> Unit = {},
    viewModel: AudiobooksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AudiobooksScreen(
        uiState = uiState,
        onBack = onBack,
        onSearchChange = viewModel::onSearchChange,
        onSearchSubmit = viewModel::onSearchSubmit,
        onClearSearch = viewModel::onClearSearch,
        onTopicClick = viewModel::onTopicClick,
        onRetry = viewModel::onRetry,
        onPlayAudiobook = { book ->
            viewModel.onPlayAudiobook(book)
            onOpenFullAudioPlayer()
        },
        onSaveAudiobook = viewModel::onSaveAudiobook,
        onDownloadAudiobook = viewModel::onDownloadAudiobook,
        onOpenVaultItem = onOpenVaultItem,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun AudiobooksScreen(
    uiState: AudiobooksUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onTopicClick: (String) -> Unit,
    onRetry: () -> Unit,
    onPlayAudiobook: (AudiobookItem) -> Unit = {},
    onSaveAudiobook: (AudiobookItem) -> Unit,
    onDownloadAudiobook: (AudiobookItem) -> Unit,
    onOpenVaultItem: (String) -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AppTopBar(title = stringResource(R.string.audiobooks_title), onBack = onBack) }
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
                placeholder = "Search audiobooks or authors",
                modifier = Modifier.padding(top = Spacing.small)
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Spacing.medium, vertical = Spacing.small),
                horizontalArrangement = Arrangement.spacedBy(Spacing.small)
            ) {
                items(AUDIOBOOK_TOPICS, key = { it }) { topic ->
                    FilterChip(
                        selected = uiState.activeTopic == topic,
                        onClick = { onTopicClick(topic) },
                        label = { Text(topic) }
                    )
                }
            }
            when (val state = uiState.loadState) {
                AudiobookLoadState.Loading -> LoadingState()
                is AudiobookLoadState.Error -> ErrorState(message = state.message, onRetry = onRetry)
                is AudiobookLoadState.Success -> {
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
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "No audiobooks found",
                            message = "Try searching another author or choose a topic above."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Spacing.medium),
                            verticalArrangement = Arrangement.spacedBy(Spacing.medium)
                        ) {
                            items(state.items, key = { it.id }) { book ->
                                AudiobookCard(
                                    book = book,
                                    vaultStatus = uiState.vaultStatuses[book.id],
                                    onPlay = { onPlayAudiobook(book) },
                                    onSave = { onSaveAudiobook(book) },
                                    onDownload = { onDownloadAudiobook(book) },
                                    onOpenInVault = { onOpenVaultItem(book.id) }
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
private fun AudiobookCard(
    book: AudiobookItem,
    vaultStatus: DownloadStatus?,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onDownload: () -> Unit,
    onOpenInVault: () -> Unit
) {
    var expanded by rememberSaveable(book.id) { mutableStateOf(false) }
    val isSaved = vaultStatus != null
    val isDownloaded = vaultStatus == DownloadStatus.DOWNLOADED
    val isDownloading = vaultStatus == DownloadStatus.DOWNLOADING

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { if (book.description.isNotBlank()) expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(Spacing.medium)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(
                    size = 84.dp,
                    contentDescription = "Cover for ${book.title}",
                    artworkUrl = book.artworkUrl,
                    cornerRadius = 14.dp
                )
                Spacer(Modifier.width(Spacing.medium))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(book.genre, book.releaseYear?.toString()).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.small))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onPlay,
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isDownloaded) "Listen" else "Play")
                        }
                        IconButton(
                            onClick = if (isDownloaded) onOpenInVault else onDownload,
                            enabled = !isDownloading,
                            modifier = Modifier.size(42.dp)
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else if (isDownloaded) {
                                Icon(Icons.Default.DownloadDone, contentDescription = "Downloaded", tint = MaterialTheme.colorScheme.primary)
                            } else {
                                Icon(Icons.Default.Download, contentDescription = "Download audiobook")
                            }
                        }
                        IconButton(
                            onClick = if (isSaved) onOpenInVault else onSave,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                                contentDescription = if (isSaved) "Open in Vault" else "Save to Vault",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (book.description.isNotBlank()) {
                Spacer(Modifier.height(Spacing.small))
                Text(
                    text = book.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) 8 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
