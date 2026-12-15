package com.example.vidora.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.example.vidora.model.MediaQualityOption
import com.example.vidora.model.SessionDownloadStatus

data class DownloadPollSnapshot(
    val status: SessionDownloadStatus,
    val progressPercent: Int,
    val totalBytes: Long?,
    val localUri: String?,
    val errorReason: String?,
)

interface MediaDownloader {
    fun enqueueDownload(
        title: String,
        quality: MediaQualityOption,
        userConfirmed: Boolean,
    ): Result<Long>

    fun queryStatus(downloadId: Long): DownloadPollSnapshot?
}

class AndroidDownloadManagerEngine(
    private val context: Context,
) : MediaDownloader {

    private val downloadManager: DownloadManager by lazy {
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    }

    override fun enqueueDownload(
        title: String,
        quality: MediaQualityOption,
        userConfirmed: Boolean,
    ): Result<Long> {
        if (!userConfirmed) {
            return Result.failure(IllegalStateException("لا يمكن بدء التنزيل قبل موافقة المستخدم الصريحة."))
        }
        return runCatching {
            val uri = Uri.parse(quality.url)
            val ext = when {
                quality.containerLabel.equals("WebM", ignoreCase = true) -> "webm"
                quality.containerLabel.equals("MOV", ignoreCase = true) -> "mov"
                else -> "mp4"
            }
            val safeTitle = title
                .replace(Regex("""[^\p{L}\p{N}_\-\s]"""), "")
                .trim()
                .ifBlank { "vidora_video" }
                .take(40)
            val qualityTag = quality.tier.label.replace("/", "_").replace(" ", "")
            val fileName = "${safeTitle}_${qualityTag}_${System.currentTimeMillis() % 10000}.$ext"

            val request = DownloadManager.Request(uri).apply {
                setTitle("$safeTitle (${quality.tier.label})")
                setDescription("تنزيل عبر VIDORA • ${quality.containerLabel}")
                setMimeType(quality.mimeType)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VIDORA/$fileName")
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            downloadManager.enqueue(request)
        }
    }

    override fun queryStatus(downloadId: Long): DownloadPollSnapshot? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        downloadManager.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val downloadedCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)

            val rawStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_PENDING
            val bytesSoFar = if (downloadedCol >= 0) cursor.getLong(downloadedCol) else 0L
            val totalBytes = if (totalCol >= 0) cursor.getLong(totalCol).takeIf { it > 0 } else null
            val localUri = if (uriCol >= 0) cursor.getString(uriCol) else null
            val reasonCode = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0

            val mappedStatus = when (rawStatus) {
                DownloadManager.STATUS_PENDING -> SessionDownloadStatus.PENDING
                DownloadManager.STATUS_RUNNING -> SessionDownloadStatus.RUNNING
                DownloadManager.STATUS_PAUSED -> SessionDownloadStatus.PAUSED
                DownloadManager.STATUS_SUCCESSFUL -> SessionDownloadStatus.COMPLETED
                DownloadManager.STATUS_FAILED -> SessionDownloadStatus.FAILED
                else -> SessionDownloadStatus.PENDING
            }

            val pct = when {
                mappedStatus == SessionDownloadStatus.COMPLETED -> 100
                totalBytes != null && totalBytes > 0 -> ((bytesSoFar * 100L) / totalBytes).toInt().coerceIn(0, 99)
                else -> 0
            }

            val errorText = if (mappedStatus == SessionDownloadStatus.FAILED) {
                "تعذر إكمال التنزيل (رمز النظام: $reasonCode)"
            } else {
                null
            }

            return DownloadPollSnapshot(
                status = mappedStatus,
                progressPercent = pct,
                totalBytes = totalBytes,
                localUri = localUri,
                errorReason = errorText,
            )
        }
        return null
    }
}
