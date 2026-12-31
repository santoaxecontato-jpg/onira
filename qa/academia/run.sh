#!/usr/bin/env bash
# ONIRA Business Academy: só JDK, sem rede e sem Android. Dados inventados. Cada frente acrescenta a sua linha no fim.
export LC_ALL=C.UTF-8
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" -sourcepath app/src/main/java:qa/core:qa/core/nativa $J/core/academia/*.java onira-business/robo/*.java $(find qa/academia -name '*.java')
cp -r app/src/main/resources/. "$O"/
R="java -ea -Dstdout.encoding=UTF-8 -cp $O"
# Uma linha por frente.
$R TrabalhoTest
$R com.aiuniverse.nexus.core.academia.TributarioTest
$R com.aiuniverse.nexus.SaberTest
$R com.aiuniverse.nexus.CfoTest
$R com.aiuniverse.nexus.core.academia.AcademiaTest
$R com.aiuniverse.nexus.core.academia.ComandosTest
$R com.aiuniverse.nexus.core.business.CadastroTest
# Por último: roteamento, ligação no núcleo, exame e mapa. Com uma pasta como argumento, grava mapa.txt e mapa.json.
$R com.aiuniverse.nexus.ExameTest "${1:-}"
