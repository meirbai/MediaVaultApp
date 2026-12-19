package com.example.mediavaultapp.data.repository

import android.content.Context
import android.util.Log
import com.example.mediavaultapp.data.local.db.VaultItemEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.local.db.toEntity
import com.example.mediavaultapp.data.service.MediaDownloadService
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.VaultRepository
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "VaultRepositoryImpl"

class VaultRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    accounts: com.example.mediavaultapp.di.AccountDatabases,
    private val firestore: FirebaseFirestore
) : VaultRepository {

    private val account = accounts.current()
    private val vaultItemDao = account.db.vaultItemDao()
    private val cloudScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun observeItems(): Flow<List<VaultItem>> =
        vaultItemDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeItem(id: String): Flow<VaultItem?> =
        vaultItemDao.observeById(id).map { it?.toDomain() }

    override suspend fun syncFromCloud(): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = account.uid
            ?: return@withContext Result.success(Unit)
        try {
            val snapshot = userVaultCollection(uid).get().await()
            val remoteEntities = snapshot.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val title = doc.getString("title") ?: return@mapNotNull null
                val existingLocal = vaultItemDao.getById(id)
                VaultItemEntity(
                    id = id,
                    title = title,
                    creator = doc.getString("creator").orEmpty().ifBlank { "Unknown" },
                    type = doc.getString("type") ?: MediaType.VIDEO.name,
                    thumbnailUrl = doc.getString("thumbnailUrl"),
                    streamUrl = doc.getString("streamUrl"),
                    youtubeVideoId = doc.getString("youtubeVideoId"),
                    localFilePath = existingLocal?.localFilePath,
                    downloadStatus = existingLocal?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED.name,
                    downloadProgress = existingLocal?.downloadProgress ?: 0,
                    notes = doc.getString("notes").orEmpty(),
                    isFavorite = doc.getBoolean("isFavorite") ?: false,
                    updatedAtMillis = doc.getLong("updatedAtMillis") ?: System.currentTimeMillis()
                )
            }
            if (remoteEntities.isNotEmpty()) {
                vaultItemDao.upsertAll(remoteEntities)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud sync failed", e)
            Result.failure(e)
        }
    }

    override suspend fun saveItem(item: VaultItem): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = vaultItemDao.getById(item.id)
            val merged = item.copy(
                localFilePath = item.localFilePath ?: existing?.localFilePath,
                downloadStatus = if (existing?.downloadStatus == DownloadStatus.DOWNLOADED.name && item.downloadStatus != DownloadStatus.DOWNLOADING) {
                    DownloadStatus.DOWNLOADED
                } else {
                    item.downloadStatus
                },
                downloadProgress = if (existing?.downloadStatus == DownloadStatus.DOWNLOADED.name && item.downloadStatus != DownloadStatus.DOWNLOADING) {
                    100
                } else {
                    item.downloadProgress
                },
                updatedAtMillis = System.currentTimeMillis()
            )
            vaultItemDao.upsert(merged.toEntity())
            // Sync to Firestore asynchronously so local saves and downloads NEVER block!
            pushToCloudAsync(merged)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateItem(
        id: String,
        title: String,
        creator: String,
        notes: String,
        isFavorite: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            vaultItemDao.updateMetadata(
                id = id,
                title = title,
                creator = creator,
                notes = notes,
                isFavorite = isFavorite,
                updatedAtMillis = now
            )
            val updated = vaultItemDao.getById(id)?.toDomain()
            if (updated != null) {
                pushToCloudAsync(updated)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteItem(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = vaultItemDao.getById(id)
            existing?.localFilePath?.let { path ->
                runCatching { File(path).delete() }
            }
            vaultItemDao.deleteById(id)
            val uid = account.uid
            if (uid != null) {
                cloudScope.launch {
                    runCatching {
                        userVaultCollection(uid).document(id).delete().await()
                    }.onFailure { Log.w(TAG, "Cloud delete failed for $id", it) }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun downloadItem(item: VaultItem, audioOnly: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                // Immediately mark DOWNLOADING in Room so UI shows progress on the very first frame!
                val musicDownload = item.type == MediaType.MUSIC || (audioOnly && item.type == MediaType.VIDEO)
                val initial = item.copy(
                    type = if (musicDownload) MediaType.MUSIC else item.type,
                    downloadStatus = DownloadStatus.DOWNLOADING,
                    downloadProgress = 1,
                    updatedAtMillis = System.currentTimeMillis()
                )
                vaultItemDao.upsert(initial.toEntity())
                pushToCloudAsync(initial)

                val intent = MediaDownloadService.createIntent(
                    context = context,
                    itemId = item.id,
                    title = item.title,
                    downloadUrl = item.streamUrl,
                    youtubeVideoId = item.youtubeVideoId,
                    audioOnly = audioOnly || musicDownload,
                    mediaType = initial.type
                )
                context.startService(intent.putExtra("owner", requireNotNull(account.uid)))
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun pushToCloudAsync(item: VaultItem) {
        val uid = account.uid ?: return
        val data = hashMapOf(
            "id" to item.id,
            "title" to item.title,
            "creator" to item.creator,
            "type" to item.type.name,
            "thumbnailUrl" to item.thumbnailUrl,
            "streamUrl" to item.streamUrl?.takeIf { it.startsWith("https://") && item.youtubeVideoId == null },
            "youtubeVideoId" to item.youtubeVideoId,
            "notes" to item.notes,
            "isFavorite" to item.isFavorite,
            "updatedAtMillis" to item.updatedAtMillis
        )
        cloudScope.launch {
            runCatching {
                userVaultCollection(uid).document(item.id).set(data).await()
            }.onFailure { Log.w(TAG, "Cloud write failed for ${item.id}", it) }
        }
    }

    private fun userVaultCollection(uid: String) =
        firestore.collection("users").document(uid).collection("vault_items")
}
