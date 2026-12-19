package com.example.mediavaultapp.presentation.vault

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.PlayableTrack
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.PlayerRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.example.mediavaultapp.domain.usecase.DeleteVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.DownloadVaultItemUseCase
import com.example.mediavaultapp.domain.usecase.UpdateVaultItemUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultDetailUiState(
    val isLoading: Boolean = true,
    val item: VaultItem? = null,
    val error: String? = null,
    val snackbarMessage: String? = null,
    val deleted: Boolean = false
)

private data class VaultDetailTransient(
    val error: String? = null,
    val snackbarMessage: String? = null,
    val deleted: Boolean = false
)

@HiltViewModel
class VaultDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    vaultRepository: VaultRepository,
    private val playerRepository: PlayerRepository,
    private val updateVaultItem: UpdateVaultItemUseCase,
    private val deleteVaultItem: DeleteVaultItemUseCase,
    private val downloadVaultItem: DownloadVaultItemUseCase
) : ViewModel() {

    private val itemId: String = savedStateHandle.get<String>("itemId").orEmpty()
    private val _transient = MutableStateFlow(VaultDetailTransient())

    val uiState: StateFlow<VaultDetailUiState> = vaultRepository.observeItem(itemId)
        .catch { e ->
            _transient.update { it.copy(error = e.localizedMessage ?: "Failed to load item") }
            emit(null)
        }
        .combine(_transient) { item, transient ->
            VaultDetailUiState(
                isLoading = false,
                item = item,
                error = transient.error,
                snackbarMessage = transient.snackbarMessage,
                deleted = transient.deleted
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VaultDetailUiState())

    fun onUpdate(title: String, creator: String, notes: String, isFavorite: Boolean) {
        viewModelScope.launch {
            updateVaultItem(itemId, title, creator, notes, isFavorite)
                .onSuccess {
                    _transient.update { it.copy(snackbarMessage = "Item updated") }
                }
                .onFailure { err ->
                    _transient.update { it.copy(snackbarMessage = err.localizedMessage ?: "Update failed") }
                }
        }
    }

    fun onDownload() {
        val current = uiState.value.item ?: return
        viewModelScope.launch {
            downloadVaultItem(current)
                .onSuccess {
                    _transient.update { it.copy(snackbarMessage = "Download started") }
                }
                .onFailure { err ->
                    _transient.update { it.copy(snackbarMessage = err.localizedMessage ?: "Download failed") }
                }
        }
    }

    fun onDelete() {
        viewModelScope.launch {
            deleteVaultItem(itemId)
                .onSuccess {
                    _transient.update { it.copy(deleted = true) }
                }
                .onFailure { err ->
                    _transient.update { it.copy(snackbarMessage = err.localizedMessage ?: "Delete failed") }
                }
        }
    }

    fun onPlayInGlobalAudioPlayer(localPath: String) {
        val current = uiState.value.item ?: return
        playerRepository.playTrack(
            PlayableTrack(
                id = current.id,
                title = current.title,
                artist = current.creator,
                sourceLabel = "Offline ${current.type.label}",
                artworkUrl = current.thumbnailUrl,
                streamOrLocalUri = localPath
            )
        )
    }

    fun onClearSnackbar() {
        _transient.update { it.copy(snackbarMessage = null) }
    }
}
