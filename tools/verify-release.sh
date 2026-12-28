#!/usr/bin/env bash
# Run on the final signed APK before uploading it or updating version.json.
set -euo pipefail
apk=${1:?Usage: tools/verify-release.sh path/to/app-release.apk}
if [[ -n "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}" ]]; then
  sdk=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
  for dir in "$sdk"/build-tools/*; do
    if [[ -x "$dir/apksigner" && -x "$dir/aapt" ]]; then PATH="$dir:$PATH"; fi
  done
fi
# Public certificate digest from the published Vault v1.5.2 APK. No private key required.
expected=fd90214c7a853c53dbe2dde4e22b5b7373b9f827519293859b3c7d7bf8cdb455
certs=$(apksigner verify --print-certs "$apk")
actual=$(printf '%s\n' "$certs" | awk '/^(Signer #[0-9]+|V[0-9.]+ Signer:) certificate SHA-256 digest:/ {print tolower($NF)}' | sort -u)
if [[ "$actual" != "$expected" ]]; then
  echo "Wrong signer. Use the existing Vault release keystore." >&2
  exit 1
fi
metadata=$(aapt dump badging "$apk")
if [[ "$metadata" != "package: name='com.suhasofficially.vault' "* || "$metadata" == *"application-debuggable"* ]]; then
  echo "Expected a non-debuggable Vault APK." >&2
  exit 1
fi
printf 'Vault release signer verified. %s\n' "${metadata%%$'\n'*}"
