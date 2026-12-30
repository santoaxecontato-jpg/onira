#!/usr/bin/env bash
# Builds NEXUS.apk with the project's fixed key. NEXUS_SIGNING = "password:base64 of the PKCS12 file".
set -euo pipefail
umask 077
export NEXUS_KEYSTORE="${RUNNER_TEMP:-/tmp}/nexus.p12" NEXUS_KEYSTORE_PASSWORD="${NEXUS_SIGNING%%:*}"
trap 'rm -f "$NEXUS_KEYSTORE"' EXIT
echo "::add-mask::$NEXUS_KEYSTORE_PASSWORD"
printf %s "${NEXUS_SIGNING#*:}" | tr -d '[:space:]' | base64 -d > "$NEXUS_KEYSTORE"
gradle --no-daemon :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk NEXUS.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs NEXUS.apk
