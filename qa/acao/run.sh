#!/usr/bin/env bash
# ONIRA Action Center: só JDK, sem rede e sem Android. Dados inventados. Cada frente acrescenta a sua linha no fim.
export LC_ALL=C.UTF-8
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" -sourcepath app/src/main/java $J/core/acao/*.java $(find qa/acao -name '*.java')
cp -r app/src/main/resources/. "$O"/
R="java -ea -Dstdout.encoding=UTF-8 -cp $O"
# Uma linha por frente.
$R InterpretaTest
$R AvisosTest
$R eventosTest
$R TelaTest
$R com.aiuniverse.nexus.core.acao.PonteTest
$R com.aiuniverse.nexus.core.acao.RespostasTest
