package com.example.vidora.data

import com.example.vidora.model.BannerNotification
import com.example.vidora.model.DetectedMedia
import com.example.vidora.model.PermissionStatus
import com.example.vidora.model.QaScenarioType
import com.example.vidora.model.QaTestRecord
import com.example.vidora.model.QaTestStatus
import com.example.vidora.model.SessionDownloadStatus
import com.example.vidora.model.SessionDownloadTask
import com.example.vidora.model.SmartButtonState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Session-only Media Information Repository.
 * Holds detected media for the active page/navigation session,
 * prevents duplicate detections via canonical signatures,
 * and tracks current-session downloads without permanent database storage.
 */
class MediaInformationRepository {

    private val _detectedMedia = MutableStateFlow<List<DetectedMedia>>(emptyList())
    val detectedMedia: StateFlow<List<DetectedMedia>> = _detectedMedia.asStateFlow()

    private val _selectedMediaSignature = MutableStateFlow<String?>(null)
    val selectedMediaSignature: StateFlow<String?> = _selectedMediaSignature.asStateFlow()

    private val _smartButtonState = MutableStateFlow(SmartButtonState.IDLE)
    val smartButtonState: StateFlow<SmartButtonState> = _smartButtonState.asStateFlow()

    private val _bannerNotification = MutableStateFlow<BannerNotification?>(null)
    val bannerNotification: StateFlow<BannerNotification?> = _bannerNotification.asStateFlow()

    private val _sessionDownloads = MutableStateFlow<List<SessionDownloadTask>>(emptyList())
    val sessionDownloads: StateFlow<List<SessionDownloadTask>> = _sessionDownloads.asStateFlow()

    private val _qaRecords = MutableStateFlow(
        QaScenarioType.entries.map { QaTestRecord(scenario = it) }
    )
    val qaRecords: StateFlow<List<QaTestRecord>> = _qaRecords.asStateFlow()

    private val seenSignatures = mutableSetOf<String>()

    fun clearPageMedia() {
        _detectedMedia.value = emptyList()
        _selectedMediaSignature.value = null
        _smartButtonState.value = SmartButtonState.IDLE
        _bannerNotification.value = null
    }

    fun selectMedia(signatureId: String) {
        if (_detectedMedia.value.any { it.signatureId == signatureId }) {
            _selectedMediaSignature.value = signatureId
            recomputeSmartButtonState()
        }
    }

    fun dismissBanner() {
        _bannerNotification.value = null
    }

    fun upsertDetectedMedia(incoming: List<DetectedMedia>) {
        if (incoming.isEmpty()) {
            return
        }

        val current = _detectedMedia.value.toMutableList()
        var newlyDiscoveredTitle: String? = null
        var changedSourceTitle: String? = null

        for (item in incoming) {
            val existingBySignatureIdx = current.indexOfFirst { it.signatureId == item.signatureId }
            if (existingBySignatureIdx >= 0) {
                // Same video already detected -> merge enriched metadata (e.g. duration / probed sizes) without duplicating
                val existing = current[existingBySignatureIdx]
                current[existingBySignatureIdx] = item.copy(
                    detectedAtMs = existing.detectedAtMs,
                    sourceChanged = existing.sourceChanged,
                )
                continue
            }

            // Check if the same video element switched its source during playback
            val sameElementIdx = current.indexOfFirst {
                it.pageUrl == item.pageUrl && it.elementKey == item.elementKey
            }
            if (sameElementIdx >= 0) {
                val updated = item.copy(sourceChanged = true)
                current[sameElementIdx] = updated
                seenSignatures.add(updated.signatureId)
                changedSourceTitle = updated.title
                if (_selectedMediaSignature.value == current[sameElementIdx].signatureId || _selectedMediaSignature.value == null) {
                    _selectedMediaSignature.value = updated.signatureId
                }
            } else {
                // Brand new video on this page (or navigating to another video)
                current.add(item)
                if (seenSignatures.add(item.signatureId)) {
                    newlyDiscoveredTitle = item.title
                }
            }
        }

        _detectedMedia.value = current
        if (_selectedMediaSignature.value == null || current.none { it.signatureId == _selectedMediaSignature.value }) {
            _selectedMediaSignature.value = current.firstOrNull()?.signatureId
        }

        if (changedSourceTitle != null) {
            _bannerNotification.value = BannerNotification(
                id = System.nanoTime(),
                mediaTitle = changedSourceTitle,
                message = "تم رصد تغير مصدر الفيديو أثناء التشغيل وتحديث الجودات.",
                isSourceChange = true,
            )
        } else if (newlyDiscoveredTitle != null) {
            _bannerNotification.value = BannerNotification(
                id = System.nanoTime(),
                mediaTitle = newlyDiscoveredTitle,
                message = "تم اكتشاف وسيط فيديو في الصفحة.",
                isSourceChange = false,
            )
        }

        recomputeSmartButtonState()
    }

