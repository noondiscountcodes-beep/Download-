package com.example.vidora.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.vidora.engine.MediaDetectionLayer
import com.example.vidora.model.BannerNotification
import com.example.vidora.model.DetectedMedia
import com.example.vidora.model.QaScenarioType
import com.example.vidora.model.SmartButtonState
import com.example.vidora.ui.BrowserUiState
import com.example.vidora.ui.components.DetectionNotificationBanner
import com.example.vidora.ui.components.SmartDownloadFloatingButton
import com.example.vidora.ui.theme.CyanContainer
import com.example.vidora.ui.theme.ElectricCyan
import com.example.vidora.ui.theme.GlassOutline
import com.example.vidora.ui.theme.MidnightCard
import com.example.vidora.ui.theme.MidnightSurface
import com.example.vidora.ui.theme.ObsidianVoid
import com.example.vidora.ui.theme.SoftViolet
import com.example.vidora.ui.theme.TechMonoStyle
import com.example.vidora.ui.theme.VioletContainer

private class VidoraJsBridge(
    private val onSnapshot: (String) -> Unit,
) {
    @JavascriptInterface
    fun onMediaSnapshot(rawJson: String) {
        onSnapshot(rawJson)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    browserState: BrowserUiState,
    detectedMedia: List<DetectedMedia>,
    activeMedia: DetectedMedia?,
    smartButtonState: SmartButtonState,
    bannerNotification: BannerNotification?,
    onAddressChange: (String) -> Unit,
    onNavigateInput: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onRescan: () -> Unit,
    onAttachWebActions: (
        onLoadUrl: (String) -> Unit,
        onBack: () -> Unit,
        onForward: () -> Unit,
        onReload: () -> Unit,
        onRescan: () -> Unit,
    ) -> Unit,
    onPageStarted: (String) -> Unit,
    onPageFinished: (String, String?, Boolean, Boolean) -> Unit,
    onProgressChanged: (Int, Boolean, Boolean) -> Unit,
    onJsMediaSnapshot: (String) -> Unit,
    onSmartButtonClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onLaunchQaScenario: (QaScenarioType) -> Unit,
    onNavigateToQaLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedUrl by remember { mutableStateOf("") }

    DisposableEffect(webViewRef) {
        val current = webViewRef
        if (current != null) {
            onAttachWebActions(
                { url ->
                    lastLoadedUrl = url
                    current.loadUrl(url)
                },
                { if (current.canGoBack()) current.goBack() },
                { if (current.canGoForward()) current.goForward() },
                { current.reload() },
                { current.evaluateJavascript(MediaDetectionLayer.DETECTION_OBSERVER_JS, null) },
            )
        } else {
            onAttachWebActions({}, {}, {}, {}, {})
        }
        onDispose {
            onAttachWebActions({}, {}, {}, {}, {})
        }
    }

    BackHandler(enabled = browserState.canGoBack) {
        onBack()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
    ) {
        // Top Browser Control & Address Bar
        Surface(
            color = MidnightSurface,
            border = BorderStroke(0.5.dp, GlassOutline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = browserState.addressInput,
                            onValueChange = onAddressChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.browser_url_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                )
                            },
                            singleLine = true,
                            textStyle = TechMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    focusManager.clearFocus()
                                    onNavigateInput()
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = GlassOutline,
                                focusedContainerColor = MidnightCard,
                                unfocusedContainerColor = MidnightCard,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_address_input"),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            onNavigateInput()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanContainer)
                            .testTag("browser_go_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.browser_go_cd),
                            tint = ElectricCyan,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onBack,
                            enabled = browserState.canGoBack,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.browser_back_cd),
                                tint = if (browserState.canGoBack) MaterialTheme.colorScheme.onSurface else GlassOutline,
                            )
                        }
                        IconButton(
                            onClick = onForward,
                            enabled = browserState.canGoForward,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.browser_forward_cd),
                                tint = if (browserState.canGoForward) MaterialTheme.colorScheme.onSurface else GlassOutline,
                            )
                        }
                        IconButton(
                            onClick = onReload,
                            enabled = browserState.currentUrl.isNotBlank(),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.browser_refresh_cd),
                                tint = if (browserState.currentUrl.isNotBlank()) MaterialTheme.colorScheme.onSurface else GlassOutline,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = onRescan,
                            enabled = browserState.currentUrl.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            color = MidnightCard,
                            border = BorderStroke(1.dp, GlassOutline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("browser_rescan_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = stringResource(R.string.browser_scan_cd),
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "فحص الصفحة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                )
                            }
                        }
                    }
                }

                if (browserState.isLoading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (browserState.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = ElectricCyan,
                        trackColor = GlassOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }

        // Main Browser Viewport + In-App Visual Notification + Smart Button
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (browserState.currentUrl.isBlank()) {
                BrowserLaunchpadHome(
                    onLaunchQaScenario = onLaunchQaScenario,
                    onNavigateToQaLab = onNavigateToQaLab,
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            setBackgroundColor(android.graphics.Color.parseColor("#080A10"))
                            addJavascriptInterface(
                                VidoraJsBridge { rawJson -> onJsMediaSnapshot(rawJson) },
                                "VidoraBridge",
                            )
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean = false

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    super.onPageStarted(view, url, favicon)
                                    if (!url.isNullOrBlank()) {
                                        lastLoadedUrl = url
                                        onPageStarted(url)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(
                                        MediaDetectionLayer.DETECTION_OBSERVER_JS,
                                        null,
                                    )
                                    onPageFinished(
                                        url.orEmpty(),
                                        view?.title,
                                        view?.canGoBack() == true,
                                        view?.canGoForward() == true,
                                    )
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean,
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    view?.evaluateJavascript(
                                        MediaDetectionLayer.DETECTION_OBSERVER_JS,
                                        null,
                                    )
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?,
                                ): Boolean {
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    onProgressChanged(
                                        newProgress,
                                        view?.canGoBack() == true,
                                        view?.canGoForward() == true,
                                    )
                                }
                            }
                            webViewRef = this
                            if (browserState.currentUrl.isNotBlank()) {
                                lastLoadedUrl = browserState.currentUrl
                                loadUrl(browserState.currentUrl)
                            }
                        }
                    },
                    update = { wv ->
                        val targetUrl = browserState.currentUrl
                        if (targetUrl.isNotBlank() && targetUrl != lastLoadedUrl) {
                            lastLoadedUrl = targetUrl
                            wv.loadUrl(targetUrl)
                        }
                    },
                    onRelease = { wv ->
                        wv.stopLoading()
                        wv.removeJavascriptInterface("VidoraBridge")
                        wv.destroy()
                        if (webViewRef === wv) {
                            webViewRef = null
                        }
                        lastLoadedUrl = ""
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("vidora_webview"),
                )
            }

            DetectionNotificationBanner(
                banner = bannerNotification,
                onViewQualities = onSmartButtonClick,
                onDismiss = onDismissBanner,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            SmartDownloadFloatingButton(
                state = smartButtonState,
                detectedCount = detectedMedia.size,
                activeMedia = activeMedia,
                onClick = onSmartButtonClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun BrowserLaunchpadHome(
    onLaunchQaScenario: (QaScenarioType) -> Unit,
    onNavigateToQaLab: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricCyan.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.8f, size.height * 0.15f),
                        radius = size.width * 0.65f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SoftViolet.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.65f),
                        radius = size.width * 0.6f,
                    ),
                )
            }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MidnightCard.copy(alpha = 0.9f)),
            border = BorderStroke(1.dp, GlassOutline),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(CyanContainer, VioletContainer))
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = ElectricCyan,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "VIDORA Media Engine",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan,
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.browser_home_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.browser_home_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { onLaunchQaScenario(QaScenarioType.DIRECT_MP4) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = Color(0xFF002026),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_mp4_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.browser_quick_demo_mp4),
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onNavigateToQaLab,
                        border = BorderStroke(1.dp, SoftViolet),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_qa_lab_button"),
                    ) {
                        Icon(
                            Icons.Filled.Science,
                            contentDescription = null,
                            tint = SoftViolet,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "مختبر الجودة",
                            color = SoftViolet,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Text(
            text = "اختبارات سريعة داخل المتصفح الحقيقي",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        QaScenarioType.entries.forEach { scenario ->
            Surface(
                onClick = { onLaunchQaScenario(scenario) },
                shape = RoundedCornerShape(16.dp),
                color = MidnightCard,
                border = BorderStroke(1.dp, GlassOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_scenario_${scenario.name}"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = scenario.titleAr,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = scenario.descriptionAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "تشغيل الاختبار",
                        tint = ElectricCyan,
                    )
                }
            }
        }
    }
}
