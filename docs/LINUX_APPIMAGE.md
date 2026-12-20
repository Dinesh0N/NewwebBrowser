# Oxide Browser v2.0 for Linux (Universal Zero-Dependency AppImage)

Oxide Browser includes a dedicated **Linux Desktop** edition in [`linux/`](../linux/), powered by Chromium + V8 (Electron) and packaged as a **modern, universal, zero-dependency AppImage** (`Oxide-Browser-2.0.0-x86_64.AppImage`).

## Why This AppImage Works on All Modern Linux Distros Without Dependencies
- **Static FUSE 3 `type2-runtime` (musl)**: Unlike legacy `electron-builder` AppImages that crash with `libfuse.so.2: cannot open shared object file`, Oxide's AppImage embeds the statically-linked FUSE 3 `type2-runtime`. **No `libfuse2` installation required** on Ubuntu 22.04/24.04/25.04, Debian 12/13, Fedora 39–42, Arch, Manjaro, Linux Mint 22, Pop!_OS, openSUSE, or SteamOS.
- **Ubuntu 24.04+ AppArmor Sandbox Auto-Compatibility**: Oxide's `AppRun` automatically detects kernels with `apparmor_restrict_unprivileged_userns=1` or disabled user namespaces and applies the proper launch flags automatically—preventing the common Electron SUID sandbox crash on Ubuntu 24.04+.
- **Self-Contained Chromium Engine**: Bundles Chromium, V8, Skia, FFmpeg, EGL/GLESv2, and Vulkan/SwiftShader—zero system WebKitGTK or browser library mismatches.
- **Wayland & X11 Auto-Detection**: Automatically selects Wayland or X11 via `--ozone-platform-hint=auto` with VA-API hardware video decoding.

## Running on Any Modern Linux Distro
Download **`Oxide-Browser-2.0.0-x86_64.AppImage`** (from the repository's **Releases** page or `releases/`) and run:
```bash
chmod +x Oxide-Browser-2.0.0-x86_64.AppImage
./Oxide-Browser-2.0.0-x86_64.AppImage
```
*(In container/WSL environments without `/dev/fuse`, run `./Oxide-Browser-2.0.0-x86_64.AppImage --appimage-extract-and-run`.)*

## Building Locally
Requires **Node.js 20+**, **npm**, and **squashfs-tools**:
```bash
# Build universal x86_64 AppImage (static FUSE3)
./linux/build-appimage.sh

# Or build ARM64 AppImage
./linux/build-appimage.sh arm64
```
Output is written to `linux/dist/Oxide-Browser-2.0.0-x86_64.AppImage`.
