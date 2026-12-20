package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class BrowserRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val tabSnapshotDao: TabSnapshotDao,
    private val migrationProgressDao: MigrationProgressDao,
    private val downloadDao: DownloadDao,
    private val pinnedShortcutDao: PinnedShortcutDao,
    private val offlinePageDao: OfflinePageDao,
    private val preferences: BrowserPreferences,
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val migrationProgress: Flow<List<MigrationStepProgressEntity>> = migrationProgressDao.observeAll()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()
    val pinnedShortcuts: Flow<List<PinnedShortcutEntity>> = pinnedShortcutDao.observeAll()
    val offlinePages: Flow<List<OfflinePageEntity>> = offlinePageDao.observeAll()
    val settings: StateFlow<BrowserSettingsState> = preferences.state

    suspend fun seedDefaultShortcutsIfEmpty() {
        if (pinnedShortcutDao.count() == 0) {
            pinnedShortcutDao.insertAll(DefaultPinnedShortcuts)
        }
    }

    suspend fun addPinnedShortcut(title: String, url: String) {
        val cleanUrl = UrlUtils.resolveInputToUrl(url, settings.value.searchEngine)
        if (cleanUrl.isBlank()) return
        val domain = UrlUtils.extractDomain(cleanUrl)
        val cleanTitle = title.trim().ifBlank { domain.ifBlank { cleanUrl } }
        val monogram = cleanTitle.take(2).uppercase()
        pinnedShortcutDao.upsert(
            PinnedShortcutEntity(
                title = cleanTitle,
                url = cleanUrl,
                monogram = monogram,
                orderIndex = pinnedShortcutDao.count(),
            ),
        )
    }

    suspend fun deletePinnedShortcut(id: Long) = pinnedShortcutDao.deleteById(id)

    suspend fun recordDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        contentLengthBytes: Long,
    ) {
        downloadDao.insert(
            DownloadEntity(
                systemDownloadId = systemDownloadId,
                fileName = fileName,
                url = url,
                mimeType = mimeType,
                contentLengthBytes = contentLengthBytes,
            ),
        )
    }

    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)
    suspend fun clearDownloads() = downloadDao.clearAll()

    suspend fun toggleBookmark(url: String, title: String, currentlySaved: Boolean): Boolean {
        return if (currentlySaved) {
            bookmarkDao.deleteByUrl(url)
            false
        } else {
            val cleanTitle = title.ifBlank { UrlUtils.extractDomain(url).ifBlank { url } }
            bookmarkDao.upsert(
                BookmarkEntity(
                    url = url,
                    title = cleanTitle,
                    domain = UrlUtils.extractDomain(url),
                ),
            )
            true
        }
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun recordHistory(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("oxide://")) return
        val domain = UrlUtils.extractDomain(url)
        val cleanTitle = title.ifBlank { domain.ifBlank { url } }
        historyDao.insert(
            HistoryEntity(
                url = url,
                title = cleanTitle,
                domain = domain,
            ),
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)
    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun loadTabSnapshots(): List<TabSnapshotEntity> = tabSnapshotDao.getAll()

    suspend fun saveTabSnapshots(snapshots: List<TabSnapshotEntity>) {
        tabSnapshotDao.clearAll()
        if (snapshots.isNotEmpty()) {
            tabSnapshotDao.insertAll(snapshots)
        }
    }

    suspend fun setMigrationStepCompleted(stepId: String, completed: Boolean) {
        migrationProgressDao.upsert(
            MigrationStepProgressEntity(
                stepId = stepId,
                completed = completed,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun resetMigrationProgress() = migrationProgressDao.clearAll()

    suspend fun saveOfflinePage(
        title: String,
        url: String,
        filePath: String,
        sizeBytes: Long,
    ) {
        val domain = UrlUtils.extractDomain(url)
        offlinePageDao.upsert(
            OfflinePageEntity(
                title = title.ifBlank { domain.ifBlank { url } },
                url = url,
                domain = domain,
                filePath = filePath,
                sizeBytes = sizeBytes,
            ),
        )
    }

    suspend fun deleteOfflinePage(id: Long) = offlinePageDao.deleteById(id)
    suspend fun clearOfflinePages() = offlinePageDao.clearAll()

    fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)
    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setAccentTheme(accent: AccentTheme) = preferences.setAccentTheme(accent)
    fun setBottomAddressBar(enabled: Boolean) = preferences.setBottomAddressBar(enabled)
    fun setPullToRefreshEnabled(enabled: Boolean) = preferences.setPullToRefreshEnabled(enabled)
    fun setEdgeSwipeNavEnabled(enabled: Boolean) = preferences.setEdgeSwipeNavEnabled(enabled)
    fun setOmniboxGesturesEnabled(enabled: Boolean) = preferences.setOmniboxGesturesEnabled(enabled)
    fun setShowScrollToTopFab(enabled: Boolean) = preferences.setShowScrollToTopFab(enabled)
    fun setPreferredTranslateLang(langCode: String) = preferences.setPreferredTranslateLang(langCode)
    fun setBiometricAppLock(enabled: Boolean) = preferences.setBiometricAppLock(enabled)
    fun setBiometricPrivateLock(enabled: Boolean) = preferences.setBiometricPrivateLock(enabled)
    fun setShieldEnabled(enabled: Boolean) = preferences.setShieldEnabled(enabled)
    fun setTurboLiteMode(enabled: Boolean) = preferences.setTurboLiteMode(enabled)
    fun setForceDarkWeb(enabled: Boolean) = preferences.setForceDarkWeb(enabled)
    fun setWebDarknessLevel(level: Int) = preferences.setWebDarknessLevel(level)
    fun setAskBeforeDownload(enabled: Boolean) = preferences.setAskBeforeDownload(enabled)
    fun setWifiOnlyDownloads(enabled: Boolean) = preferences.setWifiOnlyDownloads(enabled)
    fun setJavaScriptEnabled(enabled: Boolean) = preferences.setJavaScriptEnabled(enabled)
    fun setDesktopModeDefault(enabled: Boolean) = preferences.setDesktopModeDefault(enabled)
    fun setTextZoom(zoom: Int) = preferences.setTextZoom(zoom)
    fun setHttpsOnlyMode(enabled: Boolean) = preferences.setHttpsOnlyMode(enabled)
    fun setSafeBrowsingEnabled(enabled: Boolean) = preferences.setSafeBrowsingEnabled(enabled)
    fun setAntiPhishingEnabled(enabled: Boolean) = preferences.setAntiPhishingEnabled(enabled)
    fun setBlockThirdPartyCookies(enabled: Boolean) = preferences.setBlockThirdPartyCookies(enabled)
    fun setStrictCspMode(enabled: Boolean) = preferences.setStrictCspMode(enabled)
    fun addHostPin(host: String, spkiPin: String) = preferences.addHostPin(host, spkiPin)
    fun removeHostPin(host: String) = preferences.removeHostPin(host)
    fun incrementBlockedCount() = preferences.incrementBlockedCount()
    fun resetBlockedCount() = preferences.resetBlockedCount()
}
