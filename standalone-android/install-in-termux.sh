#!/bin/sh
# Run this INSIDE the Termux app on your phone (not on a PC).
# It installs a proot Ubuntu userland on the phone, downloads the
# Linux-arm64 OpenCode CLI binary, and starts the OpenCode server
# on the phone itself (127.0.0.1:4096). Then point the Android
# APK (or any browser) at http://127.0.0.1:4096.
set -eu

PASSWORD="${OPENCODE_PASSWORD:-change-me-please}"
RELEASE_URL="https://github.com/bnbcast/opencode/releases/latest/download/cli-linux-arm64.zip"

echo "==> Installing Termux packages"
pkg update -y
pkg install -y proot-distro curl unzip

if ! proot-distro list 2>/dev/null | grep -q '^ubuntu'; then
  echo "==> Installing Ubuntu (proot) — this downloads a few hundred MB, once"
  proot-distro install ubuntu
fi

echo "==> Setting up OpenCode inside Ubuntu (proot)"
proot-distro login ubuntu -- bash -ec "
  apt-get update
  apt-get install -y curl unzip ca-certificates git
  mkdir -p \"\$HOME/opencode-bin\"
  curl -L --retry 5 -o /tmp/cli-linux-arm64.zip '$RELEASE_URL'
  unzip -o /tmp/cli-linux-arm64.zip -d \"\$HOME/opencode-bin\"
  chmod +x \"\$HOME/opencode-bin/opencode\"
  \"\$HOME/opencode-bin/opencode\" --version || true
"

echo ""
echo "Done. Start the server on the phone any time with:"
echo ""
echo "  proot-distro login ubuntu -- bash -c \"OPENCODE_PASSWORD=$PASSWORD ~/opencode-bin/opencode serve --hostname 127.0.0.1 --port 4096\""
echo ""
echo "Then open the OpenCode APK and use:"
echo "  Server URL:  http://127.0.0.1:4096"
echo "  Password:    $PASSWORD"
echo ""
echo "Keep Termux running in the background (disable battery optimization"
echo "for Termux in Android settings) or the server will be paused."
