#!/usr/bin/env bash
# Router integration test. Needs org.json (JSON_JAR) and permission to listen on 443 on this machine only.
set -euo pipefail
cd "$(dirname "$0")/../.."; W=$(mktemp -d); JAR="${JSON_JAR:-$W/json.jar}"
[ -f "$JAR" ] || curl -fsSL -o "$JAR" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
H="api.groq.com integrate.api.nvidia.com openrouter.ai generativelanguage.googleapis.com api.deepseek.com api.mistral.ai api.cloudflare.com api.cerebras.ai"; for h in $H; do echo "127.0.0.1 $h"; done > "$W/hosts"
SAN=$(for h in $H; do printf 'dns:%s,' "$h"; done); keytool -genkeypair -storetype PKCS12 -keystore "$W/k.p12" -storepass teste1 -alias t -keyalg RSA -validity 2 -dname CN=teste -ext "san=${SAN%,}" 2>/dev/null
J=app/src/main/java/com/aiuniverse/nexus; mkdir "$W/o"
javac -nowarn -cp "$JAR" -d "$W/o" $(find qa/router -name '*.java') $J/{AiRouter,AgentLogic,Http,Lat,Usage,Stt,VoiceLogic,ToolCall}.java $J/core/*.java
env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS java -Djdk.net.hosts.file="$W/hosts" -Djavax.net.ssl.trustStore="$W/k.p12" -Djavax.net.ssl.trustStorePassword=teste1 -cp "$W/o:$JAR" com.aiuniverse.nexus.RouterTest "$W/k.p12"
