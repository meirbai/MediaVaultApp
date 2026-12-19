package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.VaultItem
import kotlinx.coroutines.flow.Flow

interface VaultRepository {
    fun observeItems(): Flow<List<VaultItem>>
    fun observeItem(id: String): Flow<VaultItem?>
    suspend fun syncFromCloud(): Result<Unit>
    suspend fun saveItem(item: VaultItem): Result<Unit>
    suspend fun updateItem(
        id: String,
        title: String,
        creator: String,
        notes: String,
        isFavorite: Boolean
    ): Result<Unit>
    suspend fun deleteItem(id: String): Result<Unit>
    suspend fun downloadItem(item: VaultItem, audioOnly: Boolean = false): Result<Unit>
}
