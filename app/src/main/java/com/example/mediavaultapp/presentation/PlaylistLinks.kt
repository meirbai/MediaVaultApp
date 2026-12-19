package com.example.mediavaultapp.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.util.Base64
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.mediavaultapp.data.local.db.*
import com.example.mediavaultapp.domain.model.PlayableTrack
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray

private const val PREFIX = "mediavault://playlist/v1/"
private const val FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
private const val MAX_LENGTH = 60000
private val youtubeId = Regex("[a-zA-Z0-9_-]{11}")

internal data class SharedItem(val id: String, val title: String, val artist: String = "")
internal data class SharedPlaylist(val name: String, val music: Boolean, val items: List<SharedItem>) {
    fun link(): String {
        val rows = JSONArray()
        items.forEach { rows.put(JSONArray().put(it.id).put(it.title.take(240)).put(it.artist.take(120))) }
        val json = JSONArray().put(name.take(160)).put(music).put(rows)
        return PREFIX + Base64.encodeToString(json.toString().toByteArray(), FLAGS)
    }
}

internal fun parsePlaylistLink(text: String): SharedPlaylist? {
    val link = text.trim()
    if (!link.startsWith(PREFIX) || link.length > MAX_LENGTH) return null
    return try {
        val json = JSONArray(String(Base64.decode(link.removePrefix(PREFIX), FLAGS), Charsets.UTF_8))
        val name = json.getString(0).trim()
        require(name.length in 1..160)
        val rows = json.getJSONArray(2)
        require(rows.length() in 1..1000)
        val items = List(rows.length()) { index ->
            val row = rows.getJSONArray(index)
            val id = row.getString(0)
            require(youtubeId.matches(id))
            SharedItem(id, row.getString(1).take(240), row.getString(2).take(120))
        }
        SharedPlaylist(name, json.getBoolean(1), items.distinctBy { it.id })
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun SharePlaylistButton(name: String, music: Boolean, items: List<SharedItem>) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, enabled = items.isNotEmpty()) {
        Icon(Icons.Default.Share, "Share playlist")
    }
    if (!open) return
    val shared = SharedPlaylist(name, music, items.filter { youtubeId.matches(it.id) }.distinctBy { it.id })
    val link = shared.link()
    val canShare = shared.items.isNotEmpty() && link.length <= MAX_LENGTH
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Share playlist") },
        text = {
            Text(when {
                shared.items.isEmpty() -> "Add a YouTube song or video to share this playlist."
                !canShare -> "This playlist is too large for a link. Share a smaller selection."
                else -> "Anyone with MediaVault can import a copy of “$name”. " +
                    "YouTube items included: ${shared.items.size} of ${items.size}."
            })
        },
        confirmButton = {
            if (canShare) TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                context.startActivity(Intent.createChooser(send, "Share playlist"))
                open = false
            }) { Text("Share link") }
            else TextButton(onClick = { open = false }) { Text("Close") }
        },
        dismissButton = {
            if (canShare) TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Playlist link", link))
                open = false
            }) { Text("Copy link") }
        }
    )
}

@HiltViewModel
internal class PlaylistImportModel @Inject constructor(private val db: MediaVaultDatabase) : ViewModel() {
    var saving by mutableStateOf(false)
        private set

    fun save(source: SharedPlaylist, done: (Boolean) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            val id = "pl_${UUID.randomUUID()}"
            val now = System.currentTimeMillis()
            val success = try {
                db.withTransaction {
                    if (source.music) {
                        val dao = db.playlistDao()
                        dao.upsertPlaylist(PlaylistEntity(id, source.name, "", null, now))
                        source.items.forEachIndexed { index, item ->
                            val track = PlayableTrack(
                                id = "yt_${item.id}", title = item.title, artist = item.artist,
                                sourceLabel = "YouTube Music",
                                artworkUrl = "https://i.ytimg.com/vi/${item.id}/hqdefault.jpg",
                                streamOrLocalUri = "ytmusic://${item.id}"
                            )
                            dao.upsertPlaylistTrack(track.toPlaylistTrackEntity(id, now + index))
                        }
                    } else {
                        val dao = db.videoPlaylistDao()
                        dao.insert(VideoPlaylistEntity(id, source.name))
                        source.items.forEachIndexed { index, item ->
                            dao.add(VideoPlaylistEntry(id, item.id, item.title, now + index))
                        }
                    }
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                saving = false
            }
            done(success)
        }
    }
}

@Composable
internal fun ImportPlaylistDialog(initial: String = "", close: () -> Unit) {
    val model: PlaylistImportModel = hiltViewModel()
    val context = LocalContext.current
    var text by remember(initial) { mutableStateOf(initial) }
    val playlist = remember(text) { parsePlaylistLink(text) }
    AlertDialog(
        onDismissRequest = { if (!model.saving) close() },
        title = { Text("Import playlist") },
        text = {
            if (playlist == null) {
                OutlinedTextField(text, { text = it }, label = { Text("MediaVault playlist link") },
                    maxLines = 3, isError = text.isNotBlank(),
                    supportingText = { if (text.isNotBlank()) Text("Check the link and paste it again.") })
            } else {
                val type = if (playlist.music) "Music" else "Video"
                Text("Save “${playlist.name}” to My Vault?\n$type playlist · ${playlist.items.size} ${if (playlist.items.size == 1) "item" else "items"}")
            }
        },
        confirmButton = {
            TextButton(enabled = playlist != null && !model.saving, onClick = {
                model.save(requireNotNull(playlist)) { success ->
                    if (success) close()
                    Toast.makeText(context, if (success) "Saved to My Vault → Playlists" else "Couldn’t save playlist", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Save copy") }
        },
        dismissButton = { TextButton(onClick = close, enabled = !model.saving) { Text("Cancel") } }
    )
}
