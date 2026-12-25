#!/usr/bin/env bash
# Back up the database and the photographs of an environment into backups/<env>/<timestamp>/.
# The database must be running.
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
load_env
out="$ROOT/backups/$ENV_NAME/$(date +%Y%m%d-%H%M%S)"
umask 077
mkdir -p "$out"
if ! native; then
  compose exec -T db pg_dump -U postgres -Fc -f /tmp/db.dump retailviya
  compose cp db:/tmp/db.dump "$out/db.dump"
  compose exec -T app tar -C /data -czf /tmp/storage.tgz storage
  compose cp app:/tmp/storage.tgz "$out/storage.tgz"
else
  if [[ "$DB_MODE" == docker ]]; then
    compose exec -T db pg_dump -U postgres -Fc -f /tmp/db.dump retailviya
    compose cp db:/tmp/db.dump "$out/db.dump"
  else
    PGPASSWORD="$POSTGRES_PASSWORD" "$(pg_bin)/pg_dump" -h 127.0.0.1 -p "$DB_PORT" -U postgres -Fc retailviya > "$out/db.dump"
  fi
  mkdir -p "$RUN_DIR/storage"
  tar -C "$RUN_DIR" -czf "$out/storage.tgz" storage
fi
echo "Backup written to $out"
