#!/usr/bin/env bash
# Operator administration of businesses. The database must be running.
#   tenant.sh <env> list
#   tenant.sh <env> limits <slug> <plan-name> <max-users|none> <max-products|none> <max-ai-jobs-per-month|none>
#   tenant.sh <env> suspend <slug> | resume <slug>
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
load_env
action="${2:-}"

sql() { # statements on stdin, values passed as psql variables so they are never pasted into SQL
  if ! native || [[ "$DB_MODE" == docker ]]; then compose exec -T db psql -v ON_ERROR_STOP=1 -U postgres -d retailviya "$@"
  else PGPASSWORD="$POSTGRES_PASSWORD" "$(pg_bin)/psql" -v ON_ERROR_STOP=1 -h 127.0.0.1 -p "$DB_PORT" -U postgres -d retailviya "$@"; fi
}
number() { [[ "$1" == none ]] && return; [[ "$1" =~ ^[0-9]+$ ]] || die "Limits are whole numbers or 'none'."; echo "$1"; }

case "$action" in
  list) echo "select slug, name, plan, max_users, max_products, max_ai_jobs, suspended from tenant order by created_at;" | sql ;;
  limits)
    [[ $# == 7 ]] || die "usage: tenant.sh <env> limits <slug> <plan> <users|none> <products|none> <ai-jobs|none>"
    users="$(number "$5")"; products="$(number "$6")"; jobs="$(number "$7")"
    echo "update tenant set plan = :'plan', max_users = nullif(:'u','')::int, max_products = nullif(:'p','')::int,
          max_ai_jobs = nullif(:'j','')::int where slug = :'slug';" |
      sql -v slug="$3" -v plan="$4" -v u="$users" -v p="$products" -v j="$jobs" ;;
  suspend|resume)
    [[ $# == 3 ]] || die "usage: tenant.sh <env> $action <slug>"
    flag=false; [[ $action == suspend ]] && flag=true
    echo "update tenant set suspended = :'flag'::boolean where slug = :'slug';" | sql -v slug="$3" -v flag="$flag" ;;
  *) die "usage: tenant.sh <env> list|limits|suspend|resume ..." ;;
esac
