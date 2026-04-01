#!/usr/bin/env bash
# =====================================================================
# gen-keystore.sh  – regenerate the self-signed TLS keystore
# =====================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
KEYSTORE="$ROOT/src/main/resources/keystore.p12"

keytool -genkeypair \
  -alias mcp-server \
  -keyalg RSA \
  -keysize 2048 \
  -validity 3650 \
  -storetype PKCS12 \
  -keystore "$KEYSTORE" \
  -storepass changeit \
  -dname "CN=localhost, OU=MCP, O=Example, L=San Francisco, ST=CA, C=US" \
  -ext "SAN=dns:localhost,ip:127.0.0.1"

echo "Keystore written to: $KEYSTORE"
echo "NOTE: self-signed cert – for development only."
