#!/usr/bin/env bash
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
load_env
if ! native; then compose ps; exit; fi
for p in backend web; do
  [[ "$p" == web && "$ENV_NAME" == test ]] && continue
  if alive "$p"; then echo "$p: running (pid $(cat "$RUN_DIR/$p.pid"), log $RUN_DIR/$p.log)"; else echo "$p: stopped"; fi
done
curl -fsS "http://127.0.0.1:$APP_PORT/actuator/health" 2>/dev/null && echo || echo "health: not reachable"
