package com.example.browser

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookmarkEntity
import com.example.data.BrowserDatabase
import com.example.data.BrowserPreferences
import com.example.data.BrowserRepository
import com.example.data.BrowserSettingsState
import com.example.data.DownloadEntity
import com.example.data.HistoryEntity
import com.example.data.PinnedShortcutEntity
import com.example.data.SearchEngine
import com.example.data.TabSnapshotEntity
import com.example.data.ThemeMode
import com.example.data.UrlUtils
import com.example.security.AntiPhishingAnalyzer
import com.example.security.HttpsEnforcer
import com.example.security.PhishingAssessment
import com.example.security.PinVerificationStatus
import com.example.security.RuntimeSecurityAuditor
import com.example.security.RuntimeSecuritySnapshot
import com.example.security.SecurityWarningState
import com.example.security.TlsCertificateInfo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "",
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val blockedOnPage: Int = 0,
    val lastLoadTimeMs: Long? = null,
    val errorMessage: String? = null,
    val findActiveIndex: Int = 0,
    val findTotalMatches: Int = 0,
    val tlsCert: TlsCertificateInfo? = null,
) {
    val isHomePage: Boolean get() = url.isBlank()
}

data class ReaderArticleState(
    val title: String,
    val url: String,
    val domain: String,
    val paragraphs: List<String>,
    val wordCount: Int,
    val readingMinutes: Int,
)

data class LongPressTarget(
    val url: String,
    val isImage: Boolean,
)

sealed interface BrowserOverlay {
    data object None : BrowserOverlay
    data object TabSwitcher : BrowserOverlay
    data object Bookmarks : BrowserOverlay
    data object History : BrowserOverlay
    data object Downloads : BrowserOverlay
    data object Settings : BrowserOverlay
    data object ShieldInfo : BrowserOverlay
    data object MoreMenu : BrowserOverlay
    data object Workbench : BrowserOverlay
    data object ReaderMode : BrowserOverlay
    data object SecurityCenter : BrowserOverlay
}

sealed interface WebCommand {
    data class LoadUrl(val tabId: String, val url: String) : WebCommand
    data class Reload(val tabId: String) : WebCommand
    data class Stop(val tabId: String) : WebCommand
    data class GoBack(val tabId: String) : WebCommand
    data class GoForward(val tabId: String) : WebCommand
    data class FindAll(val tabId: String, val query: String) : WebCommand
    data class FindNext(val tabId: String, val forward: Boolean) : WebCommand
    data class ClearFind(val tabId: String) : WebCommand
    data class ExtractReaderMode(val tabId: String) : WebCommand
    data class ApplyDarkWebCss(val tabId: String, val enabled: Boolean) : WebCommand
    data class InjectCspHardening(val tabId: String) : WebCommand
    data class DestroyTab(val tabId: String) : WebCommand
    data class DestroyTabs(val tabIds: List<String>) : WebCommand
    data object ClearAllCaches : WebCommand
}

