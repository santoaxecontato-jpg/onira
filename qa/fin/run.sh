#!/usr/bin/env bash
# Finance tests: only a JDK is needed. No network, no Android, no external model. All names and values are invented. Run qa/core/run.sh and qa/business/run.sh too.
set -euo pipefail
export LC_ALL=C.UTF-8
cd "$(dirname "$0")/../.."; O=$(mktemp -d); J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" $J/core/*.java $J/core/academia/*.java $J/core/acao/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java onira-business/robo/*.java $J/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java $(find qa/fin -name '*.java')
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.core.fin.ContaFinTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources:." com.aiuniverse.nexus.FinTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.FontesTest
