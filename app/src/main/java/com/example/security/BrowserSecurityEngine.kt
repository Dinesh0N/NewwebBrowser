package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.http.SslCertificate
import android.net.http.SslError
import android.os.Build
import android.webkit.WebViewClient
import java.net.URI
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale

enum class PhishingRiskLevel {
    SAFE,
    SUSPICIOUS,
    HIGH_RISK,
}

data class PhishingAssessment(
    val url: String,
    val host: String,
    val riskLevel: PhishingRiskLevel,
    val reasons: List<String>,
) {
    val shouldWarn: Boolean get() = riskLevel != PhishingRiskLevel.SAFE
}

enum class PinVerificationStatus {
    NO_PIN_CONFIGURED,
    PIN_MATCHED,
    PIN_MISMATCH,
}

data class TlsCertificateInfo(
    val host: String,
    val subject: String,
    val issuer: String,
    val validNotBefore: String,
    val validNotAfter: String,
    val spkiSha256Pin: String,
    val pinStatus: PinVerificationStatus,
)

sealed interface SecurityWarningState {
    val tabId: String
    val url: String

    data class PhishingWarning(
        override val tabId: String,
        override val url: String,
        val host: String,
        val riskLevel: PhishingRiskLevel,
        val reasons: List<String>,
    ) : SecurityWarningState

    data class SafeBrowsingWarning(
        override val tabId: String,
        override val url: String,
        val threatTypeLabel: String,
    ) : SecurityWarningState

    data class TlsErrorWarning(
        override val tabId: String,
        override val url: String,
        val primaryErrorLabel: String,
        val issuer: String,
    ) : SecurityWarningState

    data class PinMismatchWarning(
        override val tabId: String,
        override val url: String,
        val host: String,
        val observedPin: String,
        val expectedPins: Set<String>,
    ) : SecurityWarningState
}

data class HttpsUpgradeResult(
    val targetUrl: String,
    val wasUpgraded: Boolean,
)

data class PermissionAuditEntry(
    val name: String,
    val shortName: String,
    val protectionLabel: String,
    val isDangerous: Boolean,
    val isGranted: Boolean,
)

data class RuntimeSecuritySnapshot(
    val androidApiLevel: Int,
    val isolatedRendererSupported: Boolean,
    val safeBrowsingApiSupported: Boolean,
    val cleartextBlockedByManifest: Boolean,
    val backupDisabledByManifest: Boolean,
    val permissions: List<PermissionAuditEntry>,
    val dangerousPermissionCount: Int,
)

/**
 * Pure-Kotlin URL & anti-phishing heuristic analyzer that executes prior to WebView navigation.
 * Detects homograph/confusable scripts, punycode lookalikes, credential userinfo spoofing,
 * brand-impersonation subdomains, suspicious IP login URLs, and unsafe navigation schemes.
 */
object AntiPhishingAnalyzer {

    private val protectedBrands = mapOf(
        "google" to setOf("google.com", "google.co.uk", "googleapis.com", "googleusercontent.com", "accounts.google.com", "youtube.com"),
        "paypal" to setOf("paypal.com", "paypalobjects.com"),
        "apple" to setOf("apple.com", "icloud.com"),
        "microsoft" to setOf("microsoft.com", "live.com", "outlook.com", "office.com", "azure.com"),
        "amazon" to setOf("amazon.com", "amazon.co.uk", "amazonaws.com"),
        "github" to setOf("github.com", "githubusercontent.com", "github.io"),
        "chase" to setOf("chase.com"),
        "bankofamerica" to setOf("bankofamerica.com"),
        "coinbase" to setOf("coinbase.com"),
        "binance" to setOf("binance.com"),
        "netflix" to setOf("netflix.com"),
        "facebook" to setOf("facebook.com", "fb.com"),
        "instagram" to setOf("instagram.com"),
    )

    private val authKeywords = setOf(
        "login", "signin", "sign-in", "verify", "verification", "account",
        "secure", "security", "update", "wallet", "billing", "confirm",
        "password", "recover", "unlock", "banking", "webscr",
    )

    private val highAbuseTlds = setOf("tk", "ml", "ga", "cf", "gq", "zip", "mov", "top", "xyz", "click")

    private val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun analyze(rawUrl: String): PhishingAssessment {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return PhishingAssessment(trimmed, "", PhishingRiskLevel.SAFE, emptyList())
        }

        val lower = trimmed.lowercase(Locale.US)
        val reasons = mutableListOf<String>()
        var risk = PhishingRiskLevel.SAFE

