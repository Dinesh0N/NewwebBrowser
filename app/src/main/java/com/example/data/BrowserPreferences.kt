package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class BrowserSettingsState(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentTheme: AccentTheme = AccentTheme.DYNAMIC,
    val bottomAddressBar: Boolean = false,
    val pullToRefreshEnabled: Boolean = true,
    val edgeSwipeNavEnabled: Boolean = true,
    val omniboxGesturesEnabled: Boolean = true,
    val showScrollToTopFab: Boolean = true,
    val preferredTranslateLang: String = "en",
    val biometricAppLock: Boolean = false,
    val biometricPrivateLock: Boolean = false,
    val shieldEnabled: Boolean = true,
    val turboLiteMode: Boolean = false,
    val forceDarkWeb: Boolean = false,
    val webDarknessLevel: Int = 92,
    val javaScriptEnabled: Boolean = true,
    val desktopModeDefault: Boolean = false,
    val textZoom: Int = 100,
    val totalBlockedRequests: Long = 0L,
    val httpsOnlyMode: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val antiPhishingEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val strictCspMode: Boolean = true,
    val askBeforeDownload: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val pinnedHosts: Map<String, Set<String>> = emptyMap(),
)

class BrowserPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<BrowserSettingsState> = _state.asStateFlow()

    private fun readState(): BrowserSettingsState {
        val engineName = prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.GOOGLE.name)
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val accentName = prefs.getString(KEY_ACCENT_THEME, AccentTheme.DYNAMIC.name)
        return BrowserSettingsState(
            searchEngine = SearchEngine.entries.firstOrNull { it.name == engineName }
                ?: SearchEngine.GOOGLE,
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeName }
                ?: ThemeMode.SYSTEM,
            accentTheme = AccentTheme.entries.firstOrNull { it.name == accentName }
                ?: AccentTheme.DYNAMIC,
            bottomAddressBar = prefs.getBoolean(KEY_BOTTOM_ADDRESS_BAR, false),
            pullToRefreshEnabled = prefs.getBoolean(KEY_PULL_TO_REFRESH, true),
            edgeSwipeNavEnabled = prefs.getBoolean(KEY_EDGE_SWIPE_NAV, true),
            omniboxGesturesEnabled = prefs.getBoolean(KEY_OMNIBOX_GESTURES, true),
            showScrollToTopFab = prefs.getBoolean(KEY_SCROLL_TOP_FAB, true),
            preferredTranslateLang = prefs.getString(KEY_TRANSLATE_LANG, "en").orEmpty().ifBlank { "en" },
            biometricAppLock = prefs.getBoolean(KEY_BIOMETRIC_APP_LOCK, false),
            biometricPrivateLock = prefs.getBoolean(KEY_BIOMETRIC_PRIVATE_LOCK, false),
            shieldEnabled = prefs.getBoolean(KEY_SHIELD_ENABLED, true),
            turboLiteMode = prefs.getBoolean(KEY_TURBO_LITE, false),
            forceDarkWeb = prefs.getBoolean(KEY_FORCE_DARK_WEB, false),
            webDarknessLevel = prefs.getInt(KEY_WEB_DARKNESS_LEVEL, 92).coerceIn(0, 100),
            javaScriptEnabled = prefs.getBoolean(KEY_JS_ENABLED, true),
            desktopModeDefault = prefs.getBoolean(KEY_DESKTOP_DEFAULT, false),
            textZoom = prefs.getInt(KEY_TEXT_ZOOM, 100).coerceIn(75, 160),
            totalBlockedRequests = prefs.getLong(KEY_TOTAL_BLOCKED, 0L),
            httpsOnlyMode = prefs.getBoolean(KEY_HTTPS_ONLY, true),
            safeBrowsingEnabled = prefs.getBoolean(KEY_SAFE_BROWSING, true),
            antiPhishingEnabled = prefs.getBoolean(KEY_ANTI_PHISHING, true),
            blockThirdPartyCookies = prefs.getBoolean(KEY_BLOCK_3P_COOKIES, true),
            strictCspMode = prefs.getBoolean(KEY_STRICT_CSP, true),
            askBeforeDownload = prefs.getBoolean(KEY_ASK_BEFORE_DOWNLOAD, true),
            wifiOnlyDownloads = prefs.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, false),
            pinnedHosts = deserializePins(prefs.getString(KEY_PINNED_HOSTS, null)),
        )
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit { putString(KEY_SEARCH_ENGINE, engine.name) }
        _state.value = _state.value.copy(searchEngine = engine)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setAccentTheme(accent: AccentTheme) {
        prefs.edit { putString(KEY_ACCENT_THEME, accent.name) }
        _state.value = _state.value.copy(accentTheme = accent)
    }

    fun setBottomAddressBar(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BOTTOM_ADDRESS_BAR, enabled) }
        _state.value = _state.value.copy(bottomAddressBar = enabled)
    }

    fun setPullToRefreshEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_PULL_TO_REFRESH, enabled) }
        _state.value = _state.value.copy(pullToRefreshEnabled = enabled)
    }

    fun setEdgeSwipeNavEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_EDGE_SWIPE_NAV, enabled) }
        _state.value = _state.value.copy(edgeSwipeNavEnabled = enabled)
    }

    fun setOmniboxGesturesEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_OMNIBOX_GESTURES, enabled) }
        _state.value = _state.value.copy(omniboxGesturesEnabled = enabled)
    }

    fun setShowScrollToTopFab(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SCROLL_TOP_FAB, enabled) }
        _state.value = _state.value.copy(showScrollToTopFab = enabled)
    }

    fun setPreferredTranslateLang(langCode: String) {
        val clean = langCode.trim().ifBlank { "en" }
        prefs.edit { putString(KEY_TRANSLATE_LANG, clean) }
        _state.value = _state.value.copy(preferredTranslateLang = clean)
    }

    fun setBiometricAppLock(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BIOMETRIC_APP_LOCK, enabled) }
        _state.value = _state.value.copy(biometricAppLock = enabled)
    }

    fun setBiometricPrivateLock(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BIOMETRIC_PRIVATE_LOCK, enabled) }
        _state.value = _state.value.copy(biometricPrivateLock = enabled)
    }

    fun setShieldEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SHIELD_ENABLED, enabled) }
        _state.value = _state.value.copy(shieldEnabled = enabled)
    }

    fun setTurboLiteMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_TURBO_LITE, enabled) }
        _state.value = _state.value.copy(turboLiteMode = enabled)
    }

    fun setForceDarkWeb(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_FORCE_DARK_WEB, enabled) }
        _state.value = _state.value.copy(forceDarkWeb = enabled)
    }

    fun setWebDarknessLevel(level: Int) {
        val clamped = level.coerceIn(0, 100)
        val autoEnable = clamped > 0
        prefs.edit {
            putInt(KEY_WEB_DARKNESS_LEVEL, clamped)
            putBoolean(KEY_FORCE_DARK_WEB, autoEnable)
        }
        _state.value = _state.value.copy(
            webDarknessLevel = clamped,
            forceDarkWeb = autoEnable,
        )
    }

    fun setAskBeforeDownload(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ASK_BEFORE_DOWNLOAD, enabled) }
        _state.value = _state.value.copy(askBeforeDownload = enabled)
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_WIFI_ONLY_DOWNLOADS, enabled) }
        _state.value = _state.value.copy(wifiOnlyDownloads = enabled)
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_JS_ENABLED, enabled) }
        _state.value = _state.value.copy(javaScriptEnabled = enabled)
    }

    fun setDesktopModeDefault(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DESKTOP_DEFAULT, enabled) }
        _state.value = _state.value.copy(desktopModeDefault = enabled)
    }

    fun setTextZoom(zoom: Int) {
        val clamped = zoom.coerceIn(75, 160)
        prefs.edit { putInt(KEY_TEXT_ZOOM, clamped) }
        _state.value = _state.value.copy(textZoom = clamped)
    }

    fun setHttpsOnlyMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_HTTPS_ONLY, enabled) }
        _state.value = _state.value.copy(httpsOnlyMode = enabled)
    }

    fun setSafeBrowsingEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SAFE_BROWSING, enabled) }
        _state.value = _state.value.copy(safeBrowsingEnabled = enabled)
    }

    fun setAntiPhishingEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ANTI_PHISHING, enabled) }
        _state.value = _state.value.copy(antiPhishingEnabled = enabled)
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BLOCK_3P_COOKIES, enabled) }
        _state.value = _state.value.copy(blockThirdPartyCookies = enabled)
    }

    fun setStrictCspMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_STRICT_CSP, enabled) }
        _state.value = _state.value.copy(strictCspMode = enabled)
    }

    fun addHostPin(host: String, spkiPin: String) {
        val normalizedHost = host.lowercase(Locale.US).trim()
        val normalizedPin = spkiPin.trim()
        if (normalizedHost.isBlank() || !normalizedPin.startsWith("sha256/")) return
        val current = _state.value.pinnedHosts.toMutableMap()
        val updatedPins = (current[normalizedHost] ?: emptySet()) + normalizedPin
        current[normalizedHost] = updatedPins
        prefs.edit { putString(KEY_PINNED_HOSTS, serializePins(current)) }
        _state.value = _state.value.copy(pinnedHosts = current.toMap())
    }

    fun removeHostPin(host: String) {
        val normalizedHost = host.lowercase(Locale.US).trim()
        val current = _state.value.pinnedHosts.toMutableMap()
        if (current.remove(normalizedHost) != null) {
            prefs.edit { putString(KEY_PINNED_HOSTS, serializePins(current)) }
            _state.value = _state.value.copy(pinnedHosts = current.toMap())
        }
    }

    fun incrementBlockedCount() {
        val updated = _state.value.totalBlockedRequests + 1L
        prefs.edit { putLong(KEY_TOTAL_BLOCKED, updated) }
        _state.value = _state.value.copy(totalBlockedRequests = updated)
    }

    fun resetBlockedCount() {
        prefs.edit { putLong(KEY_TOTAL_BLOCKED, 0L) }
        _state.value = _state.value.copy(totalBlockedRequests = 0L)
    }

    private fun serializePins(map: Map<String, Set<String>>): String {
        val root = JSONObject()
        map.forEach { (host, pins) ->
            val arr = JSONArray()
            pins.forEach { arr.put(it) }
            root.put(host, arr)
        }
        return root.toString()
    }

    private fun deserializePins(raw: String?): Map<String, Set<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, Set<String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val host = keys.next()
                val arr = root.optJSONArray(host) ?: continue
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.startsWith("sha256/")) set.add(v)
                }
                if (set.isNotEmpty()) result[host] = set
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val PREFS_NAME = "oxide_browser_prefs"
        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SHIELD_ENABLED = "shield_enabled"
        private const val KEY_TURBO_LITE = "turbo_lite_mode"
        private const val KEY_FORCE_DARK_WEB = "force_dark_web"
        private const val KEY_JS_ENABLED = "js_enabled"
        private const val KEY_DESKTOP_DEFAULT = "desktop_default"
        private const val KEY_TEXT_ZOOM = "text_zoom"
        private const val KEY_TOTAL_BLOCKED = "total_blocked"
        private const val KEY_HTTPS_ONLY = "https_only_mode"
        private const val KEY_SAFE_BROWSING = "safe_browsing_enabled"
        private const val KEY_ANTI_PHISHING = "anti_phishing_enabled"
        private const val KEY_BLOCK_3P_COOKIES = "block_3p_cookies"
        private const val KEY_STRICT_CSP = "strict_csp_mode"
        private const val KEY_PINNED_HOSTS = "pinned_hosts_json"
        private const val KEY_WEB_DARKNESS_LEVEL = "web_darkness_level"
        private const val KEY_ASK_BEFORE_DOWNLOAD = "ask_before_download"
        private const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
        private const val KEY_ACCENT_THEME = "accent_theme"
        private const val KEY_BOTTOM_ADDRESS_BAR = "bottom_address_bar"
        private const val KEY_PULL_TO_REFRESH = "pull_to_refresh"
        private const val KEY_EDGE_SWIPE_NAV = "edge_swipe_nav"
        private const val KEY_OMNIBOX_GESTURES = "omnibox_gestures"
        private const val KEY_SCROLL_TOP_FAB = "scroll_top_fab"
        private const val KEY_TRANSLATE_LANG = "preferred_translate_lang"
        private const val KEY_BIOMETRIC_APP_LOCK = "biometric_app_lock"
        private const val KEY_BIOMETRIC_PRIVATE_LOCK = "biometric_private_lock"
    }
}
