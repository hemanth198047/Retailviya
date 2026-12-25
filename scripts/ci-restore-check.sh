#!/usr/bin/env bash
# Used by CI against a fresh staging environment: create data, back up, add more, restore, and check the result.
set -euo pipefail
cd "$(dirname "$0")/.."
base=https://localhost:8443
jar="$(mktemp)"
api() { curl -fsSk -b "$jar" -c "$jar" -H 'X-Requested-With: retailviya' "$@"; }
json() { api -H 'Content-Type: application/json' "$@"; }

json -d '{"businessName":"CI Store","fullName":"CI","email":"ci@example.test","password":"ci-only-password-1"}' \
  "$base/api/v1/auth/register" >/dev/null
product="$(json -d '{"clientRef":"11111111-1111-4111-8111-111111111111","quantity":3}' "$base/api/v1/products" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')"
# a 1x1 PNG
base64 -d > /tmp/ci.png <<<'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC'
image="$(api -F 'file=@/tmp/ci.png;type=image/png' "$base/api/v1/products/$product/images" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')"

./scripts/backup.sh staging
json -d '{"clientRef":"22222222-2222-4222-8222-222222222222"}' "$base/api/v1/products" >/dev/null
./scripts/restore.sh staging "$(ls -d backups/staging/* | tail -n 1)" --yes
./scripts/start.sh staging

total="$(api "$base/api/v1/products" | python3 -c 'import json,sys; print(json.load(sys.stdin)["total"])')"
[[ "$total" == 1 ]] || { echo "expected 1 product after restore, found $total"; exit 1; }
api -o /dev/null "$base/api/v1/images/$image/original"
echo "Restore check passed."
