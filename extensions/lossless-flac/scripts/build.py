#!/usr/bin/env python3
"""Builds main.js from src/: the bundle is the files in name order, one blank line apart.

    python3 scripts/build.py          # writes main.js
    python3 scripts/build.py --check  # exits 1 when main.js is not what src/ builds

The published main.js is byte for byte this output, so a reader can rebuild the package they
install and diff it.
"""
import glob
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = sorted(glob.glob(os.path.join(ROOT, "src", "*.js")))
OUT = os.path.join(ROOT, "main.js")


def build() -> str:
    parts = [open(p, encoding="utf-8").read().rstrip("\n") for p in SRC]
    return "\n\n".join(parts) + "\n"


if __name__ == "__main__":
    text = build()
    if "--check" in sys.argv:
        current = open(OUT, encoding="utf-8").read()
        if current != text:
            sys.exit("main.js is not what src/ builds: run python3 scripts/build.py")
        print("main.js matches src/ (%d bytes, %d files)" % (len(text), len(SRC)))
    else:
        open(OUT, "w", encoding="utf-8").write(text)
        print("main.js written (%d bytes from %d files)" % (len(text), len(SRC)))
