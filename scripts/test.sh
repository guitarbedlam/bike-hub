#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
TEMP="$(mktemp -d)"
trap 'rm -rf "$TEMP"' EXIT
javac -encoding UTF-8 --release 8 -d "$TEMP" src/io/github/guitarbedlam/bikehub/UpdatePolicy.java src/io/github/guitarbedlam/bikehub/NavGeometry.java src/io/github/guitarbedlam/bikehub/FavoriteOrder.java src/io/github/guitarbedlam/bikehub/Stopwatch.java src/io/github/guitarbedlam/bikehub/CyclingPower.java tests/CoreTests.java
java -cp "$TEMP" io.github.guitarbedlam.bikehub.CoreTests
python3 scripts/check-public-source.py
python3 scripts/check-web.py
if command -v node >/dev/null; then node --check web/icons.js; fi
