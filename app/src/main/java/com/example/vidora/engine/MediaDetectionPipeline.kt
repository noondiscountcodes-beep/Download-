package com.example.vidora.engine

import com.example.vidora.data.MediaInformationRepository
import com.example.vidora.model.DetectedMedia
import com.example.vidora.model.PermissionStatus
import com.example.vidora.model.RawDomMediaSnapshot

/**
 * Coordinates the 6 VIDORA layers:
 * 1. MediaDetectionLayer
 * 2. SourceAdapterRegistry
 * 3. DownloadPermissionValidator
 * 4. QualityMetadataParser
 * 5. MediaInformationRepository
 * (6. DownloadEngine is invoked only upon explicit user confirmation)
 */
class MediaDetectionPipeline(
    private val adapterRegistry: SourceAdapterRegistry,
    private val repository: MediaInformationRepository,
) {
    fun processSnapshots(snapshots: List<RawDomMediaSnapshot>): List<DetectedMedia> {
        val now = System.currentTimeMillis()
        val processed = snapshots.mapNotNull { snap ->
            val adapter = adapterRegistry.resolveBestAdapter(snap) ?: return@mapNotNull null
            val extraction = adapter.extract(snap)
            val validation = DownloadPermissionValidator.validate(extraction)

            val qualities = if (validation.status == PermissionStatus.ALLOWED) {
                QualityMetadataParser.parseRealQualities(
                    candidates = validation.allowedCandidates,
                    fallbackWidth = snap.videoWidth,
                    fallbackHeight = snap.videoHeight,
                )
            } else {
                emptyList()
            }

            val signature = MediaInformationRepository.computeSignature(
                pageUrl = snap.pageUrl,
                elementKey = snap.elementKey,
                qualityUrls = qualities.map { it.url }.ifEmpty {
                    listOfNotNull(snap.currentSrc) + snap.sources.map { it.url }
                },
                marker = "${validation.status.name}_${snap.hasEmeOrDrm}",
            )

            DetectedMedia(
                signatureId = signature,
                elementKey = snap.elementKey,
                pageUrl = snap.pageUrl,
                title = extraction.title,
                thumbnailUrl = extraction.thumbnailUrl,
                durationSeconds = extraction.durationSeconds,
                adapterId = adapter.id,
                adapterName = adapter.name,
                permissionStatus = validation.status,
                denialReason = validation.denialReason,
                qualities = qualities,
                detectedAtMs = now,
            )
        }

        if (processed.isNotEmpty()) {
            repository.upsertDetectedMedia(processed)
        }
        return processed
    }

    fun processSnapshotJson(rawJson: String): List<DetectedMedia> {
        val snapshots = MediaDetectionLayer.parseSnapshotJson(rawJson)
        return processSnapshots(snapshots)
    }
}
