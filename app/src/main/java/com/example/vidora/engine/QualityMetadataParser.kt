package com.example.vidora.engine

import com.example.vidora.model.MediaQualityOption
import com.example.vidora.model.QualityTier
import com.example.vidora.model.RawSourceCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object QualityMetadataParser {

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Parses ONLY qualities explicitly offered by the source.
     * Never invents, extrapolates, or fabricates synthetic quality tiers.
     */
    fun parseRealQualities(
        candidates: List<RawSourceCandidate>,
        fallbackWidth: Int? = null,
        fallbackHeight: Int? = null,
    ): List<MediaQualityOption> {
        if (candidates.isEmpty()) return emptyList()

        val singleCandidate = candidates.size == 1
        val mapped = candidates.mapNotNull { candidate ->
            val url = candidate.url.trim()
            if (url.isEmpty()) return@mapNotNull null

            val resolvedWidth = candidate.width ?: if (singleCandidate) fallbackWidth else null
            val resolvedHeight = candidate.height ?: if (singleCandidate) fallbackHeight else null
            val inferredLabel = candidate.qualityLabel ?: extractExplicitResolutionHintFromUrl(url)
            val tier = QualityTier.fromLabelOrHeight(inferredLabel, resolvedHeight)

            val mime = normalizeMime(candidate.mimeType, url)
            val container = containerDisplayLabel(mime, url)
            val audioKnown = candidate.hasAudio ?: inferMuxedAudioDefault(container, url)

            MediaQualityOption(
                id = "${url.hashCode()}_${tier.name}",
                url = url,
                tier = tier,
                width = resolvedWidth,
                height = resolvedHeight,
                mimeType = mime,
                containerLabel = container,
                estimatedSizeBytes = candidate.sizeBytes,
                hasAudio = audioKnown,
                isHighestAvailable = false,
            )
        }
            .distinctBy { "${it.url}|${it.tier.name}" }
            .sortedByDescending { it.tier.rank }

        if (mapped.isEmpty()) return emptyList()

        val maxRank = mapped.maxOf { it.tier.rank }
        var highestMarked = false
        return mapped.map { option ->
            if (!highestMarked && option.tier.rank == maxRank) {
                highestMarked = true
                option.copy(isHighestAvailable = true)
            } else {
                option
            }
        }
    }

    suspend fun enrichSizesWithHeadRequests(
        qualities: List<MediaQualityOption>,
        client: OkHttpClient = defaultClient,
    ): List<MediaQualityOption> = withContext(Dispatchers.IO) {
        coroutineScope {
            qualities.map { option ->
                if (option.estimatedSizeBytes != null && option.estimatedSizeBytes > 0) {
                    async { option }
                } else {
                    async {
                        val probed = runCatching {
                            val req = Request.Builder().url(option.url).head().build()
                            client.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val len = resp.header("Content-Length")?.toLongOrNull()
                                    val contentType = resp.header("Content-Type")?.substringBefore(';')?.trim()
                                    len to contentType
                                } else null
                            }
                        }.getOrNull()
                        if (probed != null) {
                            val (len, contentType) = probed
                            option.copy(
                                estimatedSizeBytes = len?.takeIf { it > 0 } ?: option.estimatedSizeBytes,
                                mimeType = if (!contentType.isNullOrBlank() && contentType.startsWith("video/")) {
                                    contentType
                                } else {
                                    option.mimeType
                                },
                            )
                        } else {
                            option
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private fun extractExplicitResolutionHintFromUrl(url: String): String? {
        val filename = url.substringBefore('?').substringAfterLast('/').lowercase()
        val match = Regex("""(?<![0-9])(4320p|2160p|1440p|1080p|720p|480p|360p|240p|144p|96p|8k|4k)(?![a-z0-9])""")
            .find(filename)
        return match?.groupValues?.getOrNull(1)
    }

    private fun normalizeMime(rawMime: String, url: String): String {
        val clean = rawMime.substringBefore(';').trim().lowercase()
        if (clean.isNotBlank()) return clean
        val cleanUrl = url.substringBefore('?').lowercase()
        return when {
            cleanUrl.endsWith(".webm") -> "video/webm"
            cleanUrl.endsWith(".mov") -> "video/quicktime"
            cleanUrl.endsWith(".m4v") -> "video/x-m4v"
            else -> "video/mp4"
        }
    }

    private fun containerDisplayLabel(mime: String, url: String): String {
        val lowerUrl = url.lowercase()
        return when {
            mime.contains("webm") || lowerUrl.endsWith(".webm") -> "WebM"
            mime.contains("quicktime") || lowerUrl.endsWith(".mov") -> "MOV"
            else -> "MP4"
        }
    }

    private fun inferMuxedAudioDefault(container: String, url: String): Boolean? {
        val lower = url.lowercase()
        if (lower.contains("video_only") || lower.contains("no_audio") || lower.contains("muted")) {
            return false
        }
        return if (container == "MP4" || container == "WebM") true else null
    }

    fun formatBytesArabic(bytes: Long?): String {
        if (bytes == null || bytes <= 0) return "غير محدد"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(java.util.Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(java.util.Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatDurationArabic(seconds: Double?): String {
        if (seconds == null || !seconds.isFinite() || seconds <= 0) return "غير متوفرة"
        val total = seconds.toLong()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", m, s)
        }
    }
}
