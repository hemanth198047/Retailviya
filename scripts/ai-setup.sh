#!/usr/bin/env bash
# One-time set-up of the local AI worker on Linux or macOS. Needs Python 3.12 or 3.13.
source "$(dirname "$0")/lib.sh"
W="$ROOT/worker"
python3 -c 'import sys; sys.exit(0 if (3,12) <= sys.version_info < (3,14) else 1)' || die "Python 3.12 or 3.13 is required."
[[ -x "$W/.venv/bin/python" ]] || python3 -m venv "$W/.venv"
"$W/.venv/bin/python" -m pip install -q -r "$W/requirements.txt"
if [[ ! -f "$W/worker.env" || "${1:-}" == "--pair" ]]; then
  url="${SERVER_URL:-}"; token="${WORKER_TOKEN:-}"
  [[ -n "$url" ]] || read -r -p "Server address (for example https://localhost): " url
  [[ -n "$token" ]] || { read -r -s -p "Worker token (Settings, AI workers): " token; echo; }
  (umask 077; printf 'SERVER_URL=%s\nWORKER_TOKEN=%s\n' "$url" "$token" > "$W/worker.env")
fi
"$W/.venv/bin/python" "$W/retail_worker.py" --check
echo "Set-up finished. Start the worker with scripts/ai-start.sh"
