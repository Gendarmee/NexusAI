#!/usr/bin/env bash
set -euo pipefail

BASE="${BASE:-http://localhost}"

echo "NexusAI demo"
echo "Waiting for the gateway..."
for _ in $(seq 1 90); do
  if curl -fsS "$BASE/actuator/health" >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

if ! curl -fsS "$BASE/actuator/health" >/dev/null 2>&1; then
  echo "Gateway is not ready. Run: docker compose up --build -d" >&2
  exit 1
fi

TOKEN=$(curl -fsS -X POST "$BASE/keycloak/realms/nexus/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=nexus-web -d username=demo -d password=demo \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')

AUTH="Authorization: Bearer $TOKEN"

echo "Profile:"
curl -fsS "$BASE/api/v1/users/me" -H "$AUTH" | python3 -m json.tool

echo "Billing:"
curl -fsS "$BASE/api/v1/billing/me" -H "$AUTH" | python3 -c \
  'import json,sys; d=json.load(sys.stdin); print(f"plan={d[\"plan\"][\"name\"]} available={d[\"balance\"][\"available\"]}")'

echo "Chat:"
curl -fsS "$BASE/v1/chat/completions" \
  -H "$AUTH" -H "Content-Type: application/json" \
  -d '{"model":"nexus/chat","max_tokens":256,"messages":[{"role":"user","content":"Привет, NexusAI! Покажи, что ты умеешь."}]}' \
  | python3 -c 'import json,sys; d=json.load(sys.stdin); print(d["choices"][0]["message"]["content"]); print(d["usage"])'

echo "Creating an API key..."
KEY=$(curl -fsS "$BASE/api/v1/users/me/api-keys" -H "$AUTH" -H "Content-Type: application/json" \
  -d '{"name":"demo-script"}' | python3 -c 'import json,sys; print(json.load(sys.stdin)["key"])')

echo "API key models:"
curl -fsS "$BASE/v1/models" -H "Authorization: Bearer $KEY" | python3 -c \
  'import json,sys; d=json.load(sys.stdin); print(f"models={len(d[\"data\"])}")'

echo "Demo completed. Open http://localhost and sign in as demo/demo."
