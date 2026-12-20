# Oxide Browser v2.0 for Linux (AppImage)

Oxide Browser now ships with a dedicated **Linux Desktop** edition in [`linux/`](../linux/), powered by Chromium + V8 (Electron) and packaged as a portable, single-file **AppImage** (`Oxide-Browser-2.0.0-x86_64.AppImage`) that runs on Ubuntu, Debian, Fedora, Arch Linux, openSUSE, Linux Mint, Pop!_OS, and SteamOS without root privileges or system WebKit dependencies.

## Linux Desktop Features
- **Chromium + Hardware GPU Acceleration**: Wayland & X11 Ozone auto-detection (`--ozone-platform-hint=auto`) and VA-API video decoding.
- **Oxide Shield & Hardened Security**:
  - 90+ domain ad, tracker, and cryptominer blocker across normal and Private tabs.
  - Ephemeral in-memory Chromium session partitions for **Private Tabs** (`Ctrl+Shift+N`).
  - Strict **HTTPS-Only** automatic upgrade (sparing `localhost` and LAN addresses).
  - Pre-navigation **Anti-Phishing & Punycode/IDN Homograph Guard** with warning interstitials.
  - **Fail-Closed TLS Verification** (`certificate-error` always rejects untrusted certificates) + optional **Strict CSP**.
- **Full v2.0 Feature Parity**:
  - **14-Language Page Translate** (`.translate.goog` direct proxy) + live **Translated Page Banner** & **Show Original**.
  - **Custom Web Page Color Slider** (`White #FFFFFF` → `Pure AMOLED Black #000000`) preserving photo/video colors.
  - **Read Aloud (TTS)** floating expandable player with selected-text priority, seek slider, speed (`0.75x`–`2.0x`), pitch (`Low`/`Tone`/`High`), and voice picker.
  - **Reader Mode**, **View Page Source (HTML)** (`Ctrl+U`), **Find-in-Page** (`Ctrl+F`), **Save as PDF** (`Ctrl+P`), **Save Offline Page (MHTML)**, **Immersive Fullscreen** (`F11`), **Bookmark Markdown Export**, and native **Download Manager**.

## Running the Prebuilt AppImage (from GitHub Releases)
```bash
chmod +x Oxide-Browser-2.0.0-x86_64.AppImage
./Oxide-Browser-2.0.0-x86_64.AppImage
```
> Note: On Ubuntu 22.04+, if AppImages require FUSE 2, either install `libfuse2` (`sudo apt install libfuse2`) or run with `--appimage-extract-and-run`.

## Building the Linux AppImage Locally
Requires **Node.js 20+** and **npm**:
```bash
# Build x86_64 AppImage (runs unit tests automatically)
./linux/build-appimage.sh

# Or build ARM64 AppImage (Raspberry Pi / ARM laptops)
./linux/build-appimage.sh arm64
```
Output is created in `linux/dist/Oxide-Browser-2.0.0-x86_64.AppImage` along with its `.sha256` checksum.

## Automated GitHub Release Builds
Every push to `main`/`master` triggers [`.github/workflows/build-apk.yml`](../.github/workflows/build-apk.yml), which runs both the Android JVM test suite and the Linux `node --test` suite and publishes **both** `oxide-browser-v2.0.apk` and `Oxide-Browser-2.0.0-x86_64.AppImage` to your repository's **Releases** page (`v2.0-latest`).
