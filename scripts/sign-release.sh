#!/bin/sh
# Usage: scripts/sign-release.sh /absolute/path/to/keys (pause.p12 and pass)
set -eu
keys=${1:?Pass the external signing directory}
tools="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/34.0.0"
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
version=$("$tools/aapt" dump badging "$unsigned" | sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p")
case "$version" in
    ""|*[!0-9.]* ) echo "Expected a numeric release version" >&2; exit 1 ;;
esac
mkdir -p build/release
file="Pause-$version.apk"
"$tools/zipalign" -c 4 "$unsigned"
"$tools/apksigner" sign --ks "$keys/pause.p12" --ks-key-alias pause --ks-pass "file:$keys/pass" \
    --v4-signing-enabled false --out "build/release/$file" "$unsigned"
cd build/release
"$tools/apksigner" verify --verbose --print-certs "$file"
"$tools/zipalign" -c 4 "$file"
manifest=$("$tools/aapt" dump xmltree "$file" AndroidManifest.xml)
if printf '%s\n' "$manifest" | grep -Eq 'android.permission.(INTERNET|SYSTEM_ALERT_WINDOW)|android:debuggable|FixtureActivity'; then
    echo "Unexpected permissions or debug features" >&2
    exit 1
fi
sha256sum "$file" > "$file.sha256"
sha256sum -c "$file.sha256"