data class BrowserUiState(
    val tabs: List<BrowserTabState> = emptyList(),
    val activeTabId: String = "",
    val overlay: BrowserOverlay = BrowserOverlay.None,
    val isFindBarVisible: Boolean = false,
    val findQuery: String = "",
    val isEditingUrl: Boolean = false,
    val urlInput: String = "",
    val tabSwitcherPrivateFilter: Boolean = false,
    val webViewVersion: String = "System WebView",
    val webViewPackage: String = "com.google.android.webview",
    val sessionBlockedRequests: Int = 0,
    val averageLoadTimeMs: Long? = null,
    val readerArticle: ReaderArticleState? = null,
    val longPressTarget: LongPressTarget? = null,
    val activeWarning: SecurityWarningState? = null,
    val runtimeSecuritySnapshot: RuntimeSecuritySnapshot? = null,
    val securityThreatsBlocked: Int = 0,
) {
    val activeTab: BrowserTabState
        get() = tabs.firstOrNull { it.id == activeTabId }
            ?: tabs.firstOrNull()
            ?: BrowserTabState()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val database = BrowserDatabase.getInstance(application)
    private val preferences = BrowserPreferences(application)
    private val repository = BrowserRepository(
        bookmarkDao = database.bookmarkDao(),
        historyDao = database.historyDao(),
        tabSnapshotDao = database.tabSnapshotDao(),
        migrationProgressDao = database.migrationProgressDao(),
        downloadDao = database.downloadDao(),
        pinnedShortcutDao = database.pinnedShortcutDao(),
        preferences = preferences,
    )

    val settings: StateFlow<BrowserSettingsState> = repository.settings
    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val pinnedShortcuts: StateFlow<List<PinnedShortcutEntity>> = repository.pinnedShortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(BrowserTabState(isDesktopMode = preferences.state.value.desktopModeDefault)),
        ),
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _commands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 32)
    val commands = _commands.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val pageStartTimestamps = mutableMapOf<String, Long>()
    private val recentLoadTimes = ArrayDeque<Long>()
    private val sessionPhishingBypassHosts = mutableSetOf<String>()

    init {
        val initialTab = _uiState.value.tabs.first()
        val auditSnapshot = RuntimeSecurityAuditor.captureSnapshot(application)
        _uiState.update {
            it.copy(
                activeTabId = initialTab.id,
                runtimeSecuritySnapshot = auditSnapshot,
            )
        }
        detectWebViewRuntime(application)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching { WebView.startSafeBrowsing(application) {} }
        }
        viewModelScope.launch { repository.seedDefaultShortcutsIfEmpty() }
        restoreStandardTabs()
    }

    private fun detectWebViewRuntime(context: Context) {
        val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()
        } else {
            null
        }
        val version = pkg?.versionName ?: runCatching {
            val ua = WebSettings.getDefaultUserAgent(context)
            Regex("Chrome/([\\d.]+)").find(ua)?.groupValues?.getOrNull(1)
        }.getOrNull() ?: "Chromium-based"
        val packageName = pkg?.packageName ?: "android.webkit"
        _uiState.update {
            it.copy(
                webViewVersion = version,
                webViewPackage = packageName,
            )
        }
    }

    private fun restoreStandardTabs() {
        viewModelScope.launch {
            val snapshots = repository.loadTabSnapshots()
            if (snapshots.isNotEmpty()) {
                val restored = snapshots.map { snap ->
                    BrowserTabState(
                        id = snap.id,
                        url = snap.url,
                        title = snap.title,
                        isPrivate = false,
                        isDesktopMode = settings.value.desktopModeDefault,
                    )
                }
                val alreadyNavigated = _uiState.value.tabs.any { it.url.isNotBlank() }
                if (!alreadyNavigated) {
                    val lastActive = snapshots.maxByOrNull { it.lastActiveAt }?.id ?: restored.first().id
                    _uiState.update {
                        it.copy(
                            tabs = restored,
                            activeTabId = lastActive,
                            urlInput = restored.firstOrNull { tab -> tab.id == lastActive }?.url.orEmpty(),
                        )
                    }
                }
            }
        }
    }

    private fun persistStandardTabs() {
        val state = _uiState.value
        val standardTabs = state.tabs.filter { !it.isPrivate }
        val snapshots = standardTabs.mapIndexed { index, tab ->
            TabSnapshotEntity(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                orderIndex = index,
                lastActiveAt = if (tab.id == state.activeTabId) System.currentTimeMillis() else index.toLong(),
            )
        }
        viewModelScope.launch {
            repository.saveTabSnapshots(snapshots)
        }
    }

    fun handleIncomingIntentUrl(rawUrl: String?) {
        if (rawUrl.isNullOrBlank()) return
        val resolved = UrlUtils.resolveInputToUrl(rawUrl, settings.value.searchEngine)
        if (resolved.isBlank()) return
        openNewTab(isPrivate = false, initialUrl = resolved)
    }

    fun openNewTab(isPrivate: Boolean, initialUrl: String = "", selectImmediately: Boolean = true) {
        val tab = BrowserTabState(
            url = initialUrl,
            title = if (initialUrl.isNotBlank()) UrlUtils.extractDomain(initialUrl) else "",
            isPrivate = isPrivate,
            isDesktopMode = settings.value.desktopModeDefault,
        )
        _uiState.update {
            it.copy(
                tabs = it.tabs + tab,
                activeTabId = if (selectImmediately) tab.id else it.activeTabId,
                overlay = if (selectImmediately) BrowserOverlay.None else it.overlay,
                isFindBarVisible = if (selectImmediately) false else it.isFindBarVisible,
                findQuery = if (selectImmediately) "" else it.findQuery,
                isEditingUrl = false,
                urlInput = if (selectImmediately) initialUrl else it.urlInput,
                tabSwitcherPrivateFilter = if (selectImmediately) isPrivate else it.tabSwitcherPrivateFilter,
                longPressTarget = null,
            )
        }
        if (initialUrl.isNotBlank() && selectImmediately) {
            pageStartTimestamps[tab.id] = SystemClock.elapsedRealtime()
            _commands.tryEmit(WebCommand.LoadUrl(tab.id, initialUrl))
        }
        if (!selectImmediately) {
            _messages.tryEmit(if (isPrivate) "Opened in private tab" else "Opened in new tab")
        }
        if (!isPrivate) persistStandardTabs()
    }

    fun selectTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update {
            it.copy(
                activeTabId = tabId,
                overlay = BrowserOverlay.None,
                isFindBarVisible = false,
                findQuery = "",
                isEditingUrl = false,
                urlInput = target.url,
            )
        }
        if (!target.isPrivate) persistStandardTabs()
    }

    fun closeTab(tabId: String) {
        val current = _uiState.value
        val target = current.tabs.firstOrNull { it.id == tabId } ?: return
        pageStartTimestamps.remove(tabId)
        _commands.tryEmit(WebCommand.DestroyTab(tabId))
        val remaining = current.tabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val replacement = BrowserTabState(
                isPrivate = false,
                isDesktopMode = settings.value.desktopModeDefault,
            )
            _uiState.update {
                it.copy(
                    tabs = listOf(replacement),
                    activeTabId = replacement.id,
                    urlInput = "",
                    isFindBarVisible = false,
                    tabSwitcherPrivateFilter = false,
                )
            }
        } else {
            val nextActive = if (current.activeTabId == tabId) {
                remaining.lastOrNull { it.isPrivate == target.isPrivate }?.id ?: remaining.last().id
            } else {
                current.activeTabId
            }
            val activeObj = remaining.first { it.id == nextActive }
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    urlInput = activeObj.url,
                    isFindBarVisible = false,
                )
            }
        }
        persistStandardTabs()
    }

    fun closeAllTabs(isPrivate: Boolean) {
        val current = _uiState.value
        val toClose = current.tabs.filter { it.isPrivate == isPrivate }.map { it.id }
        if (toClose.isEmpty()) return
        toClose.forEach { pageStartTimestamps.remove(it) }
        _commands.tryEmit(WebCommand.DestroyTabs(toClose))
        val remaining = current.tabs.filter { it.isPrivate != isPrivate }
        if (remaining.isEmpty()) {
            val replacement = BrowserTabState(
                isPrivate = false,
                isDesktopMode = settings.value.desktopModeDefault,
            )
            _uiState.update {
                it.copy(
                    tabs = listOf(replacement),
                    activeTabId = replacement.id,
                    urlInput = "",
                    isFindBarVisible = false,
                    tabSwitcherPrivateFilter = false,
                )
            }
        } else {
            val activeStillExists = remaining.any { it.id == current.activeTabId }
            val nextActiveId = if (activeStillExists) current.activeTabId else remaining.last().id
            val nextActive = remaining.first { it.id == nextActiveId }
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActiveId,
                    urlInput = nextActive.url,
                    isFindBarVisible = false,
                    tabSwitcherPrivateFilter = nextActive.isPrivate,
                )
            }
        }
        persistStandardTabs()
    }

    fun setTabSwitcherPrivateFilter(showPrivate: Boolean) {
        _uiState.update { it.copy(tabSwitcherPrivateFilter = showPrivate) }
    }

    fun isHostPhishingBypassed(host: String): Boolean {
        return host.lowercase() in sessionPhishingBypassHosts
    }

    fun navigateInput(rawInput: String) {
        val resolved = UrlUtils.resolveInputToUrl(rawInput, settings.value.searchEngine)
        if (resolved.isBlank()) return
        val tabId = _uiState.value.activeTabId

        // 1. Pre-navigation anti-phishing & unsafe-scheme gate
        if (settings.value.antiPhishingEnabled) {
            val assessment = AntiPhishingAnalyzer.analyze(resolved)
            if (assessment.shouldWarn && !isHostPhishingBypassed(assessment.host)) {
                onPhishingDetected(tabId, assessment)
                return
            }
        }

        // 2. Strict HTTPS-Only upgrade
        val upgrade = HttpsEnforcer.enforce(resolved, settings.value.httpsOnlyMode)
        val finalUrl = upgrade.targetUrl
        if (upgrade.wasUpgraded) {
            _messages.tryEmit("Upgraded connection to HTTPS")
        }

        pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
        _uiState.update { state ->
            state.copy(
                overlay = BrowserOverlay.None,
                activeWarning = null,
                isEditingUrl = false,
                urlInput = finalUrl,
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = finalUrl,
                            errorMessage = null,
                            blockedOnPage = 0,
                            tlsCert = null,
                            isLoading = true,
                            progress = 10,
                        )
                    } else {
                        tab
                    }
                },
            )
        }
        _commands.tryEmit(WebCommand.LoadUrl(tabId, finalUrl))
        persistStandardTabs()
    }

    fun goHome() {
        val tabId = _uiState.value.activeTabId
        pageStartTimestamps.remove(tabId)
        _commands.tryEmit(WebCommand.Stop(tabId))
        _commands.tryEmit(WebCommand.ClearFind(tabId))
        _uiState.update { state ->
            state.copy(
                overlay = BrowserOverlay.None,
                isFindBarVisible = false,
                findQuery = "",
                isEditingUrl = false,
                urlInput = "",
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = "",
                            title = "",
                            isLoading = false,
                            progress = 0,
                            errorMessage = null,
                            blockedOnPage = 0,
                            lastLoadTimeMs = null,
                            canGoBack = false,
                            canGoForward = false,
                        )
                    } else {
                        tab
                    }
                },
            )
        }
        persistStandardTabs()
    }

    fun startEditingUrl() {
        val activeUrl = _uiState.value.activeTab.url
        _uiState.update { it.copy(isEditingUrl = true, urlInput = activeUrl) }
    }

    fun updateUrlInput(text: String) {
        _uiState.update { it.copy(urlInput = text) }
    }

    fun cancelEditingUrl() {
        _uiState.update { it.copy(isEditingUrl = false, urlInput = it.activeTab.url) }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isHomePage) return
        if (tab.isLoading) {
            _commands.tryEmit(WebCommand.Stop(tab.id))
        } else {
            pageStartTimestamps[tab.id] = SystemClock.elapsedRealtime()
            _uiState.update { state ->
                state.copy(
                    tabs = state.tabs.map { t ->
                        if (t.id == tab.id) t.copy(errorMessage = null, blockedOnPage = 0) else t
                    },
                )
            }
            _commands.tryEmit(WebCommand.Reload(tab.id))
        }
    }

    fun goBack() {
        val tab = _uiState.value.activeTab
        if (tab.canGoBack) {
            _commands.tryEmit(WebCommand.GoBack(tab.id))
        } else if (!tab.isHomePage) {
            goHome()
        }
    }

    fun goForward() {
        val tab = _uiState.value.activeTab
        if (tab.canGoForward) {
            _commands.tryEmit(WebCommand.GoForward(tab.id))
        }
    }

    fun toggleDesktopMode() {
        val tab = _uiState.value.activeTab
        val next = !tab.isDesktopMode
        _uiState.update { state ->
            state.copy(
                overlay = BrowserOverlay.None,
                tabs = state.tabs.map { t ->
                    if (t.id == tab.id) t.copy(isDesktopMode = next) else t
                },
            )
        }
        if (!tab.isHomePage) {
            _commands.tryEmit(WebCommand.Reload(tab.id))
        }
    }

    fun requestReaderMode() {
        val tab = _uiState.value.activeTab
        if (tab.isHomePage) return
        _uiState.update { it.copy(overlay = BrowserOverlay.None) }
        _commands.tryEmit(WebCommand.ExtractReaderMode(tab.id))
    }

    fun onReaderContentExtracted(title: String, paragraphs: List<String>) {
        val tab = _uiState.value.activeTab
        if (paragraphs.isEmpty()) {
            _messages.tryEmit("No readable article text found on this page")
            return
        }
        val words = paragraphs.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
        val mins = (words / 220).coerceAtLeast(1)
        _uiState.update {
            it.copy(
                readerArticle = ReaderArticleState(
                    title = title.ifBlank { tab.title.ifBlank { UrlUtils.extractDomain(tab.url) } },
                    url = tab.url,
                    domain = UrlUtils.extractDomain(tab.url),
                    paragraphs = paragraphs,
                    wordCount = words,
                    readingMinutes = mins,
                ),
                overlay = BrowserOverlay.ReaderMode,
            )
        }
    }

    fun showLongPressMenu(url: String, isImage: Boolean) {
        if (url.isBlank()) return
        _uiState.update { it.copy(longPressTarget = LongPressTarget(url = url, isImage = isImage)) }
    }

    fun dismissLongPressMenu() {
        _uiState.update { it.copy(longPressTarget = null) }
    }

    fun enqueueDownload(
        url: String,
        userAgent: String = "",
        contentDisposition: String = "",
        mimeType: String = "",
        contentLength: Long = -1L,
    ) {
        if (url.isBlank()) return
        val app = getApplication<Application>()
        val guessedMime = mimeType.ifBlank { "application/octet-stream" }
        val fileName = URLUtil.guessFileName(url, contentDisposition, guessedMime)
            .ifBlank { "oxide_download_${System.currentTimeMillis()}" }

        val downloadId = runCatching {
            val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription(UrlUtils.extractDomain(url))
                setMimeType(guessedMime)
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                } else {
                    setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            dm.enqueue(request)
        }.getOrDefault(-1L)

        viewModelScope.launch {
            repository.recordDownload(
                systemDownloadId = downloadId,
                fileName = fileName,
                url = url,
                mimeType = guessedMime,
                contentLengthBytes = contentLength,
            )
        }
        _messages.tryEmit(
            if (downloadId >= 0L) "Downloading $fileName" else "Saved $fileName to Downloads",
        )
    }

    fun deleteDownload(id: Long) {
        viewModelScope.launch { repository.deleteDownload(id) }
    }

    fun clearDownloads() {
        viewModelScope.launch { repository.clearDownloads() }
    }

    fun addPinnedShortcut(title: String, url: String) {
        viewModelScope.launch {
            repository.addPinnedShortcut(title, url)
            _messages.tryEmit("Shortcut pinned")
        }
    }

    fun deletePinnedShortcut(id: Long) {
        viewModelScope.launch {
            repository.deletePinnedShortcut(id)
            _messages.tryEmit("Shortcut removed")
        }
    }

    fun openOverlay(overlay: BrowserOverlay) {
        val privateTab = _uiState.value.activeTab.isPrivate
        _uiState.update {
            it.copy(
                overlay = overlay,
                isEditingUrl = false,
                tabSwitcherPrivateFilter = if (overlay == BrowserOverlay.TabSwitcher) {
                    privateTab
                } else {
                    it.tabSwitcherPrivateFilter
                },
            )
        }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(overlay = BrowserOverlay.None) }
    }

    fun showFindBar() {
        _uiState.update { it.copy(overlay = BrowserOverlay.None, isFindBarVisible = true) }
    }

    fun closeFindBar() {
        val tabId = _uiState.value.activeTabId
        _commands.tryEmit(WebCommand.ClearFind(tabId))
        _uiState.update { state ->
            state.copy(
                isFindBarVisible = false,
                findQuery = "",
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(findActiveIndex = 0, findTotalMatches = 0) else t
                },
            )
        }
    }

    fun updateFindQuery(query: String) {
        val tabId = _uiState.value.activeTabId
        _uiState.update { it.copy(findQuery = query) }
        if (query.isBlank()) {
            _commands.tryEmit(WebCommand.ClearFind(tabId))
            _uiState.update { state ->
                state.copy(
                    tabs = state.tabs.map { t ->
                        if (t.id == tabId) t.copy(findActiveIndex = 0, findTotalMatches = 0) else t
                    },
                )
            }
        } else {
            _commands.tryEmit(WebCommand.FindAll(tabId, query))
        }
    }

    fun findNext(forward: Boolean) {
        _commands.tryEmit(WebCommand.FindNext(_uiState.value.activeTabId, forward))
    }

    fun onPageStarted(tabId: String, url: String, canBack: Boolean, canForward: Boolean) {
        if (!pageStartTimestamps.containsKey(tabId)) {
            pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
        }
        _uiState.update { state ->
            state.copy(
                urlInput = if (tabId == state.activeTabId && !state.isEditingUrl) url else state.urlInput,
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) {
                        t.copy(
                            url = url,
                            isLoading = true,
                            progress = 15,
                            canGoBack = canBack,
                            canGoForward = canForward,
                            errorMessage = null,
                            blockedOnPage = 0,
                        )
                    } else {
                        t
                    }
                },
            )
        }
    }

    fun onPageFinished(tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        val resolvedTitle = title.ifBlank { UrlUtils.extractDomain(url) }
        val elapsedMs = pageStartTimestamps.remove(tabId)?.let { start ->
            (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
        }
        if (elapsedMs != null) {
            if (recentLoadTimes.size >= 20) recentLoadTimes.removeFirst()
            recentLoadTimes.addLast(elapsedMs)
        }
        val avgMs = if (recentLoadTimes.isEmpty()) null else recentLoadTimes.average().toLong()

        _uiState.update { state ->
            state.copy(
                urlInput = if (tabId == state.activeTabId && !state.isEditingUrl) url else state.urlInput,
                averageLoadTimeMs = avgMs ?: state.averageLoadTimeMs,
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) {
                        t.copy(
                            url = url,
                            title = resolvedTitle,
                            isLoading = false,
                            progress = 100,
                            lastLoadTimeMs = elapsedMs ?: t.lastLoadTimeMs,
                            canGoBack = canBack,
                            canGoForward = canForward,
                        )
                    } else {
                        t
                    }
                },
            )
        }
        if (settings.value.forceDarkWeb) {
            _commands.tryEmit(WebCommand.ApplyDarkWebCss(tabId, true))
        }
        if (tab != null && !tab.isPrivate) {
            viewModelScope.launch { repository.recordHistory(url, resolvedTitle) }
            persistStandardTabs()
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(progress = progress, isLoading = progress in 1..99) else t
                },
            )
        }
    }

    fun onTitleChanged(tabId: String, title: String) {
        if (title.isBlank()) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t -> if (t.id == tabId) t.copy(title = title) else t },
            )
        }
    }

    fun onPageError(tabId: String, message: String) {
        pageStartTimestamps.remove(tabId)
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(isLoading = false, errorMessage = message) else t
                },
            )
        }
    }

    fun onRequestBlocked(tabId: String) {
        repository.incrementBlockedCount()
        _uiState.update { state ->
            state.copy(
                sessionBlockedRequests = state.sessionBlockedRequests + 1,
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(blockedOnPage = t.blockedOnPage + 1) else t
                },
            )
        }
    }

    fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, count: Int) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) {
                        t.copy(
                            findActiveIndex = if (count > 0) activeOrdinal + 1 else 0,
                            findTotalMatches = count,
                        )
                    } else {
                        t
                    }
                },
            )
        }
    }

    fun toggleCurrentBookmark() {
        val tab = _uiState.value.activeTab
        if (tab.isHomePage) return
        val currentlySaved = bookmarks.value.any { it.url == tab.url }
        viewModelScope.launch {
            val saved = repository.toggleBookmark(tab.url, tab.title, currentlySaved)
            _messages.tryEmit(if (saved) "Bookmark saved" else "Bookmark removed")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun setSearchEngine(engine: SearchEngine) = repository.setSearchEngine(engine)
    fun setThemeMode(mode: ThemeMode) = repository.setThemeMode(mode)

    fun setShieldEnabled(enabled: Boolean) {
        repository.setShieldEnabled(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage) _commands.tryEmit(WebCommand.Reload(tab.id))
    }

    fun setTurboLiteMode(enabled: Boolean) {
        repository.setTurboLiteMode(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage) _commands.tryEmit(WebCommand.Reload(tab.id))
    }

    fun setForceDarkWeb(enabled: Boolean) {
        repository.setForceDarkWeb(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage) _commands.tryEmit(WebCommand.ApplyDarkWebCss(tab.id, enabled))
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        repository.setJavaScriptEnabled(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage) _commands.tryEmit(WebCommand.Reload(tab.id))
    }

    fun setDesktopModeDefault(enabled: Boolean) = repository.setDesktopModeDefault(enabled)
    fun setTextZoom(zoom: Int) = repository.setTextZoom(zoom)

    fun setHttpsOnlyMode(enabled: Boolean) {
        repository.setHttpsOnlyMode(enabled)
    }

    fun setSafeBrowsingEnabled(enabled: Boolean) {
        repository.setSafeBrowsingEnabled(enabled)
    }

    fun setAntiPhishingEnabled(enabled: Boolean) {
        repository.setAntiPhishingEnabled(enabled)
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        repository.setBlockThirdPartyCookies(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage) _commands.tryEmit(WebCommand.Reload(tab.id))
    }

    fun setStrictCspMode(enabled: Boolean) {
        repository.setStrictCspMode(enabled)
        val tab = _uiState.value.activeTab
        if (!tab.isHomePage && enabled) {
            _commands.tryEmit(WebCommand.InjectCspHardening(tab.id))
        }
    }

    fun onPhishingDetected(tabId: String, assessment: PhishingAssessment) {
        _commands.tryEmit(WebCommand.Stop(tabId))
        _uiState.update { state ->
            state.copy(
                isEditingUrl = false,
                securityThreatsBlocked = state.securityThreatsBlocked + 1,
                activeWarning = SecurityWarningState.PhishingWarning(
                    tabId = tabId,
                    url = assessment.url,
                    host = assessment.host,
                    riskLevel = assessment.riskLevel,
                    reasons = assessment.reasons,
                ),
            )
        }
    }

    fun onSafeBrowsingThreat(tabId: String, url: String, threatLabel: String) {
        _commands.tryEmit(WebCommand.Stop(tabId))
        _uiState.update { state ->
            state.copy(
                securityThreatsBlocked = state.securityThreatsBlocked + 1,
                activeWarning = SecurityWarningState.SafeBrowsingWarning(
                    tabId = tabId,
                    url = url,
                    threatTypeLabel = threatLabel,
                ),
            )
        }
    }

    fun onTlsError(tabId: String, url: String, errorLabel: String, issuer: String) {
        _commands.tryEmit(WebCommand.Stop(tabId))
        _uiState.update { state ->
            state.copy(
                securityThreatsBlocked = state.securityThreatsBlocked + 1,
                activeWarning = SecurityWarningState.TlsErrorWarning(
                    tabId = tabId,
                    url = url,
                    primaryErrorLabel = errorLabel,
                    issuer = issuer,
                ),
            )
        }
    }

    fun onTlsCertificateObserved(tabId: String, url: String, certInfo: TlsCertificateInfo?) {
        _uiState.update { state ->
            val mismatchWarning = if (certInfo != null && certInfo.pinStatus == PinVerificationStatus.PIN_MISMATCH) {
                val expected = settings.value.pinnedHosts[certInfo.host].orEmpty()
                SecurityWarningState.PinMismatchWarning(
                    tabId = tabId,
                    url = url,
                    host = certInfo.host,
                    observedPin = certInfo.spkiSha256Pin,
                    expectedPins = expected,
                )
            } else {
                state.activeWarning
            }
            if (certInfo?.pinStatus == PinVerificationStatus.PIN_MISMATCH) {
                _commands.tryEmit(WebCommand.Stop(tabId))
            }
            state.copy(
                activeWarning = mismatchWarning,
                securityThreatsBlocked = if (certInfo?.pinStatus == PinVerificationStatus.PIN_MISMATCH) {
                    state.securityThreatsBlocked + 1
                } else {
                    state.securityThreatsBlocked
                },
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(tlsCert = certInfo) else t
                },
            )
        }
    }

    fun dismissSecurityWarningGoSafe() {
        val warning = _uiState.value.activeWarning
        _uiState.update { it.copy(activeWarning = null) }
        if (warning != null) {
            val tab = _uiState.value.tabs.firstOrNull { it.id == warning.tabId }
            if (tab != null && tab.canGoBack) {
                _commands.tryEmit(WebCommand.GoBack(tab.id))
            } else {
                goHome()
            }
        }
    }

    fun proceedPastPhishingWarning() {
        val warning = _uiState.value.activeWarning as? SecurityWarningState.PhishingWarning ?: return
        if (warning.host.isNotBlank()) {
            sessionPhishingBypassHosts.add(warning.host.lowercase())
        }
        val upgraded = HttpsEnforcer.enforce(warning.url, settings.value.httpsOnlyMode).targetUrl
        _uiState.update { it.copy(activeWarning = null) }
        pageStartTimestamps[warning.tabId] = SystemClock.elapsedRealtime()
        _uiState.update { state ->
            state.copy(
                urlInput = upgraded,
                tabs = state.tabs.map { t ->
                    if (t.id == warning.tabId) t.copy(url = upgraded, isLoading = true, progress = 10) else t
                },
            )
        }
        _commands.tryEmit(WebCommand.LoadUrl(warning.tabId, upgraded))
    }

    fun pinCurrentSiteCertificate() {
        val cert = _uiState.value.activeTab.tlsCert ?: return
        if (!cert.spkiSha256Pin.startsWith("sha256/") || cert.host.isBlank()) {
            _messages.tryEmit("SPKI pin not available for this connection")
            return
        }
        repository.addHostPin(cert.host, cert.spkiSha256Pin)
        val updatedCert = cert.copy(pinStatus = PinVerificationStatus.PIN_MATCHED)
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == state.activeTabId) t.copy(tlsCert = updatedCert) else t
                },
            )
        }
        _messages.tryEmit("Pinned TLS key for ${cert.host}")
    }

    fun removeHostPin(host: String) {
        repository.removeHostPin(host)
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.tlsCert?.host == host) {
                        t.copy(tlsCert = t.tlsCert.copy(pinStatus = PinVerificationStatus.NO_PIN_CONFIGURED))
                    } else {
                        t
                    }
                },
            )
        }
        _messages.tryEmit("Removed pin for $host")
    }

    fun clearAllBrowsingData() {
        viewModelScope.launch {
            repository.clearHistory()
            repository.resetBlockedCount()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            _commands.tryEmit(WebCommand.ClearAllCaches)
            _uiState.update { state ->
                state.copy(
                    sessionBlockedRequests = 0,
                    tabs = state.tabs.map { it.copy(blockedOnPage = 0) },
                )
            }
            _messages.tryEmit("Browsing data cleared")
        }
    }

    fun notifyMessage(message: String) {
        _messages.tryEmit(message)
    }
}
