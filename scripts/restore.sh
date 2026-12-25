#!/usr/bin/env bash
# Replace an environment's database and photographs with a backup. Everything newer is lost.
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
load_env
dir="${2:-}"
[[ -f "$dir/db.dump" && -f "$dir/storage.tgz" ]] || die "usage: restore.sh <env> <backup directory> [--yes]"
dir="$(cd "$dir" && pwd)"
if [[ "${3:-}" != "--yes" ]]; then
  read -r -p "This REPLACES all data in '$ENV_NAME'. Type the environment name to continue: " answer
  [[ "$answer" == "$ENV_NAME" ]] || die "Restore cancelled."
fi

in_db() { compose exec -T db "$@"; }

if ! native; then
  compose stop proxy app
  compose up -d --wait db
else
  stop_process web
  stop_process backend
  db_start
fi

if ! native || [[ "$DB_MODE" == docker ]]; then
  compose cp "$dir/db.dump" db:/tmp/db.dump
  in_db dropdb -U postgres --force retailviya
  in_db createdb -U postgres -O retailviya_owner retailviya
  in_db pg_restore -U postgres --exit-on-error -d retailviya /tmp/db.dump
else
  bin="$(pg_bin)"; conn=(-h 127.0.0.1 -p "$DB_PORT" -U postgres)
  export PGPASSWORD="$POSTGRES_PASSWORD"
  "$bin/dropdb" "${conn[@]}" --force retailviya
  "$bin/createdb" "${conn[@]}" -O retailviya_owner retailviya
  "$bin/pg_restore" "${conn[@]}" --exit-on-error -d retailviya "$dir/db.dump"
fi

if ! native; then
  # Root inside this one-off container: the backup files are readable only by their owner.
  compose run --rm --no-deps --user 0:0 -v "$dir:/backup:ro" --entrypoint sh app \
    -c 'find /data/storage -mindepth 1 -delete && tar -C /data -xzf /backup/storage.tgz && chown -R retailviya /data/storage'
else
  # The current photographs are set aside, not deleted.
  if [[ -d "$RUN_DIR/storage" ]]; then mv "$RUN_DIR/storage" "$RUN_DIR/storage.before-restore-$(date +%s)"; fi
  tar -C "$RUN_DIR" -xzf "$dir/storage.tgz"
fi
echo "Restored. Start it with scripts/start.sh $ENV_NAME"
