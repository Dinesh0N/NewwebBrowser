#!/usr/bin/env node
'use strict';

/**
 * Universal Modern Linux AppImage Builder for Oxide Browser v2.0
 *
 * Solves the two biggest modern Linux AppImage breakage issues:
 * 1. Replaces electron-builder's legacy 2019 FUSE-2 runtime (which crashes on
 *    Ubuntu 22.04/24.04+, Debian 12+, Fedora 40+, Mint 22 due to missing libfuse2)
 *    with the official statically-linked FUSE-3 AppImage type2-runtime (musl).
 * 2. Wraps Electron in an AppArmor-aware AppRun script that automatically handles
 *    Ubuntu 24.04+ unprivileged userns restrictions (--no-sandbox fallback only
 *    when blocked by kernel/AppArmor) and Wayland/X11 auto-detection.
 */

import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const LINUX_DIR = path.resolve(__dirname, '..');
const DIST_DIR = path.join(LINUX_DIR, 'dist');
const BUILD_DIR = path.join(LINUX_DIR, 'build');
const PKG = JSON.parse(fs.readFileSync(path.join(LINUX_DIR, 'package.json'), 'utf8'));

const targetArg = (process.argv[2] || 'x64').toLowerCase();
const isArm64 = targetArg === 'arm64' || targetArg === 'aarch64';
const ebArchFlag = isArm64 ? '--arm64' : '--x64';
const appImageArch = isArm64 ? 'aarch64' : 'x86_64';
const unpackedDirName = isArm64 ? 'linux-arm64-unpacked' : 'linux-unpacked';

const RUNTIME_URL = `https://github.com/AppImage/type2-runtime/releases/download/continuous/runtime-${appImageArch}`;
const CACHE_DIR = path.join(os.homedir(), '.cache', 'oxide-appimage');
const RUNTIME_CACHE_PATH = path.join(CACHE_DIR, `type2-runtime-${appImageArch}`);
const OUTPUT_FILENAME = `Oxide-Browser-${PKG.version}-${appImageArch}.AppImage`;
const OUTPUT_PATH = path.join(DIST_DIR, OUTPUT_FILENAME);

function run(cmd, args, opts = {}) {
  console.log(`$ ${cmd} ${args.join(' ')}`);
  execFileSync(cmd, args, { stdio: 'inherit', ...opts });
}

function findExecutable(name) {
  try {
    const out = execFileSync('which', [name], { encoding: 'utf8' }).trim();
    if (out && fs.existsSync(out)) return out;
  } catch {
    // fallback below
  }
  const cacheBase = path.join(os.homedir(), '.cache', 'electron-builder');
  if (fs.existsSync(cacheBase)) {
    const stack = [cacheBase];
    while (stack.length > 0) {
      const dir = stack.pop();
      for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
          stack.push(full);
        } else if (entry.name === name && full.includes('linux-x64')) {
          return full;
        }
      }
    }
  }
  return null;
}

function ensureStaticType2Runtime() {
  fs.mkdirSync(CACHE_DIR, { recursive: true });
  if (fs.existsSync(RUNTIME_CACHE_PATH) && fs.statSync(RUNTIME_CACHE_PATH).size > 100_000) {
    console.log(`Using cached static FUSE3 type2-runtime: ${RUNTIME_CACHE_PATH}`);
    return RUNTIME_CACHE_PATH;
  }
  console.log(`Downloading static FUSE3 type2-runtime (${appImageArch})...`);
  run('curl', ['-fsSL', '--retry', '3', '-o', RUNTIME_CACHE_PATH, RUNTIME_URL]);
  fs.chmodSync(RUNTIME_CACHE_PATH, 0o755);
  return RUNTIME_CACHE_PATH;
}

function ensureMksquashfs() {
  const existing = findExecutable('mksquashfs');
  if (existing) return existing;
  // Trigger electron-builder's bundled squashfs download once if system squashfs-tools is absent
  console.log('System mksquashfs not found; checking electron-builder cache...');
  run('npx', ['electron-builder', '--linux', 'AppImage', ebArchFlag], { cwd: LINUX_DIR });
  const after = findExecutable('mksquashfs');
  if (!after) {
    throw new Error('mksquashfs not found. Install squashfs-tools (sudo apt install squashfs-tools).');
  }
  return after;
}

