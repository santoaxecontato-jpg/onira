#!/usr/bin/env bash
# Code security: Gitleaks looks for keys and passwords in the whole history; Semgrep looks for known security mistakes in the code.
# Free, no AI, nothing goes to the tablet. Versions are pinned. Usage: bash qa/seguranca/run.sh [commit to compare with]
# Semgrep fails only on what is NEW since that commit: what was already there was reviewed (docs/SEGURANCA.md) and is listed, not blocked.
set -euo pipefail
cd "$(dirname "$0")/../.."
GITLEAKS=v8.30.1; SEMGREP=1.190.0; RULES=58d30412abfcfc47500ad2c6ffd5915741b18916; T=${TMPDIR:-/tmp}/onira-seguranca; mkdir -p "$T"

# ---- Gitleaks: the Go checksum database confirms the version is the one published ----
if [ -n "${SO_SEMGREP:-}" ]; then echo "INFO Gitleaks não rodou aqui (SO_SEMGREP)"; elif ! command -v gitleaks >/dev/null; then GOBIN="$T" go install "github.com/zricethezav/gitleaks/v8@$GITLEAKS"; PATH="$T:$PATH"; fi
if [ -z "${SO_SEMGREP:-}" ]; then
  # Each finding shows file, line, commit and rule, with the value hidden (--redact).
  gitleaks git --config .gitleaks.toml --redact --verbose --no-banner --exit-code 1 .
  echo "PASS Gitleaks: nenhuma chave ou senha no histórico"
fi

# ---- Semgrep with the official rules at a fixed commit (Semgrep Rules License: internal use) ----
command -v semgrep >/dev/null || pip install -q "semgrep==$SEMGREP"
if [ ! -d "$T/regras/.git" ]; then git clone -q --filter=blob:none https://github.com/semgrep/semgrep-rules "$T/regras"; fi
git -C "$T/regras" checkout -q "$RULES"
# Audit rules that only point at places to look; here they mark reviewed code (innerHTML with esc, numbers compared with ==, fixed programs on the PC).
NOISE="html-in-template-string missing-template-string-indicator insecure-document-method insecure-innerhtml eqeq no-string-eqeq arbitrary-sleep gcm-detection java-pattern-from-string-parameter jquery-insecure-method jquery-insecure-selector dangerous-subprocess-use-audit python36-compatibility-Popen1 python36-compatibility-Popen2 unsafe-dynamic-method hardcoded-conditional"
ARGS=(--metrics=off --disable-version-check --quiet --error --severity ERROR --severity WARNING --exclude qa --exclude 'app/src/androidTest' --exclude '*.min.js' --config "$T/regras/java" --config "$T/regras/javascript" --config "$T/regras/python" --config "$T/regras/kotlin" --config .semgrep.yml)
# Rule ids carry their folder in front, so the noise is taken out by the last part of the id.
semgrep scan "${ARGS[@]}" ${1:+--baseline-commit "$1"} --json -o "$T/semgrep.json" app companion ci || true
python3 -I - "$T/semgrep.json" "$NOISE" <<'P'
import json, sys
d = json.load(open(sys.argv[1])); noise = set(sys.argv[2].split())
bad = [x for x in d["results"] if x["check_id"].split(".")[-1] not in noise]
for x in bad: print("FALHA", x["check_id"].split(".")[-1], x["path"] + ":" + str(x["start"]["line"]), "-", x["extra"]["message"].strip().splitlines()[0][:160])
errs = [e for e in d.get("errors", []) if e.get("level") == "error" and "Syntax error" not in str(e.get("message"))]
for e in errs: print("ERRO", str(e.get("message"))[:200])
if bad or errs: sys.exit(1)
print("PASS Semgrep: nenhum erro de segurança novo" if len(sys.argv) > 1 else "PASS Semgrep")
P
