package com.example.mediavaultapp.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.mediavaultapp.domain.model.DropboxConfig
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.theme.Spacing

@Composable
fun DropboxConnectDialog(
    initialConfig: DropboxConfig,
    onDismiss: () -> Unit,
    onSaveAndSync: (accessToken: String, folderPath: String, sharedFolderUrl: String) -> Unit
) {
    var sharedFolderUrl by rememberSaveable { mutableStateOf(initialConfig.sharedFolderUrl) }
    var accessToken by rememberSaveable { mutableStateOf(initialConfig.accessToken) }
    var folderPath by rememberSaveable { mutableStateOf(initialConfig.folderPath) }
    var showAdvancedApi by rememberSaveable { mutableStateOf(initialConfig.accessToken.isNotBlank()) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val hasChanges = sharedFolderUrl != initialConfig.sharedFolderUrl ||
        accessToken != initialConfig.accessToken ||
        folderPath != initialConfig.folderPath

    fun requestDismiss() {
        if (hasChanges) showDiscardConfirm = true else onDismiss()
    }

    if (showDiscardConfirm) {
        ConfirmActionDialog(
            title = "Discard changes?",
            message = "Your Dropbox settings haven't been saved yet.",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            isDestructive = true,
            onConfirm = {
                showDiscardConfirm = false
                onDismiss()
            },
            onDismiss = { showDiscardConfirm = false }
        )
    }

    AlertDialog(
        onDismissRequest = ::requestDismiss,
        title = { Text("Connect Dropbox Music") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.small)
            ) {
                Text(
                    text = "Paste a public Dropbox Shared Folder link (or single audio file link) set to 'Anyone with link can view'. All MP3/M4A/WAV files will sync straight to Music Studio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = sharedFolderUrl,
                    onValueChange = { sharedFolderUrl = it },
                    label = { Text("Dropbox Share Link (Folder or Song)") },
                    placeholder = { Text("https://www.dropbox.com/scl/fo/...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                TextButton(onClick = { showAdvancedApi = !showAdvancedApi }) {
                    Text(if (showAdvancedApi) "Hide Dropbox API Token Setup" else "Show Dropbox API Token Setup")
                }

                AnimatedVisibility(visible = showAdvancedApi) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        OutlinedTextField(
                            supportingText = { Text("Used when the share link is empty.") },
                            value = accessToken,
                            onValueChange = { accessToken = it },
                            label = { Text("Dropbox Access Token (sl....)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = folderPath,
                            onValueChange = { folderPath = it },
                            label = { Text("Dropbox Folder Path (e.g. /Music)") },
                            placeholder = { Text("/Music (or leave empty for root)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndSync(accessToken, folderPath, sharedFolderUrl) }
            ) {
                Text("Save & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = ::requestDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddDropboxTrackLinkDialog(
    isImporting: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (url: String, title: String, artist: String) -> Unit
) {
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var artist by rememberSaveable { mutableStateOf("") }
    var urlError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        title = { Text("Import Dropbox Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Text(
                    "Paste any public Dropbox share link to a song (.mp3, .m4a, .wav) or shared music folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; urlError = null },
                    label = { Text("Dropbox Share URL *") },
                    placeholder = { Text("https://www.dropbox.com/scl/fi/.../song.mp3?dl=0") },
                    isError = urlError != null,
                    supportingText = urlError?.let { err -> { Text(err) } },
                    enabled = !isImporting,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Custom Title (optional)") },
                    enabled = !isImporting,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist (optional)") },
                    enabled = !isImporting,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isImporting,
                onClick = {
                    val trimmed = url.trim()
                    if (trimmed.isBlank()) {
                        urlError = "Paste a valid https:// Dropbox link"
                    } else {
                        onAdd(trimmed, title, artist)
                    }
                }
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Importing...")
                } else {
                    Text("Import")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isImporting, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
