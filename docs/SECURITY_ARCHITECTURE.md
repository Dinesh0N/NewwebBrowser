# Oxide Android Browser — Security Architecture

This document defines the multi-layered security architecture implemented in **Oxide** (`com.aistudio.oxidebrowser.krmvtq`).

## 1. Process Sandboxing & Site Isolation
- **Android OS Sandbox**: Oxide runs under a unique Linux UID with SELinux confinement and `android:allowBackup="false"` so browsing databases, bookmarks, and preferences cannot be extracted via ADB or cloud backups.
- **Out-of-Process Isolated Renderer**: On Android 8.0+ (API 26+), Chromium System WebView executes web content inside a separate, unprivileged isolated renderer process (`setRendererPriorityPolicy`).
- **Crash Containment**: `WebViewClient.onRenderProcessGone(...)` intercepts isolated renderer crashes or OS memory evictions, safely destroys the affected WebView instance, and prevents browser-process crashes.
- **Origin & Storage Isolation**: Private tabs disable DOM storage, disable caching (`LOAD_NO_CACHE`), reject third-party cookies, and purge cache/history/form data on tab destruction.

## 2. WebView Hardening
Configured in `app/src/main/java/com/example/browser/WebViewHost.kt`:
- `allowFileAccess = false`
- `allowContentAccess = false`
- `allowFileAccessFromFileURLs = false`
- `allowUniversalAccessFromFileURLs = false`
- `saveFormData = false`
- `mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW`
- `javaScriptCanOpenWindowsAutomatically = false` (popups require explicit user gesture)
- `CookieManager.setAcceptThirdPartyCookies(view, false)` enforced by default
- Top-level navigation to `javascript:`, `data:`, `file:`, `vbscript:`, and `content:` schemes is blocked in `shouldOverrideUrlLoading`.

## 3. Strict HTTPS Enforcement & Network Security Config
- **OS-Level Transport Lock** (`app/src/main/res/xml/network_security_config.xml` & `AndroidManifest.xml`):
  - `android:usesCleartextTraffic="false"`
  - `<base-config cleartextTrafficPermitted="false">`
  - `<certificates src="system" />` — blocks rogue user-installed MITM Certificate Authorities.
- **HTTPS-Only Auto-Upgrade** (`HttpsEnforcer`): Upgrades `http://` navigations and clicked links to `https://` automatically before WebView loads them.

## 4. Content Security Policy (CSP)
- **Mixed Content Block**: `WebSettings.MIXED_CONTENT_NEVER_ALLOW` prevents HTTPS documents from loading HTTP scripts, frames, or assets.
- **Strict CSP Hardening** (`CspHardener`): Injects an idempotent meta CSP directive (`upgrade-insecure-requests; block-all-mixed-content; object-src 'none'; base-uri 'self'`) when Strict CSP mode is enabled.

## 5. Google Safe Browsing API
- Declared via `<meta-data android:name="android.webkit.WebView.EnableSafeBrowsing" android:value="true" />` and `<meta-data android:name="android.webkit.WebView.MetricsOptOut" android:value="true" />`.
- Initialized at launch via `WebView.startSafeBrowsing(context)` (API 27+) and enabled on every WebView (`settings.safeBrowsingEnabled = true`).
- `onSafeBrowsingHit(...)` invokes `callback.backToSafety(true)` and surfaces a Material 3 warning interstitial detailing the threat category (phishing, malware, unwanted software, or deceptive billing).

## 6. Fail-Closed TLS & SPKI Certificate Pinning
- **Fail-Closed Validation**: `WebViewClient.onReceivedSslError(...)` unconditionally calls `handler.cancel()` and displays an explicit warning interstitial — untrusted or expired certificates are never silently accepted.
- **SPKI SHA-256 Pinning** (`CertificatePinningEngine`): Inspects live `X509Certificate` chains (API 29+), computes RFC 7469 `sha256/<base64>` SPKI fingerprints, and allows users to pin any host from the **Security Center**. Subsequent connections verify the active key against saved pins and halt loading on mismatch.

## 7. Anti-Phishing & Homograph Protection
`AntiPhishingAnalyzer` scans every main-frame navigation prior to loading for:
- Mixed-script Cyrillic/Greek + Latin homograph spoofing
- Punycode (`xn--`) IDN lookalikes
- Deceptive `@` userinfo authority spoofing (`https://brand.com@evil.example`)
- Brand-impersonation subdomains and high-abuse TLDs with credential keywords
- Direct numeric IP login/verification pages
- Unsafe navigation schemes (`javascript:`, `data:`, `file:`)

## 8. Minimal Permissions & Dependency Hygiene
- **Zero Dangerous Permissions**: Only `INTERNET` and `ACCESS_NETWORK_STATE` (install-time normal permissions) are declared. File uploads use Android's zero-permission Storage Access Framework (`OpenMultipleDocuments`), and downloads use `DownloadManager`.
- **Default-Deny Web Hardware APIs**: `WebChromeClient.onPermissionRequest(...)` calls `request.deny()` and `onGeolocationPermissionsShowPrompt(...)` denies geolocation by default.
- **Dependency Hygiene**: Unused libraries remain disabled in `app/build.gradle.kts`, and the rendering engine tracks Google Play–updated System Chromium WebView (displayed live in Settings & Security Center).
