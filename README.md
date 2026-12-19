# Oxide Browser for Android

Oxide is a fast, security-hardened Material 3 (Material You) Android web browser built with Kotlin, Jetpack Compose, Room, and Android's isolated System Chromium WebView, paired with an interactive Chromium `//url` + `cxx` Rust Rewrite Workbench.

## Key Features
- **Material 3 Adaptive UI**: Dynamic Material You color support, Light/Dark/System themes, distinct deep-violet Private browsing mode, bottom bar for phones, and Navigation Rail for tablets/foldables.
- **High-Speed Browsing**: Multi-tab WebView pool, hardware GPU rendering, high-priority isolated renderer, 90+ domain ad/tracker/cryptominer blocker (Oxide Shield), Turbo Lite data-saver mode, Force Dark Web, Reader Mode, Find-in-Page, and live load-speed telemetry.
- **Hardened Security Center**:
  - Strict HTTPS-Only auto-upgrade + OS-level `network_security_config.xml` (cleartext blocked, system-CA-only trust).
  - Google Safe Browsing integration + pre-navigation anti-phishing & homograph/punycode detector with full-screen warning interstitials.
  - Fail-closed TLS validation (`onReceivedSslError` always cancels untrusted certs) + live X.509 & SPKI SHA-256 certificate pinning.
  - Strict Content Security Policy (`upgrade-insecure-requests; block-all-mixed-content; object-src 'none'; base-uri 'self'`) and `MIXED_CONTENT_NEVER_ALLOW`.
  - Minimal permissions (`INTERNET` and `ACCESS_NETWORK_STATE` only — zero dangerous runtime permissions).
- **Interactive Rust Rewrite Workbench**: Phase 1 Chromium `//url` parser/canonicalizer live inspector, 16-case parity suite, and `cxx` FFI migration blueprints.

## Documentation
- [Security Architecture](docs/SECURITY_ARCHITECTURE.md)
- [Chromium-to-Rust Migration Roadmap](docs/RUST_MIGRATION_ROADMAP.md)

## Building & Testing Locally

```bash
# Run unit tests (URL canonicalizer parity + security engine tests)
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

The generated APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
When pushed to GitHub, the included GitHub Actions workflow automatically runs all tests and publishes `oxide-browser-v1.0.apk` directly to your repository's **Releases** page (and as a workflow artifact). You can also generate an APK/AAB directly from the AI Studio settings menu.
