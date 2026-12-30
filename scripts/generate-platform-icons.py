#!/usr/bin/env python3
"""Generate Electron installer icons from the HELIX website's master logo."""

from __future__ import annotations

import argparse
import subprocess
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "public" / "helix-logo.jpg"
OUTPUT = ROOT / "assets"


def master_icon() -> Image.Image:
    if not SOURCE.is_file():
        raise SystemExit(f"Missing master logo: {SOURCE}")
    image = Image.open(SOURCE).convert("RGBA")
    side = int(min(image.width, image.height) * 0.72)
    left = (image.width - side) // 2
    top = (image.height - side) // 2
    return image.crop((left, top, left + side, top + side))


def make_windows(image: Image.Image) -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    image.resize((1024, 1024), Image.Resampling.LANCZOS).save(
        OUTPUT / "helix.ico",
        format="ICO",
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)],
    )


def make_linux(image: Image.Image) -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    image.resize((512, 512), Image.Resampling.LANCZOS).save(OUTPUT / "helix.png", format="PNG")


def make_macos(image: Image.Image) -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    make_linux(image)  # Also used by BrowserWindow as the in-app window icon.
    iconset = OUTPUT / "helix.iconset"
    iconset.mkdir(parents=True, exist_ok=True)
    for size in (16, 32, 128, 256, 512):
        normal = image.resize((size, size), Image.Resampling.LANCZOS)
        normal.save(iconset / f"icon_{size}x{size}.png", format="PNG")
        doubled = image.resize((size * 2, size * 2), Image.Resampling.LANCZOS)
        doubled.save(iconset / f"icon_{size}x{size}@2x.png", format="PNG")
    subprocess.run(
        ["iconutil", "-c", "icns", str(iconset), "-o", str(OUTPUT / "helix.icns")],
        check=True,
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--platform", choices=("windows", "linux", "macos"), required=True)
    args = parser.parse_args()
    image = master_icon()
    if args.platform == "windows":
        make_windows(image)
    elif args.platform == "linux":
        make_linux(image)
    else:
        make_macos(image)
    print(f"Generated HELIX {args.platform} installer icon(s) from {SOURCE.name}")


if __name__ == "__main__":
    main()