    fun updateMediaQualities(signatureId: String, updatedItem: DetectedMedia) {
        _detectedMedia.value = _detectedMedia.value.map {
            if (it.signatureId == signatureId) updatedItem else it
        }
        recomputeSmartButtonState()
    }

    fun addSessionDownload(task: SessionDownloadTask) {
        _sessionDownloads.value = listOf(task) + _sessionDownloads.value
        recomputeSmartButtonState()
    }

    fun updateSessionDownload(
        downloadManagerId: Long,
        progressPercent: Int,
        status: SessionDownloadStatus,
        totalBytes: Long?,
        localUri: String?,
        errorReason: String?,
    ) {
        _sessionDownloads.value = _sessionDownloads.value.map { task ->
            if (task.downloadManagerId == downloadManagerId) {
                task.copy(
                    progressPercent = progressPercent,
                    status = status,
                    fileSizeBytes = totalBytes ?: task.fileSizeBytes,
                    localUri = localUri ?: task.localUri,
                    errorReason = errorReason,
                )
            } else {
                task
            }
        }
        recomputeSmartButtonState()
    }

    fun recordQaResult(
        scenario: QaScenarioType,
        observedState: SmartButtonState,
        detectedCount: Int,
        details: String,
    ) {
        val passed = observedState == scenario.expectedButtonState && when (scenario) {
            QaScenarioType.MULTI_VIDEO -> detectedCount >= 2
            QaScenarioType.DIRECT_MP4, QaScenarioType.DIRECT_WEBM, QaScenarioType.DYNAMIC_SOURCE_CHANGE -> detectedCount >= 1
            else -> true
        }
        _qaRecords.value = _qaRecords.value.map { rec ->
            if (rec.scenario == scenario) {
                rec.copy(
                    status = if (passed) QaTestStatus.PASSED else QaTestStatus.FAILED,
                    observedButtonState = observedState,
                    observedDetails = details,
                    detectedCount = detectedCount,
                    testedAtMs = System.currentTimeMillis(),
                    certified = passed,
                )
            } else {
                rec
            }
        }
    }

    fun activeMedia(): DetectedMedia? {
        val sig = _selectedMediaSignature.value
        return _detectedMedia.value.firstOrNull { it.signatureId == sig } ?: _detectedMedia.value.firstOrNull()
    }

    fun recomputeSmartButtonState() {
        val active = activeMedia()
        if (active == null) {
            _smartButtonState.value = SmartButtonState.IDLE
            return
        }

        val relatedTask = _sessionDownloads.value.firstOrNull { it.mediaSignatureId == active.signatureId }
        if (relatedTask != null) {
            when (relatedTask.status) {
                SessionDownloadStatus.PENDING,
                SessionDownloadStatus.RUNNING,
                SessionDownloadStatus.PAUSED -> {
                    _smartButtonState.value = SmartButtonState.DOWNLOADING
                    return
                }
                SessionDownloadStatus.COMPLETED -> {
                    _smartButtonState.value = SmartButtonState.COMPLETED
                    return
                }
                SessionDownloadStatus.FAILED -> Unit
            }
        }

        _smartButtonState.value = when (active.permissionStatus) {
            PermissionStatus.PROTECTED_DRM -> SmartButtonState.PROTECTED_MEDIA
            PermissionStatus.UNSUPPORTED_FORMAT,
            PermissionStatus.NO_DIRECT_DOWNLOAD_LINK,
            PermissionStatus.AUTH_REQUIRED -> SmartButtonState.UNSUPPORTED_MEDIA
            PermissionStatus.ALLOWED -> {
                if (active.qualities.isNotEmpty()) {
                    SmartButtonState.DOWNLOAD_AVAILABLE
                } else {
                    SmartButtonState.VIDEO_DETECTED
                }
            }
        }
    }

    companion object {
        fun computeSignature(pageUrl: String, elementKey: String, qualityUrls: List<String>, marker: String): String {
            val normalizedPage = pageUrl.substringBefore('#')
            val joinedUrls = qualityUrls.sorted().joinToString("|")
            return "${normalizedPage}_${elementKey}_${joinedUrls.hashCode()}_${marker}"
        }
    }
}
