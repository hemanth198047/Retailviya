#!/usr/bin/env bash
# Stop an environment. Data is kept.
source "$(dirname "$0")/lib.sh"
use_env "${1:-}"
load_env
if native; then
  stop_process web
  stop_process backend
  db_stop
else
  compose stop
fi
echo "$ENV_NAME is stopped. Its data is kept."
