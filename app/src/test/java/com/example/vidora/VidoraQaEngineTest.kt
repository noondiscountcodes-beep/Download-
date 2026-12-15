package com.example.vidora

import com.example.vidora.data.MediaInformationRepository
import com.example.vidora.engine.MediaDetectionPipeline
import com.example.vidora.engine.QualityMetadataParser
import com.example.vidora.engine.SourceAdapterRegistry
import com.example.vidora.model.PermissionStatus
import com.example.vidora.model.QualityTier
import com.example.vidora.model.RawDomMediaSnapshot
import com.example.vidora.model.RawSourceCandidate
import com.example.vidora.model.SmartButtonState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VidoraQaEngineTest {

    private fun newPipeline(): Pair<SourceAdapterRegistry, Pair<MediaInformationRepository, MediaDetectionPipeline>> {
        val registry = SourceAdapterRegistry()
        val repo = MediaInformationRepository()
        val pipe = MediaDetectionPipeline(registry, repo)
        return registry to (repo to pipe)
    }

    @Test
    fun `qa case 1 - direct mp4 detects exact real qualities without fabricating tiers`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val snap = RawDomMediaSnapshot(
            elementKey = "v1",
            pageUrl = "https://example.com/watch",
            pageTitle = "MP4 Demo",
            videoTitle = "Demo MP4",
            posterUrl = null,
            durationSeconds = 120.0,
            currentSrc = "https://example.com/v_720p.mp4",
            videoWidth = 1280,
            videoHeight = 720,
            sources = listOf(
                RawSourceCandidate("https://example.com/v_1080p.mp4", "video/mp4", "1080p", 1920, 1080, hasAudio = false, sizeBytes = 4200000L),
                RawSourceCandidate("https://example.com/v_720p.mp4", "video/mp4", "720p", 1280, 720, hasAudio = true, sizeBytes = 2100000L),
                RawSourceCandidate("https://example.com/v_360p.mp4", "video/mp4", "360p", 640, 360, hasAudio = true, sizeBytes = 900000L),
            ),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )

        val result = pipe.processSnapshots(listOf(snap))
        assertEquals(1, result.size)
        assertEquals(SmartButtonState.DOWNLOAD_AVAILABLE, repo.smartButtonState.value)
        assertEquals(3, result[0].qualities.size)
        assertEquals(QualityTier.P1080, result[0].qualities[0].tier)
        assertTrue(result[0].qualities[0].isHighestAvailable)
        assertEquals(false, result[0].qualities[0].hasAudio)
        assertEquals(true, result[0].qualities[1].hasAudio)
    }

    @Test
    fun `qa case 2 - webm single quality returns only one real quality`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val snap = RawDomMediaSnapshot(
            elementKey = "v_webm",
            pageUrl = "https://example.com/webm",
            pageTitle = "WebM",
            videoTitle = "WebM Clip",
            posterUrl = null,
            durationSeconds = 15.0,
            currentSrc = "https://example.com/clip.webm",
            videoWidth = 854,
            videoHeight = 480,
            sources = listOf(RawSourceCandidate("https://example.com/clip.webm", "video/webm", "480p", 854, 480, hasAudio = true)),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )

        val result = pipe.processSnapshots(listOf(snap))
        assertEquals(1, result[0].qualities.size)
        assertEquals(QualityTier.P480, result[0].qualities[0].tier)
        assertEquals("WebM", result[0].qualities[0].containerLabel)
        assertEquals(SmartButtonState.DOWNLOAD_AVAILABLE, repo.smartButtonState.value)
    }

    @Test
    fun `qa case 3 - multi video prevents duplicate detection`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val first = RawDomMediaSnapshot(
            elementKey = "vid_1",
            pageUrl = "https://example.com/multi",
            pageTitle = "Multi",
            videoTitle = "Video One",
            posterUrl = null,
            durationSeconds = 10.0,
            currentSrc = "https://example.com/one.mp4",
            videoWidth = 1280,
            videoHeight = 720,
            sources = listOf(RawSourceCandidate("https://example.com/one.mp4", "video/mp4", height = 720)),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )
        val second = first.copy(
            elementKey = "vid_2",
            videoTitle = "Video Two",
            currentSrc = "https://example.com/two.webm",
            sources = listOf(RawSourceCandidate("https://example.com/two.webm", "video/webm", height = 480)),
        )

        pipe.processSnapshots(listOf(first, second))
        // Re-emit identical snapshot -> must NOT duplicate
        pipe.processSnapshots(listOf(first, second))

        assertEquals(2, repo.detectedMedia.value.size)
    }

    @Test
    fun `qa case 4 - dynamic source change updates active video without duplicating`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val initial = RawDomMediaSnapshot(
            elementKey = "player_main",
            pageUrl = "https://example.com/dyn",
            pageTitle = "Dynamic",
            videoTitle = "Dynamic 360",
            posterUrl = null,
            durationSeconds = 20.0,
            currentSrc = "https://example.com/v_360p.mp4",
            videoWidth = 640,
            videoHeight = 360,
            sources = listOf(RawSourceCandidate("https://example.com/v_360p.mp4", "video/mp4", "360p", 640, 360)),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )
        pipe.processSnapshots(listOf(initial))

        val mutated = initial.copy(
            videoTitle = "Dynamic 720",
            currentSrc = "https://example.com/v_720p.mp4",
            videoWidth = 1280,
            videoHeight = 720,
            sources = listOf(RawSourceCandidate("https://example.com/v_720p.mp4", "video/mp4", "720p", 1280, 720)),
        )
        pipe.processSnapshots(listOf(mutated))

        assertEquals(1, repo.detectedMedia.value.size)
        assertTrue(repo.detectedMedia.value[0].sourceChanged)
        assertEquals(QualityTier.P720, repo.detectedMedia.value[0].qualities[0].tier)
        assertTrue(repo.bannerNotification.value?.isSourceChange == true)
    }

    @Test
    fun `qa case 5 - adaptive stream without export reports no direct link`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val snap = RawDomMediaSnapshot(
            elementKey = "hls_1",
            pageUrl = "https://example.com/live",
            pageTitle = "Live",
            videoTitle = "Live Stream",
            posterUrl = null,
            durationSeconds = null,
            currentSrc = "https://example.com/stream.m3u8",
            videoWidth = null,
            videoHeight = null,
            sources = listOf(RawSourceCandidate("https://example.com/stream.m3u8", "application/vnd.apple.mpegurl")),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = true,
            requiresAuthOrToken = false,
        )

        val result = pipe.processSnapshots(listOf(snap))
        assertEquals(PermissionStatus.NO_DIRECT_DOWNLOAD_LINK, result[0].permissionStatus)
        assertEquals(SmartButtonState.UNSUPPORTED_MEDIA, repo.smartButtonState.value)
        assertTrue(result[0].qualities.isEmpty())
    }

    @Test
    fun `qa case 6 - unsupported format returns unsupported media`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val snap = RawDomMediaSnapshot(
            elementKey = "wmv_1",
            pageUrl = "https://example.com/legacy",
            pageTitle = "Legacy",
            videoTitle = "Old WMV",
            posterUrl = null,
            durationSeconds = null,
            currentSrc = "https://example.com/movie.wmv",
            videoWidth = null,
            videoHeight = null,
            sources = listOf(RawSourceCandidate("https://example.com/movie.wmv", "video/x-ms-wmv")),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )

        val result = pipe.processSnapshots(listOf(snap))
        assertEquals(PermissionStatus.UNSUPPORTED_FORMAT, result[0].permissionStatus)
        assertEquals(SmartButtonState.UNSUPPORTED_MEDIA, repo.smartButtonState.value)
    }

    @Test
    fun `qa case 7 - protected drm media blocks download and exposes protected state`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair

        val snap = RawDomMediaSnapshot(
            elementKey = "drm_1",
            pageUrl = "https://example.com/drm",
            pageTitle = "Protected",
            videoTitle = "Widevine Video",
            posterUrl = null,
            durationSeconds = 90.0,
            currentSrc = "https://example.com/enc.mp4",
            videoWidth = 1280,
            videoHeight = 720,
            sources = listOf(RawSourceCandidate("https://example.com/enc.mp4", "video/mp4", height = 720)),
            hasEmeOrDrm = true,
            drmReason = "DRM Protected",
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )

        val result = pipe.processSnapshots(listOf(snap))
        assertEquals(PermissionStatus.PROTECTED_DRM, result[0].permissionStatus)
        assertEquals(SmartButtonState.PROTECTED_MEDIA, repo.smartButtonState.value)
        assertTrue(result[0].qualities.isEmpty())
    }

    @Test
    fun `quality tier mapping covers below 144p up to above 4k accurately`() {
        assertEquals(QualityTier.BELOW_144P, QualityTier.fromHeight(96))
        assertEquals(QualityTier.P144, QualityTier.fromHeight(144))
        assertEquals(QualityTier.P240, QualityTier.fromHeight(240))
        assertEquals(QualityTier.P360, QualityTier.fromHeight(360))
        assertEquals(QualityTier.P480, QualityTier.fromHeight(480))
        assertEquals(QualityTier.P720, QualityTier.fromHeight(720))
        assertEquals(QualityTier.P1080, QualityTier.fromHeight(1080))
        assertEquals(QualityTier.P1440, QualityTier.fromHeight(1440))
        assertEquals(QualityTier.P2160_4K, QualityTier.fromHeight(2160))
        assertEquals(QualityTier.ABOVE_4K, QualityTier.fromHeight(4320))
    }

    @Test
    fun `dynamic json adapter registers at runtime without rebuild`() {
        val (registry, pair) = newPipeline()
        val (_, pipe) = pair
        val json = """
            {
              "id": "partner_cdn",
              "name": "Partner CDN Adapter",
              "hostPattern": "cdn.partner.org",
              "allowedExtensions": ["mp4"]
            }
        """.trimIndent()
        val regResult = registry.registerDynamicAdapterFromJson(json)
        assertTrue(regResult.isSuccess)
        assertFalse(regResult.getOrThrow().certified)

        val snap = RawDomMediaSnapshot(
            elementKey = "p1",
            pageUrl = "https://cdn.partner.org/video/1",
            pageTitle = "Partner",
            videoTitle = "Partner Clip",
            posterUrl = null,
            durationSeconds = 30.0,
            currentSrc = "https://cdn.partner.org/files/video_1440p.mp4",
            videoWidth = 2560,
            videoHeight = 1440,
            sources = listOf(RawSourceCandidate("https://cdn.partner.org/files/video_1440p.mp4", "video/mp4", height = 1440)),
            hasEmeOrDrm = false,
            drmReason = null,
            isAdaptiveWithoutExport = false,
            requiresAuthOrToken = false,
        )
        val detected = pipe.processSnapshots(listOf(snap))
        assertEquals("partner_cdn", detected[0].adapterId)
        assertEquals(QualityTier.P1440, detected[0].qualities[0].tier)
    }

    @Test
    fun `js bridge snapshot json parses and detects video accurately`() {
        val (_, pair) = newPipeline()
        val (repo, pipe) = pair
        val rawJson = """
            {
              "reason": "initial",
              "items": [
                {
                  "elementKey": "vid_1",
                  "pageUrl": "https://example.org/watch",
                  "pageTitle": "Sample Page",
                  "videoTitle": "4K Showcase",
                  "posterUrl": "https://example.org/poster.png",
                  "durationSeconds": 45.5,
                  "currentSrc": "https://example.org/clip_4k.mp4",
                  "videoWidth": 3840,
                  "videoHeight": 2160,
                  "sources": [
                    {
                      "url": "https://example.org/clip_4k.mp4",
                      "mimeType": "video/mp4",
                      "qualityLabel": "2160p",
                      "width": 3840,
                      "height": 2160,
                      "hasAudio": true,
                      "sizeBytes": 12500000,
                      "isAuthorizedExport": false
                    }
                  ],
                  "hasEmeOrDrm": false,
                  "drmReason": null,
                  "isAdaptiveWithoutExport": false,
                  "requiresAuthOrToken": false
                }
              ]
            }
        """.trimIndent()
        val detected = pipe.processSnapshotJson(rawJson)
        assertEquals(1, detected.size)
        assertEquals(QualityTier.P2160_4K, detected[0].qualities[0].tier)
        assertEquals(SmartButtonState.DOWNLOAD_AVAILABLE, repo.smartButtonState.value)
    }
}
