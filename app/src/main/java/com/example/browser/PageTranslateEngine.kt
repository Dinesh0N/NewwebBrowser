package com.example.browser

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class TranslateLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val ttsLocaleTag: String,
)

/**
 * Pure-Kotlin webpage translation engine using Google Translate's modern
 * `.translate.goog` proxy format (avoids frame/CSP blocks and double-wrapping)
 * with clean original-URL restoration and 14 built-in languages.
 */
object PageTranslateEngine {

    val supportedLanguages: List<TranslateLanguage> = listOf(
        TranslateLanguage("en", "English", "English", "en-US"),
        TranslateLanguage("hi", "Hindi", "हिन्दी", "hi-IN"),
        TranslateLanguage("ta", "Tamil", "தமிழ்", "ta-IN"),
        TranslateLanguage("te", "Telugu", "తెలుగు", "te-IN"),
        TranslateLanguage("bn", "Bengali", "বাংলা", "bn-IN"),
        TranslateLanguage("mr", "Marathi", "मराठी", "mr-IN"),
        TranslateLanguage("es", "Spanish", "Español", "es-ES"),
        TranslateLanguage("fr", "French", "Français", "fr-FR"),
        TranslateLanguage("de", "German", "Deutsch", "de-DE"),
        TranslateLanguage("pt", "Portuguese", "Português", "pt-BR"),
        TranslateLanguage("ar", "Arabic", "العربية", "ar-SA"),
        TranslateLanguage("ja", "Japanese", "日本語", "ja-JP"),
        TranslateLanguage("ko", "Korean", "한국어", "ko-KR"),
        TranslateLanguage("zh-CN", "Chinese", "中文", "zh-CN"),
    )

    fun findLanguage(code: String?): TranslateLanguage {
        val clean = code?.trim().orEmpty()
        return supportedLanguages.firstOrNull { it.code.equals(clean, ignoreCase = true) }
            ?: supportedLanguages.first()
    }

    fun isTranslatedUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        return host.endsWith(".translate.goog") ||
            (host == "translate.google.com" && (uri.rawPath?.startsWith("/translate") == true))
    }

    fun detectCurrentTargetLang(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val query = runCatching { URI(rawUrl).rawQuery }.getOrNull().orEmpty()
        if (query.isBlank()) return null
        val params = parseQueryParams(query)
        return params["_x_tr_tl"] ?: params["tl"]
    }

    /**
     * Restores the original source URL from a `.translate.goog` or legacy
     * `translate.google.com/translate?u=...` URL.
     */
    fun restoreOriginalUrl(rawUrl: String): String {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return rawUrl
        val host = uri.host?.lowercase(Locale.US) ?: return rawUrl

        if (host == "translate.google.com") {
            val params = parseQueryParams(uri.rawQuery.orEmpty())
            val embedded = params["u"]
            if (!embedded.isNullOrBlank()) {
                return runCatching { URLDecoder.decode(embedded, "UTF-8") }.getOrDefault(embedded)
            }
            return rawUrl
        }

        if (!host.endsWith(".translate.goog")) return rawUrl
        val encodedHost = host.removeSuffix(".translate.goog")
        val originalHost = decodeTranslateHost(encodedHost)
        val cleanedQuery = stripTranslateParams(uri.rawQuery)
        val path = uri.rawPath.orEmpty().ifBlank { "/" }
        val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
        val querySuffix = if (cleanedQuery.isNotBlank()) "?$cleanedQuery" else ""
        return "https://$originalHost$path$querySuffix$fragment"
    }

    /**
     * Converts any HTTP/HTTPS webpage URL into Google Translate's direct
     * `.translate.goog` format. Unwraps already-translated URLs first so
     * switching languages never double-wraps.
     */
    fun buildTranslateUrl(rawUrl: String, targetLangCode: String): String {
        val cleanTarget = findLanguage(targetLangCode).code
        val baseUrl = if (isTranslatedUrl(rawUrl)) restoreOriginalUrl(rawUrl) else rawUrl.trim()
        val uri = runCatching { URI(baseUrl) }.getOrNull() ?: return legacyFallback(baseUrl, cleanTarget)
        val scheme = uri.scheme?.lowercase(Locale.US)
        val host = uri.host?.lowercase(Locale.US)
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            return baseUrl
        }
        // IP literals or non-standard ports use the legacy query proxy
        val isIpLiteral = host.all { it.isDigit() || it == '.' || it == ':' }
        if (isIpLiteral || (uri.port != -1 && uri.port != 80 && uri.port != 443)) {
            return legacyFallback(baseUrl, cleanTarget)
        }

        val proxyHost = "${encodeTranslateHost(host)}.translate.goog"
        val path = uri.rawPath.orEmpty().ifBlank { "/" }
        val existingQuery = stripTranslateParams(uri.rawQuery)
        val trParams = "_x_tr_sl=auto&_x_tr_tl=$cleanTarget&_x_tr_hl=$cleanTarget&_x_tr_pto=wapp"
        val combinedQuery = if (existingQuery.isNotBlank()) "$existingQuery&$trParams" else trParams
        val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
        return "https://$proxyHost$path?$combinedQuery$fragment"
    }

    internal fun encodeTranslateHost(host: String): String {
        // Official .translate.goog rule: existing '-' becomes '--', then '.' becomes '-'
        return host.replace("-", "--").replace(".", "-")
    }

    internal fun decodeTranslateHost(encodedHost: String): String {
        // Reverse: replace '--' with placeholder, '-' -> '.', placeholder -> '-'
        val sentinel = "\u0000"
        return encodedHost
            .replace("--", sentinel)
            .replace("-", ".")
            .replace(sentinel, "-")
    }

    private fun stripTranslateParams(rawQuery: String?): String {
        if (rawQuery.isNullOrBlank()) return ""
        return rawQuery.split("&")
            .filter { pair ->
                val key = pair.substringBefore("=")
                key.isNotBlank() && !key.startsWith("_x_tr_")
            }
            .joinToString("&")
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split("&")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
    }

    private fun legacyFallback(url: String, targetLang: String): String {
        val encoded = URLEncoder.encode(url, "UTF-8")
        return "https://translate.google.com/translate?sl=auto&tl=$targetLang&hl=$targetLang&u=$encoded"
    }
}
