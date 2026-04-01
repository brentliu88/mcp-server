#!/usr/bin/env bash
# =====================================================================
# run.sh  –  Compile and start the MCP server from the local Maven cache
# =====================================================================
set -euo pipefail
cd "$(dirname "$0")"

KS="src/main/resources/keystore.p12"
[ -f "$KS" ] || { echo "Regenerating keystore..."; bash scripts/gen-keystore.sh; }

echo "==> Starting Spring AI 2.0 MCP Server on https://localhost:8443 ..."
python3 scripts/run_local.py
