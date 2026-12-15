package com.example.vidora.model

enum class QualityTier(
    val label: String,
    val rank: Int,
) {
    BELOW_144P("<144p", 1),
    P144("144p", 2),
    P240("240p", 3),
    P360("360p", 4),
    P480("480p", 5),
    P720("720p", 6),
    P1080("1080p", 7),
    P1440("1440p", 8),
    P2160_4K("2160p / 4K", 9),
    ABOVE_4K(">4K", 10),
    UNKNOWN("أصلية", 0),
    ;

    companion object {
        fun fromHeight(height: Int?): QualityTier {
            if (height == null || height <= 0) return UNKNOWN
            return when {
                height < 144 -> BELOW_144P
                height <= 180 -> P144
                height <= 280 -> P240
                height <= 400 -> P360
                height <= 540 -> P480
                height <= 820 -> P720
                height <= 1200 -> P1080
                height <= 1700 -> P1440
                height <= 2400 -> P2160_4K
                else -> ABOVE_4K
            }
        }

        fun fromLabelOrHeight(label: String?, height: Int?): QualityTier {
            if (height != null && height > 0) return fromHeight(height)
            val norm = label?.trim()?.lowercase().orEmpty()
            return when {
                norm.contains("8k") || norm.contains("4320") || norm.contains(">4k") -> ABOVE_4K
                norm.contains("4k") || norm.contains("2160") -> P2160_4K
                norm.contains("1440") || norm.contains("2k") -> P1440
                norm.contains("1080") || norm.contains("fhd") -> P1080
                norm.contains("720") || norm.contains("hd") -> P720
                norm.contains("480") || norm.contains("sd") -> P480
                norm.contains("360") -> P360
                norm.contains("240") -> P240
                norm.contains("<144") || norm.contains("96p") || norm.contains("120p") -> BELOW_144P
                norm.contains("144") -> P144
                else -> UNKNOWN
            }
        }
    }
}

enum class SmartButtonState {
    IDLE,
    VIDEO_DETECTED,
    DOWNLOAD_AVAILABLE,
    DOWNLOADING,
    COMPLETED,
    UNSUPPORTED_MEDIA,
    PROTECTED_MEDIA,
}

enum class PermissionStatus {
    ALLOWED,
    UNSUPPORTED_FORMAT,
    PROTECTED_DRM,
    NO_DIRECT_DOWNLOAD_LINK,
    AUTH_REQUIRED,
}

data class MediaQualityOption(
    val id: String,
    val url: String,
    val tier: QualityTier,
    val width: Int? = null,
    val height: Int? = null,
    val mimeType: String,
    val containerLabel: String,
    val estimatedSizeBytes: Long? = null,
    val hasAudio: Boolean? = null,
    val isHighestAvailable: Boolean = false,
)

data class DetectedMedia(
    val signatureId: String,
    val elementKey: String,
    val pageUrl: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Double? = null,
    val adapterId: String,
    val adapterName: String,
    val permissionStatus: PermissionStatus,
    val denialReason: String? = null,
    val qualities: List<MediaQualityOption>,
    val detectedAtMs: Long,
    val sourceChanged: Boolean = false,
)

data class RawSourceCandidate(
    val url: String,
    val mimeType: String,
    val qualityLabel: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val hasAudio: Boolean? = null,
    val sizeBytes: Long? = null,
    val isAuthorizedExport: Boolean = false,
)

data class RawDomMediaSnapshot(
    val elementKey: String,
    val pageUrl: String,
    val pageTitle: String,
    val videoTitle: String?,
    val posterUrl: String?,
    val durationSeconds: Double?,
    val currentSrc: String?,
    val videoWidth: Int?,
    val videoHeight: Int?,
    val sources: List<RawSourceCandidate>,
    val hasEmeOrDrm: Boolean,
    val drmReason: String?,
    val isAdaptiveWithoutExport: Boolean,
    val requiresAuthOrToken: Boolean,
)

enum class SessionDownloadStatus {
    PENDING,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
}

