#!/usr/bin/env python3
"""Builds main.js from src/: the bundle is the files in name order, one blank line apart.

    python3 scripts/build.py          # writes main.js
    python3 scripts/build.py --check  # exits 1 when main.js is not what src/ builds

    python3 scripts/build.py --package [--check]  # write/check the bundle and reproducible ZIP

The published main.js is byte for byte this output, so a reader can rebuild the package they
install and diff it.
"""
import glob
import io
import zipfile
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = sorted(glob.glob(os.path.join(ROOT, "src", "*.js")))
OUT = os.path.join(ROOT, "main.js")
PACKAGE = os.path.join(ROOT, "lossless-flac.zip")
PACKAGE_FILES = ("manifest.json", "main.js", "icon.png", "LICENSE", "README.md")


def build() -> str:
    parts = [open(p, encoding="utf-8").read().rstrip("\n") for p in SRC]
    return "\n\n".join(parts) + "\n"


def package(bundle: str) -> bytes:
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w") as archive:
        for name in PACKAGE_FILES:
            info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            if name == "main.js":
                data = bundle.encode("utf-8")
            else:
                with open(os.path.join(ROOT, name), "rb") as source:
                    data = source.read()
            archive.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    return out.getvalue()


if __name__ == "__main__":
    text = build()
    if "--package" in sys.argv:
        expected = package(text)
        if "--check" in sys.argv:
            with open(PACKAGE, "rb") as current:
                if current.read() != expected:
                    sys.exit("ZIP does not match the reproducible package")
        else:
            with open(PACKAGE, "wb") as target:
                target.write(expected)
    if "--check" in sys.argv:
        current = open(OUT, encoding="utf-8").read()
        if current != text:
            sys.exit("main.js is not what src/ builds: run python3 scripts/build.py")
        print("main.js matches src/ (%d bytes, %d files)" % (len(text), len(SRC)))
    else:
        open(OUT, "w", encoding="utf-8").write(text)
        print("main.js written (%d bytes from %d files)" % (len(text), len(SRC)))
