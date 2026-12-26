#!/usr/bin/env bash
source "$(dirname "$0")/lib.sh"
RUN_DIR="$ROOT/.runtime/ai"
W="$ROOT/worker"
[[ -x "$W/.venv/bin/python" && -f "$W/worker.env" ]] || die "Run scripts/ai-setup.sh first."
spawn worker "$W" "$W/.venv/bin/python" "$W/retail_worker.py"
sleep 3
alive worker || { tail -n 20 "$RUN_DIR/worker.log" >&2; die "The AI worker did not start."; }
echo "AI worker is running. Log: $RUN_DIR/worker.log"
