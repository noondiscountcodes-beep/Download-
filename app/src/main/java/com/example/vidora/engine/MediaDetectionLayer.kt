package com.example.vidora.engine

import com.example.vidora.model.RawDomMediaSnapshot
import com.example.vidora.model.RawSourceCandidate
import org.json.JSONArray
import org.json.JSONObject

object MediaDetectionLayer {

    /**
     * Read-only DOM & HTML5 media observer.
     * - Never injects buttons or visual UI into external web pages.
     * - Never attempts DRM key extraction or authentication bypass.
     * - Uses WeakMap to identify video elements without modifying DOM attributes.
     */
    val DETECTION_OBSERVER_JS: String = """
        (function() {
            if (window.__vidoraObserverInstalled) {
                if (typeof window.__vidoraEmitSnapshot === 'function') {
                    window.__vidoraEmitSnapshot('rescan');
                }
                return;
            }
            window.__vidoraObserverInstalled = true;
            var weakIds = new WeakMap();
            var nextId = 1;
            var debounceTimer = null;

            function getElementKey(el) {
                if (!weakIds.has(el)) {
                    weakIds.set(el, 'vid_' + (nextId++));
                }
                return weakIds.get(el);
            }

            function resolveUrl(raw) {
                if (!raw) return '';
                try {
                    return new URL(raw, window.location.href).href;
                } catch (e) {
                    return raw;
                }
            }

            function inferMimeFromUrl(url) {
                var lower = (url || '').toLowerCase().split('?')[0];
                if (lower.endsWith('.mp4') || lower.endsWith('.m4v')) return 'video/mp4';
                if (lower.endsWith('.webm')) return 'video/webm';
                if (lower.endsWith('.mov')) return 'video/quicktime';
                if (lower.endsWith('.m3u8')) return 'application/vnd.apple.mpegurl';
                if (lower.endsWith('.mpd')) return 'application/dash+xml';
                if (lower.endsWith('.wmv')) return 'video/x-ms-wmv';
                if (lower.endsWith('.flv')) return 'video/x-flv';
                if (lower.endsWith('.swf')) return 'application/x-shockwave-flash';
                return '';
            }

            function parseAudioFlag(val) {
                if (val === 'false' || val === '0' || val === 'no') return false;
                if (val === 'true' || val === '1' || val === 'yes') return true;
                return null;
            }

            function collectSnapshots() {
                var pageUrl = window.location.href || '';
                var pageTitle = document.title || '';
                var videos = Array.prototype.slice.call(document.querySelectorAll('video'));
                var results = [];

                var exportMeta = document.querySelector('meta[name="vidora:export"]');
                var exportJson = [];
                if (exportMeta && exportMeta.getAttribute('content')) {
                    try {
                        exportJson = JSON.parse(exportMeta.getAttribute('content'));
                    } catch (e) {}
                }

                var directLinks = Array.prototype.slice.call(
                    document.querySelectorAll('a[download], a[data-vidora-export], a[href*=".mp4"], a[href*=".webm"]')
                );

                videos.forEach(function(video, idx) {
                    var key = getElementKey(video);
                    var currentSrc = video.currentSrc || video.getAttribute('src') || '';
                    if (currentSrc && !currentSrc.startsWith('blob:')) {
                        currentSrc = resolveUrl(currentSrc);
                    }
                    var poster = video.getAttribute('poster') ? resolveUrl(video.getAttribute('poster')) : null;
                    var duration = (isFinite(video.duration) && video.duration > 0) ? video.duration : null;
                    var vWidth = video.videoWidth > 0 ? video.videoWidth : null;
                    var vHeight = video.videoHeight > 0 ? video.videoHeight : null;

                    var drmAttr = video.getAttribute('data-drm') === 'true' ||
                        !!video.closest('[data-drm="true"]') ||
                        !!document.querySelector('meta[name="vidora:drm"][content="true"]');
                    var hasMediaKeys = !!video.mediaKeys;
                    var hasEme = drmAttr || hasMediaKeys || !!video.__vidoraEncrypted;
                    var drmReason = hasEme ? (video.getAttribute('data-drm-reason') || 'محتوى محمي بنظام EME/DRM') : null;

                    var requiresAuth = video.getAttribute('data-auth-required') === 'true' ||
                        !!document.querySelector('meta[name="vidora:auth-required"][content="true"]');

                    var sources = [];
                    var sourceNodes = Array.prototype.slice.call(video.querySelectorAll('source'));
                    sourceNodes.forEach(function(srcNode) {
                        var sUrl = srcNode.getAttribute('src') || '';
                        if (!sUrl) return;
                        var resolved = sUrl.startsWith('blob:') ? sUrl : resolveUrl(sUrl);
                        var mime = srcNode.getAttribute('type') || inferMimeFromUrl(resolved);
                        var qLabel = srcNode.getAttribute('data-quality') || srcNode.getAttribute('label') || srcNode.getAttribute('size') || null;
                        var hAttr = parseInt(srcNode.getAttribute('data-height') || srcNode.getAttribute('size') || '', 10);
                        var wAttr = parseInt(srcNode.getAttribute('data-width') || '', 10);
                        var sizeAttr = parseInt(srcNode.getAttribute('data-bytes') || '', 10);
                        var audioFlag = parseAudioFlag(srcNode.getAttribute('data-audio'));
                        sources.push({
                            url: resolved,
                            mimeType: mime,
                            qualityLabel: qLabel,
                            width: isNaN(wAttr) ? null : wAttr,
                            height: isNaN(hAttr) ? null : hAttr,
                            hasAudio: audioFlag,
                            sizeBytes: isNaN(sizeAttr) ? null : sizeAttr,
                            isAuthorizedExport: false
                        });
                    });

                    if (currentSrc) {
                        var already = sources.some(function(s) { return s.url === currentSrc; });
                        if (!already) {
                            sources.push({
                                url: currentSrc,
                                mimeType: video.getAttribute('type') || inferMimeFromUrl(currentSrc),
                                qualityLabel: video.getAttribute('data-quality') || null,
                                width: vWidth,
                                height: vHeight,
                                hasAudio: parseAudioFlag(video.getAttribute('data-audio')),
                                sizeBytes: null,
                                isAuthorizedExport: false
                            });
                        }
                    }

                    if (idx === 0 && Array.isArray(exportJson)) {
                        exportJson.forEach(function(item) {
                            if (item && item.url) {
                                sources.push({
                                    url: resolveUrl(item.url),
                                    mimeType: item.mimeType || inferMimeFromUrl(item.url),
                                    qualityLabel: item.quality || null,
                                    width: item.width || null,
                                    height: item.height || null,
                                    hasAudio: item.hasAudio !== undefined ? item.hasAudio : null,
                                    sizeBytes: item.sizeBytes || null,
                                    isAuthorizedExport: true
                                });
                            }
                        });
                    }

                    if (idx === 0) {
                        directLinks.forEach(function(link) {
                            var href = link.getAttribute('href') || '';
                            if (!href) return;
                            var resolvedLink = resolveUrl(href);
                            var exists = sources.some(function(s) { return s.url === resolvedLink; });
                            if (!exists && (link.hasAttribute('download') || link.hasAttribute('data-vidora-export'))) {
                                var hAttr = parseInt(link.getAttribute('data-height') || '', 10);
                                var sizeAttr = parseInt(link.getAttribute('data-bytes') || '', 10);
                                sources.push({
                                    url: resolvedLink,
                                    mimeType: link.getAttribute('type') || inferMimeFromUrl(resolvedLink),
                                    qualityLabel: link.getAttribute('data-quality') || null,
                                    width: null,
                                    height: isNaN(hAttr) ? null : hAttr,
                                    hasAudio: parseAudioFlag(link.getAttribute('data-audio')),
                                    sizeBytes: isNaN(sizeAttr) ? null : sizeAttr,
                                    isAuthorizedExport: true
                                });
                            }
                        });
                    }

                    var isAdaptiveOnly = false;
                    if (!hasEme && sources.length > 0) {
                        var hasAnyDirect = sources.some(function(s) {
                            var u = (s.url || '').toLowerCase();
                            var m = (s.mimeType || '').toLowerCase();
                            var isStream = u.startsWith('blob:') || u.includes('.m3u8') || u.includes('.mpd') ||
                                m.includes('mpegurl') || m.includes('dash+xml');
                            return !isStream;
                        });
                        if (!hasAnyDirect) {
                            isAdaptiveOnly = true;
                        }
                    } else if (!hasEme && sources.length === 0 && (currentSrc.startsWith('blob:') || currentSrc.includes('.m3u8') || currentSrc.includes('.mpd'))) {
                        isAdaptiveOnly = true;
                    }

                    var titleText = video.getAttribute('data-title') ||
                        video.getAttribute('title') ||
                        video.getAttribute('aria-label') ||
                        pageTitle ||
                        ('فيديو #' + (idx + 1));

                    results.push({
                        elementKey: key,
                        pageUrl: pageUrl,
                        pageTitle: pageTitle,
                        videoTitle: titleText,
                        posterUrl: poster,
                        durationSeconds: duration,
                        currentSrc: currentSrc || null,
                        videoWidth: vWidth,
                        videoHeight: vHeight,
                        sources: sources,
                        hasEmeOrDrm: hasEme,
                        drmReason: drmReason,
                        isAdaptiveWithoutExport: isAdaptiveOnly,
                        requiresAuthOrToken: requiresAuth
                    });
                });

                // Also detect standalone direct downloadable video links on pages with no <video> tag
                if (videos.length === 0 && directLinks.length > 0) {
                    var linkSources = [];
                    directLinks.forEach(function(link) {
                        var href = link.getAttribute('href') || '';
                        if (!href) return;
                        var resolved = resolveUrl(href);
                        linkSources.push({
                            url: resolved,
                            mimeType: link.getAttribute('type') || inferMimeFromUrl(resolved),
                            qualityLabel: link.getAttribute('data-quality') || null,
                            width: null,
                            height: null,
                            hasAudio: parseAudioFlag(link.getAttribute('data-audio')),
                            sizeBytes: null,
                            isAuthorizedExport: true
                        });
                    });
                    if (linkSources.length > 0) {
                        results.push({
                            elementKey: 'link_bundle_0',
                            pageUrl: pageUrl,
                            pageTitle: pageTitle,
                            videoTitle: pageTitle || 'ملف فيديو مباشر',
                            posterUrl: null,
                            durationSeconds: null,
                            currentSrc: linkSources[0].url,
                            videoWidth: null,
                            videoHeight: null,
                            sources: linkSources,
                            hasEmeOrDrm: false,
                            drmReason: null,
                            isAdaptiveWithoutExport: false,
                            requiresAuthOrToken: false
                        });
                    }
                }

                return results;
            }

            function bindVideoListeners() {
                var videos = document.querySelectorAll('video');
                videos.forEach(function(video) {
                    if (video.__vidoraBound) return;
                    video.__vidoraBound = true;
                    ['loadedmetadata', 'play', 'emptied', 'durationchange', 'loadstart'].forEach(function(ev) {
                        video.addEventListener(ev, function() {
                            scheduleEmit(ev);
                        });
                    });
                    video.addEventListener('encrypted', function() {
                        video.__vidoraEncrypted = true;
                        scheduleEmit('encrypted');
                    });
                });
            }

            function scheduleEmit(reason) {
                if (debounceTimer) clearTimeout(debounceTimer);
                debounceTimer = setTimeout(function() {
                    emitNow(reason);
                }, 140);
            }

            function emitNow(reason) {
                bindVideoListeners();
                var payload = {
                    reason: reason || 'scan',
                    items: collectSnapshots()
                };
                if (window.VidoraBridge && typeof window.VidoraBridge.onMediaSnapshot === 'function') {
                    window.VidoraBridge.onMediaSnapshot(JSON.stringify(payload));
                }
            }

            window.__vidoraEmitSnapshot = emitNow;

            var observer = new MutationObserver(function(mutations) {
                var relevant = false;
                for (var i = 0; i < mutations.length; i++) {
                    var m = mutations[i];
                    if (m.type === 'attributes' && (m.target.nodeName === 'VIDEO' || m.target.nodeName === 'SOURCE')) {
                        relevant = true;
                        break;
                    }
                    if (m.type === 'childList') {
                        relevant = true;
                        break;
                    }
                }
                if (relevant) {
                    scheduleEmit('dom_mutation');
                }
            });

            if (document.body) {
                observer.observe(document.body, {
                    childList: true,
                    subtree: true,
                    attributes: true,
                    attributeFilter: ['src', 'data-drm', 'data-quality', 'poster']
                });
            }

            emitNow('initial');
        })();
    """.trimIndent()