        fun escalate(level: PhishingRiskLevel, reason: String) {
            reasons.add(reason)
            if (level.ordinal > risk.ordinal) risk = level
        }

        // 1. Block dangerous top-level schemes
        when {
            lower.startsWith("javascript:") -> {
                escalate(PhishingRiskLevel.HIGH_RISK, "JavaScript URL scheme blocked from top-level navigation.")
                return PhishingAssessment(trimmed, "", risk, reasons)
            }
            lower.startsWith("data:") -> {
                escalate(PhishingRiskLevel.HIGH_RISK, "Inline data: URI can spoof trusted login pages.")
                return PhishingAssessment(trimmed, "", risk, reasons)
            }
            lower.startsWith("file:") -> {
                escalate(PhishingRiskLevel.HIGH_RISK, "Direct local file:// access is disabled for WebView isolation.")
                return PhishingAssessment(trimmed, "", risk, reasons)
            }
            lower.startsWith("vbscript:") -> {
                escalate(PhishingRiskLevel.HIGH_RISK, "Unsupported scripting scheme blocked.")
                return PhishingAssessment(trimmed, "", risk, reasons)
            }
        }

        // Parse authority & host safely without crashing on non-ASCII or malformed input
        val afterScheme = trimmed.substringAfter("://", missingDelimiterValue = trimmed)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val pathAndQuery = afterScheme.substringAfter('/', missingDelimiterValue = "").lowercase(Locale.US)

        // 2. Credential / userinfo spoofing (e.g., https://google.com@evil.com)
        if (authority.contains('@')) {
            escalate(
                PhishingRiskLevel.HIGH_RISK,
                "Deceptive '@' authority detected (commonly used to disguise the real destination host).",
            )
        }

        val hostWithPort = authority.substringAfterLast('@')
        val host = extractCleanHost(hostWithPort)
        val lowerHost = host.lowercase(Locale.US)

        if (lowerHost.isBlank()) {
            return PhishingAssessment(trimmed, "", risk, reasons)
        }

        // 3. Confusable non-ASCII / mixed-script homograph detection (e.g., Cyrillic 'а' vs Latin 'a')
        val hasLatin = host.any { ch -> ch in 'a'..'z' || ch in 'A'..'Z' }
        val hasCyrillic = host.any { ch -> ch in '\u0400'..'\u04FF' }
        val hasGreek = host.any { ch -> ch in '\u0370'..'\u03FF' }
        val hasNonAscii = host.any { ch -> ch.code > 127 }
        if ((hasLatin && (hasCyrillic || hasGreek)) || (hasCyrillic && hasGreek)) {
            escalate(
                PhishingRiskLevel.HIGH_RISK,
                "Mixed-script homograph domain detected (characters look like another alphabet).",
            )
        } else if (hasNonAscii) {
            escalate(
                PhishingRiskLevel.SUSPICIOUS,
                "Internationalized non-ASCII domain name — verify the spelling carefully.",
            )
        }

        // 4. Punycode IDN label detection
        val labels = lowerHost.split('.').filter { it.isNotBlank() }
        val hasPunycode = labels.any { it.startsWith("xn--") }
        if (hasPunycode) {
            escalate(
                PhishingRiskLevel.SUSPICIOUS,
                "Punycode (xn--) internationalized domain detected; confirm domain authenticity.",
            )
        }

        // 5. Raw IP address host check
        val isLoopback = lowerHost == "localhost" || lowerHost == "127.0.0.1" || lowerHost == "::1"
        val isIpLiteral = ipv4Regex.matches(lowerHost) || (lowerHost.contains(':') && !lowerHost.contains('.'))
        if (isIpLiteral && !isLoopback) {
            val hasAuthPath = authKeywords.any { kw -> pathAndQuery.contains(kw) }
            if (hasAuthPath) {
                escalate(
                    PhishingRiskLevel.HIGH_RISK,
                    "Direct IP address requesting sign-in or account verification.",
                )
            } else {
                escalate(
                    PhishingRiskLevel.SUSPICIOUS,
                    "Direct numeric IP address without a verified domain name.",
                )
            }
        }

