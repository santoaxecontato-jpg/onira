#!/usr/bin/env bash
# O AgentEngine de verdade, com modelo simulado: nenhuma promessa sem ação encerra uma tarefa, e o que fica em segundo plano sempre dá o resultado. Só JDK, sem rede e sem Android.
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=app/src/main/java/com/aiuniverse/nexus
javac -nowarn -encoding UTF-8 -d "$O" $J/{AgentEngine,AgentLogic,ToolCall,ClaudeMode}.java $J/core/*.java $J/core/academia/*.java $J/core/acao/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java \
  onira-business/robo/*.java qa/core/com/aiuniverse/nexus/*.java qa/core/nativa/com/aiuniverse/nexus/NativaTest.java qa/router/json/org/json/*.java qa/router/fakes/android/content/*.java qa/router/fakes/android/os/SystemClock.java $(find qa/agente -name '*.java')
cp -r app/src/main/resources/. "$O"/
java -Dstdout.encoding=UTF-8 -cp "$O" com.aiuniverse.nexus.AgenteTest
