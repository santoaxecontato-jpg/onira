#!/usr/bin/env bash
# Usage: ci/publicar-versao.sh N /path/NEXUS_ASSINATURA.txt
# Signs the CI build base-N (built in the public repo $SRC) outside GitHub and puts it in the "versoes" branch, where the tablet looks for updates.
set -euo pipefail
umask 077
N=$1; R=santoaxecontato-jpg/nexus-android; SRC=${ORIGEM:-santoaxecontato-jpg/onira}; W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
for f in NEXUS-sem-assinatura.apk apksigner.jar; do
  ID=$(gh api "repos/$SRC/releases/tags/base-$N" --jq ".assets[]|select(.name==\"$f\")|.id")
  gh api -H 'Accept: application/octet-stream' "repos/$SRC/releases/assets/$ID" > "$W/$f"
done
S=$(cat "$2"); export PASS="${S%%:*}"; printf %s "${S#*:}" | base64 -d > "$W/k.p12"
java -jar "$W/apksigner.jar" sign --ks "$W/k.p12" --ks-type PKCS12 --ks-key-alias nexus --ks-pass env:PASS --key-pass env:PASS --out "$W/NEXUS.apk" "$W/NEXUS-sem-assinatura.apk"
java -jar "$W/apksigner.jar" verify "$W/NEXUS.apk"
cp "$W/NEXUS.apk" "${OUT:-./NEXUS.apk}"
SHA=$(sha256sum "$W/NEXUS.apk" | cut -d' ' -f1)
printf '{"code":%s,"name":"12.0.%s","sha256":"%s"}\n' "$N" "$N" "$SHA" > "$W/versao.json"
G="$W/git"; git init -q "$G"; cp "$W/NEXUS.apk" "$W/versao.json" "$G/"
git -C "$G" add -A; git -C "$G" -c user.name=santoaxecontato-jpg -c user.email=341721301+santoaxecontato-jpg@users.noreply.github.com commit -qm "NEXUS 12.0.$N"
git -C "$G" push -q -f "https://github.com/$R.git" HEAD:refs/heads/versoes
echo "versoes: 12.0.$N $SHA"
