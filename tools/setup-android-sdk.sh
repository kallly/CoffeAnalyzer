#!/usr/bin/env bash
# Installe le SDK Android minimal. Idempotent. Dossier : $ANDROID_HOME ou /opt/android-sdk.
set -euo pipefail
SDK="${ANDROID_HOME:-/opt/android-sdk}"
TOOLS_ZIP=commandlinetools-linux-17093898_latest.zip
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  tmp=$(mktemp -d)
  curl -fsSL "https://dl.google.com/android/repository/$TOOLS_ZIP" -o "$tmp/t.zip"
  unzip -q "$tmp/t.zip" -d "$tmp"
  mkdir -p "$SDK/cmdline-tools"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$tmp"
fi
M="$SDK/cmdline-tools/latest/bin/sdkmanager"
[ -x "$M" ] || M="$SDK/cmdline-tools/latest/bin/sdkmanager.sh"
yes | "$M" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
"$M" --sdk_root="$SDK" "platforms;android-37.2" "build-tools;37.0.0" "platform-tools" >/dev/null
echo "sdk.dir=$SDK" > "$(dirname "$0")/../android/local.properties"
echo "SDK prêt : $SDK"
