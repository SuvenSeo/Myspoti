#!/usr/bin/env python3
# Myspoti, GPL-3.0.
# Package the shared Myspoti mark for the desktop launcher and window.
from pathlib import Path
from shutil import copyfile

from PIL import Image

icons = Path(__file__).resolve().parent
brand = icons.parents[2] / "docs" / "brand"
png = brand / "myspoti-logo-512.png"

copyfile(brand / "myspoti-logo.svg", icons / "myspoti.svg")
copyfile(png, icons / "myspoti.png")
copyfile(png, icons.parent / "src" / "main" / "resources" / "myspoti.png")

with Image.open(png) as logo:
    sizes = (16, 24, 32, 48, 64, 128, 256)
    logo.save(icons / "myspoti.ico", sizes=[(size, size) for size in sizes])
