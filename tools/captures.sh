#!/usr/bin/env bash
# Régénère docs/captures (toutes, ou celles d'un test : tools/captures.sh home). Muet si tout va bien.
set -uo pipefail
cd "$(dirname "$0")/../android"
log=$(mktemp)
./gradlew :app:recordRoborazziDebug --tests "*CaptureTest${1:+.$1}" >"$log" 2>&1 || { grep -E "^e: |FAILED|Error|went wrong|^> " "$log" | grep -v "> Task" | head -30; exit 1; }
rm -f "$log"
