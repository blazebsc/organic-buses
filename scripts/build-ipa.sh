#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
IOS_DIR="$ROOT/app/iosApp"
DERIVED="${DERIVED_DATA:-$ROOT/build/ios-device}"
OUT_DIR="$ROOT/dist"

cd "$IOS_DIR"
if command -v xcodegen >/dev/null 2>&1; then
  XGEN=(xcodegen)
elif [ -x "$HOME/.local/share/omarchy-apple-dev/xcodegen/xcodegen-2.49.0/xcodegen" ]; then
  XGEN=("$HOME/.local/share/omarchy-apple-dev/xcodegen/xcodegen-2.49.0/xcodegen")
else
  echo "xcodegen is required" >&2
  exit 1
fi
"${XGEN[@]}" generate --spec project.yml

if command -v xcodebuild >/dev/null 2>&1; then
  XBUILD=(xcodebuild)
elif command -v x86sim >/dev/null 2>&1; then
  XBUILD=(x86sim tool xcodebuild)
elif [ -x "$HOME/AppImages/x86sim.appimage" ]; then
  XBUILD=("$HOME/AppImages/x86sim.appimage" tool xcodebuild)
else
  echo "xcodebuild (macOS) or x86sim tool xcodebuild (Linux) is required" >&2
  exit 1
fi

"${XBUILD[@]}" \
  -project OrganicBuses.xcodeproj \
  -scheme OrganicBuses \
  -configuration Release \
  -sdk iphoneos \
  -destination "generic/platform=iOS" \
  -derivedDataPath "$DERIVED" \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  DEVELOPMENT_TEAM="" \
  build

APP="$DERIVED/Build/Products/Release-iphoneos/OrganicBuses.app"
if [ ! -d "$APP" ]; then
  echo "Built app not found at $APP" >&2
  exit 1
fi

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/Payload" "$OUT_DIR"
cp -R "$APP" "$STAGE/Payload/OrganicBuses.app"
(
  cd "$STAGE"
  zip -qry "$OUT_DIR/OrganicBuses-unsigned.ipa" Payload
)
echo "Unsigned IPA: $OUT_DIR/OrganicBuses-unsigned.ipa"
