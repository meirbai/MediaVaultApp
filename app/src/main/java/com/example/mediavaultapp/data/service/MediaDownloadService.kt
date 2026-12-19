package com.example.mediavaultapp.data.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.mediavaultapp.R
import com.example.mediavaultapp.data.local.db.VaultItemDao
import com.example.mediavaultapp.data.remote.YouTubeStreamExtractor
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.MediaType
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TAG = "MediaDownloadService"
private const val CHANNEL_ID = "media_downloads"

@AndroidEntryPoint
class MediaDownloadService : Service() {

    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var accounts: com.example.mediavaultapp.di.AccountDatabases
    @Inject lateinit var youTubeStreamExtractor: YouTubeStreamExtractor

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeDownloads = AtomicInteger(0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val itemId = intent?.getStringExtra(EXTRA_ITEM_ID)
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Media" }
        val downloadUrl = intent?.getStringExtra(EXTRA_DOWNLOAD_URL)
        val youtubeVideoId = intent?.getStringExtra(EXTRA_YOUTUBE_VIDEO_ID)
        val audioOnly = intent?.getBooleanExtra(EXTRA_AUDIO_ONLY, false) ?: false
        val mediaType = intent?.getStringExtra(EXTRA_MEDIA_TYPE) ?: MediaType.VIDEO.name

        val account = accounts.current()
        val vaultItemDao = account.db.vaultItemDao()
        if (account.uid == null || account.uid != intent?.getStringExtra("owner") || itemId.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        activeDownloads.incrementAndGet()
        serviceScope.launch {
            try {
                vaultItemDao.updateDownloadState(
                    id = itemId,
                    status = DownloadStatus.DOWNLOADING.name,
                    progress = 3,
                    localFilePath = null,
                    updatedAtMillis = System.currentTimeMillis()
                )

                val downloadsDir = File(filesDir, "downloads/${account.db.openHelper.databaseName}").apply { mkdirs() }
                val safeName = itemId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

                val targetFile = when {
                    !youtubeVideoId.isNullOrBlank() -> {
                        vaultItemDao.updateDownloadProgress(itemId, 6)
                        val resolved = youTubeStreamExtractor
                            .extractDownloadableStream(youtubeVideoId, audioOnly = audioOnly)
                            .getOrThrow()

                        val finalFile = File(downloadsDir, "$safeName.${resolved.extension}")
                        if (resolved.companionAudioUrl != null && !audioOnly) {
                            // Download H.264 video track + AAC audio track and mux into a standard playable MP4!
                            val tmpVideo = File(downloadsDir, "${safeName}_v.mp4")
                            val tmpAudio = File(downloadsDir, "${safeName}_a.m4a")
                            try {
                                downloadFileWithProgress(vaultItemDao,
                                    url = resolved.primaryUrl,
                                    destination = tmpVideo,
                                    itemId = itemId,
                                    userAgent = resolved.userAgent,
                                    minProgress = 8,
                                    maxProgress = 72
                                )
                                downloadFileWithProgress(vaultItemDao,
                                    url = resolved.companionAudioUrl,
                                    destination = tmpAudio,
                                    itemId = itemId,
                                    userAgent = resolved.userAgent,
                                    minProgress = 72,
                                    maxProgress = 90
                                )
                                vaultItemDao.updateDownloadProgress(itemId, 92)
                                muxVideoAndAudioToMp4(tmpVideo, tmpAudio, finalFile)
                            } finally {
                                tmpVideo.delete()
                                tmpAudio.delete()
                            }
                        } else {
                            downloadFileWithProgress(vaultItemDao,
                                url = resolved.primaryUrl,
                                destination = finalFile,
                                itemId = itemId,
                                userAgent = resolved.userAgent,
                                minProgress = 8,
                                maxProgress = 98
                            )
                        }
                        finalFile
                    }
                    !downloadUrl.isNullOrBlank() -> {
                        val ext = guessExtension(downloadUrl, mediaType)
                        val outFile = File(downloadsDir, "$safeName.$ext")
                        downloadFileWithProgress(vaultItemDao,
                            url = downloadUrl,
                            destination = outFile,
                            itemId = itemId,
                            userAgent = "Mozilla/5.0 (Linux; Android 14)",
                            minProgress = 5,
                            maxProgress = 98
                        )
                        outFile
                    }
                    else -> throw IllegalStateException("No downloadable media stream available")
                }

                vaultItemDao.updateDownloadState(
                    id = itemId,
                    status = DownloadStatus.DOWNLOADED.name,
                    progress = 100,
                    localFilePath = targetFile.absolutePath,
                    updatedAtMillis = System.currentTimeMillis()
                )
                if (account.uid == accounts.current().uid) postCompletionNotification(title, success = true)
            } catch (e: Throwable) {
                Log.e(TAG, "Download failed for $itemId", e)
                vaultItemDao.updateDownloadState(
                    id = itemId,
                    status = DownloadStatus.FAILED.name,
                    progress = 0,
                    localFilePath = null,
                    updatedAtMillis = System.currentTimeMillis()
                )
                if (account.uid == accounts.current().uid) postCompletionNotification(title, success = false)
            } finally {
                if (activeDownloads.decrementAndGet() <= 0) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun downloadFileWithProgress(
        vaultItemDao: VaultItemDao,
        url: String,
        destination: File,
        itemId: String,
        userAgent: String,
        minProgress: Int,
        maxProgress: Int
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L
            var lastReported = minProgress

            body.byteStream().use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = input.read(buffer)
                    while (read >= 0) {
                        if (read > 0) {
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                val span = (maxProgress - minProgress).coerceAtLeast(1)
                                val pct = (minProgress + (downloadedBytes * span) / totalBytes).toInt()
                                    .coerceIn(minProgress, maxProgress)
                                if (pct >= lastReported + 3) {
                                    lastReported = pct
                                    vaultItemDao.updateDownloadProgress(itemId, pct)
                                }
                            }
                        }
                        read = input.read(buffer)
                    }
                }
            }
            if (downloadedBytes < 1024L) {
                destination.delete()
                throw IllegalStateException("Downloaded file was unexpectedly empty")
            }
        }
    }

