#!/usr/bin/env bash
# Signs the unsigned release APK with HintReader's key (docs/RELEASE.md → Signing):
# v2 with the original key, v3 with the release key and the lineage that hands the app over
# to it (key rotation, effective on Android 9+). Prints the path of the signed APK.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
KEYS="$HOME/.hintreader"
PROPS="$KEYS/release.properties"
[[ -f "$PROPS" ]] || { echo "No release signing config in ~/.hintreader" >&2; exit 1; }
prop() { grep "^$1=" "$PROPS" | cut -d= -f2-; }

APKSIGNER="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)apksigner"
IN="$ROOT/app/build/outputs/apk/release/app-release-unsigned.apk"
VERSION="$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' "$ROOT/app/build.gradle.kts")"
OUT="$ROOT/app/build/outputs/apk/release/HintReader-$VERSION.apk"
[[ -f "$IN" ]] || { echo "No unsigned release APK: run ./gradlew :app:assembleRelease" >&2; exit 1; }

# Passwords go through the environment, not the command line.
export ORIG_PASS="$(prop originalStorePassword)" ORIG_KEY_PASS="$(prop originalKeyPassword)"
export NEW_PASS="$(prop storePassword)" NEW_KEY_PASS="$(prop keyPassword)"
"$APKSIGNER" sign --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --ks "$KEYS/$(prop originalStoreFile)" --ks-key-alias "$(prop originalKeyAlias)" \
  --ks-pass env:ORIG_PASS --key-pass env:ORIG_KEY_PASS \
  --next-signer \
  --ks "$KEYS/$(prop storeFile)" --ks-key-alias "$(prop keyAlias)" \
  --ks-pass env:NEW_PASS --key-pass env:NEW_KEY_PASS \
  --lineage "$KEYS/$(prop lineageFile)" --rotation-min-sdk-version 28 \
  --out "$OUT" "$IN"
rm -f "$OUT.idsig"
echo "$OUT"
