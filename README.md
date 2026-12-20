# Oxide Browser v2.0 (Android + Linux AppImage)

Oxide v2.0 is a fast, security-hardened Material 3 web browser available for **Android** (Kotlin, Jetpack Compose, Room, isolated System Chromium WebView) and **Linux Desktop** (portable **AppImage**, Chromium + V8, Wayland/X11), paired with an interactive Chromium `//url` + `cxx` Rust Rewrite Workbench.

## What's New in v2.0
- **Linux Desktop Support + Portable AppImage (`linux/`)**: Full Linux desktop browser with Chromium + VA-API GPU acceleration, multi-tab strip, Private session partitions, Oxide Shield ad/tracker blocker, HTTPS-Only, Anti-Phishing, fail-closed TLS, 14-language Translate, Read Aloud TTS, Reader Mode, View Page Source (`Ctrl+U`), Save as PDF / Offline MHTML, Custom White-to-AMOLED Black tone slider, keyboard shortcuts, XDG `.desktop` + AppStream metadata, and one-command `./linux/build-appimage.sh` + GitHub Actions AppImage publishing.
- **Upgraded Page Translation (14 Languages + Show Original)**: Switched from legacy single-language framing to modern `.translate.goog` direct translation proxy (with proper hyphenated-host escaping and zero double-wrapping), searchable **14-language Translate Sheet** (`English`, `Hindi`, `Tamil`, `Telugu`, `Bengali`, `Marathi`, `Spanish`, `French`, `German`, `Portuguese`, `Arabic`, `Japanese`, `Korean`, `Chinese`), persistent preferred language, and a live **Translated Page Banner** with one-tap **Language** switch and **Original** restore.
- **Overhauled Read Aloud (On-Device TTS)**: Fixed OEM TTS thread-race stalls with main-thread dispatch and atomic utterance tokens, added **selected-text-first reading** (`window.getSelection()`), `<html lang>` auto-detection with locale fallback, sentence-safe chunking (`<= 650` chars), and an **expandable player** featuring a paragraph **Seek Slider**, **Estimated Time Remaining**, **6 Speed steps (`0.75x`–`2.0x`)**, **Speech Pitch cycle (`Low`/`Tone`/`High`)**, and quick **Voice Language chips**.
- **Rich Gesture Navigation (Android)**:
  - **Edge Swipe Back & Forward**: Swipe inward from the left or right screen edge with a Material 3 floating arrow indicator.
  - **Address Bar Gestures**: Swipe the Omnibox horizontally to switch tabs, or pull vertically to open the Tab Switcher, with haptic feedback.
  - **Swipe-to-Close Tabs** in the Tab Switcher + native **Pull-to-Refresh** at the top of pages.
- **New Power & UX Features**:
  - **Immersive Fullscreen Reading Mode** (hides top & bottom chrome with a floating **Exit Fullscreen** pill / `F11` on Linux).
  - **View Page Source (HTML Inspector)** with live line filtering, monospace text selection, Copy, and Share.
  - **Floating Scroll-to-Top Mini-FAB** on long webpages and a **Detected Videos Quick Pill** badge when streams are found.
  - **Export Bookmarks** as Markdown directly from the Bookmarks screen.

## Core Browser & Security Features
- **Material 3 Adaptive UI & Customisation**: Dynamic Material You colors plus custom Accent Themes (`Dynamic`, `Copper`, `Ocean`, `Emerald`, `Amethyst`, `Crimson`), Light/Dark/System modes, **Bottom Address Bar** one-handed mode, distinct Private browsing palette, and Navigation Rail for tablets/foldables.
- **Voice Search & Google Lens (Android)**: Zero-permission Android Voice Search in Omnibox & Home search pill, Google Lens visual search button, and **Search image with Google Lens** on image long-press.
- **Offline Pages (MHT/MHTML Web Archives)**: Save full webpages locally to read with zero internet connection.
- **Biometric Lock (Android)**: Native Android `BiometricPrompt` (fingerprint, face unlock, or device PIN/pattern) for **App Lock** and **Private Tab Lock** with automatic background re-arming.
- **All Webpage Image & Video Downloader (Android)**: Passive network media stream sniffer (`.mp4`, `.webm`, `.m3u8`, `.mp3`, `.webp`, `.jpg`, `.png`, `.gif`) combined with live DOM extraction (`<video>`, `<audio>`, `<img>`, `<picture>`, OpenGraph tags), category filters, and one-tap **Download All Images**.
- **Custom Web Page Color Slider (White `#FFFFFF` → AMOLED Black `#000000`)**: Smooth custom darkness slider, quick presets (`White`, `Soft`, `Dark`, `AMOLED Black`), and live preview while preserving photo/video colors.
- **Hardened Security Center**:
  - Strict HTTPS-Only auto-upgrade + OS-level `network_security_config.xml` on Android.
  - Google Safe Browsing integration + pre-navigation anti-phishing & homograph/punycode detector with full-screen warning interstitials.
  - Fail-closed TLS validation + live X.509 & SPKI SHA-256 certificate pinning.
  - Strict Content Security Policy (`upgrade-insecure-requests; block-all-mixed-content; object-src 'none'`).
  - Zero dangerous runtime permissions on Android (`INTERNET`, `ACCESS_NETWORK_STATE`, `USE_BIOMETRIC` normal permissions only).

## Documentation
- [Linux Desktop & AppImage Guide](docs/LINUX_APPIMAGE.md)
- [Security Architecture](docs/SECURITY_ARCHITECTURE.md)
- [Chromium-to-Rust Migration Roadmap](docs/RUST_MIGRATION_ROADMAP.md)

## Building & Testing Locally

### Android APK
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:exportFinalApk
```
The prebuilt Android APK is included directly at [`releases/oxide-browser-v2.0.apk`](releases/oxide-browser-v2.0.apk).

### Linux Desktop AppImage (`x86_64` / `arm64`, Universal Static FUSE3)
```bash
# Run Linux engine unit tests
cd linux && npm test

# Build portable Linux x86_64 AppImage (no libfuse2 required, Ubuntu 24.04+ AppArmor ready)
./linux/build-appimage.sh
```
Because the self-contained Chromium AppImage is ~79 MB (which exceeds GitHub's git API upload limit), it is automatically built and published directly to your repository's **GitHub Releases** page (`Releases` → `v2.0-latest` → `Oxide-Browser-2.0.0-x86_64.AppImage`) by `.github/workflows/build-linux-appimage.yml` on every push.

### Automated GitHub Releases (APK + AppImage)
When pushed to GitHub, the included GitHub Actions workflows automatically run all tests and publish **both** `Oxide-Browser-2.0.0-x86_64.AppImage` (static FUSE3, zero `libfuse2` dependency, Ubuntu 24.04+ AppArmor ready) and `oxide-browser-v2.0.apk` directly to your repository's **Releases** page (`v2.0-latest`).
