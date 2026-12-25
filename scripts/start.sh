#!/usr/bin/env bash
# Start an environment: dev (hot reload), test (built app, own database), staging or prod (Docker).
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
create_env
load_env

if ! native; then
  docker info >/dev/null 2>&1 || die "Docker is not running."
  compose up -d --build --wait
  port_suffix=""; [[ "$HTTPS_PORT" == 443 ]] || port_suffix=":$HTTPS_PORT"
  echo "$ENV_NAME is running at https://$SITE_ADDRESS$port_suffix"
  exit 0
fi

command -v java >/dev/null || die "Java 21 is required."
command -v npm >/dev/null || die "Node.js 22 is required."
db_start

echo "Building the backend..."
(cd "$ROOT/backend" && ${GRADLE_CMD:-./gradlew} -q bootJar)
[[ -d "$ROOT/web/node_modules" ]] || (cd "$ROOT/web" && npm ci)

mkdir -p "$RUN_DIR"
static_dir=""
if [[ "$ENV_NAME" == test ]]; then
  (cd "$ROOT/web" && npm run build >/dev/null)
  static_dir="$ROOT/web/dist"
fi
# Run a copy, so that rebuilding never changes the jar under a running process.
alive backend || cp "$ROOT/backend/build/libs/retailviya.jar" "$RUN_DIR/retailviya.jar"
DB_URL="jdbc:postgresql://127.0.0.1:$DB_PORT/retailviya" STORAGE_DIR="$RUN_DIR/storage" STATIC_DIR="$static_dir" \
  API_DOCS_ENABLED=true spawn backend "$RUN_DIR" java -jar "$RUN_DIR/retailviya.jar"
wait_for "http://127.0.0.1:$APP_PORT/actuator/health" backend

if [[ "$ENV_NAME" == dev ]]; then
  APP_PORT="$APP_PORT" WEB_PORT="$WEB_PORT" spawn web "$ROOT/web" node "$ROOT/web/node_modules/vite/bin/vite.js" --host
  wait_for "http://127.0.0.1:$WEB_PORT/" web
  echo "dev is running: web http://localhost:$WEB_PORT  API http://localhost:$APP_PORT"
else
  echo "test is running at http://localhost:$APP_PORT"
fi
