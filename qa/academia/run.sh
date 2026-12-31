#!/usr/bin/env bash
# Testes da ONIRA Business Academy: só JDK, sem rede e sem Android. Cada área acrescenta a sua linha "java" no fim.
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -d "$O" $J/core/*.java $J/core/academia/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java onira-business/robo/*.java $J/AgentLogic.java qa/academia/com/aiuniverse/nexus/*.java
T() { java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" "com.aiuniverse.nexus.$1"; }
T CfoTest
