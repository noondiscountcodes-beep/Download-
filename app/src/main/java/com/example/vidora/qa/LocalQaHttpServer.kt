package com.example.vidora.qa

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Embedded local HTTP/1.1 loopback server serving the 7 real HTML5 QA pages
 * and playable MP4/WebM assets from assets/qa/ for authentic WebView, OkHttp HEAD,
 * and Android DownloadManager verification.
 */
class LocalQaHttpServer(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    var port: Int = 0
        private set

    fun start(): Int {
        if (port > 0 && serverSocket?.isClosed == false) return port
        val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        port = socket.localPort
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                runCatching {
                    val client = socket.accept()
                    launch { handleClient(client) }
                }
            }
        }
        return port
    }

    fun baseUrl(): String {
        val activePort = if (port > 0) port else start()
        return "http://127.0.0.1:$activePort"
    }

    fun stop() {
        acceptJob?.cancel()
        runCatching { serverSocket?.close() }
        port = 0
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1].substringBefore('?')

            // Drain headers
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }

            val out = sock.getOutputStream()
            when {
                rawPath.startsWith("/media/") -> serveAsset(out, method, rawPath.removePrefix("/media/"))
                rawPath == "/qa/mp4" -> serveHtml(out, method, "اختبار MP4 المباشر", buildDirectMp4Html())
                rawPath == "/qa/webm" -> serveHtml(out, method, "اختبار WebM المباشر", buildWebmHtml())
                rawPath == "/qa/multi-video" -> serveHtml(out, method, "اختبار تعدد الفيديوهات", buildMultiVideoHtml())
                rawPath == "/qa/dynamic-source" -> serveHtml(out, method, "اختبار تغير المصدر", buildDynamicSourceHtml())
                rawPath == "/qa/no-direct-link" -> serveHtml(out, method, "اختبار غياب الرابط المباشر", buildNoDirectLinkHtml())
                rawPath == "/qa/unsupported" -> serveHtml(out, method, "اختبار الوسائط غير المدعومة", buildUnsupportedHtml())
                rawPath == "/qa/protected-drm" -> serveHtml(out, method, "اختبار المحتوى المحمي DRM", buildProtectedDrmHtml())
                else -> serveNotFound(out)
            }
        }
    }

    private fun serveHtml(out: OutputStream, method: String, title: String, bodyHtml: String) {
        val fullHtml = """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$title — مختبر VIDORA</title>
              <style>
                body {
                  margin: 0; padding: 18px;
                  background: #080A10; color: #F3F6FC;
                  font-family: sans-serif; line-height: 1.6;
                }
                .card {
                  background: #111624; border: 1px solid #2B3554;
                  border-radius: 16px; padding: 16px; margin-bottom: 16px;
                }
                .badge {
                  display: inline-block; padding: 4px 10px; border-radius: 999px;
                  background: #083242; color: #00E5FF; font-size: 12px; font-weight: bold;
                }
                .badge-warn { background: #3A2807; color: #F59E0B; }
                .badge-drm { background: #3E101D; color: #F43F5E; }
                video {
                  width: 100%; border-radius: 12px; background: #000;
                  margin-top: 12px; border: 1px solid #2B3554;
                }
                button {
                  background: #00E5FF; color: #002026; border: none;
                  padding: 10px 16px; border-radius: 10px; font-weight: bold;
                  margin-top: 10px; cursor: pointer;
                }
              </style>
            </head>
            <body>
              $bodyHtml
            </body>
            </html>
        """.trimIndent()
        val bytes = fullHtml.toByteArray(Charsets.UTF_8)
        writeHttpResponse(out, "200 OK", "text/html; charset=utf-8", bytes, method == "HEAD")
    }

    private fun serveAsset(out: OutputStream, method: String, fileName: String) {
        val safeName = fileName.replace("..", "")
        val assetBytes = runCatching {
            context.assets.open("qa/$safeName").use { it.readBytes() }
        }.getOrNull()
        if (assetBytes == null) {
            serveNotFound(out)
            return
        }
        val contentType = when {
            safeName.endsWith(".mp4") -> "video/mp4"
            safeName.endsWith(".webm") -> "video/webm"
            safeName.endsWith(".png") -> "image/png"
            else -> "application/octet-stream"
        }
        writeHttpResponse(out, "200 OK", contentType, assetBytes, method == "HEAD")
    }

    private fun serveNotFound(out: OutputStream) {
        val bytes = "Not Found".toByteArray()
        writeHttpResponse(out, "404 Not Found", "text/plain", bytes, headOnly = false)
    }

    private fun writeHttpResponse(
        out: OutputStream,
        status: String,
        contentType: String,
        bytes: ByteArray,
        headOnly: Boolean,
    ) {
        val header = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (!headOnly) {
            out.write(bytes)
        }
        out.flush()
    }

    private fun buildDirectMp4Html(): String = """
        <div class="card">
          <span class="badge">اختبار QA 1 • MP4 مباشر متعدد الجودات</span>
          <h2>عرض تجريبي بتدرج جودات حقيقي</h2>
          <p>يوفر المصدر أربع جودات فعلية فقط (144p، 360p، 720p بصوت مدمج، و1080p بدون صوت).</p>
          <video controls playsinline poster="/media/poster_mp4.png" data-title="فيلم تجريبي MP4 عالي الدقة">
            <source src="/media/clip_1080p_video_only.mp4" type="video/mp4" data-quality="1080p" data-height="1080" data-width="1920" data-audio="false" />
            <source src="/media/clip_720p.mp4" type="video/mp4" data-quality="720p" data-height="720" data-width="1280" data-audio="true" />
            <source src="/media/clip_360p.mp4" type="video/mp4" data-quality="360p" data-height="360" data-width="640" data-audio="true" />
            <source src="/media/clip_144p.mp4" type="video/mp4" data-quality="144p" data-height="144" data-width="256" data-audio="true" />
          </video>
        </div>
    """.trimIndent()

    private fun buildWebmHtml(): String = """
        <div class="card">
          <span class="badge">اختبار QA 2 • WebM بجودة واحدة</span>
          <h2>مقطع WebM بجودة واحدة فقط</h2>
          <p>لا يفترض المحرك أي جودات إضافية؛ يجب أن يعرض 480p WebM فقط مع الصوت المدمج.</p>
          <video controls playsinline poster="/media/poster_webm.png" data-title="مقطع WebM قياسي 480p">
            <source src="/media/clip_480p.webm" type="video/webm" data-quality="480p" data-height="480" data-width="854" data-audio="true" />
          </video>
        </div>
    """.trimIndent()

    private fun buildMultiVideoHtml(): String = """
        <div class="card">
          <span class="badge">اختبار QA 3 • أكثر من فيديو في الصفحة</span>
          <h2>صفحة تضم مقطعين مستقلين</h2>
          <p>يجب أن يكتشف المحرك الفيديوهين معًا دون تكرار.</p>
          <video controls playsinline poster="/media/poster_mp4.png" data-title="الفيديو الأول: دليل البدء (720p)">
            <source src="/media/clip_720p.mp4" type="video/mp4" data-quality="720p" data-height="720" data-audio="true" />
          </video>
        </div>
        <div class="card">
          <h3>الفيديو الثاني: معاينة WebM</h3>
          <video controls playsinline poster="/media/poster_webm.png" data-title="الفيديو الثاني: معاينة WebM (480p)">
            <source src="/media/clip_480p.webm" type="video/webm" data-quality="480p" data-height="480" data-audio="true" />
          </video>
        </div>
    """.trimIndent()

    private fun buildDynamicSourceHtml(): String = """
        <div class="card">
          <span class="badge">اختبار QA 4 • تغير المصدر أثناء التشغيل</span>
          <h2 id="dynTitle">المصدر الحالي: 360p MP4</h2>
          <p>اضغط الزر لتبديل مصدر الفيديو ديناميكيًا أثناء التشغيل (أو انتظر التبديل التلقائي).</p>
          <video id="dynVideo" controls playsinline poster="/media/poster_mp4.png" data-title="مشهد ديناميكي (360p)" data-quality="360p" data-audio="true" src="/media/clip_360p.mp4"></video>
          <button onclick="switchTo720()">تبديل المصدر الآن إلى 720p</button>
          <script>
            function switchTo720() {
              var v = document.getElementById('dynVideo');
              v.setAttribute('data-title', 'مشهد ديناميكي محدث (720p)');
              v.setAttribute('data-quality', '720p');
              v.src = '/media/clip_720p.mp4';
              v.load();
              document.getElementById('dynTitle').innerText = 'تم التبديل إلى المصدر الجديد: 720p MP4';
            }
          </script>
        </div>
    """.trimIndent()

    private fun buildNoDirectLinkHtml(): String = """
        <div class="card">
          <span class="badge badge-warn">اختبار QA 5 • لا يوجد رابط تنزيل مباشر</span>
          <h2>بث تكيفي HLS بدون نقطة تصدير مصرح بها</h2>
          <p>المصدر يعرض بثًا تكيفيًا فقط دون رابط تنزيل مباشر؛ يجب أن يوضح النظام السبب للمستخدم.</p>
          <video controls playsinline poster="/media/poster_mp4.png" data-title="بث مباشر بدون رابط تنزيل">
            <source src="/streams/live/playlist.m3u8" type="application/vnd.apple.mpegurl" />
          </video>
        </div>
    """.trimIndent()

    private fun buildUnsupportedHtml(): String = """
        <div class="card">
          <span class="badge badge-warn">اختبار QA 6 • وسيط غير مدعوم</span>
          <h2>صيغة قديمة غير مدعومة (WMV / Flash)</h2>
          <p>يجب تصنيف هذا الوسيط كـ Unsupported Media مع توضيح السبب وعدم بدء أي تنزيل.</p>
          <video controls poster="/media/poster_webm.png" data-title="ملف أرشيف بصيغة WMV">
            <source src="/legacy/archive_clip.wmv" type="video/x-ms-wmv" />
          </video>
        </div>
    """.trimIndent()

    private fun buildProtectedDrmHtml(): String = """
        <div class="card">
          <span class="badge badge-drm">اختبار QA 7 • محتوى محمي DRM</span>
          <h2>بث محمي بإدارة الحقوق الرقمية (Widevine EME)</h2>
          <p>يُمنع فك التشفير أو استخراج المفاتيح. يظل التشغيل الرسمي داخل المشغل متاحًا للمحتوى المصرح به.</p>
          <video controls playsinline poster="/media/poster_mp4.png"
                 data-drm="true"
                 data-drm-reason="محمي بنظام Widevine EME؛ لا يتجاوز VIDORA أنظمة الحماية."
                 data-title="عرض محمي بإدارة الحقوق الرقمية">
            <source src="/media/clip_720p.mp4" type="video/mp4" data-quality="720p" />
          </video>
        </div>
    """.trimIndent()
}
