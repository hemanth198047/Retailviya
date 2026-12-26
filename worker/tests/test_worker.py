"""Real image processing and real OCR; only Ollama is replaced, because CI has no GPU or vision model."""
import json
import sys
from pathlib import Path

import pytest
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import describe  # noqa: E402
import imaging  # noqa: E402
import retail_worker  # noqa: E402


def product_photo():
    image = Image.new("RGB", (1200, 1200), (236, 234, 230))
    draw = ImageDraw.Draw(image)
    draw.ellipse((450, 250, 750, 550), fill=(170, 40, 40))
    draw.rectangle((400, 500, 800, 950), fill=(150, 35, 35))
    for y in range(520, 940, 30):
        draw.line((410, y, 790, y), fill=(240, 200, 90), width=6)
    return image


def test_removes_the_background_without_repainting_the_product():
    image = product_photo()
    rgba, alpha, warning = imaging.remove_background(image)
    assert rgba.size == image.size
    assert alpha[700, 600] > 0.9 and alpha[50, 50] < 0.1
    assert rgba.getpixel((600, 700))[:3] == image.getpixel((600, 700))
    assert warning is None


def test_flags_blur_darkness_and_a_clipped_product():
    sharp = imaging.quality(product_photo())
    blurred = imaging.quality(product_photo().filter(ImageFilter.GaussianBlur(12)))
    assert blurred["sharpness"] < sharp["sharpness"]
    assert any("blurred" in i for i in blurred["issues"])
    assert any("dark" in i for i in imaging.quality(Image.new("RGB", (1200, 1200), (10, 10, 10)))["issues"])
    import numpy as np
    alpha = np.zeros((100, 100), dtype=np.float32)
    alpha[30:70, 0:50] = 1
    assert any("edge" in i for i in imaging.quality(product_photo(), alpha)["issues"])


def test_blank_picture_gets_a_cutout_warning():
    import numpy as np
    assert imaging.cutout_warning(np.zeros((10, 10))) is not None
    assert imaging.cutout_warning(np.ones((10, 10))) is not None


@pytest.mark.skipif(not imaging.ocr_available(), reason="Tesseract is not installed")
def test_reads_a_price_label():
    image = Image.new("RGB", (900, 260), "white")
    ImageDraw.Draw(image).text((40, 70), "MRP Rs. 499.00", fill="black", font=ImageFont.load_default(size=90))
    assert imaging.find_mrp(imaging.read_text(image)) == 499.0


@pytest.mark.parametrize("text,expected", [
    ("MRP: ₹1,299", 1299.0), ("M.R.P. Rs 75.50 incl. of all taxes", 75.5), ("MRP 100\nMRP 120", None),
    ("Price 40", None), ("Model MRPX 9000", None), ("", None),
])
def test_mrp_only_when_unambiguous(text, expected):
    assert imaging.find_mrp(text) == expected


@pytest.mark.parametrize("content", ["not json", "[]", '{"title":1,"description":"","category":""}',
                                     '{"title":" ","description":"x","category":""}'])
def test_rejects_malformed_model_output(content):
    with pytest.raises(ValueError):
        describe.validate(content)


def test_sends_photos_to_ollama_and_bounds_the_answer(monkeypatch):
    sent = {}

    class Reply:
        ok = True

        def json(self):
            return {"message": {"content": json.dumps({"title": "T" * 500, "description": "d", "category": "Idols"})}}

    monkeypatch.setattr(describe.requests, "post", lambda url, **kw: sent.update(url=url, **kw) or Reply())
    result = describe.describe("http://x", "m", [b"abc"], ["Idols"])
    assert len(result["title"]) == 200
    assert sent["json"]["messages"][0]["images"] == ["YWJj"]
    assert "Idols" in sent["json"]["messages"][0]["content"]


def test_refuses_to_send_the_token_over_plain_http(tmp_path, monkeypatch):
    monkeypatch.delenv("SERVER_URL", raising=False)
    env = tmp_path / "worker.env"
    env.write_text("SERVER_URL=http://shop.example\nWORKER_TOKEN=t\n")
    with pytest.raises(SystemExit):
        retail_worker.load_config(env)
