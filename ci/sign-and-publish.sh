#!/usr/bin/env bash
# Usage: ci/sign-and-publish.sh N /path/NEXUS_ASSINATURA.txt  — signs base-N outside GitHub and publishes v12.0.N.
set -euo pipefail
umask 077
N=$1; R=santoaxecontato-jpg/nexus-android; W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
for f in NEXUS-sem-assinatura.apk apksigner.jar; do
  ID=$(gh api "repos/$R/releases/tags/base-$N" --jq ".assets[]|select(.name==\"$f\")|.id")
  gh api -H 'Accept: application/octet-stream' "repos/$R/releases/assets/$ID" > "$W/$f"
done
S=$(cat "$2"); export PASS="${S%%:*}"; printf %s "${S#*:}" | base64 -d > "$W/k.p12"
java -jar "$W/apksigner.jar" sign --ks "$W/k.p12" --ks-type PKCS12 --ks-key-alias nexus --ks-pass env:PASS --key-pass env:PASS --out "$W/NEXUS.apk" "$W/NEXUS-sem-assinatura.apk"
java -jar "$W/apksigner.jar" verify --print-certs "$W/NEXUS.apk"
cp "$W/NEXUS.apk" "${OUT:-./NEXUS.apk}"
SHA=$(gh api "repos/$R/git/ref/tags/base-$N" --jq .object.sha)
RID=$(gh api "repos/$R/releases" -f tag_name="v12.0.$N" -f target_commitish="$SHA" -f name="NEXUS 12.0.$N" -F draft=true --jq .id)
gh api -X POST -H 'Content-Type: application/vnd.android.package-archive' "https://uploads.github.com/repos/$R/releases/$RID/assets?name=NEXUS.apk" --input "$W/NEXUS.apk" --jq '.name+" "+.digest'
gh api -X PATCH "repos/$R/releases/$RID" -F draft=false -f make_latest=true --jq .tag_name
