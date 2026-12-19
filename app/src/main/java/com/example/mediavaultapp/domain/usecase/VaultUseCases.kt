package com.example.mediavaultapp.domain.usecase

import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.SortOrder
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.VaultRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveVaultItemsUseCase @Inject constructor(
    private val repository: VaultRepository
) {
    operator fun invoke(
        filterType: MediaType? = null,
        sortOrder: SortOrder = SortOrder.NEWEST,
        downloadedOnly: Boolean = false
    ): Flow<List<VaultItem>> = repository.observeItems().map { items ->
        items
            .filter { item ->
                (filterType == null || item.type == filterType) &&
                    (!downloadedOnly || item.localFilePath != null)
            }
            .let { filtered ->
                when (sortOrder) {
                    SortOrder.NEWEST -> filtered.sortedByDescending { it.updatedAtMillis }
                    SortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
                }
            }
    }
}

class SaveVaultItemUseCase @Inject constructor(
    private val repository: VaultRepository
) {
    suspend operator fun invoke(item: VaultItem): Result<Unit> {
        if (item.title.isBlank()) {
            return Result.failure(IllegalArgumentException("Title cannot be empty"))
        }
        return repository.saveItem(
            item.copy(
                title = item.title.trim(),
                creator = item.creator.trim().ifBlank { "Unknown" },
                notes = item.notes.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }
}

class UpdateVaultItemUseCase @Inject constructor(
    private val repository: VaultRepository
) {
    suspend operator fun invoke(
        id: String,
        title: String,
        creator: String,
        notes: String,
        isFavorite: Boolean
    ): Result<Unit> {
        if (title.isBlank()) {
            return Result.failure(IllegalArgumentException("Title cannot be empty"))
        }
        return repository.updateItem(
            id = id,
            title = title.trim(),
            creator = creator.trim().ifBlank { "Unknown" },
            notes = notes.trim(),
            isFavorite = isFavorite
        )
    }
}

class DeleteVaultItemUseCase @Inject constructor(
    private val repository: VaultRepository
) {
    suspend operator fun invoke(id: String): Result<Unit> = repository.deleteItem(id)
}

class DownloadVaultItemUseCase @Inject constructor(
    private val repository: VaultRepository
) {
    suspend operator fun invoke(item: VaultItem, audioOnly: Boolean = false): Result<Unit> =
        repository.downloadItem(item, audioOnly)
}
