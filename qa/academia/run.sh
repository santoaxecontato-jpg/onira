#!/usr/bin/env bash
# ONIRA Business Academy: só JDK, sem rede e sem Android. Roda da raiz do repositório ou de qualquer pasta.
export LC_ALL=C.UTF-8
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" -sourcepath app/src/main/java $J/core/academia/*.java $(find qa/academia -name '*.java')
cp -r app/src/main/resources/. "$O"/
R="java -ea -Dstdout.encoding=UTF-8 -cp $O com.aiuniverse.nexus"
# Uma linha por frente.
$R.core.academia.TributarioTest
