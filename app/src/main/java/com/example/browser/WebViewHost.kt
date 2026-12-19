package com.example.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BrowserSettingsState
import com.example.data.TrackerBlocker
import com.example.security.AntiPhishingAnalyzer
import com.example.security.CertificatePinningEngine
import com.example.security.CspHardener
import com.example.security.HttpsEnforcer
import com.example.security.OfflineArchiveHelper
import com.example.security.PhishingAssessment
import com.example.security.TlsCertificateInfo
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private const val READER_EXTRACT_JS = """
(function() {
  try {
    var root = document.querySelector('article') || document.querySelector('main') || document.body;
    var nodes = root.querySelectorAll('h1, h2, h3, p, li, blockquote');
    var seen = {};
    var paras = [];
    for (var i = 0; i < nodes.length && paras.length < 120; i++) {
      var t = (nodes[i].innerText || '').replace(/\s+/g, ' ').trim();
      if (t.length >= 30 && !seen[t]) {
        seen[t] = true;
        paras.push(t);
      }
    }
    return JSON.stringify({ title: document.title || '', paragraphs: paras });
  } catch (e) {
    return JSON.stringify({ title: document.title || '', paragraphs: [] });
  }
})();
"""

data class JsDialogState(
    val title: String,
    val message: String,
    val isConfirm: Boolean,
    val result: JsResult,
)

