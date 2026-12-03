"""Copies the store screenshots to the site and to the fastlane metadata.

    python3 docs/images/screenshot-source/make-site-images.py

Run it after scripts/fetch-screenshots.sh has put new captures in
store/screenshots/. It writes:

- site/assets/leanmark-phone-light.png and leanmark-phone-dark.png:
  store/screenshots/light.png and dark.png scaled to 540 x 960 and reduced
  to 256 colors, as site/README.md describes.
- fastlane/metadata/android/en-US/images/phoneScreenshots/1.png and 2.png:
  byte-for-byte copies of light.png and dark.png.

Needs Python with Pillow.
"""

import pathlib
import shutil

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[3]
STORE = ROOT / "store/screenshots"
SITE = ROOT / "site/assets"
FASTLANE = ROOT / "fastlane/metadata/android/en-US/images/phoneScreenshots"

for index, theme in enumerate(["light", "dark"], start=1):
    source = STORE / f"{theme}.png"
    image = Image.open(source).convert("RGB")
    if image.size != (1080, 1920):
        raise SystemExit(f"{source}: expected 1080 x 1920, found {image.size}")
    small = image.resize((540, 960), Image.LANCZOS).quantize(colors=256, method=Image.MEDIANCUT)
    target = SITE / f"leanmark-phone-{theme}.png"
    small.save(target, optimize=True)
    print(f"{target.relative_to(ROOT)} {target.stat().st_size} bytes")
    copy = FASTLANE / f"{index}.png"
    shutil.copyfile(source, copy)
    print(f"{copy.relative_to(ROOT)} {copy.stat().st_size} bytes")
