#!/usr/bin/env bash
# Jeton JWT RS256 de DÉVELOPPEMENT, avec les claims du Kernel (sub, actorId, principal, tid,
# permissions, roles). À utiliser avec HH_JWT_PUBLIC_KEY_LOCATION=file:.dev-keys/public.pem
# (et de préférence HH_KERNEL_STUB=true). Jamais en production : l'API y valide le JWKS du Kernel.
#
#   scripts/dev-jwt.sh [userId] [permissions séparées par des virgules] [durée en secondes]
#   scripts/dev-jwt.sh 11111111-2222-3333-4444-555555555555 ANNOUNCE_MODERATE,LITIGE_RESOLVE
set -Eeuo pipefail
cd "$(dirname "$0")/.."
DIR=.dev-keys
mkdir -p "$DIR"
if [[ ! -f "$DIR/private.pem" ]]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$DIR/private.pem" 2>/dev/null
  openssl rsa -in "$DIR/private.pem" -pubout -out "$DIR/public.pem" 2>/dev/null
fi
USER_ID="${1:-$(cat /proc/sys/kernel/random/uuid)}"
PERMS="${2:-}"
TTL="${3:-3600}"
TENANT="${KERNEL_TENANT_ID:-$(grep -E '^KERNEL_TENANT_ID=' .env 2>/dev/null | cut -d= -f2 || true)}"
TENANT="${TENANT:-11111111-1111-1111-1111-111111111111}"
NOW=$(date +%s)
b64() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
perms_json=$(printf '%s' "$PERMS" | awk -F, '{for(i=1;i<=NF;i++){printf "%s\"%s\"", (i>1?",":""), $i}}')
HEADER=$(printf '{"alg":"RS256","typ":"JWT"}' | b64)
PAYLOAD=$(printf '{"iss":"kernel-core","sub":"%s","actorId":"%s","principal":"dev-%s","tid":"%s","permissions":[%s],"roles":[],"iat":%d,"exp":%d}' \
  "$USER_ID" "$USER_ID" "${USER_ID:0:8}" "$TENANT" "$perms_json" "$NOW" "$((NOW + TTL))" | b64)
SIG=$(printf '%s.%s' "$HEADER" "$PAYLOAD" | openssl dgst -sha256 -sign "$DIR/private.pem" | b64)
printf '%s.%s.%s\n' "$HEADER" "$PAYLOAD" "$SIG"
