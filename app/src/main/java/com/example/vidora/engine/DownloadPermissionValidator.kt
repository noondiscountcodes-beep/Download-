package com.example.vidora.engine

import com.example.vidora.model.PermissionStatus
import com.example.vidora.model.RawSourceCandidate

data class PermissionValidationResult(
    val status: PermissionStatus,
    val allowedCandidates: List<RawSourceCandidate>,
    val denialReason: String? = null,
)

object DownloadPermissionValidator {

    private val supportedMimePrefixes = setOf(
        "video/mp4",
        "video/webm",
        "video/quicktime",
        "video/x-m4v",
        "video/3gpp",
    )

    private val supportedExtensions = setOf("mp4", "webm", "mov", "m4v", "3gp")

    private val unsupportedMimeMarkers = setOf(
        "video/x-ms-wmv",
        "video/x-flv",
        "application/x-shockwave-flash",
        "video/x-msvideo",
    )

    private val unsupportedExtensions = setOf("wmv", "flv", "swf", "avi", "rmvb")

    fun validate(extraction: AdapterExtractionResult): PermissionValidationResult {
        if (extraction.hasEmeOrDrm) {
            return PermissionValidationResult(
                status = PermissionStatus.PROTECTED_DRM,
                allowedCandidates = emptyList(),
                denialReason = extraction.drmReason
                    ?: "هذا المحتوى محمي بتقنية DRM. لا يقوم VIDORA بفك التشفير أو استخراج المفاتيح، ويمكنك الاستمرار بالمشاهدة الرسمية.",
            )
        }

        if (extraction.requiresAuthOrToken) {
            return PermissionValidationResult(
                status = PermissionStatus.AUTH_REQUIRED,
                allowedCandidates = emptyList(),
                denialReason = "يتطلب هذا الفيديو صلاحيات وصول أو تسجيل دخول خاص؛ لا يتم تجاوز المصادقة أو صلاحيات المواقع.",
            )
        }

        if (extraction.isAdaptiveWithoutExport) {
            return PermissionValidationResult(
                status = PermissionStatus.NO_DIRECT_DOWNLOAD_LINK,
                allowedCandidates = emptyList(),
                denialReason = "المصدر يعتمد على بث تكيفي (HLS/DASH/Blob) دون توفير رابط تنزيل أو تصدير مصرح به.",
            )
        }

        val httpCandidates = extraction.candidates.filter {
            val u = it.url.trim().lowercase()
            u.startsWith("http://") || u.startsWith("https://")
        }

        if (httpCandidates.isEmpty()) {
            val hasAdaptive = extraction.candidates.any {
                val u = it.url.lowercase()
                u.startsWith("blob:") || u.contains(".m3u8") || u.contains(".mpd")
            }
            return if (hasAdaptive) {
                PermissionValidationResult(
                    status = PermissionStatus.NO_DIRECT_DOWNLOAD_LINK,
                    allowedCandidates = emptyList(),
                    denialReason = "لا يعرض المصدر رابط تنزيل مباشر أو واجهة تصدير متاحة.",
                )
            } else {
                PermissionValidationResult(
                    status = PermissionStatus.UNSUPPORTED_FORMAT,
                    allowedCandidates = emptyList(),
                    denialReason = "لم يتم العثور على رابط وسيط مدعوم للتنزيل في هذا العنصر.",
                )
            }
        }

        val supported = httpCandidates.filter { isSupportedDirectCandidate(it) }
        if (supported.isEmpty()) {
            return PermissionValidationResult(
                status = PermissionStatus.UNSUPPORTED_FORMAT,
                allowedCandidates = emptyList(),
                denialReason = "صيغة هذا الوسيط غير مدعومة للتنزيل المباشر (يدعم VIDORA صيغ MP4 وWebM والروابط المصرح بها فقط).",
            )
        }

        return PermissionValidationResult(
            status = PermissionStatus.ALLOWED,
            allowedCandidates = supported,
            denialReason = null,
        )
    }

    private fun isSupportedDirectCandidate(candidate: RawSourceCandidate): Boolean {
        val urlClean = candidate.url.lowercase().substringBefore('?').substringBefore('#')
        val ext = urlClean.substringAfterLast('.', "")
        val mime = candidate.mimeType.lowercase().substringBefore(';').trim()

        if (mime in unsupportedMimeMarkers || ext in unsupportedExtensions) {
            return false
        }
        if (urlClean.endsWith(".m3u8") || urlClean.endsWith(".mpd") || mime.contains("mpegurl") || mime.contains("dash+xml")) {
            return candidate.isAuthorizedExport && ext in supportedExtensions
        }
        if (mime in supportedMimePrefixes || ext in supportedExtensions) {
            return true
        }
        return candidate.isAuthorizedExport && mime.startsWith("video/")
    }
}
