"""Times each step on real photographs: python benchmark.py photo1.jpg photo2.jpg ..."""
import sys
import time

from PIL import Image

import describe as vision
import imaging
from retail_worker import gpu_info

if len(sys.argv) < 2:
    sys.exit(__doc__)
imaging.session()
print("GPU:", gpu_info() or "none")
for path in sys.argv[1:]:
    image = Image.open(path).convert("RGB")
    image.thumbnail((1600, 1600))
    timings = {}
    start = time.monotonic()
    imaging.remove_background(image)
    timings["background"] = time.monotonic() - start
    start = time.monotonic()
    imaging.read_text(image)
    timings["ocr"] = time.monotonic() - start
    if vision.model_available("http://127.0.0.1:11434", "qwen3-vl:8b"):
        with open(path, "rb") as f:
            data = f.read()
        start = time.monotonic()
        vision.describe("http://127.0.0.1:11434", "qwen3-vl:8b", [data], [])
        timings["describe"] = time.monotonic() - start
    print(path, image.size, " ".join(f"{k}={v:.2f}s" for k, v in timings.items()))
