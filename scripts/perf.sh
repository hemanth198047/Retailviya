#!/usr/bin/env bash
# Response times with a large catalogue. Runs against the started test environment (scripts/start.sh test),
# in a new throwaway business, and never touches another environment.
source "$(dirname "$0")/lib.sh"
use_env test
load_env
products="${1:-15000}"
[[ "$products" =~ ^[0-9]+$ ]] || die "usage: perf.sh [number-of-products]"
base="http://127.0.0.1:$APP_PORT"
jar="$(mktemp)"; trap 'rm -f "${jar:?}"' EXIT
email="perf-$(date +%s)@example.test"
curl -fsS -c "$jar" -H 'X-Requested-With: retailviya' -H 'Content-Type: application/json' -o /dev/null \
  -d "{\"businessName\":\"Perf $(date +%s)\",\"fullName\":\"Perf\",\"email\":\"$email\",\"password\":\"$(secret)\"}" \
  "$base/api/v1/auth/register"
slug="$(curl -fsS -b "$jar" "$base/api/v1/auth/me" | grep -o '"slug":"[^"]*"' | cut -d'"' -f4)"

query="
update tenant set catalogue_on = true where slug = '$slug';
insert into product(tenant_id, id, sku, client_ref, title, description, selling_price, stock_qty, status, published_at, created_by)
select t.id, gen_random_uuid(), 'P-' || n, gen_random_uuid(), 'Product ' || n || ' steel bowl', 'A test product', 10 + n % 500,
       n % 7, 'PUBLISHED', now(), u.id
from tenant t join app_user u on u.tenant_id = t.id, generate_series(1, $products) n where t.slug = '$slug';
analyze product;"
if [[ "$DB_MODE" == docker ]]; then compose exec -T db psql -v ON_ERROR_STOP=1 -q -U postgres -d retailviya -c "$query"
else PGPASSWORD="$POSTGRES_PASSWORD" "$(pg_bin)/psql" -v ON_ERROR_STOP=1 -q -h 127.0.0.1 -p "$DB_PORT" -U postgres -d retailviya -c "$query"; fi

echo "$products products; median and slowest of 10 requests, in seconds"
for path in "/api/v1/products" "/api/v1/products?q=bowl&page=100" "/api/v1/dashboard" "/api/v1/insights" "/api/v1/channels" \
  "/api/public/catalogue/$slug" "/api/public/catalogue/$slug?q=Product%209999"; do
  for _ in $(seq 10); do curl -fsS -b "$jar" -o /dev/null -w '%{time_total}\n' "$base$path"; done |
    sort -n | awk -v p="${path//$slug/SHOP}" '{a[NR]=$1} END {printf "%-50s %.3f %.3f\n", p, a[5], a[NR]}'
done
