#!/usr/bin/env bash
# Local type-check against the compile classpath. No output = clean.
set -euo pipefail
cd "$(dirname "$0")/.."
CP=$(sed "s#^#${CP_DIR:-/home/claude/tylermessick/cp}/#" "${CP_DIR:-/home/claude/tylermessick/cp}/cp.txt" | paste -sd:)
OUT=$(mktemp -d)
javac -Xmaxerrs 100 -proc:none -nowarn -d "$OUT" -cp "$CP" $(find src/main/java -name '*.java') 2>&1 | grep -v '^Note:\|JAVA_TOOL\|_JAVA_OPT' || true
rm -rf "$OUT"
