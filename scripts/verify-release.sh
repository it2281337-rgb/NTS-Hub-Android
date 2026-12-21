#!/usr/bin/env bash
set -euo pipefail

version="${1:?Usage: scripts/verify-release.sh 1.0.3 path/to/NTS-Hub-1.0.3.apk}"
apk="${2:?Missing APK path}"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
[[ -f "$apk" && "$(basename "$apk")" == "NTS-Hub-$version.apk" ]]
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then echo "Set ANDROID_HOME to your Android SDK." >&2; exit 1; fi
tools="$sdk/build-tools/35.0.0"
out="$("$tools/apksigner" verify --verbose --print-certs "$apk")"
expected="f804999606144d8d494fb21385962db0721f96e8e6401c7cda6fa675e083c5a1"
[[ "$(grep -c 'certificate SHA-256 digest:' <<<"$out")" -eq 1 ]]
grep -Fxq "Signer #1 certificate SHA-256 digest: $expected" <<<"$out"
badging="$("$tools/aapt2" dump badging "$apk")"
header="${badging%%$'\n'*}"
grep -Fq "name='com.n1t0s.ntshub'" <<<"$header"
grep -Fq "versionName='$version'" <<<"$header"
printf 'APK signature, package and version verified: %s\n' "$apk"
