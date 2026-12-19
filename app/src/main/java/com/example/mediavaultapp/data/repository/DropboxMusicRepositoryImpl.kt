package com.example.mediavaultapp.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.mediavaultapp.BuildConfig
import com.example.mediavaultapp.data.local.db.DropboxTrackDao
import com.example.mediavaultapp.data.local.db.DropboxTrackEntity
import com.example.mediavaultapp.data.local.db.toDomain
import com.example.mediavaultapp.data.remote.DropboxApi
import com.example.mediavaultapp.data.remote.DropboxContinueRequest
import com.example.mediavaultapp.data.remote.DropboxEntryDto
import com.example.mediavaultapp.data.remote.DropboxListFolderRequest
import com.example.mediavaultapp.data.remote.DropboxTempLinkRequest
import com.example.mediavaultapp.data.remote.extractFileNameFromDropboxUrl
import com.example.mediavaultapp.data.remote.isAudioFileName
import com.example.mediavaultapp.data.remote.parseArtistAndTitle
import com.example.mediavaultapp.data.remote.parseContentDispositionFileName
import com.example.mediavaultapp.data.remote.toDropboxDirectFileUrl
import com.example.mediavaultapp.data.remote.toDropboxBinaryDownloadUrl
import com.example.mediavaultapp.domain.model.DropboxConfig
import com.example.mediavaultapp.domain.model.DropboxTrack
import com.example.mediavaultapp.domain.repository.DropboxMusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipFile
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import okhttp3.Response

private val Context.dropboxDataStore: DataStore<Preferences> by preferencesDataStore(name = "dropbox_music_config")

class DropboxMusicRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dropboxApi: DropboxApi,
    private val okHttpClient: OkHttpClient,
    private val dropboxTrackDao: DropboxTrackDao
) : DropboxMusicRepository {

    override val config: Flow<DropboxConfig> = context.dropboxDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            DropboxConfig(
                accessToken = prefs[KEY_TOKEN]?.trim()
                    ?: BuildConfig.DROPBOX_ACCESS_TOKEN,
                folderPath = prefs[KEY_FOLDER_PATH].orEmpty(),
                sharedFolderUrl = prefs[KEY_SHARED_FOLDER_URL]?.trim()
                    ?: BuildConfig.DROPBOX_SHARED_FOLDER_URL
            )
        }

    override fun observeTracks(): Flow<List<DropboxTrack>> =
        dropboxTrackDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveConfig(
        accessToken: String,
        folderPath: String,
        sharedFolderUrl: String
    ) {
        context.dropboxDataStore.edit { prefs ->
            prefs[KEY_TOKEN] = accessToken.trim()
            prefs[KEY_FOLDER_PATH] = folderPath.trim()
            prefs[KEY_SHARED_FOLDER_URL] = sharedFolderUrl.trim()
        }
    }

    override suspend fun syncDropboxTracks(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val currentConfig = config.first()
            if (!currentConfig.isConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Paste a Dropbox Shared Folder link, Song link, or Access Token first.")
                )
            }

            val (entities, isFullFolderReplace) = when {
                currentConfig.sharedFolderUrl.isNotBlank() ->
                    downloadAndImportDropboxShareUrl(
                        rawUrl = currentConfig.sharedFolderUrl,
                        isManualLink = false
                    )
                else -> syncViaApiToken(currentConfig) to true
            }

            dropboxTrackDao.saveSync(entities, isFullFolderReplace)
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            val reason = when (e.code()) {
                401 -> "Dropbox rejected the access token. Replace it in Settings or paste a public share link."
                403 -> "Dropbox denied access. Check the token’s file permissions or paste a public share link."
                409 -> "Dropbox could not list that folder. Check the path in the token’s Dropbox folder, or clear the path to sync its root."
                429 -> "Dropbox has temporarily limited requests. Try again later."
                else -> "Dropbox returned HTTP ${e.code()}. Try syncing again later."
            }
            Result.failure(IllegalStateException(reason, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncViaApiToken(cfg: DropboxConfig): List<DropboxTrackEntity> = coroutineScope {
        val bearer = "Bearer ${cfg.accessToken.removePrefix("Bearer ").trim()}"
        val cleanPath = normalizeDropboxPath(cfg.folderPath)

        val allEntries = mutableListOf<DropboxEntryDto>()
        var response = dropboxApi.listFolder(
            bearerToken = bearer,
            body = DropboxListFolderRequest(
                path = cleanPath,
                recursive = false
            )
        )
        allEntries += response.entries
        while (response.hasMore && !response.cursor.isNullOrBlank()) {
            response = dropboxApi.listFolderContinue(
                bearerToken = bearer,
                body = DropboxContinueRequest(cursor = response.cursor.orEmpty())
            )
            allEntries += response.entries
        }

        val audioEntries = allEntries.filter { entry ->
            entry.tag == "file" && isAudioFileName(entry.name.orEmpty())
        }

        val now = System.currentTimeMillis()
        audioEntries.mapIndexed { index, entry ->
            async {
                val fileName = entry.name.orEmpty()
                val path = entry.pathLower ?: entry.pathDisplay
                val (artist, title) = parseArtistAndTitle(fileName)
                val tempLink = if (!path.isNullOrBlank()) {
                    runCatching {
                        dropboxApi.getTemporaryLink(bearer, DropboxTempLinkRequest(path)).link
                    }.getOrNull()
                } else null

                val id = entry.id?.replace(":", "_") ?: "dbx_${fileName.hashCode()}"
                val existing = dropboxTrackDao.getById(id)
                DropboxTrackEntity(
                    id = id,
                    title = title,
                    artist = artist,
                    fileName = fileName,
                    streamUrl = tempLink ?: existing?.streamUrl,
                    localFilePath = existing?.localFilePath,
                    dropboxPath = path,
                    sizeBytes = entry.size ?: 0L,
                    isManualLink = false,
                    addedAtMillis = now - index
                )
            }
        }.awaitAll()
    }

    /**
     * Universal Dropbox downloader that handles BOTH Shared Folder links (ZIP archives)
     * AND Single File share links (/scl/fi/..., /s/..., or direct audio URLs).
     * Returns Pair(importedEntities, isFolderZipArchive).
     */
    private fun downloadAndImportDropboxShareUrl(
        rawUrl: String,
        isManualLink: Boolean,
        customTitle: String = "",
        customArtist: String = ""
    ): Pair<List<DropboxTrackEntity>, Boolean> {
        val primaryUrl = toDropboxBinaryDownloadUrl(rawUrl)
        val targetDir = File(context.filesDir, "dropbox_music").apply { mkdirs() }
        val now = System.currentTimeMillis()

        val initial = executeDropboxGet(primaryUrl)
        val directUrl = toDropboxDirectFileUrl(primaryUrl)
        val download = if (initial.isSuccessful && isHtmlContentType(initial) && directUrl != primaryUrl) {
            initial.close()
            executeDropboxGet(directUrl)
        } else initial
        download.use { response ->
            if (!response.isSuccessful) {
                val reason = when (response.code) {
                    401, 403 -> "Check that anyone with the link can view and download."
                    404, 410 -> "This shared item may have been moved or its link disabled."
                    429 -> "Dropbox has temporarily limited downloads. Try again later."
                    else -> "Try syncing again later."
                }
                throw IllegalStateException("Dropbox returned HTTP ${response.code}. $reason")
            }
            if (isHtmlContentType(response)) {
                throw IllegalStateException(
                    "Dropbox returned a web preview instead of audio. Make sure the link is public ('Anyone with link can view')."
                )
            }

            val body = response.body ?: throw IllegalStateException("Empty response from Dropbox")
            val bis = BufferedInputStream(body.byteStream(), 32 * 1024)
            bis.mark(8)
            val magic = ByteArray(4)
            var readCount = 0
            while (readCount < 4) {
                val n = bis.read(magic, readCount, 4 - readCount)
                if (n <= 0) break
                readCount += n
            }
            bis.reset()

            val isZip = readCount == 4 &&
                magic[0] == 0x50.toByte() &&
                magic[1] == 0x4B.toByte() &&
                (magic[2] == 0x03.toByte() || magic[2] == 0x05.toByte())

            if (isZip) {
                val results = mutableListOf<DropboxTrackEntity>()
                val archive = File.createTempFile("dropbox-", ".zip", context.cacheDir)
                try {
                    archive.outputStream().use { bis.copyTo(it) }
                    ZipFile(archive).use { zip ->
                        var index = 0
                        for (entry in zip.entries()) {
                            val fullEntryName = entry.name
                            val rawName = fullEntryName.substringAfterLast('/')
                            val isMacMetadata = fullEntryName.contains("__MACOSX") || rawName.startsWith("._")
                            if (!entry.isDirectory && !isMacMetadata && isAudioFileName(rawName)) {
                                val safeFile = File(targetDir, sanitizeLocalFileName(rawName))
                                safeFile.outputStream().use { out ->
                                    zip.getInputStream(entry).use { it.copyTo(out) }
                                }
                                if (safeFile.length() > 512L) {
                                    val (artist, title) = parseArtistAndTitle(rawName)
                                    results += DropboxTrackEntity(
                                        id = "dbx_zip_${rawName.lowercase().hashCode()}",
                                        title = title,
                                        artist = artist,
                                        fileName = rawName,
                                        streamUrl = null,
                                        localFilePath = safeFile.absolutePath,
                                        dropboxPath = null,
                                        sizeBytes = safeFile.length(),
                                        isManualLink = isManualLink,
                                        addedAtMillis = now - index
                                    )
                                    index++
                                } else {
                                    safeFile.delete()
                                }
                            }
                        }
                    }
                } finally {
                    archive.delete()
                }
                return results to !isManualLink
            } else {
                // Single audio file download (works for /scl/fi/..., /s/..., or direct audio URLs!)
                val headerFileName = parseContentDispositionFileName(response.header("Content-Disposition"))
                val finalUrlFileName = extractFileNameFromDropboxUrl(response.request.url.toString())
                val rawUrlFileName = extractFileNameFromDropboxUrl(rawUrl)
                val baseName = headerFileName
                    ?: finalUrlFileName.takeIf { isAudioFileName(it) }
                    ?: rawUrlFileName
                val ensuredFileName = ensureAudioExtension(baseName, response.header("Content-Type"))
                val safeFile = File(targetDir, sanitizeLocalFileName(ensuredFileName))

                safeFile.outputStream().use { out ->
                    bis.copyTo(out)
                }

                if (safeFile.length() < 1024L) {
                    safeFile.delete()
                    throw IllegalStateException("Downloaded file is empty or not a valid audio stream. Check the Dropbox share link.")
                }

                val (parsedArtist, parsedTitle) = parseArtistAndTitle(ensuredFileName)
                val stableKey = safeFile.name.lowercase().hashCode()
                val entity = DropboxTrackEntity(
                    id = if (isManualLink) "dbx_link_$stableKey" else "dbx_file_$stableKey",
                    title = customTitle.ifBlank { parsedTitle },
                    artist = customArtist.ifBlank { parsedArtist },
                    fileName = ensuredFileName,
                    streamUrl = primaryUrl,
                    localFilePath = safeFile.absolutePath,
                    dropboxPath = null,
                    sizeBytes = safeFile.length(),
                    isManualLink = true,
                    addedAtMillis = now
                )
                return listOf(entity) to false
            }
        }
    }

    override suspend fun addSharedFileLink(
        sharedFileUrl: String,
        customTitle: String,
        customArtist: String
    ): Result<DropboxTrack> = withContext(Dispatchers.IO) {
        try {
            val (imported, _) = downloadAndImportDropboxShareUrl(
                rawUrl = sharedFileUrl,
                isManualLink = true,
                customTitle = customTitle,
                customArtist = customArtist
            )
            if (imported.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No audio files (.mp3/.m4a/.wav) found at that Dropbox link.")
                )
            }
            dropboxTrackDao.upsertAll(imported)
            Result.success(imported.first().toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun resolvePlayableUrl(track: DropboxTrack): Result<String> =
        withContext(Dispatchers.IO) {
            track.localFilePath?.takeIf { File(it).exists() && File(it).length() > 512L }?.let {
                return@withContext Result.success(it)
            }
            val cfg = config.first()
            if (!track.dropboxPath.isNullOrBlank() && cfg.accessToken.isNotBlank()) {
                val bearer = "Bearer ${cfg.accessToken.removePrefix("Bearer ").trim()}"
                val fresh = runCatching {
                    dropboxApi.getTemporaryLink(bearer, DropboxTempLinkRequest(track.dropboxPath)).link
                }.getOrNull()
                if (!fresh.isNullOrBlank()) {
                    dropboxTrackDao.updateStreamUrl(track.id, fresh)
                    return@withContext Result.success(fresh)
                }
            }
            track.streamUrl?.takeIf { it.isNotBlank() }?.let { remoteUrl ->
                // Download & cache locally on first play if not yet cached, avoiding MediaPlayer 302 redirect failures
                val cached = runCatching {
                    val (downloaded, _) = downloadAndImportDropboxShareUrl(
                        rawUrl = remoteUrl,
                        isManualLink = true,
                        customTitle = track.title,
                        customArtist = track.artist
                    )
                    downloaded.firstOrNull()?.localFilePath
                }.getOrNull()
                if (!cached.isNullOrBlank()) {
                    return@withContext Result.success(cached)
                }
                return@withContext Result.success(remoteUrl)
            }
            Result.failure(IllegalStateException("Could not resolve audio stream from Dropbox. Try syncing again in Settings."))
        }

    override suspend fun deleteTrack(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = dropboxTrackDao.getById(id)
            existing?.localFilePath?.let { runCatching { File(it).delete() } }
            dropboxTrackDao.deleteById(id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeDropboxGet(url: String): Response {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "*/*")
            .build()
        return okHttpClient.newCall(request).execute()
    }

    private fun isHtmlContentType(response: Response): Boolean =
        response.header("Content-Type").orEmpty().contains("text/html", ignoreCase = true)

    private fun sanitizeLocalFileName(name: String): String =
        name.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "dropbox_track.mp3" }

    private fun ensureAudioExtension(fileName: String, contentType: String?): String {
        if (isAudioFileName(fileName)) return fileName
        val ct = contentType.orEmpty().lowercase()
        val ext = when {
            ct.contains("mp4") || ct.contains("m4a") -> "m4a"
            ct.contains("wav") -> "wav"
            ct.contains("ogg") -> "ogg"
            ct.contains("flac") -> "flac"
            ct.contains("aac") -> "aac"
            else -> "mp3"
        }
        return "${fileName.substringBeforeLast('.').ifBlank { "Dropbox Track" }}.$ext"
    }

    private fun normalizeDropboxPath(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed == "/") return ""
        return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("dropbox_access_token")
        val KEY_FOLDER_PATH = stringPreferencesKey("dropbox_folder_path")
        val KEY_SHARED_FOLDER_URL = stringPreferencesKey("dropbox_shared_folder_url")
    }
}