        // 6. Brand impersonation in subdomains or hyphenated lookalike hosts
        val registrableDomain = extractRegistrableDomain(labels)
        val hasAuthKeywordInUrl = authKeywords.any { kw ->
            lowerHost.contains(kw) || pathAndQuery.contains(kw)
        }
        for ((brand, officialDomains) in protectedBrands) {
            val isOfficial = officialDomains.any { official ->
                lowerHost == official || lowerHost.endsWith(".$official")
            }
            if (!isOfficial && lowerHost.contains(brand)) {
                val level = if (hasAuthKeywordInUrl || labels.size >= 3 || hasPunycode) {
                    PhishingRiskLevel.HIGH_RISK
                } else {
                    PhishingRiskLevel.SUSPICIOUS
                }
                escalate(
                    level,
                    "Domain mentions \"$brand\" but is hosted on \"$registrableDomain\", not an official $brand domain.",
                )
                break
            }
        }

        // 7. High-abuse TLD combined with credential keywords
        val tld = labels.lastOrNull().orEmpty()
        if (tld in highAbuseTlds && hasAuthKeywordInUrl) {
            escalate(
                PhishingRiskLevel.HIGH_RISK,
                "Suspicious top-level domain (.$tld) combined with account or login terms.",
            )
        }

        // 8. Excessive subdomain depth obfuscating the true root domain
        if (labels.size >= 5 && hasAuthKeywordInUrl) {
            escalate(
                PhishingRiskLevel.SUSPICIOUS,
                "Unusually deep subdomain structure (${labels.size} labels) often used to hide the true domain.",
            )
        }

        return PhishingAssessment(
            url = trimmed,
            host = lowerHost,
            riskLevel = risk,
            reasons = reasons.distinct(),
        )
    }

    private fun extractCleanHost(hostWithPort: String): String {
        if (hostWithPort.startsWith("[")) {
            return hostWithPort.substringAfter("[").substringBefore("]")
        }
        return hostWithPort.substringBefore(":")
    }

    private fun extractRegistrableDomain(labels: List<String>): String {
        if (labels.size <= 2) return labels.joinToString(".")
        return labels.takeLast(2).joinToString(".")
    }
}

/**
 * Enforces strict HTTPS-Only upgrades before navigation.
 */
object HttpsEnforcer {
    fun enforce(url: String, httpsOnlyEnabled: Boolean): HttpsUpgradeResult {
        val trimmed = url.trim()
        if (!httpsOnlyEnabled) return HttpsUpgradeResult(trimmed, wasUpgraded = false)
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            HttpsUpgradeResult(
                targetUrl = "https://" + trimmed.substring(7),
                wasUpgraded = true,
            )
        } else {
            HttpsUpgradeResult(trimmed, wasUpgraded = false)
        }
    }
}

/**
 * Computes real RFC 7469 SPKI SHA-256 certificate pins from X.509 public keys and validates
 * active TLS connections against user-configured host pins.
 */
object CertificatePinningEngine {

    private const val BASE64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun computeSpkiSha256Pin(encodedPublicKey: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(encodedPublicKey)
        return "sha256/${encodeBase64(digest)}"
    }

    fun verifyPin(
        host: String,
        observedPin: String,
        pinnedHosts: Map<String, Set<String>>,
    ): PinVerificationStatus {
        val normalizedHost = host.lowercase(Locale.US).trim()
        val expected = pinnedHosts[normalizedHost]
            ?: pinnedHosts.entries.firstOrNull { (pinnedDomain, _) ->
                normalizedHost.endsWith(".$pinnedDomain")
            }?.value
        if (expected.isNullOrEmpty()) return PinVerificationStatus.NO_PIN_CONFIGURED
        return if (observedPin in expected) {
            PinVerificationStatus.PIN_MATCHED
        } else {
            PinVerificationStatus.PIN_MISMATCH
        }
    }

