#!/usr/bin/env bash
set -euo pipefail

# Generates a verified update.json manifest for GitHub Pages from a built APK.
# Fails closed if package name, versionCode, APK URL, or signing certificate fails verification.
#
# Usage:
#   scripts/generate_update_manifest.sh \
#     --apk path/to/MOMENTA.apk \
#     --url https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1/MOMENTA-v1.1.apk \
#     --out update.json \
#     [--expected-package com.aistudio.momenta.lvngmt] \
#     [--expected-cert-sha256 <hex_csv>] \
#     [--notes "..."] [--notes-ar "..."] [--notes-ar-eg "..."]

APK_PATH=""
APK_URL=""
OUT_PATH="update.json"
EXPECTED_PACKAGE="com.aistudio.momenta.lvngmt"
EXPECTED_CERTS="${EXPECTED_SIGNING_CERT_SHA256:-}"
NOTES_EN="Bug fixes and performance improvements."
NOTES_AR="إصلاحات وتحسينات في الأداء."
NOTES_AR_EG="تصليحات وتحسينات في الأداء."

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk) APK_PATH="$2"; shift 2 ;;
    --url) APK_URL="$2"; shift 2 ;;
    --out) OUT_PATH="$2"; shift 2 ;;
    --expected-package) EXPECTED_PACKAGE="$2"; shift 2 ;;
    --expected-cert-sha256) EXPECTED_CERTS="$2"; shift 2 ;;
    --notes) NOTES_EN="$2"; shift 2 ;;
    --notes-ar) NOTES_AR="$2"; shift 2 ;;
    --notes-ar-eg) NOTES_AR_EG="$2"; shift 2 ;;
    *) echo "Unknown option: $1" >&2; exit 2 ;;
  esac
done

if [[ -z "$APK_PATH" || ! -s "$APK_PATH" ]]; then
  echo "ERROR: --apk must point to a non-empty APK file." >&2
  exit 1
fi

if [[ ! "$APK_URL" =~ ^https://github\.com/.+/releases/download/.+\.apk$ ]]; then
  echo "ERROR: --url must be an HTTPS GitHub Releases APK download URL." >&2
  exit 1
fi

if [[ -z "${ANDROID_HOME:-}" ]]; then
  echo "ERROR: ANDROID_HOME is not set (needed for aapt2 and apksigner)." >&2
  exit 1
fi

BUILD_TOOLS_DIR=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -n 1)
AAPT2="$BUILD_TOOLS_DIR/aapt2"
APKSIGNER="$BUILD_TOOLS_DIR/apksigner"

BADGING=$("$AAPT2" dump badging "$APK_PATH")
PKG_LINE=$(printf '%s\n' "$BADGING" | head -n 1)
PKG_NAME=$(printf '%s\n' "$PKG_LINE" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
VERSION_CODE=$(printf '%s\n' "$PKG_LINE" | sed -n "s/.*versionCode='\([^']*\)'.*/\1/p")
VERSION_NAME=$(printf '%s\n' "$PKG_LINE" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")
MIN_SDK=$(printf '%s\n' "$BADGING" | sed -n "s/^sdkVersion:'\([^']*\)'.*/\1/p" | head -n 1)
TARGET_SDK=$(printf '%s\n' "$BADGING" | sed -n "s/^targetSdkVersion:'\([^']*\)'.*/\1/p" | head -n 1)

if [[ "$PKG_NAME" != "$EXPECTED_PACKAGE" ]]; then
  echo "ERROR: packageName mismatch (expected=$EXPECTED_PACKAGE actual=$PKG_NAME)." >&2
  exit 1
fi

if [[ -z "$VERSION_CODE" || ! "$VERSION_CODE" =~ ^[0-9]+$ || "$VERSION_CODE" -lt 1 ]]; then
  echo "ERROR: Invalid versionCode extracted from APK: '$VERSION_CODE'." >&2
  exit 1
fi

if [[ -z "$VERSION_NAME" ]]; then
  echo "ERROR: Missing versionName in APK." >&2
  exit 1
fi

MIN_SDK="${MIN_SDK:-24}"
TARGET_SDK="${TARGET_SDK:-37}"

CERT_OUT=$("$APKSIGNER" verify --print-certs "$APK_PATH")
ACTUAL_CERT_SHA256=$(printf '%s\n' "$CERT_OUT" | grep -i "SHA-256 digest:" | head -n 1 | awk '{print tolower($NF)}' | tr -d ':')

if [[ -z "$ACTUAL_CERT_SHA256" || ! "$ACTUAL_CERT_SHA256" =~ ^[0-9a-f]{64}$ ]]; then
  echo "ERROR: Could not extract valid signing certificate SHA-256." >&2
  exit 1
fi

if [[ -n "$EXPECTED_CERTS" ]]; then
  NORMALIZED_LIST=$(printf '%s' "$EXPECTED_CERTS" | tr '[:upper:]' '[:lower:]' | tr -d ': ')
  MATCHED=0
  IFS=',' read -r -a CERT_ARR <<< "$NORMALIZED_LIST"
  for candidate in "${CERT_ARR[@]}"; do
    if [[ "$candidate" == "$ACTUAL_CERT_SHA256" ]]; then
      MATCHED=1
      break
    fi
  done
  if [[ "$MATCHED" -ne 1 ]]; then
    echo "ERROR: APK signing cert SHA-256 ($ACTUAL_CERT_SHA256) is not in expected allowlist ($NORMALIZED_LIST)." >&2
    exit 1
  fi
fi

FILE_SHA256=$(sha256sum "$APK_PATH" | awk '{print tolower($1)}')
SIZE_BYTES=$(wc -c < "$APK_PATH" | tr -d '[:space:]')
PUBLISHED_AT=$(date -u +"%Y-%m-%dT%H:%M:%SZ")

mkdir -p "$(dirname "$OUT_PATH")"

python3 - "$OUT_PATH" "$PKG_NAME" "$VERSION_CODE" "$VERSION_NAME" "$TARGET_SDK" "$MIN_SDK" "$APK_URL" "$FILE_SHA256" "$SIZE_BYTES" "$NOTES_EN" "$NOTES_AR" "$NOTES_AR_EG" "$PUBLISHED_AT" << 'PYEOF'
import json
import sys

out_path, pkg, vcode, vname, target_sdk, min_sdk, url, sha256, size_bytes, notes_en, notes_ar, notes_ar_eg, published_at = sys.argv[1:]
manifest = {
    "packageName": pkg,
    "versionCode": int(vcode),
    "versionName": vname,
    "targetSdk": int(target_sdk),
    "minSupportedAndroidApi": int(min_sdk),
    "apkUrl": url,
    "sha256": sha256,
    "sizeBytes": int(size_bytes),
    "releaseNotes": notes_en,
    "releaseNotesAr": notes_ar,
    "releaseNotesArEg": notes_ar_eg,
    "publishedAt": published_at,
}
with open(out_path, "w", encoding="utf-8") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=2)
    f.write("\n")
PYEOF

echo "Generated verified update manifest at $OUT_PATH"
echo "  packageName: $PKG_NAME"
echo "  versionCode: $VERSION_CODE ($VERSION_NAME)"
echo "  targetSdk:   $TARGET_SDK"
echo "  sizeBytes:   $SIZE_BYTES"
echo "  apkSha256:   $FILE_SHA256"
echo "  certSha256:  $ACTUAL_CERT_SHA256"
