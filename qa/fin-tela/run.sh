#!/bin/sh
# PDF, encrypted files and formats of Finanças on a computer. The PDF library here is Apache PDFBox 1.8 behind the names of
# pdfbox-android (qa/fin-tela/pdfbox): it tries our code, not the library that goes in the APK.
set -e
cd "$(dirname "$0")/../.."
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
mkdir -p "$OUT/classes" "$OUT/data"
ANDROID_JAR=${ANDROID_JAR:-/home/claude/ref/android.jar}
LIBS=/usr/share/java/pdfbox-1.8.16.jar:/usr/share/java/fontbox-1.8.16.jar:/usr/share/java/commons-logging.jar:/usr/share/java/bcprov.jar
# The app's other classes are read only for their types: R and Vosk are made up from what the sources mention.
python3 -I qa/fin-tela/stubs.py app/src/main/java "$OUT/stub"
javac -encoding UTF-8 -nowarn -d "$OUT/classes" -cp "$LIBS:$ANDROID_JAR" $(find app/src/main/java "$OUT/stub" qa/fin-tela/pdfbox qa/fin-tela/Testes.java -name '*.java')
python3 -I qa/fin-tela/pdfs.py "$OUT/data"
java -Dstdout.encoding=UTF-8 -cp "$OUT/classes:app/src/main/resources:$LIBS:$ANDROID_JAR" com.aiuniverse.nexus.Testes "$OUT/data"
