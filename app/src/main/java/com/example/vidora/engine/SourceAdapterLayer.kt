package com.example.vidora.engine

import com.example.vidora.model.DynamicAdapterDescriptor
import com.example.vidora.model.RawDomMediaSnapshot
import com.example.vidora.model.RawSourceCandidate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

data class AdapterExtractionResult(
    val adapterId: String,
    val adapterName: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Double?,
    val candidates: List<RawSourceCandidate>,
    val hasEmeOrDrm: Boolean,
    val drmReason: String?,
    val isAdaptiveWithoutExport: Boolean,
    val requiresAuthOrToken: Boolean,
)

interface SourceAdapter {
    val id: String
    val name: String
    val priority: Int
    val isBuiltIn: Boolean
    val isCertified: Boolean
    val enabled: Boolean
    val hostDescription: String

    fun supports(snapshot: RawDomMediaSnapshot): Boolean
    fun extract(snapshot: RawDomMediaSnapshot): AdapterExtractionResult
}

class ProtectedAndAdaptiveGuardAdapter(
    override val isCertified: Boolean = true,
    override val enabled: Boolean = true,
) : SourceAdapter {
    override val id: String = "guard_drm_adaptive"
    override val name: String = "حارس الحماية والبث التكيفي"
    override val priority: Int = 100
    override val isBuiltIn: Boolean = true
    override val hostDescription: String = "يفحص علامات DRM وEME والبث التكيفي بدون تصدير"

    override fun supports(snapshot: RawDomMediaSnapshot): Boolean {
        return snapshot.hasEmeOrDrm || snapshot.requiresAuthOrToken || snapshot.isAdaptiveWithoutExport
    }

    override fun extract(snapshot: RawDomMediaSnapshot): AdapterExtractionResult {
        return AdapterExtractionResult(
            adapterId = id,
            adapterName = name,
            title = snapshot.videoTitle ?: snapshot.pageTitle.ifBlank { "وسيط محمي أو بث تكيفي" },
            thumbnailUrl = snapshot.posterUrl,
            durationSeconds = snapshot.durationSeconds,
            candidates = snapshot.sources,
            hasEmeOrDrm = snapshot.hasEmeOrDrm,
            drmReason = snapshot.drmReason,
            isAdaptiveWithoutExport = snapshot.isAdaptiveWithoutExport,
            requiresAuthOrToken = snapshot.requiresAuthOrToken,
        )
    }
}

class MultiQualitySourceAdapter(
    override val isCertified: Boolean = false,
    override val enabled: Boolean = true,
) : SourceAdapter {
    override val id: String = "html5_multi_quality"
    override val name: String = "محول المصادر متعددة الجودات"
    override val priority: Int = 80
    override val isBuiltIn: Boolean = true
    override val hostDescription: String = "يستخرج عناصر <source> المتعددة وواجهات التصدير المصرح بها"

    override fun supports(snapshot: RawDomMediaSnapshot): Boolean {
        return snapshot.sources.size > 1 || snapshot.sources.any { it.isAuthorizedExport }
    }

    override fun extract(snapshot: RawDomMediaSnapshot): AdapterExtractionResult {
        return AdapterExtractionResult(
            adapterId = id,
            adapterName = name,
            title = snapshot.videoTitle ?: snapshot.pageTitle.ifBlank { "فيديو متعدد الجودات" },
            thumbnailUrl = snapshot.posterUrl,
            durationSeconds = snapshot.durationSeconds,
            candidates = snapshot.sources,
            hasEmeOrDrm = snapshot.hasEmeOrDrm,
            drmReason = snapshot.drmReason,
            isAdaptiveWithoutExport = snapshot.isAdaptiveWithoutExport,
            requiresAuthOrToken = snapshot.requiresAuthOrToken,
        )
    }
}

class Html5DirectVideoAdapter(
    override val isCertified: Boolean = false,
    override val enabled: Boolean = true,
) : SourceAdapter {
    override val id: String = "html5_direct"
    override val name: String = "محول HTML5 القياسي المباشر"
    override val priority: Int = 50
    override val isBuiltIn: Boolean = true
    override val hostDescription: String = "يدعم وسائط <video> المباشرة بصيغ MP4 وWebM"

    override fun supports(snapshot: RawDomMediaSnapshot): Boolean {
        return snapshot.sources.isNotEmpty() || !snapshot.currentSrc.isNullOrBlank()
    }

    override fun extract(snapshot: RawDomMediaSnapshot): AdapterExtractionResult {
        val candidates = if (snapshot.sources.isNotEmpty()) {
            snapshot.sources
        } else {
            listOfNotNull(
                snapshot.currentSrc?.let {
                    RawSourceCandidate(
                        url = it,
                        mimeType = "",
                        width = snapshot.videoWidth,
                        height = snapshot.videoHeight,
                    )
                }
            )
        }
        return AdapterExtractionResult(
            adapterId = id,
            adapterName = name,
            title = snapshot.videoTitle ?: snapshot.pageTitle.ifBlank { "فيديو HTML5" },
            thumbnailUrl = snapshot.posterUrl,
            durationSeconds = snapshot.durationSeconds,
            candidates = candidates,
            hasEmeOrDrm = snapshot.hasEmeOrDrm,
            drmReason = snapshot.drmReason,
            isAdaptiveWithoutExport = snapshot.isAdaptiveWithoutExport,
            requiresAuthOrToken = snapshot.requiresAuthOrToken,
        )
    }
}