function buildAppRunScript() {
  return `#!/bin/sh
set -e
HERE="$(dirname "$(readlink -f "$0")")"

export PATH="$HERE:$HERE/usr/bin:$PATH"
export LD_LIBRARY_PATH="$HERE:$HERE/usr/lib:\${LD_LIBRARY_PATH:-}"
export ELECTRON_IS_DEV=0
export CHROME_DESKTOP="oxide-browser.desktop"

EXTRA_FLAGS="--ozone-platform-hint=auto"

# Automatically handle Ubuntu 24.04+ / Debian 12+ / Arch AppArmor userns sandbox restriction
NEED_NO_SANDBOX=0
if [ "$(id -u)" -eq 0 ]; then
  NEED_NO_SANDBOX=1
elif [ -r /proc/sys/kernel/apparmor_restrict_unprivileged_userns ] && [ "$(cat /proc/sys/kernel/apparmor_restrict_unprivileged_userns 2>/dev/null)" = "1" ]; then
  NEED_NO_SANDBOX=1
elif [ -r /proc/sys/kernel/unprivileged_userns_clone ] && [ "$(cat /proc/sys/kernel/unprivileged_userns_clone 2>/dev/null)" = "0" ]; then
  NEED_NO_SANDBOX=1
fi

if [ "$NEED_NO_SANDBOX" -eq 1 ]; then
  EXTRA_FLAGS="$EXTRA_FLAGS --no-sandbox"
fi

# Prefer Wayland when active, with clean X11 fallback
if [ -n "\${WAYLAND_DISPLAY:-}" ]; then
  EXTRA_FLAGS="$EXTRA_FLAGS --enable-features=UseOzonePlatform,WaylandWindowDecorations,VaapiVideoDecoder"
fi

exec "$HERE/oxide-browser-linux" $EXTRA_FLAGS "$@"
`;
}

function buildDesktopFile() {
  return `[Desktop Entry]
Type=Application
Name=Oxide Browser
GenericName=Web Browser
Comment=Fast, security-hardened Linux web browser with Oxide Shield
Exec=AppRun %U
Icon=oxide-browser
Terminal=false
Categories=Network;WebBrowser;
MimeType=text/html;text/xml;application/xhtml+xml;x-scheme-handler/http;x-scheme-handler/https;
StartupWMClass=oxide-browser-linux
StartupNotify=true
X-AppImage-Version=${PKG.version}
`;
}

