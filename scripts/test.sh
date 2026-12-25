#!/usr/bin/env bash
# All automated tests, against a throwaway database inside the test environment.
source "$(dirname "$0")/lib.sh"
use_env test
create_env
load_env
was_running=0; if alive backend; then was_running=1; fi
db_start

psql_admin() {
  if [[ "$DB_MODE" == docker ]]; then compose exec -T db psql -v ON_ERROR_STOP=1 -q -U postgres -c "$1"
  else PGPASSWORD="$POSTGRES_PASSWORD" "$(pg_bin)/psql" -v ON_ERROR_STOP=1 -q -h 127.0.0.1 -p "$DB_PORT" -U postgres -d postgres -c "$1"; fi
}
psql_admin "drop database if exists retailviya_autotest with (force)"
psql_admin "create database retailviya_autotest owner retailviya_owner"

(cd "$ROOT/backend" && TEST_DB_URL="jdbc:postgresql://127.0.0.1:$DB_PORT/retailviya_autotest" ${GRADLE_CMD:-./gradlew} test)
(cd "$ROOT/web" && { [[ -d node_modules ]] || npm ci; } && npm test && npm run build)
if [[ $was_running == 0 ]]; then db_stop; fi
echo "All tests passed."
