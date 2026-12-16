#!/usr/bin/env bash
# Package the unsigned Gradle output once for both GitHub and local phone installs.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-$(sed -n 's/^sdk.dir=//p' local.properties)}
tools="$sdk/build-tools/36.0.0"
keys="${NINETY_SIGNING_DIR:-.toolchain/release-signing}"
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
identity=19bc8cfae49371819f453cfbb3bdeb4b22c68160ce01e345791676375826cc66
metadata=$("$tools/aapt" dump badging "$unsigned")
version=$(sed -n "s/^package: name='com\.niranjan\.ninety' .*versionName='\([^']*\)'.*/\1/p" <<< "$metadata")
if [[ ! $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ || $metadata == *application-debuggable* ]]; then
    echo "Expected a non-debuggable Ninety release with a numeric version." >&2
    exit 1
fi
dest="${NINETY_OUTPUT_DIR:-.toolchain/releases/v$version}"
mkdir -p "$dest"
tmp=$(mktemp -d "$dest/.sign.XXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
name="Ninety-$version.apk"
"$tools/zipalign" -P 16 4 "$unsigned" "$tmp/aligned.apk"
"$tools/apksigner" sign --ks "$keys/ninety-release.p12" --ks-key-alias ninety-release \
    --ks-pass "file:$keys/keystore-password" --v4-signing-enabled false \
    --out "$tmp/$name" "$tmp/aligned.apk"
"$tools/zipalign" -c -P 16 4 "$tmp/$name"
cert=$("$tools/apksigner" verify --print-certs "$tmp/$name")
if ! grep -Fxq "Signer #1 certificate SHA-256 digest: $identity" <<< "$cert"; then
    echo "Unexpected signing certificate. No APK published." >&2
    exit 1
fi
mv "$tmp/$name" "$dest/$name"
(cd "$dest" && sha256sum "$name" > SHA256SUMS.txt)
echo "Verified $dest/$name and wrote SHA256SUMS.txt"
