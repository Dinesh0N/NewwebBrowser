package com.example

import com.example.security.AntiPhishingAnalyzer
import com.example.security.CertificatePinningEngine
import com.example.security.HttpsEnforcer
import com.example.security.PhishingRiskLevel
import com.example.security.PinVerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserSecurityEngineTest {

    @Test
    fun `anti-phishing allows legitimate official HTTPS domains`() {
        val safeUrls = listOf(
            "https://accounts.google.com/signin",
            "https://github.com/chromium/chromium",
            "https://en.wikipedia.org/wiki/Transport_Layer_Security",
            "https://developer.android.com/privacy-and-security/security-config",
            "http://127.0.0.1:8080/health",
        )
        for (url in safeUrls) {
            val result = AntiPhishingAnalyzer.analyze(url)
            assertEquals("Expected SAFE for $url", PhishingRiskLevel.SAFE, result.riskLevel)
            assertFalse(result.shouldWarn)
        }
    }

    @Test
    fun `anti-phishing blocks dangerous schemes`() {
        val dangerous = listOf(
            "javascript:alert(document.cookie)",
            "data:text/html,<form>Login</form>",
            "file:///data/data/com.example/databases/browser.db",
        )
        for (url in dangerous) {
            val result = AntiPhishingAnalyzer.analyze(url)
            assertEquals("Expected HIGH_RISK for $url", PhishingRiskLevel.HIGH_RISK, result.riskLevel)
            assertTrue(result.shouldWarn)
        }
    }

    @Test
    fun `anti-phishing flags userinfo at-sign credential spoofing`() {
        val result = AntiPhishingAnalyzer.analyze("https://accounts.google.com@evil-phish.example/login")
        assertEquals(PhishingRiskLevel.HIGH_RISK, result.riskLevel)
        assertTrue(result.reasons.any { it.contains("'@'") })
    }

    @Test
    fun `anti-phishing detects Cyrillic mixed-script homograph attack`() {
        // Cyrillic small letter 'а' (\u0430) disguised inside Latin "paypal.com"
        val homograph = "https://p\u0430ypal.com/signin"
        val result = AntiPhishingAnalyzer.analyze(homograph)
        assertEquals(PhishingRiskLevel.HIGH_RISK, result.riskLevel)
        assertTrue(result.reasons.any { it.contains("homograph", ignoreCase = true) })
    }

    @Test
    fun `anti-phishing flags punycode IDN labels`() {
        val result = AntiPhishingAnalyzer.analyze("https://xn--80ak6aa92e.com/")
        assertEquals(PhishingRiskLevel.SUSPICIOUS, result.riskLevel)
        assertTrue(result.shouldWarn)
    }

    @Test
    fun `anti-phishing detects brand impersonation subdomain`() {
        val result = AntiPhishingAnalyzer.analyze("https://paypal.com.verify-account.xyz/login")
        assertEquals(PhishingRiskLevel.HIGH_RISK, result.riskLevel)
        assertTrue(result.reasons.any { it.contains("paypal", ignoreCase = true) })
    }

    @Test
    fun `anti-phishing flags direct IP login page`() {
        val result = AntiPhishingAnalyzer.analyze("https://198.51.100.42/account/verify")
        assertEquals(PhishingRiskLevel.HIGH_RISK, result.riskLevel)
        assertTrue(result.shouldWarn)
    }

    @Test
    fun `https enforcer upgrades http to https when enabled`() {
        val upgraded = HttpsEnforcer.enforce("http://example.com/path?a=1", httpsOnlyEnabled = true)
        assertEquals("https://example.com/path?a=1", upgraded.targetUrl)
        assertTrue(upgraded.wasUpgraded)

        val alreadySecure = HttpsEnforcer.enforce("https://example.com/path", httpsOnlyEnabled = true)
        assertEquals("https://example.com/path", alreadySecure.targetUrl)
        assertFalse(alreadySecure.wasUpgraded)

        val disabled = HttpsEnforcer.enforce("http://example.com/path", httpsOnlyEnabled = false)
        assertEquals("http://example.com/path", disabled.targetUrl)
        assertFalse(disabled.wasUpgraded)
    }

    @Test
    fun `certificate pinning engine computes deterministic SPKI pin and verifies host`() {
        val sampleSpki = "mock-public-key-bytes-for-testing".toByteArray()
        val pin = CertificatePinningEngine.computeSpkiSha256Pin(sampleSpki)
        assertTrue(pin.startsWith("sha256/"))
        assertEquals(pin, CertificatePinningEngine.computeSpkiSha256Pin(sampleSpki))

        val pinnedMap = mapOf("example.com" to setOf(pin))
        assertEquals(
            PinVerificationStatus.PIN_MATCHED,
            CertificatePinningEngine.verifyPin("example.com", pin, pinnedMap),
        )
        assertEquals(
            PinVerificationStatus.PIN_MATCHED,
            CertificatePinningEngine.verifyPin("sub.example.com", pin, pinnedMap),
        )
        assertEquals(
            PinVerificationStatus.PIN_MISMATCH,
            CertificatePinningEngine.verifyPin("example.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", pinnedMap),
        )
        assertEquals(
            PinVerificationStatus.NO_PIN_CONFIGURED,
            CertificatePinningEngine.verifyPin("other.org", pin, pinnedMap),
        )
    }
}