data class SessionDownloadTask(
    val downloadManagerId: Long,
    val mediaSignatureId: String,
    val title: String,
    val qualityLabel: String,
    val mimeType: String,
    val fileSizeBytes: Long?,
    val progressPercent: Int,
    val status: SessionDownloadStatus,
    val localUri: String? = null,
    val errorReason: String? = null,
    val createdAtMs: Long,
)

data class DynamicAdapterDescriptor(
    val id: String,
    val name: String,
    val hostPattern: String,
    val allowedExtensions: List<String>,
    val requireExplicitDownloadAttr: Boolean = false,
    val certified: Boolean = false,
    val enabled: Boolean = true,
)

enum class QaScenarioType(
    val path: String,
    val titleAr: String,
    val descriptionAr: String,
    val expectedButtonState: SmartButtonState,
) {
    DIRECT_MP4(
        path = "/qa/mp4",
        titleAr = "1. صفحة تحتوي فيديو MP4 مباشرًا",
        descriptionAr = "التحقق من اكتشاف MP4 متعدد الجودات الفعلية (144p، 360p، 720p، 1080p بدون صوت) وحساب الحجم.",
        expectedButtonState = SmartButtonState.DOWNLOAD_AVAILABLE,
    ),
    DIRECT_WEBM(
        path = "/qa/webm",
        titleAr = "2. صفحة تحتوي فيديو WebM",
        descriptionAr = "التحقق من دعم صيغة WebM بجودة واحدة فعلية (480p) مع الصوت المدمج دون اختلاق جودات إضافية.",
        expectedButtonState = SmartButtonState.DOWNLOAD_AVAILABLE,
    ),
    MULTI_VIDEO(
        path = "/qa/multi-video",
        titleAr = "3. صفحة تحتوي أكثر من فيديو",
        descriptionAr = "التحقق من اكتشاف فيديوهين مستقلين في الصفحة نفسها ومنع تكرار أي منهما.",
        expectedButtonState = SmartButtonState.DOWNLOAD_AVAILABLE,
    ),
    DYNAMIC_SOURCE_CHANGE(
        path = "/qa/dynamic-source",
        titleAr = "4. صفحة تغير مصدر الفيديو أثناء التشغيل",
        descriptionAr = "التحقق من رصد MutationObserver لتبديل مصدر الفيديو من 360p إلى 720p وتحديث القائمة فورًا.",
        expectedButtonState = SmartButtonState.DOWNLOAD_AVAILABLE,
    ),
    NO_DIRECT_LINK(
        path = "/qa/no-direct-link",
        titleAr = "5. صفحة لا تعرض رابط تنزيل مباشر",
        descriptionAr = "التحقق من التعامل السليم مع بث Blob/HLS بدون رابط تصدير مصرح به وإظهار السبب بوضوح.",
        expectedButtonState = SmartButtonState.UNSUPPORTED_MEDIA,
    ),
    UNSUPPORTED_MEDIA(
        path = "/qa/unsupported",
        titleAr = "6. وسائط غير مدعومة",
        descriptionAr = "التحقق من رفض الصيغ غير المدعومة مثل WMV/Flash وإبقاء حالة الزر Unsupported Media.",
        expectedButtonState = SmartButtonState.UNSUPPORTED_MEDIA,
    ),
    PROTECTED_DRM(
        path = "/qa/protected-drm",
        titleAr = "7. محتوى محمي (DRM)",
        descriptionAr = "التحقق من اكتشاف الحماية الرقمية وعدم فك التشفير وإظهار حالة Protected Media بوضوح.",
        expectedButtonState = SmartButtonState.PROTECTED_MEDIA,
    ),
}

enum class QaTestStatus {
    PENDING,
    PASSED,
    FAILED,
}

data class QaTestRecord(
    val scenario: QaScenarioType,
    val status: QaTestStatus = QaTestStatus.PENDING,
    val observedButtonState: SmartButtonState? = null,
    val observedDetails: String? = null,
    val detectedCount: Int = 0,
    val testedAtMs: Long? = null,
    val certified: Boolean = false,
)

data class BannerNotification(
    val id: Long,
    val mediaTitle: String,
    val message: String,
    val isSourceChange: Boolean,
)
