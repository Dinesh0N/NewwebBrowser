package com.example.ui

import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.browser.BrowserOverlay
import com.example.browser.BrowserViewModel
import com.example.browser.JsDialogState
import com.example.browser.MediaKind
import com.example.browser.WebViewHost
import com.example.data.BookmarkEntity
import com.example.data.DownloadEntity
import com.example.workbench.MigrationCatalog
import com.example.workbench.WorkbenchViewModel

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    workbenchViewModel: WorkbenchViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val offlinePages by viewModel.offlinePages.collectAsStateWithLifecycle()
    val pinnedShortcuts by viewModel.pinnedShortcuts.collectAsStateWithLifecycle()
    val readAloudState by viewModel.readAloudState.collectAsStateWithLifecycle()
    val completedSteps by workbenchViewModel.completedStepIds.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val activeTab = uiState.activeTab
    val isCurrentBookmarked = remember(bookmarks, activeTab.url) {
        activeTab.url.isNotBlank() && bookmarks.any { it.url == activeTab.url }
    }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var jsDialog by remember { mutableStateOf<JsDialogState?>(null) }
    var pullToRefreshProgress by remember { mutableFloatStateOf(0f) }
    var edgeSwipeDir by remember { mutableIntStateOf(0) }
    var edgeSwipeProgress by remember { mutableFloatStateOf(0f) }
    var isPageScrolledDown by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab.id, activeTab.url) {
        isPageScrolledDown = false
        edgeSwipeDir = 0
        edgeSwipeProgress = 0f
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.navigateInput(spoken)
            }
        }
    }

    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search in Oxide")
        }
        runCatching { voiceSearchLauncher.launch(intent) }
            .onFailure { viewModel.notifyMessage("Voice recognition is not available on this device") }
    }

    LaunchedEffect(viewModel.messages) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(
        enabled = fullscreenView != null ||
            uiState.activeWarning != null ||
            uiState.longPressTarget != null ||
            uiState.overlay != BrowserOverlay.None ||
            uiState.isImmersiveFullscreen ||
            uiState.isEditingUrl ||
            uiState.isFindBarVisible ||
            activeTab.canGoBack ||
            !activeTab.isHomePage,
    ) {
        when {
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenView = null
                fullscreenCallback = null
            }
            uiState.activeWarning != null -> viewModel.dismissSecurityWarningGoSafe()
            uiState.longPressTarget != null -> viewModel.dismissLongPressMenu()
            uiState.overlay != BrowserOverlay.None -> viewModel.closeOverlay()
            uiState.isImmersiveFullscreen -> viewModel.exitImmersiveFullscreen()
            uiState.isEditingUrl -> viewModel.cancelEditingUrl()
            uiState.isFindBarVisible -> viewModel.closeFindBar()
            activeTab.canGoBack -> viewModel.goBack()
            !activeTab.isHomePage -> viewModel.goHome()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isExpanded = maxWidth >= 720.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                val hideChrome = uiState.isImmersiveFullscreen && !activeTab.isHomePage
                if (!isExpanded && !hideChrome && uiState.overlay == BrowserOverlay.None && !uiState.isEditingUrl) {
                    OxideBottomBar(
                        canGoBack = activeTab.canGoBack || !activeTab.isHomePage,
                        canGoForward = activeTab.canGoForward,
                        isHomePage = activeTab.isHomePage,
                        tabCount = uiState.tabs.size,
                        onBack = viewModel::goBack,
                        onForward = viewModel::goForward,
                        onHome = viewModel::goHome,
                        onTabs = { viewModel.openOverlay(BrowserOverlay.TabSwitcher) },
                        onMenu = { viewModel.openOverlay(BrowserOverlay.MoreMenu) },
                    )
                }
            },
        ) { innerPadding ->
            val hideChrome = uiState.isImmersiveFullscreen && !activeTab.isHomePage
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isExpanded && !hideChrome) {
                    OxideNavigationRail(
                        canGoBack = activeTab.canGoBack || !activeTab.isHomePage,
                        canGoForward = activeTab.canGoForward,
                        isHomePage = activeTab.isHomePage,
                        tabCount = uiState.tabs.size,
                        onBack = viewModel::goBack,
                        onForward = viewModel::goForward,
                        onHome = viewModel::goHome,
                        onNewTab = { viewModel.openNewTab(isPrivate = activeTab.isPrivate) },
                        onTabs = { viewModel.openOverlay(BrowserOverlay.TabSwitcher) },
                        onWorkbench = { viewModel.openOverlay(BrowserOverlay.Workbench) },
                        onMenu = { viewModel.openOverlay(BrowserOverlay.MoreMenu) },
                        modifier = Modifier.fillMaxHeight(),
                    )
                }

                val useBottomAddressBar = settings.bottomAddressBar && !isExpanded

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (useBottomAddressBar || hideChrome) Modifier.statusBarsPadding() else Modifier),
                ) {
                    if (!useBottomAddressBar && !hideChrome) {
                        OxideTopBar(
                            activeTab = activeTab,
                            isEditingUrl = uiState.isEditingUrl,
                            urlInput = uiState.urlInput,
                            shieldEnabled = settings.shieldEnabled,
                            onStartEditing = viewModel::startEditingUrl,
                            onUrlInputChange = viewModel::updateUrlInput,
                            onSubmitUrl = viewModel::navigateInput,
                            onCancelEditing = viewModel::cancelEditingUrl,
                            onShieldClick = { viewModel.openOverlay(BrowserOverlay.ShieldInfo) },
                            onReloadOrStop = viewModel::reloadOrStop,
                            onVoiceSearch = ::launchVoiceSearch,
                            onGoogleLens = { viewModel.openGoogleLens() },
                            onSwipeTab = viewModel::switchRelativeTab,
                            onPullForTabs = { viewModel.openOverlay(BrowserOverlay.TabSwitcher) },
                            omniboxGesturesEnabled = settings.omniboxGesturesEnabled,
                            isBottomBarMode = false,
                        )
                    }

                    if (!activeTab.isHomePage && !hideChrome) {
                        TranslatedPageBanner(
                            currentUrl = activeTab.url,
                            onChangeLanguage = { viewModel.openOverlay(BrowserOverlay.TranslateSheet) },
                            onShowOriginal = viewModel::showOriginalUntranslatedPage,
                        )
                    }

                    AnimatedFindBarVisibility(
                        visible = uiState.isFindBarVisible && !activeTab.isHomePage,
                        query = uiState.findQuery,
                        activeIndex = activeTab.findActiveIndex,
                        totalMatches = activeTab.findTotalMatches,
                        onQueryChange = viewModel::updateFindQuery,
                        onPrev = { viewModel.findNext(false) },
                        onNext = { viewModel.findNext(true) },
                        onClose = viewModel::closeFindBar,
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        WebViewHost(
                            activeTab = activeTab,
                            settings = settings,
                            commands = viewModel.commands,
                            isHostPhishingBypassed = viewModel::isHostPhishingBypassed,
                            onPageStarted = viewModel::onPageStarted,
                            onPageFinished = viewModel::onPageFinished,
                            onProgressChanged = viewModel::onProgressChanged,
                            onTitleChanged = viewModel::onTitleChanged,
                            onPageError = viewModel::onPageError,
                            onRequestBlocked = viewModel::onRequestBlocked,
                            onFindMatchesUpdated = viewModel::onFindMatchesUpdated,
                            onDownloadRequested = { url, ua, cd, mime, len ->
                                viewModel.requestDownload(url, ua, cd, mime, len)
                            },
                            onOpenPopupUrl = { url ->
                                viewModel.openNewTab(isPrivate = activeTab.isPrivate, initialUrl = url)
                            },
                            onLongPressLink = viewModel::showLongPressMenu,
                            onReaderExtracted = viewModel::onReaderContentExtracted,
                            onReadAloudExtracted = viewModel::onReadAloudExtracted,
                            onPageSourceExtracted = viewModel::onPageSourceExtracted,
                            onOfflineArchiveSaved = viewModel::onOfflineArchiveSaved,
                            onSniffedMedia = viewModel::onSniffedMedia,
                            onPageMediaExtracted = viewModel::onPageMediaExtracted,
                            onPullToRefreshProgress = { progress -> pullToRefreshProgress = progress },
                            onEdgeSwipeState = { dir, progress ->
                                edgeSwipeDir = dir
                                edgeSwipeProgress = progress
                            },
                            onScrollDepthChanged = { deep -> isPageScrolledDown = deep },
                            onEnterFullscreen = { view, cb ->
                                fullscreenView = view
                                fullscreenCallback = cb
                            },
                            onExitFullscreen = {
                                fullscreenView = null
                                fullscreenCallback = null
                            },
                            onJsDialog = { dialog -> jsDialog = dialog },
                            onPhishingDetected = viewModel::onPhishingDetected,
                            onSafeBrowsingThreat = viewModel::onSafeBrowsingThreat,
                            onTlsError = viewModel::onTlsError,
                            onTlsCertificateObserved = viewModel::onTlsCertificateObserved,
                            modifier = Modifier.fillMaxSize(),
                        )

                        if (activeTab.isHomePage) {
                            NewTabHomeScreen(
                                isPrivate = activeTab.isPrivate,
                                shieldEnabled = settings.shieldEnabled,
                                turboLiteMode = settings.turboLiteMode,
                                totalBlockedRequests = settings.totalBlockedRequests,
                                averageLoadTimeMs = uiState.averageLoadTimeMs,
                                downloadCount = downloads.size,
                                offlinePageCount = offlinePages.size,
                                webViewVersion = uiState.webViewVersion,
                                pinnedShortcuts = pinnedShortcuts,
                                recentBookmarks = bookmarks,
                                migrationCompletedSteps = completedSteps.size,
                                migrationTotalSteps = MigrationCatalog.totalStepCount,
                                onFocusSearch = viewModel::startEditingUrl,
                                onVoiceSearch = ::launchVoiceSearch,
                                onGoogleLens = { viewModel.openGoogleLens() },
                                onNewPrivateTab = { viewModel.openNewTab(isPrivate = true) },
                                onOpenUrl = { url -> viewModel.navigateInput(url) },
                                onAddShortcut = viewModel::addPinnedShortcut,
                                onDeleteShortcut = viewModel::deletePinnedShortcut,
                                onOpenBookmarks = { viewModel.openOverlay(BrowserOverlay.Bookmarks) },
                                onOpenDownloads = { viewModel.openOverlay(BrowserOverlay.Downloads) },
                                onOpenOfflinePages = { viewModel.openOverlay(BrowserOverlay.OfflinePages) },
                                onToggleTurboLite = { viewModel.setTurboLiteMode(!settings.turboLiteMode) },
                                onOpenWorkbench = { viewModel.openOverlay(BrowserOverlay.Workbench) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (activeTab.errorMessage != null) {
                            PageErrorSurface(
                                message = activeTab.errorMessage,
                                url = activeTab.url,
                                onRetry = viewModel::reloadOrStop,
                            )
                        }

                        // Pull-to-refresh floating indicator
                        if (!activeTab.isHomePage && pullToRefreshProgress > 0.05f) {
                            PullToRefreshPillIndicator(
                                progress = pullToRefreshProgress,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }

                        // Edge swipe Back/Forward visual indicator
                        if (!activeTab.isHomePage) {
                            EdgeSwipeNavIndicator(
                                direction = edgeSwipeDir,
                                progress = edgeSwipeProgress,
                            )
                        }

                        // Immersive fullscreen exit pill
                        if (hideChrome) {
                            ImmersiveExitPill(
                                onExit = viewModel::exitImmersiveFullscreen,
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }

                        // Detected videos quick pill
                        val detectedVideoCount = remember(uiState.activeTabMedia) {
                            uiState.activeTabMedia.count { it.kind == MediaKind.VIDEO }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = detectedVideoCount > 0 && !activeTab.isHomePage && !readAloudState.isActive && !uiState.isEditingUrl,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 12.dp, bottom = 14.dp),
                        ) {
                            Surface(
                                onClick = viewModel::requestPageMediaScan,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                shadowElevation = 4.dp,
                                modifier = Modifier.testTag("detected_videos_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Detected videos",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (detectedVideoCount == 1) "1 video" else "$detectedVideoCount videos",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }

                        // Floating Scroll-to-Top mini-FAB on long webpages
                        androidx.compose.animation.AnimatedVisibility(
                            visible = settings.showScrollToTopFab && isPageScrolledDown && !activeTab.isHomePage && !readAloudState.isActive && !uiState.isEditingUrl,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 12.dp, bottom = 14.dp),
                        ) {
                            SmallFloatingActionButton(
                                onClick = {
                                    viewModel.scrollToTop()
                                    isPageScrolledDown = false
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("scroll_to_top_fab"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Scroll to top",
                                )
                            }
                        }

                        // Live Smart Omnibox Suggestions overlay
                        if (uiState.isEditingUrl) {
                            OmniboxSuggestionsOverlay(
                                query = uiState.urlInput,
                                searchEngine = settings.searchEngine,
                                bookmarks = bookmarks,
                                history = history,
                                onAppendToken = { token ->
                                    val updated = if (token == "https://" && !uiState.urlInput.startsWith("http")) {
                                        "https://${uiState.urlInput}"
                                    } else {
                                        "${uiState.urlInput}$token"
                                    }
                                    viewModel.updateUrlInput(updated)
                                },
                                onFillQuery = viewModel::updateUrlInput,
                                onSubmitUrl = viewModel::navigateInput,
                            )
                        }

                        // Read Aloud floating expandable player
                        ReadAloudMiniPlayer(
                            state = readAloudState,
                            onToggleExpanded = viewModel::toggleReadAloudExpanded,
                            onTogglePlayPause = viewModel::toggleReadAloudPlayPause,
                            onPrevious = viewModel::readAloudPrevious,
                            onNext = viewModel::readAloudNext,
                            onSeekTo = viewModel::readAloudSeekTo,
                            onCycleSpeed = viewModel::cycleReadAloudSpeed,
                            onCyclePitch = viewModel::cycleReadAloudPitch,
                            onSelectLanguage = viewModel::setReadAloudLanguage,
                            onClose = viewModel::stopReadAloud,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }

                    if (useBottomAddressBar && !hideChrome) {
                        OxideTopBar(
                            activeTab = activeTab,
                            isEditingUrl = uiState.isEditingUrl,
                            urlInput = uiState.urlInput,
                            shieldEnabled = settings.shieldEnabled,
                            onStartEditing = viewModel::startEditingUrl,
                            onUrlInputChange = viewModel::updateUrlInput,
                            onSubmitUrl = viewModel::navigateInput,
                            onCancelEditing = viewModel::cancelEditingUrl,
                            onShieldClick = { viewModel.openOverlay(BrowserOverlay.ShieldInfo) },
                            onReloadOrStop = viewModel::reloadOrStop,
                            onVoiceSearch = ::launchVoiceSearch,
                            onGoogleLens = { viewModel.openGoogleLens() },
                            onSwipeTab = viewModel::switchRelativeTab,
                            onPullForTabs = { viewModel.openOverlay(BrowserOverlay.TabSwitcher) },
                            omniboxGesturesEnabled = settings.omniboxGesturesEnabled,
                            isBottomBarMode = true,
                            modifier = if (uiState.isEditingUrl) Modifier.imePadding() else Modifier,
                        )
                    }
                }
            }
        }

        // Full-screen overlays
        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.TabSwitcher,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TabSwitcherScreen(
                tabs = uiState.tabs,
                activeTabId = uiState.activeTabId,
                showPrivate = uiState.tabSwitcherPrivateFilter,
                recentlyClosedCount = uiState.recentlyClosedTabs.size,
                onFilterChange = viewModel::setTabSwitcherPrivateFilter,
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab,
                onNewTab = { isPriv -> viewModel.openNewTab(isPrivate = isPriv) },
                onReopenClosedTab = viewModel::reopenLastClosedTab,
                onCloseAll = viewModel::closeAllTabs,
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.Bookmarks,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            BookmarksScreen(
                bookmarks = bookmarks,
                onOpenUrl = { url -> viewModel.navigateInput(url) },
                onDelete = viewModel::deleteBookmark,
                onExportBookmarks = { exportBookmarksMarkdown(context, bookmarks, viewModel) },
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.History,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            HistoryScreen(
                history = history,
                onOpenUrl = { url -> viewModel.navigateInput(url) },
                onDelete = viewModel::deleteHistoryItem,
                onClearAll = viewModel::clearHistory,
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.Downloads,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            DownloadsManagerScreen(
                downloads = downloads,
                onOpenDownload = { item -> openDownloadedItem(context, item, viewModel) },
                onShareDownload = { item -> shareDownloadedItem(context, item) },
                onCopyDownloadUrl = { url ->
                    copyToClipboard(context, url)
                    viewModel.notifyMessage(context.getString(R.string.msg_link_copied))
                },
                onRetryDownload = viewModel::retryDownload,
                onDeleteDownload = viewModel::deleteDownload,
                onAddManualDownload = { url -> viewModel.requestDownload(url = url, bypassPrompt = false) },
                onClearAll = viewModel::clearDownloads,
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.OfflinePages,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            OfflinePagesScreen(
                pages = offlinePages,
                canSaveCurrentPage = !activeTab.isHomePage && !activeTab.url.startsWith("file://", ignoreCase = true),
                onSaveCurrentPage = viewModel::saveCurrentPageOffline,
                onOpenPage = viewModel::openOfflinePage,
                onDeletePage = viewModel::deleteOfflinePage,
                onClearAll = viewModel::clearOfflinePages,
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.MediaGrabber,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PageMediaGrabberScreen(
                pageTitle = activeTab.title,
                items = uiState.activeTabMedia,
                isScanning = uiState.isScanningMedia,
                onRescan = viewModel::requestPageMediaScan,
                onDownloadItem = { item -> viewModel.downloadMediaItem(item) },
                onDownloadAllImages = viewModel::downloadAllImages,
                onCopyUrl = { url ->
                    copyToClipboard(context, url)
                    viewModel.notifyMessage(context.getString(R.string.msg_link_copied))
                },
                onOpenInTab = { url ->
                    viewModel.closeOverlay()
                    viewModel.openNewTab(isPrivate = activeTab.isPrivate, initialUrl = url, selectImmediately = true)
                },
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.ReaderMode && uiState.readerArticle != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            uiState.readerArticle?.let { article ->
                ReaderModeScreen(
                    article = article,
                    onReadAloud = {
                        viewModel.startReadAloudFromReader()
                        viewModel.closeOverlay()
                    },
                    onDismiss = viewModel::closeOverlay,
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.PageSource,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PageSourceViewerScreen(
                url = uiState.pageSourceUrl,
                html = uiState.pageSourceHtml,
                isLoading = uiState.isLoadingPageSource,
                onCopySource = {
                    copyToClipboard(context, uiState.pageSourceHtml)
                    viewModel.notifyMessage("Page HTML copied")
                },
                onShareSource = {
                    shareUrl(context, uiState.pageSourceHtml, "HTML source: ${uiState.pageSourceUrl}")
                },
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.Settings,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            SettingsScreen(
                settings = settings,
                webViewVersion = uiState.webViewVersion,
                webViewPackage = uiState.webViewPackage,
                onSearchEngineChange = viewModel::setSearchEngine,
                onThemeModeChange = viewModel::setThemeMode,
                onAccentThemeChange = viewModel::setAccentTheme,
                onBottomAddressBarChange = viewModel::setBottomAddressBar,
                onPullToRefreshChange = viewModel::setPullToRefreshEnabled,
                onEdgeSwipeNavChange = viewModel::setEdgeSwipeNavEnabled,
                onOmniboxGesturesChange = viewModel::setOmniboxGesturesEnabled,
                onShowScrollToTopFabChange = viewModel::setShowScrollToTopFab,
                onPreferredTranslateLangChange = viewModel::setPreferredTranslateLang,
                onBiometricAppLockChange = viewModel::setBiometricAppLock,
                onBiometricPrivateLockChange = viewModel::setBiometricPrivateLock,
                onShieldChange = viewModel::setShieldEnabled,
                onTurboLiteChange = viewModel::setTurboLiteMode,
                onForceDarkWebChange = viewModel::setForceDarkWeb,
                onWebDarknessChange = viewModel::setWebDarknessLevel,
                onAskBeforeDownloadChange = viewModel::setAskBeforeDownload,
                onWifiOnlyDownloadsChange = viewModel::setWifiOnlyDownloads,
                onJsChange = viewModel::setJavaScriptEnabled,
                onDesktopDefaultChange = viewModel::setDesktopModeDefault,
                onOpenSecurityCenter = { viewModel.openOverlay(BrowserOverlay.SecurityCenter) },
                onClearAllData = viewModel::clearAllBrowsingData,
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.SecurityCenter,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            SecurityCenterScreen(
                activeTab = activeTab,
                settings = settings,
                snapshot = uiState.runtimeSecuritySnapshot,
                webViewVersion = uiState.webViewVersion,
                webViewPackage = uiState.webViewPackage,
                threatsBlocked = uiState.securityThreatsBlocked,
                onHttpsOnlyChange = viewModel::setHttpsOnlyMode,
                onSafeBrowsingChange = viewModel::setSafeBrowsingEnabled,
                onAntiPhishingChange = viewModel::setAntiPhishingEnabled,
                onBlockThirdPartyCookiesChange = viewModel::setBlockThirdPartyCookies,
                onStrictCspChange = viewModel::setStrictCspMode,
                onPinCurrentSite = viewModel::pinCurrentSiteCertificate,
                onRemoveHostPin = viewModel::removeHostPin,
                onCopySpkiPin = { pin ->
                    copyToClipboard(context, pin)
                    viewModel.notifyMessage("SPKI pin copied")
                },
                onDismiss = viewModel::closeOverlay,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == BrowserOverlay.Workbench,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            WorkbenchScreen(
                workbenchViewModel = workbenchViewModel,
                activeBrowserUrl = activeTab.url,
                onDismiss = viewModel::closeOverlay,
            )
        }

        if (uiState.overlay == BrowserOverlay.TranslateSheet) {
            TranslatePageBottomSheet(
                currentUrl = activeTab.url,
                preferredLangCode = settings.preferredTranslateLang,
                onSelectLanguage = { langCode -> viewModel.translateCurrentPage(langCode) },
                onShowOriginal = viewModel::showOriginalUntranslatedPage,
                onDismiss = viewModel::closeOverlay,
            )
        }

        if (uiState.overlay == BrowserOverlay.MoreMenu) {
            MoreMenuBottomSheet(
                activeTab = activeTab,
                settings = settings,
                isBookmarked = isCurrentBookmarked,
                hasRecentlyClosedTab = uiState.recentlyClosedTabs.isNotEmpty(),
                isImmersiveFullscreen = uiState.isImmersiveFullscreen,
                onDismiss = viewModel::closeOverlay,
                onNewTab = { viewModel.openNewTab(isPrivate = false) },
                onNewPrivateTab = { viewModel.openNewTab(isPrivate = true) },
                onDuplicateTab = viewModel::duplicateActiveTab,
                onReopenClosedTab = viewModel::reopenLastClosedTab,
                onToggleBookmark = {
                    viewModel.closeOverlay()
                    viewModel.toggleCurrentBookmark()
                },
                onPinToHome = viewModel::pinCurrentPageToHome,
                onShare = {
                    viewModel.closeOverlay()
                    shareUrl(context, activeTab.url, activeTab.title)
                },
                onCopyUrl = {
                    viewModel.closeOverlay()
                    copyToClipboard(context, activeTab.url)
                    viewModel.notifyMessage(context.getString(R.string.msg_link_copied))
                },
                onOpenExternal = {
                    viewModel.closeOverlay()
                    openExternal(context, activeTab.url)
                },
                onPrintPdf = viewModel::printCurrentPage,
                onTranslatePage = { viewModel.openOverlay(BrowserOverlay.TranslateSheet) },
                onViewPageSource = viewModel::requestPageSource,
                onScrollToTop = {
                    viewModel.closeOverlay()
                    viewModel.scrollToTop()
                },
                onOpenBookmarks = { viewModel.openOverlay(BrowserOverlay.Bookmarks) },
                onOpenHistory = { viewModel.openOverlay(BrowserOverlay.History) },
                onOpenDownloads = { viewModel.openOverlay(BrowserOverlay.Downloads) },
                onOpenOfflinePages = { viewModel.openOverlay(BrowserOverlay.OfflinePages) },
                onSavePageOffline = viewModel::saveCurrentPageOffline,
                onOpenMediaGrabber = viewModel::requestPageMediaScan,
                onReadAloud = viewModel::requestReadAloud,
                onGoogleLens = { viewModel.openGoogleLens() },
                onOpenReaderMode = viewModel::requestReaderMode,
                onFindInPage = viewModel::showFindBar,
                onToggleDesktopSite = viewModel::toggleDesktopMode,
                onToggleImmersiveFullscreen = viewModel::toggleImmersiveFullscreen,
                onToggleTurboLite = {
                    viewModel.closeOverlay()
                    viewModel.setTurboLiteMode(!settings.turboLiteMode)
                },
                onToggleForceDarkWeb = {
                    viewModel.closeOverlay()
                    viewModel.setForceDarkWeb(!settings.forceDarkWeb)
                },
                onOpenSecurityCenter = { viewModel.openOverlay(BrowserOverlay.SecurityCenter) },
                onOpenWorkbench = { viewModel.openOverlay(BrowserOverlay.Workbench) },
                onOpenSettings = { viewModel.openOverlay(BrowserOverlay.Settings) },
            )
        }

        if (uiState.overlay == BrowserOverlay.ShieldInfo) {
            ShieldInfoBottomSheet(
                activeTab = activeTab,
                settings = settings,
                sessionBlocked = uiState.sessionBlockedRequests,
                onToggleShield = viewModel::setShieldEnabled,
                onToggleTurboLite = viewModel::setTurboLiteMode,
                onToggleJavaScript = viewModel::setJavaScriptEnabled,
                onWebDarknessChange = viewModel::setWebDarknessLevel,
                onTextZoomChange = viewModel::setTextZoom,
                onOpenSecurityCenter = { viewModel.openOverlay(BrowserOverlay.SecurityCenter) },
                onDismiss = viewModel::closeOverlay,
            )
        }

        // Security warning interstitial (Anti-Phishing, Safe Browsing, TLS Error, SPKI Pin Mismatch)
        uiState.activeWarning?.let { warning ->
            SecurityWarningInterstitial(
                warning = warning,
                onGoBackSafe = viewModel::dismissSecurityWarningGoSafe,
                onProceedPhishing = viewModel::proceedPastPhishingWarning,
                onRemovePinAndRetry = { host ->
                    viewModel.removeHostPin(host)
                    viewModel.dismissSecurityWarningGoSafe()
                },
            )
        }

        uiState.longPressTarget?.let { target ->
            LongPressContextSheet(
                target = target,
                onDismiss = viewModel::dismissLongPressMenu,
                onOpenInNewTab = {
                    viewModel.openNewTab(isPrivate = false, initialUrl = target.url, selectImmediately = false)
                },
                onOpenInPrivateTab = {
                    viewModel.openNewTab(isPrivate = true, initialUrl = target.url, selectImmediately = false)
                },
                onCopyLink = {
                    viewModel.dismissLongPressMenu()
                    copyToClipboard(context, target.url)
                    viewModel.notifyMessage(context.getString(R.string.msg_link_copied))
                },
                onShareLink = {
                    viewModel.dismissLongPressMenu()
                    shareUrl(context, target.url, target.url)
                },
                onDownload = {
                    viewModel.dismissLongPressMenu()
                    viewModel.requestDownload(url = target.url)
                },
                onSearchWithLens = {
                    viewModel.openGoogleLens(imageUrl = target.url)
                },
            )
        }

        uiState.pendingDownload?.let { request ->
            DownloadConfirmDialog(
                request = request,
                onDismiss = viewModel::dismissPendingDownload,
                onCopyUrl = {
                    copyToClipboard(context, request.url)
                    viewModel.notifyMessage(context.getString(R.string.msg_link_copied))
                },
                onConfirm = viewModel::confirmPendingDownload,
            )
        }

        // Fullscreen HTML5 Video overlay (YouTube / web media)
        fullscreenView?.let { videoView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            (videoView.parent as? ViewGroup)?.removeView(videoView)
                            addView(videoView)
                        }
                    },
                )
            }
        }

        // JavaScript Alert / Confirm Material 3 Dialog
        jsDialog?.let { dlg ->
            AlertDialog(
                onDismissRequest = {
                    dlg.result.cancel()
                    jsDialog = null
                },
                title = { Text(dlg.title) },
                text = { Text(dlg.message) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dlg.result.confirm()
                            jsDialog = null
                        },
                    ) {
                        Text("OK")
                    }
                },
                dismissButton = if (dlg.isConfirm) {
                    {
                        TextButton(
                            onClick = {
                                dlg.result.cancel()
                                jsDialog = null
                            },
                        ) {
                            Text("Cancel")
                        }
                    }
                } else {
                    null
                },
            )
        }

        // Biometric Lock overlay (App Lock or Private Tabs Lock)
        if (uiState.needsBiometricUnlock) {
            BiometricLockOverlay(
                isPrivateLockOnly = !uiState.isAppLocked && uiState.isPrivateLocked,
                onUnlocked = viewModel::unlockBiometric,
                onSwitchToNormalTabs = if (!uiState.isAppLocked) {
                    {
                        val normalTab = uiState.tabs.firstOrNull { !it.isPrivate }
                        if (normalTab != null) {
                            viewModel.selectTab(normalTab.id)
                        } else {
                            viewModel.openNewTab(isPrivate = false)
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun PageErrorSurface(
    message: String,
    url: String,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(text = "Could not load page", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRetry) {
                Text(stringResource(R.string.cd_reload))
            }
        }
    }
}

private fun openDownloadedItem(
    context: Context,
    item: DownloadEntity,
    viewModel: BrowserViewModel,
) {
    val opened = runCatching {
        if (item.systemDownloadId >= 0L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = dm.getUriForDownloadedFile(item.systemDownloadId)
            if (uri != null) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, item.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)

    if (!opened) {
        viewModel.closeOverlay()
        viewModel.navigateInput(item.url)
    }
}

private fun shareDownloadedItem(context: Context, item: DownloadEntity) {
    val sharedFile = runCatching {
        if (item.systemDownloadId >= 0L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = dm.getUriForDownloadedFile(item.systemDownloadId)
            if (uri != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = item.mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, item.fileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, null))
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)
    if (!sharedFile) {
        shareUrl(context, item.url, item.fileName)
    }
}

private fun shareUrl(context: Context, url: String, title: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }
}

private fun copyToClipboard(context: Context, url: String) {
    if (url.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("URL", url))
}

private fun exportBookmarksMarkdown(
    context: Context,
    bookmarks: List<BookmarkEntity>,
    viewModel: BrowserViewModel,
) {
    if (bookmarks.isEmpty()) {
        viewModel.notifyMessage("No bookmarks to export")
        return
    }
    val markdown = buildString {
        appendLine("# Oxide Bookmarks (${bookmarks.size})")
        appendLine()
        bookmarks.forEach { b ->
            val safeTitle = b.title.ifBlank { b.domain.ifBlank { b.url } }
            appendLine("- [$safeTitle](${b.url})")
        }
    }
    shareUrl(context, markdown, "Oxide Bookmarks")
}

private fun openExternal(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
