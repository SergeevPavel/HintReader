#!/usr/bin/env python3
"""Puts README screenshots into device frames and lays them out (docs/images/*.png).

Frames are Android Studio's device art (Apache 2.0), the ones its "Frame screenshot" uses:
Pixel 9 for the phone (screen 1080x2424) and Pixel Tablet turned to portrait (1600x2560).
Screenshots must have exactly these sizes: take them on the emulators as described in
docs/DEVICE_TESTING.md (README screenshots).

Needs Pillow (e.g. `python3 -m venv /tmp/v && /tmp/v/bin/pip install pillow`).
Usage: frame-screenshots.py <dir with phone-*.png and tablet-*.png> <output dir>
"""
import sys
from pathlib import Path

from PIL import Image, ImageFilter

ART = Path("/Applications/Android Studio.app/Contents/plugins/android/resources/device-art-resources")


def frame(shot: Image.Image, device: str) -> Image.Image:
    back = Image.open(ART / device / "back.webp").convert("RGBA")
    mask = Image.open(ART / device / "mask.webp").convert("RGBA")
    if device == "pixel_9":
        origin = (55, 58)
    else:  # pixel_tablet is landscape (screen 2560x1600 at 119,117): turn it to portrait
        back = back.transpose(Image.Transpose.ROTATE_90)
        mask = mask.transpose(Image.Transpose.ROTATE_90)
        # A quarter turn maps the screen's x range [119, 2679) to y range [W - 2679, W - 119).
        origin = (117, back.height - (119 + 2560))
    if shot.size != mask.size:
        sys.exit(f"{device}: screenshot is {shot.size}, the frame's screen is {mask.size}")
    out = back.copy()
    out.paste(shot.convert("RGBA"), origin)
    out.alpha_composite(mask, origin)
    return out


def shadow(img: Image.Image, radius: int, offset: int) -> Image.Image:
    """The image on a transparent canvas with a soft drop shadow under it."""
    pad = radius * 3
    canvas = Image.new("RGBA", (img.width + 2 * pad, img.height + 2 * pad), (0, 0, 0, 0))
    alpha = img.getchannel("A").point(lambda a: a * 0.35)
    sh = Image.new("RGBA", img.size, (0, 0, 0, 255))
    sh.putalpha(alpha)
    canvas.alpha_composite(sh, (pad, pad + offset))
    canvas = canvas.filter(ImageFilter.GaussianBlur(radius))
    canvas.alpha_composite(img, (pad, pad))
    return canvas


def scaled(img: Image.Image, height: int) -> Image.Image:
    return img.resize((round(img.width * height / img.height), height), Image.Resampling.LANCZOS)


def save(img: Image.Image, path: Path) -> None:
    img = img.crop(img.getbbox())
    img.save(path, optimize=True)
    print(f"{path} {img.size[0]}x{img.size[1]} {path.stat().st_size // 1024} KB")


def main() -> None:
    src, out = Path(sys.argv[1]), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    framed = {}
    for f in sorted(src.glob("*.png")):
        device = "pixel_9" if f.name.startswith("phone-") else "pixel_tablet"
        framed[f.stem] = frame(Image.open(f), device)

    # Hero: the tablet with the phone in front of it, lower right.
    tablet = shadow(scaled(framed["tablet-word"], 1800), 24, 14)
    phone = shadow(scaled(framed["phone-word"], 1330), 24, 14)
    hero = Image.new("RGBA", (tablet.width + phone.width // 2, tablet.height), (0, 0, 0, 0))
    hero.alpha_composite(tablet, (0, 0))
    hero.alpha_composite(phone, (hero.width - phone.width, hero.height - phone.height))
    save(scaled(hero, 1600), out / "hero.png")

    # Single devices for the gallery, all the same height.
    for name in ("phone-library", "tablet-cover", "phone-page"):
        save(scaled(shadow(scaled(framed[name], 1300), 16, 8), 1100), out / f"{name}.png")


if __name__ == "__main__":
    main()