@Composable
fun WebViewHost(
    activeTab: BrowserTabState,
    settings: BrowserSettingsState,
    commands: SharedFlow<WebCommand>,
    isHostPhishingBypassed: (String) -> Boolean,
    onPageStarted: (tabId: String, url: String, canBack: Boolean, canForward: Boolean) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleChanged: (tabId: String, title: String) -> Unit,
    onPageError: (tabId: String, message: String) -> Unit,
    onRequestBlocked: (tabId: String) -> Unit,
    onFindMatchesUpdated: (tabId: String, activeOrdinal: Int, count: Int) -> Unit,
    onDownloadRequested: (url: String, userAgent: String, contentDisposition: String, mimeType: String, contentLength: Long) -> Unit,
    onOpenPopupUrl: (String) -> Unit,
    onLongPressLink: (url: String, isImage: Boolean) -> Unit,
    onReaderExtracted: (title: String, paragraphs: List<String>) -> Unit,
    onReadAloudExtracted: (title: String, paragraphs: List<String>) -> Unit,
    onOfflineArchiveSaved: (filePath: String?, title: String, url: String) -> Unit,
    onSniffedMedia: (tabId: String, item: DetectedMediaItem) -> Unit,
    onPageMediaExtracted: (tabId: String, items: List<DetectedMediaItem>) -> Unit,
    onPullToRefreshProgress: (progress: Float) -> Unit,
    onEnterFullscreen: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    onJsDialog: (JsDialogState) -> Unit,
    onPhishingDetected: (tabId: String, assessment: PhishingAssessment) -> Unit,
    onSafeBrowsingThreat: (tabId: String, url: String, threatLabel: String) -> Unit,
    onTlsError: (tabId: String, url: String, errorLabel: String, issuer: String) -> Unit,
    onTlsCertificateObserved: (tabId: String, url: String, certInfo: TlsCertificateInfo?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val webViewPool = remember { mutableStateMapOf<String, WebView>() }
    val loadedUrls = remember { mutableStateMapOf<String, String>() }
    val defaultUserAgent = remember {
        runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault("")
    }

    val currentSettings by rememberUpdatedState(settings)
    val currentBypassChecker by rememberUpdatedState(isHostPhishingBypassed)
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        pendingFileCallback = null
    }

    fun applyWebTone(view: WebView, enabled: Boolean, darknessLevel: Int) {
        val bgArgb = if (enabled && darknessLevel > 0) {
            WebDarkModeEngine.backgroundArgb(darknessLevel)
        } else {
            AndroidColor.WHITE
        }
        view.setBackgroundColor(bgArgb)
        view.evaluateJavascript(WebDarkModeEngine.buildInjectionJs(enabled, darknessLevel), null)
    }

    fun applySettings(view: WebView, tab: BrowserTabState, s: BrowserSettingsState) {
        view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        val bgArgb = if (s.forceDarkWeb && s.webDarknessLevel > 0) {
            WebDarkModeEngine.backgroundArgb(s.webDarknessLevel)
        } else {
            AndroidColor.WHITE
        }
        view.setBackgroundColor(bgArgb)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
            }
        }
        runCatching {
            CookieManager.getInstance().setAcceptThirdPartyCookies(
                view,
                !s.blockThirdPartyCookies && !tab.isPrivate,
            )
        }
        view.settings.apply {
            @SuppressLint("SetJavaScriptEnabled")
            javaScriptEnabled = s.javaScriptEnabled
            domStorageEnabled = !tab.isPrivate
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = OfflineArchiveHelper.isTrustedOfflineArchive(context, tab.url)
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            saveFormData = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = !s.turboLiteMode
            blockNetworkImage = s.turboLiteMode
            textZoom = s.textZoom
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = if (tab.isDesktopMode) DESKTOP_USER_AGENT else defaultUserAgent
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                offscreenPreRaster = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = s.safeBrowsingEnabled
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Disabled so Chromium never double-inverts our custom White-to-Black palette into light gray
                isAlgorithmicDarkeningAllowed = false
            }
        }
    }

    fun createWebView(tab: BrowserTabState): WebView {
        return WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            applySettings(this, tab, currentSettings)
            setFindListener { activeOrdinal, numberOfMatches, _ ->
                onFindMatchesUpdated(tab.id, activeOrdinal, numberOfMatches)
            }
            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                onDownloadRequested(url, userAgent, contentDisposition, mimeType, contentLength)
            }
            setOnLongClickListener { view ->
                val result = (view as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
                val extra = result.extra
                when (result.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                    -> {
                        if (!extra.isNullOrBlank()) {
                            onLongPressLink(extra, result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
                            true
                        } else {
                            false
                        }
                    }
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        if (!extra.isNullOrBlank()) {
                            onLongPressLink(extra, true)
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            // Native top-of-page pull-to-refresh gesture without hijacking normal page scroll
            val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
            val pullThresholdPx = (110f * context.resources.displayMetrics.density).coerceAtLeast(180f)
            var pullStartY = -1f
            var lastPullProgress = 0f
            setOnTouchListener { v, event ->
                if (!currentSettings.pullToRefreshEnabled) {
                    if (lastPullProgress > 0f) {
                        lastPullProgress = 0f
                        onPullToRefreshProgress(0f)
                    }
                    return@setOnTouchListener false
                }
                val wv = v as? WebView ?: return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pullStartY = if (wv.scrollY == 0) event.rawY else -1f
                        lastPullProgress = 0f
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (pullStartY >= 0f && wv.scrollY == 0) {
                            val dy = event.rawY - pullStartY
                            if (dy > touchSlop * 2f) {
                                val progress = ((dy - touchSlop * 2f) / pullThresholdPx).coerceIn(0f, 1.15f)
                                lastPullProgress = progress
                                onPullToRefreshProgress(progress)
                            } else if (dy < 0f && lastPullProgress > 0f) {
                                pullStartY = -1f
                                lastPullProgress = 0f
                                onPullToRefreshProgress(0f)
                            }
                        } else if (lastPullProgress > 0f) {
                            pullStartY = -1f
                            lastPullProgress = 0f
                            onPullToRefreshProgress(0f)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val shouldReload = event.actionMasked == MotionEvent.ACTION_UP &&
                            lastPullProgress >= 1f &&
                            wv.scrollY == 0 &&
                            !wv.url.isNullOrBlank() &&
                            wv.url != "about:blank"
                        pullStartY = -1f
                        if (lastPullProgress > 0f) {
                            lastPullProgress = 0f
                            onPullToRefreshProgress(0f)
                        }
                        if (shouldReload) {
                            wv.reload()
                        }
                    }
                }
                false
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString()
                    if (currentSettings.shieldEnabled && TrackerBlocker.shouldBlock(reqUrl)) {
                        post { onRequestBlocked(tab.id) }
                        return TrackerBlocker.emptyResponse()
                    }
                    val detected = PageMediaExtractor.classifyMediaUrl(reqUrl)
                    if (detected != null) {
                        post { onSniffedMedia(tab.id, detected) }
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    val urlStr = uri.toString()
                    val scheme = uri.scheme?.lowercase() ?: return true

                    if (scheme == "file") {
                        return !OfflineArchiveHelper.isTrustedOfflineArchive(context, urlStr)
                    }
                    if (scheme in setOf("javascript", "data", "vbscript", "content")) {
                        return true
                    }

                    if (scheme == "http" || scheme == "https") {
                        if (currentSettings.antiPhishingEnabled && request.isForMainFrame) {
                            val assessment = AntiPhishingAnalyzer.analyze(urlStr)
                            if (assessment.shouldWarn && !currentBypassChecker(assessment.host)) {
                                post { onPhishingDetected(tab.id, assessment) }
                                return true
                            }
                        }
                        if (scheme == "http" && currentSettings.httpsOnlyMode) {
                            val upgraded = HttpsEnforcer.enforce(urlStr, true)
                            if (upgraded.wasUpgraded) {
                                loadedUrls[tab.id] = upgraded.targetUrl
                                view?.loadUrl(upgraded.targetUrl)
                                return true
                            }
                        }
                        return false
                    }

                    if (scheme in setOf("mailto", "tel", "sms", "geo")) {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url.orEmpty()
                    if (safeUrl == "about:blank") return
                    loadedUrls[tab.id] = safeUrl
                    onPageStarted(
                        tab.id,
                        safeUrl,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true,
                    )
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    val safeUrl = url.orEmpty()
                    if (safeUrl.isBlank() || safeUrl == "about:blank") return
                    if (view != null && currentSettings.forceDarkWeb && currentSettings.webDarknessLevel > 0) {
                        applyWebTone(view, true, currentSettings.webDarknessLevel)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val safeUrl = url.orEmpty()
                    if (safeUrl == "about:blank") return
                    loadedUrls[tab.id] = safeUrl
                    if (view != null) {
                        if (currentSettings.strictCspMode && safeUrl.startsWith("https://", ignoreCase = true)) {
                            view.evaluateJavascript(CspHardener.INJECT_CSP_JS, null)
                        }
                        applyWebTone(view, currentSettings.forceDarkWeb, currentSettings.webDarknessLevel)
                    }
                    val certInfo = if (safeUrl.startsWith("https://", ignoreCase = true)) {
                        CertificatePinningEngine.inspectSslCertificate(
                            url = safeUrl,
                            certificate = view?.certificate,
                            pinnedHosts = currentSettings.pinnedHosts,
                        )
                    } else {
                        null
                    }
                    onTlsCertificateObserved(tab.id, safeUrl, certInfo)
                    onPageFinished(
                        tab.id,
                        safeUrl,
                        view?.title.orEmpty(),
                        view?.canGoBack() == true,
                        view?.canGoForward() == true,
                    )
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    handler?.cancel()
                    val failingUrl = error?.url ?: view?.url.orEmpty()
                    val reason = CertificatePinningEngine.describeSslError(error?.primaryError ?: -1)
                    val issuer = error?.certificate?.issuedBy?.oName
                        ?.ifBlank { error.certificate?.issuedBy?.cName }
                        ?: "Unknown issuer"
                    onTlsError(tab.id, failingUrl, reason, issuer)
                }

                override fun onSafeBrowsingHit(
                    view: WebView?,
                    request: WebResourceRequest?,
                    threatType: Int,
                    callback: SafeBrowsingResponse?,
                ) {
                    val badUrl = request?.url?.toString() ?: view?.url.orEmpty()
                    val label = CertificatePinningEngine.describeSafeBrowsingThreat(threatType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        callback?.backToSafety(true)
                    }
                    onSafeBrowsingThreat(tab.id, badUrl, label)
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    webViewPool.remove(tab.id)
                    loadedUrls.remove(tab.id)
                    (view?.parent as? ViewGroup)?.removeView(view)
                    runCatching { view?.destroy() }
                    val msg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail?.didCrash() == true) {
                        "Isolated page renderer crashed and was safely terminated."
                    } else {
                        "Isolated page renderer was recycled to protect memory."
                    }
                    onPageError(tab.id, msg)
                    return true
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        val description = error?.description?.toString().orEmpty()
                            .ifBlank { "Unable to reach this page." }
                        onPageError(tab.id, description)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view?.url == "about:blank") return
                    onProgressChanged(tab.id, newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (view?.url == "about:blank" || title == "about:blank") return
                    onTitleChanged(tab.id, title.orEmpty())
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        onEnterFullscreen(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    onExitFullscreen()
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    if (!isUserGesture) return false
                    val href = view?.hitTestResult?.extra
                    if (!href.isNullOrBlank()) {
                        onOpenPopupUrl(href)
                        return false
                    }
                    val tempWebView = WebView(context).apply {
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                req: WebResourceRequest?,
                            ): Boolean {
                                req?.url?.toString()?.let { onOpenPopupUrl(it) }
                                destroy()
                                return true
                            }
                        }
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    transport.webView = tempWebView
                    resultMsg.sendToTarget()
                    return true
                }

                override fun onJsAlert(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?,
                ): Boolean {
                    if (result == null) return false
                    onJsDialog(
                        JsDialogState(
                            title = Uri.parse(url.orEmpty()).host ?: "Page Notice",
                            message = message.orEmpty(),
                            isConfirm = false,
                            result = result,
                        ),
                    )
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?,
                ): Boolean {
                    if (result == null) return false
                    onJsDialog(
                        JsDialogState(
                            title = Uri.parse(url.orEmpty()).host ?: "Confirm Action",
                            message = message.orEmpty(),
                            isConfirm = true,
                            result = result,
                        ),
                    )
                    return true
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    request?.deny()
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?,
                ) {
                    callback?.invoke(origin, false, false)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = filePathCallback
                    return runCatching {
                        val types = fileChooserParams?.acceptTypes
                            ?.filter { it.isNotBlank() }
                            ?.toTypedArray()
                            ?.ifEmpty { arrayOf("*/*") }
                            ?: arrayOf("*/*")
                        filePickerLauncher.launch(types)
                        true
                    }.getOrElse {
                        pendingFileCallback = null
                        false
                    }
                }
            }
        }
    }

    LaunchedEffect(commands) {
        commands.collect { command ->
            when (command) {
                is WebCommand.LoadUrl -> {
                    webViewPool[command.tabId]?.let { view ->
                        view.settings.allowFileAccess =
                            OfflineArchiveHelper.isTrustedOfflineArchive(context, command.url)
                        loadedUrls[command.tabId] = command.url
                        view.loadUrl(command.url)
                    }
                }
                is WebCommand.LoadOfflineArchive -> {
                    webViewPool[command.tabId]?.let { view ->
                        if (OfflineArchiveHelper.isTrustedOfflineArchive(context, command.filePath)) {
                            view.settings.allowFileAccess = true
                            val fileUrl = OfflineArchiveHelper.toFileUrl(command.filePath)
                            loadedUrls[command.tabId] = fileUrl
                            view.loadUrl(fileUrl)
                        }
                    }
                }
                is WebCommand.SaveOfflineArchive -> {
                    webViewPool[command.tabId]?.saveWebArchive(command.filePath, false) { savedPath ->
                        onOfflineArchiveSaved(savedPath, command.title, command.url)
                    }
                }
                is WebCommand.ResetToBlank -> {
                    loadedUrls.remove(command.tabId)
                    webViewPool[command.tabId]?.loadUrl("about:blank")
                }
                is WebCommand.Reload -> webViewPool[command.tabId]?.reload()
                is WebCommand.Stop -> webViewPool[command.tabId]?.stopLoading()
                is WebCommand.GoBack -> {
                    webViewPool[command.tabId]?.let { if (it.canGoBack()) it.goBack() }
                }
                is WebCommand.GoForward -> {
                    webViewPool[command.tabId]?.let { if (it.canGoForward()) it.goForward() }
                }
                is WebCommand.ScrollToTop -> {
                    webViewPool[command.tabId]?.let { view ->
                        view.scrollTo(0, 0)
                        view.evaluateJavascript("window.scrollTo({top: 0, behavior: 'smooth'});", null)
                    }
                }
                is WebCommand.PrintPage -> {
                    webViewPool[command.tabId]?.let { view ->
                        runCatching {
                            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                            val adapter = view.createPrintDocumentAdapter(command.documentTitle)
                            printManager?.print(
                                command.documentTitle,
                                adapter,
                                PrintAttributes.Builder().build(),
                            )
                        }
                    }
                }
                is WebCommand.FindAll -> webViewPool[command.tabId]?.findAllAsync(command.query)
                is WebCommand.FindNext -> webViewPool[command.tabId]?.findNext(command.forward)
                is WebCommand.ClearFind -> webViewPool[command.tabId]?.clearMatches()
                is WebCommand.ApplyWebTone -> {
                    webViewPool[command.tabId]?.let { view ->
                        applyWebTone(view, command.enabled, command.darknessLevel)
                    }
                }
                is WebCommand.InjectCspHardening -> {
                    webViewPool[command.tabId]?.evaluateJavascript(CspHardener.INJECT_CSP_JS, null)
                }
                is WebCommand.ExtractReaderMode -> {
                    webViewPool[command.tabId]?.evaluateJavascript(READER_EXTRACT_JS) { raw ->
                        val parsed = parseReaderJson(raw)
                        onReaderExtracted(parsed.first, parsed.second)
                    }
                }
                is WebCommand.ExtractReadAloud -> {
                    webViewPool[command.tabId]?.evaluateJavascript(READER_EXTRACT_JS) { raw ->
                        val parsed = parseReaderJson(raw)
                        onReadAloudExtracted(parsed.first, parsed.second)
                    }
                }
                is WebCommand.ExtractPageMedia -> {
                    webViewPool[command.tabId]?.evaluateJavascript(PageMediaExtractor.EXTRACT_PAGE_MEDIA_JS) { raw ->
                        onPageMediaExtracted(command.tabId, PageMediaExtractor.parseExtractedMediaJson(raw))
                    }
                }
                is WebCommand.DestroyTab -> {
                    webViewPool.remove(command.tabId)?.let { view ->
                        view.stopLoading()
                        view.clearCache(true)
                        view.clearFormData()
                        view.clearHistory()
                        view.destroy()
                    }
                    loadedUrls.remove(command.tabId)
                }
                is WebCommand.DestroyTabs -> {
                    command.tabIds.forEach { id ->
                        webViewPool.remove(id)?.let { view ->
                            view.stopLoading()
                            view.clearCache(true)
                            view.clearFormData()
                            view.clearHistory()
                            view.destroy()
                        }
                        loadedUrls.remove(id)
                    }
                }
                WebCommand.ClearAllCaches -> {
                    webViewPool.values.forEach { view ->
                        view.clearCache(true)
                        view.clearHistory()
                        view.clearFormData()
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            webViewPool.values.forEach { view ->
                view.stopLoading()
                view.destroy()
            }
            webViewPool.clear()
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
        },
        update = { container ->
            val currentView = webViewPool.getOrPut(activeTab.id) { createWebView(activeTab) }
            applySettings(currentView, activeTab, settings)
            if (container.childCount != 1 || container.getChildAt(0) !== currentView) {
                (currentView.parent as? ViewGroup)?.removeView(currentView)
                container.removeAllViews()
                container.addView(currentView)
            }
            if (activeTab.url.isNotBlank() && loadedUrls[activeTab.id] != activeTab.url && currentView.url != activeTab.url) {
                loadedUrls[activeTab.id] = activeTab.url
                currentView.loadUrl(activeTab.url)
            }
        },
    )
}

private fun parseReaderJson(raw: String?): Pair<String, List<String>> {
    if (raw.isNullOrBlank() || raw == "null") return "" to emptyList()
    return runCatching {
        val unwrapped = JSONObject("{\"v\":$raw}").getString("v")
        val obj = JSONObject(unwrapped)
        val title = obj.optString("title", "")
        val arr = obj.optJSONArray("paragraphs")
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optString(i, "").trim()
                    if (p.isNotBlank()) add(p)
                }
            }
        }
        title to list
    }.getOrDefault("" to emptyList())
}