class DynamicJsonSourceAdapter(
    val descriptor: DynamicAdapterDescriptor,
) : SourceAdapter {
    override val id: String = descriptor.id
    override val name: String = descriptor.name
    override val priority: Int = 90
    override val isBuiltIn: Boolean = false
    override val isCertified: Boolean = descriptor.certified
    override val enabled: Boolean = descriptor.enabled
    override val hostDescription: String = "نطاق: ${descriptor.hostPattern} • صيغ: ${descriptor.allowedExtensions.joinToString(", ")}"

    override fun supports(snapshot: RawDomMediaSnapshot): Boolean {
        if (!enabled) return false
        val host = runCatching { URI(snapshot.pageUrl).host.orEmpty().lowercase() }.getOrDefault("")
        val pattern = descriptor.hostPattern.trim().lowercase()
        val hostMatches = pattern == "*" || host.contains(pattern)
        if (!hostMatches) return false
        return snapshot.sources.any { candidate ->
            val urlLower = candidate.url.lowercase()
            descriptor.allowedExtensions.any { ext -> urlLower.contains(".${ext.lowercase().trimStart('.')}") }
        }
    }

    override fun extract(snapshot: RawDomMediaSnapshot): AdapterExtractionResult {
        val filtered = snapshot.sources.filter { candidate ->
            val urlLower = candidate.url.lowercase()
            val extMatch = descriptor.allowedExtensions.any { ext ->
                urlLower.contains(".${ext.lowercase().trimStart('.')}")
            }
            extMatch && (!descriptor.requireExplicitDownloadAttr || candidate.isAuthorizedExport)
        }
        return AdapterExtractionResult(
            adapterId = id,
            adapterName = name,
            title = snapshot.videoTitle ?: snapshot.pageTitle.ifBlank { descriptor.name },
            thumbnailUrl = snapshot.posterUrl,
            durationSeconds = snapshot.durationSeconds,
            candidates = filtered,
            hasEmeOrDrm = snapshot.hasEmeOrDrm,
            drmReason = snapshot.drmReason,
            isAdaptiveWithoutExport = snapshot.isAdaptiveWithoutExport,
            requiresAuthOrToken = snapshot.requiresAuthOrToken,
        )
    }
}

class SourceAdapterRegistry {
    private val _adapters = MutableStateFlow<List<SourceAdapter>>(
        listOf(
            ProtectedAndAdaptiveGuardAdapter(isCertified = true),
            MultiQualitySourceAdapter(isCertified = false),
            Html5DirectVideoAdapter(isCertified = false),
        )
    )
    val adapters: StateFlow<List<SourceAdapter>> = _adapters.asStateFlow()

    fun resolveBestAdapter(snapshot: RawDomMediaSnapshot): SourceAdapter? {
        return _adapters.value
            .filter { it.enabled && it.supports(snapshot) }
            .maxByOrNull { it.priority }
    }

    fun registerDynamicAdapterFromJson(jsonText: String): Result<DynamicAdapterDescriptor> {
        return runCatching {
            val obj = JSONObject(jsonText)
            val id = obj.getString("id").trim()
            require(id.isNotBlank()) { "معرّف المحول مطلوب" }
            val name = obj.getString("name").trim()
            require(name.isNotBlank()) { "اسم المحول مطلوب" }
            val hostPattern = obj.optString("hostPattern", "*").ifBlank { "*" }
            val extsJson = obj.optJSONArray("allowedExtensions") ?: JSONArray().apply {
                put("mp4")
                put("webm")
            }
            val exts = buildList {
                for (i in 0 until extsJson.length()) {
                    val ext = extsJson.optString(i).trim()
                    if (ext.isNotEmpty()) add(ext)
                }
            }
            val descriptor = DynamicAdapterDescriptor(
                id = id,
                name = name,
                hostPattern = hostPattern,
                allowedExtensions = exts.ifEmpty { listOf("mp4", "webm") },
                requireExplicitDownloadAttr = obj.optBoolean("requireExplicitDownloadAttr", false),
                certified = false, // Must pass real QA verification before certification
                enabled = true,
            )
            val dynamicAdapter = DynamicJsonSourceAdapter(descriptor)
            _adapters.value = _adapters.value.filterNot { it.id == id } + dynamicAdapter
            descriptor
        }
    }

    fun markAdapterCertified(adapterId: String, certified: Boolean) {
        _adapters.value = _adapters.value.map { adapter ->
            if (adapter.id != adapterId) return@map adapter
            when (adapter) {
                is ProtectedAndAdaptiveGuardAdapter -> ProtectedAndAdaptiveGuardAdapter(certified, adapter.enabled)
                is MultiQualitySourceAdapter -> MultiQualitySourceAdapter(certified, adapter.enabled)
                is Html5DirectVideoAdapter -> Html5DirectVideoAdapter(certified, adapter.enabled)
                is DynamicJsonSourceAdapter -> DynamicJsonSourceAdapter(adapter.descriptor.copy(certified = certified))
                else -> adapter
            }
        }
    }

    fun toggleAdapterEnabled(adapterId: String) {
        _adapters.value = _adapters.value.map { adapter ->
            if (adapter.id != adapterId) return@map adapter
            when (adapter) {
                is ProtectedAndAdaptiveGuardAdapter -> ProtectedAndAdaptiveGuardAdapter(adapter.isCertified, !adapter.enabled)
                is MultiQualitySourceAdapter -> MultiQualitySourceAdapter(adapter.isCertified, !adapter.enabled)
                is Html5DirectVideoAdapter -> Html5DirectVideoAdapter(adapter.isCertified, !adapter.enabled)
                is DynamicJsonSourceAdapter -> DynamicJsonSourceAdapter(adapter.descriptor.copy(enabled = !adapter.enabled))
                else -> adapter
            }
        }
    }
}
