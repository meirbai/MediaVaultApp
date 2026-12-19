@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mediavaultapp.R
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.CoverArt
import com.example.mediavaultapp.presentation.EmptyState
import com.example.mediavaultapp.presentation.LoadingState
import com.example.mediavaultapp.presentation.theme.Spacing
import java.io.File

@Composable
fun VaultDetailRoute(
    onBack: () -> Unit,
    onPlayVaultVideo: (VaultItem) -> Unit = {},
    onOpenFullAudioPlayer: () -> Unit = {},
    viewModel: VaultDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    VaultDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onPlayVaultVideo = onPlayVaultVideo,
        onPlayInGlobalAudioPlayer = { uriOrPath ->
            viewModel.onPlayInGlobalAudioPlayer(uriOrPath)
            onOpenFullAudioPlayer()
        },
        onUpdate = viewModel::onUpdate,
        onDownload = viewModel::onDownload,
        onDelete = viewModel::onDelete,
        onClearSnackbar = viewModel::onClearSnackbar
    )
}

@Composable
fun VaultDetailScreen(
    uiState: VaultDetailUiState,
    onBack: () -> Unit,
    onPlayVaultVideo: (VaultItem) -> Unit,
    onPlayInGlobalAudioPlayer: (String) -> Unit,
    onUpdate: (String, String, String, Boolean) -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val item = uiState.item

    var draftTitle by rememberSaveable(item?.id) { mutableStateOf(item?.title.orEmpty()) }
    var draftCreator by rememberSaveable(item?.id) { mutableStateOf(item?.creator.orEmpty()) }
    var draftNotes by rememberSaveable(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var titleError by rememberSaveable { mutableStateOf<String?>(null) }

    // Keep drafts synced if item loads asynchronously for the first time
    LaunchedEffect(item?.id, item?.title, item?.creator, item?.notes) {
        if (item != null && draftTitle.isEmpty() && draftCreator.isEmpty() && draftNotes.isEmpty()) {
            draftTitle = item.title
            draftCreator = item.creator
            draftNotes = item.notes
        }
    }

    val hasUnsavedChanges = item != null && (
        draftTitle.trim() != item.title.trim() ||
            draftCreator.trim() != item.creator.trim() ||
            draftNotes.trim() != item.notes.trim()
        )

    fun handleBackRequest() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardConfirm = true
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (showDiscardConfirm) {
        ConfirmActionDialog(
            title = "Discard unsaved changes?",
            message = "You changed this media's details without saving. Leave without saving?",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            isDestructive = true,
            onConfirm = {
                showDiscardConfirm = false
                onBack()
            },
            onDismiss = { showDiscardConfirm = false }
        )
    }

    if (showDeleteConfirm && item != null) {
        ConfirmActionDialog(
            title = "Delete item?",
            message = "Are you sure you want to permanently delete \"${item.title}\"? This will remove both the cloud record and any downloaded offline file.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(title = "Customize Media", onBack = ::handleBackRequest) {
                if (item != null) {
                    IconButton(
                        onClick = {
                            onUpdate(
                                draftTitle.ifBlank { item.title },
                                draftCreator.ifBlank { item.creator },
                                draftNotes,
                                !item.isFavorite
                            )
                        }
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (item.isFavorite) "Remove favorite" else "Mark favorite",
                            tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    ) { padding ->
        when {
            uiState.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            item == null -> EmptyState(
                icon = Icons.Default.FolderSpecial,
                title = "Item not found",
                message = "This item may have been removed from your Vault.",
                actionLabel = "Go Back",
                onAction = onBack,
                modifier = Modifier.padding(padding)
            )
            else -> {
                val localFile = remember(item.localFilePath) {
                    item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 1024L }
                }
                val isVideoItem = item.type == MediaType.VIDEO
                val hasLocalFile = localFile != null

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(Spacing.medium)
                ) {
                    // 1. Compact Media Summary & Quick Play Header
                    ElevatedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isVideoItem) {
                                val placeholder = painterResource(R.drawable.video_img)
                                val thumbUrl = item.thumbnailUrl
                                    ?: item.youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                                Box(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black)
                                        .clickable { onPlayVaultVideo(item) },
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
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                CoverArt(
                                    size = 58.dp,
                                    contentDescription = item.title,
                                    artworkUrl = item.thumbnailUrl,
                                    cornerRadius = 12.dp
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.creator} • ${item.type.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (hasLocalFile) {
                                            Icon(
                                                imageVector = Icons.Default.DownloadDone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        val sizeInfo = localFile?.let {
                                            val kb = it.length() / 1024L
                                            if (kb >= 1024L) " (${"%.1f".format(kb / 1024f)} MB)" else " ($kb KB)"
                                        }.orEmpty()
                                        Text(
                                            text = "${item.downloadStatus.label}$sizeInfo",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            val playableAudioUri = if (hasLocalFile) localFile.absolutePath else item.streamUrl
                            val canPlay = isVideoItem || !playableAudioUri.isNullOrBlank()
                            if (canPlay) {
                                FilledTonalButton(
                                    onClick = {
                                        if (isVideoItem) {
                                            onPlayVaultVideo(item)
                                        } else if (!playableAudioUri.isNullOrBlank()) {
                                            onPlayInGlobalAudioPlayer(playableAudioUri)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play")
                                }
                            }
                        }
                    }

                    // 2. Inline Rename & Customize Form (immediately editable!)
                    ElevatedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.medium),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Rename & Customize",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = draftTitle,
                                onValueChange = {
                                    draftTitle = it
                                    titleError = null
                                },
                                label = { Text("Name / Title *") },
                                isError = titleError != null,
                                supportingText = titleError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = draftCreator,
                                onValueChange = { draftCreator = it },
                                label = { Text(if (isVideoItem) "Channel / Creator" else "Artist / Author") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = draftNotes,
                                onValueChange = { draftNotes = it },
                                label = { Text("Personal Notes & Tags") },
                                placeholder = { Text("Add timestamps, summary, or custom notes...") },
                                minLines = 3,
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    if (draftTitle.isBlank()) {
                                        titleError = "Title cannot be empty"
                                    } else {
                                        onUpdate(
                                            draftTitle.trim(),
                                            draftCreator.trim().ifBlank { "Unknown" },
                                            draftNotes.trim(),
                                            item.isFavorite
                                        )
                                    }
                                },
                                enabled = hasUnsavedChanges,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasUnsavedChanges) "Save Changes" else "All Changes Saved")
                            }
                        }
                    }

                    // 3. Offline File Management & Delete Section
                    ElevatedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.medium),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Offline Storage",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            if (localFile != null) {
                                Text(
                                    text = "File: ${localFile.name} (${localFile.length() / 1024} KB)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Not downloaded to local storage yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (item.downloadStatus == DownloadStatus.DOWNLOADING) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Downloading offline copy (${item.downloadProgress}%)...")
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (item.downloadProgress / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onDownload,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 46.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (hasLocalFile) "Re-download Offline Copy"
                                        else "Download for Offline Playback"
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete from Vault")
                            }
                        }
                    }
                }
            }
        }
    }
}
