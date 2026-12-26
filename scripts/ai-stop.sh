#!/usr/bin/env bash
source "$(dirname "$0")/lib.sh"
RUN_DIR="$ROOT/.runtime/ai"
stop_process worker
echo "AI worker is stopped. Waiting jobs stay queued on the server."
