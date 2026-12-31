#!/usr/bin/env bash
# Testes da Business Academy: só JDK, sem rede nem Android. Dados inventados. Cada frente acrescenta a sua linha no fim.
set -euo pipefail
export LC_ALL=C.UTF-8
cd "$(dirname "$0")/../.."; O=$(mktemp -d); J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" -sourcepath app/src/main/java $J/core/academia/*.java qa/academia/TrabalhoTest.java
java -Dstdout.encoding=UTF-8 -cp "$O:app/src/main/resources" TrabalhoTest