    fun inspectSslCertificate(
        url: String,
        certificate: SslCertificate?,
        pinnedHosts: Map<String, Set<String>>,
    ): TlsCertificateInfo? {
        if (certificate == null) return null
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
            .lowercase(Locale.US)
        val x509: X509Certificate? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            certificate.x509Certificate
        } else {
            null
        }
        val pin = x509?.publicKey?.encoded?.let { computeSpkiSha256Pin(it) }
            ?: "SHA-256 unavailable (< API 29)"
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val subject = certificate.issuedTo?.cName?.ifBlank { certificate.issuedTo?.dName } ?: host
        val issuer = certificate.issuedBy?.oName?.ifBlank { certificate.issuedBy?.cName } ?: "Verified System CA"
        val notBefore = x509?.notBefore?.let { formatter.format(it) } ?: "Valid"
        val notAfter = x509?.notAfter?.let { formatter.format(it) } ?: "Valid"
        val status = if (pin.startsWith("sha256/")) {
            verifyPin(host, pin, pinnedHosts)
        } else {
            PinVerificationStatus.NO_PIN_CONFIGURED
        }
        return TlsCertificateInfo(
            host = host,
            subject = subject,
            issuer = issuer,
            validNotBefore = notBefore,
            validNotAfter = notAfter,
            spkiSha256Pin = pin,
            pinStatus = status,
        )
    }

    fun describeSslError(primaryError: Int): String = when (primaryError) {
        SslError.SSL_EXPIRED -> "The server's TLS certificate has expired."
        SslError.SSL_IDMISMATCH -> "The TLS certificate hostname does not match this website."
        SslError.SSL_UNTRUSTED -> "The certificate authority is not trusted by Android."
        SslError.SSL_NOTYETVALID -> "The server's TLS certificate is not valid yet."
        SslError.SSL_DATE_INVALID -> "The certificate validity dates are invalid."
        else -> "Invalid or untrusted TLS certificate."
    }

    fun describeSafeBrowsingThreat(threatType: Int): String = when (threatType) {
        WebViewClient.SAFE_BROWSING_THREAT_PHISHING -> "Deceptive site / Phishing"
        WebViewClient.SAFE_BROWSING_THREAT_MALWARE -> "Malware distribution"
        WebViewClient.SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE -> "Unwanted software"
        WebViewClient.SAFE_BROWSING_THREAT_BILLING -> "Deceptive billing trap"
        else -> "Google Safe Browsing threat"
    }

    /** RFC 4648 Base64 encoder compatible with minSdk 24 and pure JVM tests. */
    internal fun encodeBase64(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
            out.append(BASE64_ALPHABET[(b0 ushr 2) and 0x3F])
            out.append(BASE64_ALPHABET[((b0 shl 4) or (b1 ushr 4)) and 0x3F])
            out.append(if (i + 1 < data.size) BASE64_ALPHABET[((b1 shl 2) or (b2 ushr 6)) and 0x3F] else '=')
            out.append(if (i + 2 < data.size) BASE64_ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}

/**
 * Generates an idempotent meta Content Security Policy injection script to enforce
 * HTTPS subresource upgrades, block mixed content, and restrict plugins/base-uri.
 */
object CspHardener {
    const val POLICY_DIRECTIVE =
        "upgrade-insecure-requests; block-all-mixed-content; object-src 'none'; base-uri 'self'"

    const val INJECT_CSP_JS = """
(function() {
  try {
    var id = '__oxide_csp_meta__';
    if (!document.getElementById(id) && document.head) {
      var meta = document.createElement('meta');
      meta.id = id;
      meta.httpEquiv = 'Content-Security-Policy';
      meta.content = "upgrade-insecure-requests; block-all-mixed-content; object-src 'none'; base-uri 'self'";
      document.head.insertBefore(meta, document.head.firstChild);
    }
  } catch (e) {}
})();
"""
}

/**
 * Audits actual runtime Android package security posture, declared permissions,
 * WebView multiprocess isolation capabilities, and manifest hardening flags.
 */
object RuntimeSecurityAuditor {

    fun captureSnapshot(context: Context): RuntimeSecuritySnapshot {
        val pm = context.packageManager
        val appInfo = context.applicationInfo
        val backupDisabled = (appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0
        val cleartextBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            (appInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC) == 0
        } else {
            true
        }

        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull()

        val requested = pkgInfo?.requestedPermissions?.toList().orEmpty()
        val entries = requested.map { permName ->
            val info = runCatching { pm.getPermissionInfo(permName, 0) }.getOrNull()
            val baseProtection = if (info != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.protection
                } else {
                    @Suppress("DEPRECATION")
                    info.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
                }
            } else {
                PermissionInfo.PROTECTION_NORMAL
            }
            val isDangerous = baseProtection == PermissionInfo.PROTECTION_DANGEROUS
            val granted = pm.checkPermission(permName, context.packageName) == PackageManager.PERMISSION_GRANTED
            PermissionAuditEntry(
                name = permName,
                shortName = permName.substringAfterLast('.'),
                protectionLabel = if (isDangerous) "Runtime (Dangerous)" else "Install-time (Normal)",
                isDangerous = isDangerous,
                isGranted = granted,
            )
        }

        return RuntimeSecuritySnapshot(
            androidApiLevel = Build.VERSION.SDK_INT,
            isolatedRendererSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
            safeBrowsingApiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1,
            cleartextBlockedByManifest = cleartextBlocked,
            backupDisabledByManifest = backupDisabled,
            permissions = entries,
            dangerousPermissionCount = entries.count { it.isDangerous },
        )
    }
}