    private fun muxVideoAndAudioToMp4(videoFile: File, audioFile: File, outputFile: File) {
        if (outputFile.exists()) outputFile.delete()
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIdx = findTrackIndex(videoExtractor, "video/")
                ?: throw IllegalStateException("No video track found")
            val audioTrackIdx = findTrackIndex(audioExtractor, "audio/")
                ?: throw IllegalStateException("No audio track found")

            videoExtractor.selectTrack(videoTrackIdx)
            audioExtractor.selectTrack(audioTrackIdx)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(videoExtractor.getTrackFormat(videoTrackIdx))
            val muxAudioTrack = muxer.addTrack(audioExtractor.getTrackFormat(audioTrackIdx))
            muxer.start()

            val buffer = ByteBuffer.allocate(512 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()

            copySamples(videoExtractor, muxer, muxVideoTrack, buffer, bufferInfo)
            copySamples(audioExtractor, muxer, muxAudioTrack, buffer, bufferInfo)

            muxer.stop()
        } finally {
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun copySamples(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        muxTrackIndex: Int,
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo
    ) {
        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            info.offset = 0
            info.size = sampleSize
            info.presentationTimeUs = extractor.sampleTime
            @Suppress("DEPRECATION")
            val flags = extractor.sampleFlags
            info.flags = if ((flags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
                0
            }
            muxer.writeSampleData(muxTrackIndex, buffer, info)
            extractor.advance()
        }
    }

    private fun guessExtension(url: String, mediaType: String): String {
        val clean = url.substringBefore('?').lowercase()
        return when {
            clean.endsWith(".m4a") -> "m4a"
            clean.endsWith(".mp3") -> "mp3"
            clean.endsWith(".m4v") -> "m4v"
            clean.endsWith(".mp4") -> "mp4"
            mediaType == MediaType.VIDEO.name -> "mp4"
            else -> "m4a"
        }
    }

    private fun postCompletionNotification(title: String, success: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.download_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val contentText = if (success) {
            getString(R.string.download_complete_text, title)
        } else {
            getString(R.string.download_failed_text, title)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(getString(R.string.download_notification_title))
            .setContentText(contentText)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(title.hashCode(), notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_ITEM_ID = "extra_item_id"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_DOWNLOAD_URL = "extra_download_url"
        private const val EXTRA_YOUTUBE_VIDEO_ID = "extra_youtube_video_id"
        private const val EXTRA_AUDIO_ONLY = "extra_audio_only"
        private const val EXTRA_MEDIA_TYPE = "extra_media_type"

        fun createIntent(
            context: Context,
            itemId: String,
            title: String,
            downloadUrl: String?,
            youtubeVideoId: String?,
            audioOnly: Boolean,
            mediaType: MediaType
        ): Intent = Intent(context, MediaDownloadService::class.java).apply {
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
            putExtra(EXTRA_YOUTUBE_VIDEO_ID, youtubeVideoId)
            putExtra(EXTRA_AUDIO_ONLY, audioOnly)
            putExtra(EXTRA_MEDIA_TYPE, mediaType.name)
        }
    }
}