function main() {
  console.log(`==> Step 1: Packaging Electron Chromium runtime (${ebArchFlag})...`);
  run('npx', ['electron-builder', '--linux', 'dir', ebArchFlag], { cwd: LINUX_DIR });

  const unpackedDir = path.join(DIST_DIR, unpackedDirName);
  if (!fs.existsSync(unpackedDir)) {
    throw new Error(`Expected unpacked Electron directory at ${unpackedDir}`);
  }

  const mksquashfs = ensureMksquashfs();
  const runtimePath = ensureStaticType2Runtime();

  console.log('==> Step 2: Assembling universal AppDir...');
  const appDir = path.join(DIST_DIR, 'Oxide.AppDir');
  fs.rmSync(appDir, { recursive: true, force: true });
  fs.cpSync(unpackedDir, appDir, { recursive: true });

  // Remove unused suid chrome-sandbox (cannot be SUID inside user-owned AppImage)
  const suidSandbox = path.join(appDir, 'chrome-sandbox');
  if (fs.existsSync(suidSandbox)) fs.rmSync(suidSandbox, { force: true });

  // Install universal AppRun wrapper
  const appRunPath = path.join(appDir, 'AppRun');
  fs.writeFileSync(appRunPath, buildAppRunScript(), { mode: 0o755 });

  // Install XDG desktop entry at AppDir root and usr/share/applications
  const desktopContent = buildDesktopFile();
  fs.writeFileSync(path.join(appDir, 'oxide-browser.desktop'), desktopContent);
  const appsDir = path.join(appDir, 'usr', 'share', 'applications');
  fs.mkdirSync(appsDir, { recursive: true });
  fs.writeFileSync(path.join(appsDir, 'oxide-browser.desktop'), desktopContent);

  // Install Oxide icons (root + .DirIcon + hicolor theme)
  const icon512 = path.join(BUILD_DIR, 'icons', '512x512.png');
  if (fs.existsSync(icon512)) {
    fs.copyFileSync(icon512, path.join(appDir, 'oxide-browser.png'));
    fs.copyFileSync(icon512, path.join(appDir, '.DirIcon'));
  }
  for (const sz of ['48', '64', '128', '256', '512']) {
    const srcIcon = path.join(BUILD_DIR, 'icons', `${sz}x${sz}.png`);
    if (fs.existsSync(srcIcon)) {
      const destDir = path.join(appDir, 'usr', 'share', 'icons', 'hicolor', `${sz}x${sz}`, 'apps');
      fs.mkdirSync(destDir, { recursive: true });
      fs.copyFileSync(srcIcon, path.join(destDir, 'oxide-browser.png'));
    }
  }

  // Install AppStream metainfo XML
  const metainfoSrc = path.join(BUILD_DIR, 'io.oxide.browser.metainfo.xml');
  if (fs.existsSync(metainfoSrc)) {
    const metainfoDir = path.join(appDir, 'usr', 'share', 'metainfo');
    fs.mkdirSync(metainfoDir, { recursive: true });
    fs.copyFileSync(metainfoSrc, path.join(metainfoDir, 'io.oxide.browser.metainfo.xml'));
  }

  // Verify main Electron binary exists inside AppDir
  const mainBinPath = path.join(appDir, PKG.name);
  if (!fs.existsSync(mainBinPath)) {
    throw new Error(`Expected Electron binary at ${mainBinPath} but it was not found!`);
  }

  // Validate desktop entry if validator is available
  const desktopValidator = findExecutable('desktop-file-validate');
  if (desktopValidator) {
    run(desktopValidator, [path.join(appDir, 'oxide-browser.desktop')]);
  }

  // Detect supported compressors: static FUSE3 type2-runtime supports ONLY zstd and zlib (gzip), NOT xz!
  let helpOutput = '';
  try {
    helpOutput = execFileSync(mksquashfs, ['-help'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
  } catch (err) {
    helpOutput = `${err.stdout || ''}\n${err.stderr || ''}`;
  }
  const hasZstd = /\bzstd\b/i.test(helpOutput);
  const compArgs = hasZstd
    ? ['-comp', 'zstd', '-Xcompression-level', '19', '-b', '1048576']
    : ['-comp', 'gzip', '-b', '1048576'];

  console.log(`==> Step 3: Compressing AppDir into SquashFS (${hasZstd ? 'zstd level 19' : 'gzip/zlib'} — compatible with static FUSE3 type2-runtime)...`);
  const squashfsPath = path.join(DIST_DIR, 'oxide.squashfs');
  fs.rmSync(squashfsPath, { force: true });
  run(mksquashfs, [
    appDir,
    squashfsPath,
    '-root-owned',
    '-noappend',
    ...compArgs,
  ]);

  console.log(`==> Step 4: Assembling static-FUSE3 Type-2 AppImage -> ${OUTPUT_FILENAME}...`);
  const runtimeBuf = fs.readFileSync(runtimePath);
  const outFd = fs.openSync(OUTPUT_PATH, 'w', 0o755);
  try {
    fs.writeSync(outFd, runtimeBuf);
    const sqFd = fs.openSync(squashfsPath, 'r');
    const chunk = Buffer.alloc(4 * 1024 * 1024);
    try {
      let bytesRead = 0;
      while ((bytesRead = fs.readSync(sqFd, chunk, 0, chunk.length, null)) > 0) {
        fs.writeSync(outFd, chunk, 0, bytesRead);
      }
    } finally {
      fs.closeSync(sqFd);
    }
  } finally {
    fs.closeSync(outFd);
  }
  fs.chmodSync(OUTPUT_PATH, 0o755);
  fs.rmSync(squashfsPath, { force: true });

  // Step 5: Self-test extraction using the embedded type2-runtime itself (proves compression + SquashFS integrity)
  if (!isArm64 && process.arch === 'x64') {
    console.log('==> Step 5: Verifying AppImage SquashFS extraction with embedded type2-runtime...');
    const verifyDir = path.join(DIST_DIR, '.verify-extract');
    fs.rmSync(verifyDir, { recursive: true, force: true });
    fs.mkdirSync(verifyDir, { recursive: true });
    try {
      run(OUTPUT_PATH, ['--appimage-extract', 'AppRun'], { cwd: verifyDir });
      run(OUTPUT_PATH, ['--appimage-extract', 'oxide-browser.desktop'], { cwd: verifyDir });
      if (!fs.existsSync(path.join(verifyDir, 'squashfs-root', 'AppRun'))) {
        throw new Error('AppImage extraction self-test failed: AppRun missing!');
      }
      console.log('==> Verified: type2-runtime extracted SquashFS cleanly!');
    } finally {
      fs.rmSync(verifyDir, { recursive: true, force: true });
    }
  }

  const sizeMb = (fs.statSync(OUTPUT_PATH).size / (1024 * 1024)).toFixed(2);
  console.log(`==> SUCCESS: Built universal zero-dependency AppImage: ${OUTPUT_PATH} (${sizeMb} MiB)`);
}

main();