    fun parseSnapshotJson(rawJson: String): List<RawDomMediaSnapshot> {
        if (rawJson.isBlank()) return emptyList()
        val root = JSONObject(rawJson)
        val items = root.optJSONArray("items") ?: return emptyList()
        val snapshots = ArrayList<RawDomMediaSnapshot>(items.length())
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val sourcesArray = obj.optJSONArray("sources") ?: JSONArray()
            val candidates = ArrayList<RawSourceCandidate>(sourcesArray.length())
            for (j in 0 until sourcesArray.length()) {
                val srcObj = sourcesArray.optJSONObject(j) ?: continue
                val url = srcObj.optString("url").trim()
                if (url.isEmpty()) continue
                candidates.add(
                    RawSourceCandidate(
                        url = url,
                        mimeType = srcObj.optString("mimeType", ""),
                        qualityLabel = srcObj.optString("qualityLabel").takeIf { it.isNotBlank() && it != "null" },
                        width = if (srcObj.isNull("width")) null else srcObj.optInt("width").takeIf { it > 0 },
                        height = if (srcObj.isNull("height")) null else srcObj.optInt("height").takeIf { it > 0 },
                        hasAudio = if (srcObj.isNull("hasAudio")) null else srcObj.optBoolean("hasAudio"),
                        sizeBytes = if (srcObj.isNull("sizeBytes")) null else srcObj.optLong("sizeBytes").takeIf { it > 0 },
                        isAuthorizedExport = srcObj.optBoolean("isAuthorizedExport", false),
                    )
                )
            }
            snapshots.add(
                RawDomMediaSnapshot(
                    elementKey = obj.optString("elementKey", "vid_$i"),
                    pageUrl = obj.optString("pageUrl", ""),
                    pageTitle = obj.optString("pageTitle", ""),
                    videoTitle = obj.optString("videoTitle").takeIf { it.isNotBlank() && it != "null" },
                    posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() && it != "null" },
                    durationSeconds = if (obj.isNull("durationSeconds")) null else obj.optDouble("durationSeconds").takeIf { it.isFinite() && it > 0 },
                    currentSrc = obj.optString("currentSrc").takeIf { it.isNotBlank() && it != "null" },
                    videoWidth = if (obj.isNull("videoWidth")) null else obj.optInt("videoWidth").takeIf { it > 0 },
                    videoHeight = if (obj.isNull("videoHeight")) null else obj.optInt("videoHeight").takeIf { it > 0 },
                    sources = candidates,
                    hasEmeOrDrm = obj.optBoolean("hasEmeOrDrm", false),
                    drmReason = obj.optString("drmReason").takeIf { it.isNotBlank() && it != "null" },
                    isAdaptiveWithoutExport = obj.optBoolean("isAdaptiveWithoutExport", false),
                    requiresAuthOrToken = obj.optBoolean("requiresAuthOrToken", false),
                )
            )
        }
        return snapshots
    }
}
