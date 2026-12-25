# Shared by the start, stop, status, backup and restore scripts.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

die() { echo "Error: $*" >&2; exit 1; }
secret() { LC_ALL=C tr -dc 'A-Za-z0-9' < /dev/urandom 2>/dev/null | head -c 32 || true; }

use_env() {
  ENV_NAME="${1:-}"
  case "$ENV_NAME" in dev|test|staging|prod) ;; *) die "usage: $(basename "$0") <dev|test|staging|prod>" ;; esac
  ENV_FILE="$ROOT/deploy/env/$ENV_NAME.env"
  RUN_DIR="$ROOT/.runtime/$ENV_NAME"
}

native() { [[ "$ENV_NAME" == dev || "$ENV_NAME" == test ]]; }

pg_bin() {
  local d
  if command -v initdb >/dev/null; then dirname "$(command -v initdb)"; return; fi
  for d in /usr/lib/postgresql/*/bin /opt/homebrew/opt/postgresql*/bin; do [[ -x "$d/initdb" ]] && { echo "$d"; return; }; done
  return 1
}

create_env() {
  [[ -f "$ENV_FILE" ]] && return
  mkdir -p "$(dirname "$ENV_FILE")"
  umask 077
  {
    echo "POSTGRES_PASSWORD=$(secret)"
    echo "DB_OWNER_PASSWORD=$(secret)"
    echo "DB_APP_PASSWORD=$(secret)"
    echo "ALLOW_REGISTRATION=true"
    case "$ENV_NAME" in
      dev)  printf 'APP_PORT=8080\nWEB_PORT=5173\nDB_PORT=5433\n' ;;
      test) printf 'APP_PORT=8180\nDB_PORT=5434\n' ;;
      staging) printf 'SITE_ADDRESS=localhost\nHTTP_PORT=8081\nHTTPS_PORT=8443\n' ;;
      prod) printf 'SITE_ADDRESS=localhost\nHTTP_PORT=80\nHTTPS_PORT=443\n' ;;
    esac
    if native; then
      if docker info >/dev/null 2>&1; then echo "DB_MODE=docker"; else echo "DB_MODE=local"; fi
    fi
  } > "$ENV_FILE"
  umask 022
  echo "Created $ENV_FILE with new passwords."
}

load_env() {
  [[ -f "$ENV_FILE" ]] || die "$ENV_FILE does not exist. Start the environment first."
  set -a; . "$ENV_FILE"; set +a
}

compose() {
  local file="$ROOT/deploy/compose.yml"
  native && file="$ROOT/deploy/compose.dev.yml"
  docker compose -p "retailviya-$ENV_NAME" --env-file "$ENV_FILE" -f "$file" "$@"
}

# PostgreSQL refuses to run as root, so the local mode switches to the postgres user then.
as_pg() { if [[ $(id -u) -eq 0 ]]; then runuser -u postgres -- "$@"; else "$@"; fi; }
pg_data() { if [[ $(id -u) -eq 0 ]]; then echo "/var/tmp/retailviya-$ENV_NAME-pg"; else echo "$RUN_DIR/pg"; fi; }

db_start() {
  if [[ "$DB_MODE" == docker ]]; then compose up -d --wait db; return; fi
  local bin data
  bin="$(pg_bin)" || die "PostgreSQL was not found. Install it, or set DB_MODE=docker in $ENV_FILE."
  data="$(pg_data)"
  if [[ ! -f "$data/PG_VERSION" ]]; then
    mkdir -p "$data"
    local pw="$data.pw"
    (umask 077; echo "$POSTGRES_PASSWORD" > "$pw")
    if [[ $(id -u) -eq 0 ]]; then chown postgres "$data" "$pw"; fi
    as_pg "$bin/initdb" -D "$data" -U postgres -A scram-sha-256 --pwfile="$pw" >/dev/null
    rm -f "${pw:?}"
  fi
  if ! as_pg "$bin/pg_ctl" -D "$data" status >/dev/null 2>&1; then
    as_pg "$bin/pg_ctl" -D "$data" -w -l "$data/server.log" -o "-p $DB_PORT -h 127.0.0.1 -k ''" start >/dev/null \
      || die "PostgreSQL did not start. See $data/server.log"
  fi
  PGPASSWORD="$POSTGRES_PASSWORD" DB_NAME=retailviya PATH="$bin:$PATH" \
    sh "$ROOT/deploy/db/init-roles.sh" -q -h 127.0.0.1 -p "$DB_PORT" -U postgres -d postgres
}

db_stop() {
  if [[ "$DB_MODE" == docker ]]; then compose stop db; return; fi
  local bin data; bin="$(pg_bin)" || return 0; data="$(pg_data)"
  if [[ -f "$data/PG_VERSION" ]] && as_pg "$bin/pg_ctl" -D "$data" status >/dev/null 2>&1; then
    as_pg "$bin/pg_ctl" -D "$data" -w -m fast stop >/dev/null
  fi
}

# A process counts as ours only if its command line still points into this repository.
alive() {
  local pid_file="$RUN_DIR/$1.pid" pid
  [[ -f "$pid_file" ]] || return 1
  pid="$(cat "$pid_file")"
  kill -0 "$pid" 2>/dev/null && ps -o args= -p "$pid" | grep -qF "$ROOT"
}

spawn() {
  local name="$1" dir="$2"; shift 2
  mkdir -p "$RUN_DIR"
  if alive "$name"; then echo "$name is already running."; return; fi
  (cd "$dir" && { nohup "$@" >"$RUN_DIR/$name.log" 2>&1 </dev/null & echo $! > "$RUN_DIR/$name.pid"; })
}

stop_process() {
  local name="$1" pid i
  if alive "$name"; then
    pid="$(cat "$RUN_DIR/$name.pid")"
    kill "$pid"
    for i in $(seq 1 30); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
    if kill -0 "$pid" 2>/dev/null; then kill -9 "$pid"; fi
    echo "Stopped $name."
  fi
  rm -f "${RUN_DIR:?}/${name:?}.pid"
}

wait_for() {
  local url="$1" name="$2" i
  for i in $(seq 1 90); do
    curl -fsS -o /dev/null "$url" 2>/dev/null && return
    alive "$name" || break
    sleep 1
  done
  tail -n 30 "$RUN_DIR/$name.log" >&2
  die "$name did not start."
}
