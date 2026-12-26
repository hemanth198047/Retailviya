"""Photograph checks, background removal and label reading. Runs entirely on this computer."""
import os
import re
import shutil
from decimal import Decimal
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

os.environ.setdefault("U2NET_HOME", str(Path(__file__).resolve().parent / "models"))

# Starting thresholds, not yet calibrated on real shop photographs.
BLURRED_BELOW = 60.0
DARK_BELOW = 60.0
BRIGHT_ABOVE = 225.0

_session = None


def session():
    global _session
    if _session is None:
        from rembg import new_session
        _session = new_session("u2netp")
    return _session


def remove_background(image: Image.Image):
    """Returns (RGBA image, mask as floats 0..1, warning or None). Product pixels are never repainted."""
    from rembg import remove
    mask = remove(image, session=session(), only_mask=True, post_process_mask=False)
    alpha = np.asarray(mask.convert("L"), dtype=np.float32) / 255.0
    rgba = image.convert("RGBA")
    rgba.putalpha(mask.convert("L"))
    return rgba, alpha, cutout_warning(alpha)


def cutout_warning(alpha: np.ndarray):
    covered = float((alpha > 0.5).mean())
    uncertain = float(((alpha > 0.1) & (alpha < 0.9)).mean())
    if covered < 0.03:
        return "Hardly any product was found. Keep the original."
    if covered > 0.92:
        return "Almost nothing was removed. Keep the original."
    if uncertain > 0.12:
        return "Edges are uncertain (glass, shine or fine detail). Compare carefully."
    return None


def quality(image: Image.Image, alpha=None):
    grey = cv2.cvtColor(np.asarray(image.convert("RGB")), cv2.COLOR_RGB2GRAY)
    longest = max(grey.shape)
    scaled = cv2.resize(grey, None, fx=800 / longest, fy=800 / longest) if longest > 800 else grey
    sharpness = float(cv2.Laplacian(scaled, cv2.CV_64F).var())
    brightness = float(grey.mean())
    issues = []
    if sharpness < BLURRED_BELOW:
        issues.append("May be blurred. Hold still and retake.")
    if brightness < DARK_BELOW:
        issues.append("Too dark. Add light and retake.")
    if brightness > BRIGHT_ABOVE:
        issues.append("Too bright. Reduce light or glare.")
    if longest < 1000:
        issues.append("Low resolution. Use the main camera.")
    if alpha is not None and cutout_warning(alpha) is None:
        solid = alpha > 0.5
        edges = [solid[0, :], solid[-1, :], solid[:, 0], solid[:, -1]]
        if any(edge.mean() > 0.02 for edge in edges):
            issues.append("Product touches the edge. Move back a little.")
        ys, xs = np.nonzero(solid)
        if abs(xs.mean() / solid.shape[1] - 0.5) > 0.2 or abs(ys.mean() / solid.shape[0] - 0.5) > 0.2:
            issues.append("Product is off centre.")
    return {"sharpness": round(sharpness, 1), "brightness": round(brightness, 1), "issues": issues}


def ocr_available():
    return bool(os.environ.get("TESSERACT_CMD") or shutil.which("tesseract"))


def read_text(image: Image.Image, languages="eng"):
    if not ocr_available():
        return ""
    import pytesseract
    if os.environ.get("TESSERACT_CMD"):
        pytesseract.pytesseract.tesseract_cmd = os.environ["TESSERACT_CMD"]
    text = pytesseract.image_to_string(image.convert("L"), lang=languages, timeout=60)
    return "\n".join(line.strip() for line in text.splitlines() if line.strip())[:4000]


MRP = re.compile(r"\bM\s*\.?\s*R\s*\.?\s*P\b[^0-9\n]{0,25}((?:\d{1,3}(?:,\d{2,3})+|\d+)(?:\.\d{1,2})?)", re.IGNORECASE)


def find_mrp(text: str):
    """An MRP only when the label states exactly one. It is still a proposal for a person to check."""
    values = {Decimal(v.replace(",", "")) for v in MRP.findall(text)}
    values = {v for v in values if 0 < v <= 10_000_000}
    return float(values.pop()) if len(values) == 1 else None
