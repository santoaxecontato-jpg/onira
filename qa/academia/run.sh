#!/usr/bin/env bash
# ONIRA Business Academy: só JDK, sem rede e sem Android. Roda da raiz do repositório ou de qualquer pasta.
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" $J/core/*.java $J/core/academia/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java onira-business/robo/*.java $J/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java qa/core/nativa/com/aiuniverse/nexus/*.java $(find qa/academia -name '*.java')
cp -r app/src/main/resources/. "$O"/
R="java -ea -Dstdout.encoding=UTF-8 -cp $O com.aiuniverse.nexus"
$R.core.academia.AcademiaTest
# Uma linha por frente, antes do exame.
$R.ExameTest "${1:-}"
