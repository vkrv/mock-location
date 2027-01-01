#!/usr/bin/env python3
"""Generate the Play hi-res icon and feature graphic from the brand mark."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "fastlane/metadata/android/en-US/images"
TEAL = (15, 110, 107, 255)
SAND = (244, 241, 234, 255)
INK = (16, 32, 39, 255)
WATER = (168, 196, 194, 255)
PARK = (126, 168, 142, 255)
ROAD = (232, 226, 214, 255)


def pin(draw: ImageDraw.ImageDraw, cx: float, cy: float, scale: float, fill=SAND) -> None:
    r = 20 * scale
    top = cy - 20 * scale
    draw.ellipse((cx - r, top - r, cx + r, top + r), fill=fill)
    draw.polygon(
        [
            (cx - r * 0.92, top + r * 0.35),
            (cx + r * 0.92, top + r * 0.35),
            (cx, cy + 40 * scale),
        ],
        fill=fill,
    )
    hole = 8.5 * scale
    draw.ellipse((cx - hole, top - hole, cx + hole, top + hole), fill=TEAL)


def write_icon() -> None:
    image = Image.new("RGB", (512, 512), TEAL[:3])
    draw = ImageDraw.Draw(image)
    pin(draw, 256, 268, 4.6)
    path = OUT / "icon.png"
    image.save(path, "PNG")
    print(f"Wrote {path} {image.size}")


def write_feature() -> None:
    image = Image.new("RGB", (1024, 500), TEAL[:3])
    draw = ImageDraw.Draw(image)
    # Cropped map panel in the center safe area.
    draw.rounded_rectangle((292, 70, 732, 430), radius=36, fill=(244, 241, 234))
    draw.rectangle((312, 96, 712, 404), fill=WATER[:3])
    draw.polygon([(312, 250), (430, 210), (520, 280), (470, 404), (312, 404)], fill=PARK[:3])
    draw.polygon([(560, 96), (712, 96), (712, 210), (620, 180)], fill=PARK[:3])
    draw.line((330, 360, 690, 150), fill=ROAD[:3], width=16)
    draw.line((360, 140, 680, 330), fill=ROAD[:3], width=12)
    pin(draw, 512, 268, 2.4)
    try:
        title_font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 42)
        sub_font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 22)
    except OSError:
        title_font = ImageFont.load_default()
        sub_font = title_font
    draw.text((48, 200), "PinMover", font=title_font, fill=SAND[:3])
    draw.text((48, 256), "Fake GPS Location", font=sub_font, fill=SAND[:3])
    path = OUT / "featureGraphic.png"
    image.save(path, "PNG")
    print(f"Wrote {path} {image.size}")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "phoneScreenshots").mkdir(parents=True, exist_ok=True)
    write_icon()
    write_feature()
