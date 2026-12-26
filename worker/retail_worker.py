"""The retailer's local AI worker. It only makes outgoing requests, one job at a time."""
import io
import json
import logging
import os
import shutil
import subprocess
import sys
import threading
import time
from pathlib import Path
from urllib.parse import urlparse

import requests
from PIL import Image

import describe as vision
import imaging

log = logging.getLogger("worker")
HERE = Path(__file__).resolve().parent


class Revoked(Exception):
    pass


def load_config(path=HERE / "worker.env"):
    config = {"OLLAMA_URL": "http://127.0.0.1:11434", "OLLAMA_MODEL": "qwen3-vl:8b", "OCR_LANGUAGES": "eng"}
    if path.exists():
        for line in path.read_text(encoding="utf-8-sig").splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                key, value = line.split("=", 1)
                config[key.strip()] = value.strip()
    config.update({k: v for k, v in os.environ.items() if k in (*config, "SERVER_URL", "WORKER_TOKEN", "CA_BUNDLE")})
    for key in ("SERVER_URL", "WORKER_TOKEN"):
        if not config.get(key):
            sys.exit(f"{key} is not set. Run scripts/ai-setup first.")
    url = urlparse(config["SERVER_URL"])
    if url.scheme != "https" and url.hostname not in ("localhost", "127.0.0.1", "::1"):
        sys.exit("SERVER_URL must use https, so the worker token is never sent in the clear.")
    if config.get("TESSERACT_CMD"):
        os.environ["TESSERACT_CMD"] = config["TESSERACT_CMD"]
    return config


def gpu_info():
    if not shutil.which("nvidia-smi"):
        return None
    try:
        out = subprocess.run(["nvidia-smi", "--query-gpu=name,memory.used,memory.total", "--format=csv,noheader"],
                             capture_output=True, text=True, timeout=10, check=True).stdout.strip()
        return out[:200] or None
    except (subprocess.SubprocessError, OSError):
        return None


class Worker:
    def __init__(self, config):
        self.config = config
        self.base = config["SERVER_URL"].rstrip("/") + "/api/worker/v1"
        self.http = requests.Session()
        self.http.headers.update({"Authorization": f"Bearer {config['WORKER_TOKEN']}", "X-Requested-With": "retailviya"})
        if config.get("CA_BUNDLE"):
            self.http.verify = config["CA_BUNDLE"]

    def call(self, method, path, **kwargs):
        response = self.http.request(method, self.base + path, timeout=120, allow_redirects=False,
                                     verify=self.http.verify, **kwargs)
        if response.status_code == 401:
            raise Revoked()
        response.raise_for_status()
        return response

    def capabilities(self):
        kinds = ["PHOTO"]
        if vision.model_available(self.config["OLLAMA_URL"], self.config["OLLAMA_MODEL"]):
            kinds.append("DESCRIBE")
        return kinds

    def run_once(self):
        """Claims and finishes at most one job. Returns False when there was nothing to do."""
        if shutil.disk_usage(HERE).free < 500_000_000:
            log.warning("Less than 500 MB of disk space is free; not taking work.")
            return False
        response = self.call("POST", "/claim", json={"kinds": self.capabilities(), "gpu": gpu_info()})
        if response.status_code == 204:
            return False
        job = response.json()
        log.info("Job %s %s", job["id"], job["kind"])
        done = threading.Event()
        beat = threading.Thread(target=self.heartbeat, args=(job["id"], done), daemon=True)
        beat.start()
        try:
            result, cutout = self.process(job)
            files = {"result": (None, json.dumps(result), "application/json")}
            if cutout:
                files["cutout"] = ("cutout.png", cutout, "image/png")
            self.call("POST", f"/jobs/{job['id']}/result", files=files)
            log.info("Job %s done in %d ms", job["id"], result["durationMs"])
        except Revoked:
            raise
        except Exception as error:  # reported to the server, which decides whether to retry
            log.exception("Job %s failed", job["id"])
            try:
                self.call("POST", f"/jobs/{job['id']}/fail", json={"error": f"{type(error).__name__}: {error}"[:500]})
            except requests.RequestException:
                log.warning("Could not report the failure; the job will be offered again after its lease.")
        finally:
            done.set()
        return True

    def heartbeat(self, job_id, done):
        while not done.wait(60):
            try:
                self.call("POST", f"/jobs/{job_id}/heartbeat")
            except (requests.RequestException, Revoked):
                log.warning("Heartbeat failed for job %s", job_id)

    def process(self, job):
        started = time.monotonic()
        photos = [self.call("GET", f"/jobs/{job['id']}/images/{i}").content for i in job["imageIds"]]
        cutout = None
        if job["kind"] == "PHOTO":
            image = Image.open(io.BytesIO(photos[0])).convert("RGB")
            rgba, alpha, warning = imaging.remove_background(image)
            text = imaging.read_text(image, self.config["OCR_LANGUAGES"])
            report = imaging.quality(image, alpha)
            buffer = io.BytesIO()
            rgba.save(buffer, "PNG")
            cutout = buffer.getvalue()
            result = {"photo": {**report, "ocrText": text, "cutoutWarning": warning, "mrp": imaging.find_mrp(text)}}
        else:
            found = vision.describe(self.config["OLLAMA_URL"], self.config["OLLAMA_MODEL"], photos, job.get("categories", []))
            result = {"description": found, "model": self.config["OLLAMA_MODEL"]}
        result["durationMs"] = int((time.monotonic() - started) * 1000)
        return result, cutout

    def run(self):
        wait = 5
        log.info("Connected to %s. OCR %s.", self.config["SERVER_URL"],
                 "available" if imaging.ocr_available() else "not installed")
        while True:
            try:
                if not self.run_once():
                    time.sleep(10)
                wait = 5
            except Revoked:
                sys.exit("This worker's token is no longer accepted. Pair it again in Settings.")
            except requests.RequestException as error:
                log.warning("Server not reachable (%s). Trying again in %d s.", type(error).__name__, wait)
                time.sleep(wait)
                wait = min(wait * 2, 300)


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    if "--check" in sys.argv:
        imaging.session()
        config = load_config()
        print("Background removal model: ready")
        print("Label reading (Tesseract):", "ready" if imaging.ocr_available() else "not installed")
        ready = vision.model_available(config["OLLAMA_URL"], config["OLLAMA_MODEL"])
        print(f"Vision model {config['OLLAMA_MODEL']}:", "ready" if ready else "not available (names and descriptions wait)")
        print("GPU:", gpu_info() or "none detected")
    else:
        Worker(load_config()).run()
