#!/usr/bin/env bash
# ONIRA Business tests: only a JDK is needed. No network, no Android, no external model. Run qa/core/run.sh too.
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" $J/core/*.java $J/core/academia/*.java $J/core/acao/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java onira-business/robo/*.java $J/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java qa/business/com/aiuniverse/nexus/*.java
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.BusinessTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.TogetherTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.PesquisaTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.RivalsTest
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$O:app/src/main/resources" com.aiuniverse.nexus.DnaTest
