#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

ARCH="${1:-x64}"
echo "==> Building Oxide Browser v2.0 Linux AppImage ($ARCH)..."

if ! command -v node >/dev/null 2>&1 || ! command -v npm >/dev/null 2>&1; then
  echo "Error: Node.js 20+ and npm are required to build the Linux AppImage." >&2
  exit 1
fi

npm install
npm test

if [ "$ARCH" = "arm64" ]; then
  npm run build:appimage:arm64
else
  npm run build:appimage
fi

APPIMAGE_FILE="$(ls -1 dist/Oxide-Browser-*.AppImage | head -n 1)"
if [ -n "$APPIMAGE_FILE" ]; then
  chmod +x "$APPIMAGE_FILE"
  sha256sum "$APPIMAGE_FILE" > "${APPIMAGE_FILE}.sha256"
  echo "==> Built AppImage successfully: $SCRIPT_DIR/$APPIMAGE_FILE"
  echo "==> SHA-256: $(cat "${APPIMAGE_FILE}.sha256")"
fi
