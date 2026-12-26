# Local AI worker set-up

The worker runs on your own computer and only connects outwards to the server. No router ports are opened.

## Windows 10 or 11
1. Install Python 3.12 or 3.13 (tick "Add to PATH").
2. Install Tesseract OCR (the UB Mannheim installer) to `C:\Program Files\Tesseract-OCR`. Without it, labels are not read.
3. Install Ollama, then run `ollama pull qwen3-vl:8b` (about 6 GB). Without it, names and descriptions wait in the queue.
4. In the app: Settings, AI workers, Pair a worker. Copy the token.
5. `.\scripts\ai-setup.ps1`, give the server address and token, then `.\scripts\ai-start.ps1`. Stop with `.\scripts\ai-stop.ps1`.

Linux and macOS use the `.sh` scripts.

## Settings (`worker/worker.env`)
`SERVER_URL` (https, or http on the same computer), `WORKER_TOKEN`, `OLLAMA_URL`, `OLLAMA_MODEL`,
`OCR_LANGUAGES` (for example `eng+kan+hin`), `TESSERACT_CMD`, `CA_BUNDLE` (needed for a self-signed server certificate).

The token is stored in this file as plain text. Keep the computer account private, and remove the worker in Settings
if the computer is lost.

## Behaviour
- One job at a time. Photographs first, then descriptions (queued when a product is sent for review).
- A failed job is retried after 1 and 2 minutes, then listed under Failed.
- Computer off: jobs stay queued. A job left half done is offered again after 5 minutes.
- Background removal runs on the processor. Only Ollama uses the graphics card.
- The worker does not start by itself after a reboot.

## Checking it
`python retail_worker.py --check` reports what is ready. `python benchmark.py photo.jpg` times each step.
