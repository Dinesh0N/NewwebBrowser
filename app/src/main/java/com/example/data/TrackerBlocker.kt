package com.example.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object TrackerBlocker {
    private val blockedHosts = hashSetOf(
        // Major Ad Networks & Exchanges
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "stats.g.doubleclick.net",
        "amazon-adsystem.com",
        "aax.amazon-adsystem.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "pubmatic.com",
        "rubiconproject.com",
        "adnxs.com",
        "openx.net",
        "casalemedia.com",
        "advertising.com",
        "adroll.com",
        "adform.net",
        "media.net",
        "zedo.com",
        "serving-sys.com",
        "smartadserver.com",
        "indexww.com",
        "lijit.com",
        "sharethrough.com",
        "triplelift.com",
        "33across.com",
        "bidswitch.net",
        "yieldmo.com",
        "teads.tv",
        "mgid.com",
        "revcontent.com",
        "propellerads.com",
        "popads.net",
        "popcash.net",
        // Mobile Ad SDKs
        "unityads.unity3d.com",
        "chartboost.com",
        "applovin.com",
        "mopub.com",
        "vungle.com",
        "inmobi.com",
        "ironsrc.com",
        // Analytics, Beacons & Session Replay
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "analytics.google.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "ads.linkedin.com",
        "px.ads.linkedin.com",
        "analytics.tiktok.com",
        "ads-api.twitter.com",
        "static.ads-twitter.com",
        "analytics.twitter.com",
        "bat.bing.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "static.hotjar.com",
        "fullstory.com",
        "mouseflow.com",
        "crazyegg.com",
        "clarity.ms",
        "mixpanel.com",
        "segment.io",
        "cdn.segment.com",
        "amplitude.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "newrelic.com",
        "bam.nr-data.net",
        "sentry-cdn.com",
        "omtrdc.net",
        "demdex.net",
        "bluekai.com",
        "krxd.net",
        "exelator.com",
        "rlcdn.com",
        "tapad.com",
        "addthis.com",
        "sharethis.com",
        // Cryptominers
        "coinhive.com",
        "coin-hive.com",
        "cryptoloot.pro",
        "minero.cc",
    )

    fun shouldBlock(requestUrl: String?): Boolean {
        if (requestUrl.isNullOrBlank()) return false
        val host = runCatching { Uri.parse(requestUrl).host?.lowercase(Locale.US) }.getOrNull()
            ?: return false
        if (host.isEmpty()) return false
        var candidate = host
        while (candidate.contains('.')) {
            if (blockedHosts.contains(candidate)) return true
            val dotIndex = candidate.indexOf('.')
            if (dotIndex == -1 || dotIndex + 1 >= candidate.length) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            200,
            "Blocked by Oxide Shield",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0)),
        )
    }
}

object UrlUtils {
    fun resolveInputToUrl(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        if (lower.startsWith("localhost") || lower.startsWith("127.0.0.1")) {
            return "http://$trimmed"
        }
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            !trimmed.startsWith('.') &&
            !trimmed.endsWith('.')
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
            "${searchEngine.queryPrefix}$encoded"
        }
    }

    fun extractDomain(url: String): String {
        if (url.isBlank()) return ""
        return runCatching {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.")
        }.getOrDefault("")
    }

    fun isSecureUrl(url: String): Boolean {
        return url.startsWith("https://", ignoreCase = true)
    }

    fun displayAddress(url: String): String {
        if (url.isBlank()) return ""
        val domain = extractDomain(url)
        return domain.ifBlank { url }
    }
}
