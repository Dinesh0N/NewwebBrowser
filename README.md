# Oxide Browser for Android

Oxide is a fast, security-hardened Material 3 (Material You) Android web browser built with Kotlin, Jetpack Compose, Room, and Android's isolated System Chromium WebView, paired with an interactive Chromium `//url` + `cxx` Rust Rewrite Workbench.

## Key Features
- **Material 3 Adaptive UI & Customisation**: Dynamic Material You colors plus custom Accent Themes (`Dynamic`, `Copper`, `Ocean`, `Emerald`, `Amethyst`, `Crimson`), Light/Dark/System modes, **Bottom Address Bar** one-handed mode, **Swipe Address Bar** left/right to switch tabs, distinct Private browsing palette, and Navigation Rail for tablets/foldables.
- **Pull-to-Refresh, Voice Search & Google Lens**: Native top-of-page pull-to-refresh gesture, zero-permission Android Voice Search in Omnibox & Home search pill, Google Lens visual search button, and **Search image with Google Lens** on image long-press.
- **Read Aloud (On-Device TTS)**: Built-in Android `TextToSpeech` player available on any live webpage or inside Reader Mode with play/pause, paragraph skip, speed cycling (`0.8x`–`2.0x`), and progress tracking.
- **Offline Pages (MHT Web Archives)**: Save full webpages as app-private `.mht` archives to read with zero internet connection, backed by Room storage with canonical-path isolation.
- **Biometric Lock**: Native Android `BiometricPrompt` (fingerprint, face unlock, or device PIN/pattern) for **App Lock** and **Private Tab Lock** with automatic background re-arming.
- **All Webpage Image & Video Downloader**: Passive network media stream sniffer (`.mp4`, `.webm`, `.m3u8`, `.mp3`, `.webp`, `.jpg`, `.png`, `.gif`) combined with live DOM extraction (`<video>`, `<audio>`, `<img>`, `<picture>`, OpenGraph tags), category filters, and one-tap **Download All Images**.
- **Custom Web Page Color Slider (White `#FFFFFF` → AMOLED Black `#000000`)**: Replaces CSS filter inversion with a smooth custom darkness slider, quick presets (`White`, `Soft`, `Dark`, `AMOLED Black`), and live preview while preserving photo/video colors.
- **Upgraded Download Manager**: Ask-before-downloading filename & Wi-Fi-only confirmation dialog, live progress & status polling, category filtering (`All`, `Images`, `Docs`, `Media`, `Archives`), search, manual URL download, retry, and file sharing.
- **High-Speed Power Features**: Multi-tab WebView pool, hardware GPU rendering, 90+ domain ad/tracker blocker (Oxide Shield), Turbo Lite data-saver mode, Reader Mode (with AMOLED Night paper), Save Page as PDF / Print, one-tap Translate Page, Duplicate Tab, Reopen Closed Tab, Pin to Home, Scroll to Top, and Find-in-Page.
- **Hardened Security Center**:
  - Strict HTTPS-Only auto-upgrade + OS-level `network_security_config.xml` (cleartext blocked, system-CA-only trust).
  - Google Safe Browsing integration + pre-navigation anti-phishing & homograph/punycode detector with full-screen warning interstitials.
  - Fail-closed TLS validation (`onReceivedSslError` always cancels untrusted certs) + live X.509 & SPKI SHA-256 certificate pinning.
  - Strict Content Security Policy (`upgrade-insecure-requests; block-all-mixed-content; object-src 'none'; base-uri 'self'`) and `MIXED_CONTENT_NEVER_ALLOW`.
  - Zero dangerous runtime permissions (`INTERNET`, `ACCESS_NETWORK_STATE`, and `USE_BIOMETRIC` normal permissions only).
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

The prebuilt final APK is included directly at [`releases/oxide-browser-v1.0.apk`](releases/oxide-browser-v1.0.apk) (also produced by running `./gradlew :app:exportFinalApk`).
When pushed to GitHub, the included GitHub Actions workflow automatically runs all tests and publishes `oxide-browser-v1.0.apk` to your repository's **Releases** page as well.
