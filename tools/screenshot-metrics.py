#!/usr/bin/env python3
"""Measure a screenshot of the Immersive look: what the picture actually contains.

Reads a PNG written by `tools/screenshots.sh` and prints facts a reviewer can hold against a spec
without seeing the image: where the artwork's band ends, what colour it has, whether the picture
runs to the screen's left and right edges (or a page ground sits beside it), what colour the play
control is, and the bounding boxes of the bright (white-ish) regions in the lower third.

Usage:
    python3 tools/screenshot-metrics.py app/build/screenshots/player-fullbleed.png
    python3 tools/screenshot-metrics.py app/build/screenshots/*.png --json

Only Pillow is needed (the image tooling the project already uses).
"""

from __future__ import annotations

import argparse
import json
import math
import sys
from collections import deque

from PIL import Image, ImageMath

# The artwork is measured on 8×8 px blocks ("blocks"). A block is picture when it carries colour,
# is brighter than a dark page, or is textured (a photograph has grain; a wash and a black page do
# not). The artwork is the run of rows at the top made mostly of picture blocks.
BLOCK = 8
COLOUR_SPREAD = 18
BRIGHT_BLOCK = 70
TEXTURE = 6.0
# A row belongs to the artwork while this share of it is picture...
PICTURE_ROW = 0.15
# ...and has ended after this many rows below that (a sleeve's own dark passages are shorter).
ART_GAP = 40
# A connected region of picture-blocks smaller than this many blocks is a row's thumbnail, not
# the page's picture.
MIN_ART_BLOCKS = 40
# A connected bright region smaller than this (in full-resolution pixels) is a glyph, not a block.
MIN_BLOB = 120
# "White-ish": every channel at least this bright.
BRIGHT = 200
# Something at least this tall is a control rather than a line of text.
CONTROL_HEIGHT = 40

PICTURE, PLANE, EDGE, TEXT = "picture", "plane", "edge", "text"


def luminance(pixel) -> float:
    return 0.2126 * pixel[0] + 0.7152 * pixel[1] + 0.0722 * pixel[2]


def hexcolor(rgb) -> str:
    return "#%02x%02x%02x" % tuple(int(round(max(0, min(255, c)))) for c in rgb)


def block_stats(img: Image.Image) -> tuple:
    """For each block: its mean colour and its standard deviation of luminance."""
    rgb = img.convert("RGB")
    w, h = rgb.size
    bw, bh = max(1, w // BLOCK), max(1, h // BLOCK)
    colours = list(rgb.resize((bw, bh), Image.BOX).getdata())
    grey = rgb.convert("L").convert("F")
    square = ImageMath.eval("a*a", a=grey)
    mean = list(grey.resize((bw, bh), Image.BOX).getdata())
    mean_square = list(square.resize((bw, bh), Image.BOX).getdata())
    texture = [math.sqrt(max(0.0, mean_square[i] - mean[i] * mean[i])) for i in range(bw * bh)]
    return colours, texture, bw, bh


def artwork_component(colours: list, texture: list, bw: int, bh: int) -> set | None:
    """The largest connected region of picture blocks that reaches the top of the screen."""
    mask = [[False] * bw for _ in range(bh)]
    for y in range(bh):
        for x in range(bw):
            r, g, b = colours[y * bw + x]
            mask[y][x] = (max(r, g, b) - min(r, g, b)) > COLOUR_SPREAD or luminance((r, g, b)) > BRIGHT_BLOCK or texture[y * bw + x] >= TEXTURE

    seen = [[False] * bw for _ in range(bh)]
    best = None
    for sy in range(bh):
        for sx in range(bw):
            if seen[sy][sx] or not mask[sy][sx]:
                continue
            queue = deque([(sx, sy)])
            seen[sy][sx] = True
            blocks = set()
            min_y = sy
            while queue:
                cx, cy = queue.popleft()
                blocks.add((cx, cy))
                min_y = min(min_y, cy)
                for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                    if 0 <= nx < bw and 0 <= ny < bh and not seen[ny][nx] and mask[ny][nx]:
                        seen[ny][nx] = True
                        queue.append((nx, ny))
            # Only a region that starts near the top can be the page's picture.
            if len(blocks) < 2 * MIN_ART_BLOCKS or min_y > bh * 0.3:
                continue
            if best is None or len(blocks) > len(best):
                best = blocks
    return best


def band_extent(blocks: set, block: int, bh: int) -> tuple:
    """Where the picture starts and ends across the screen: the rows most of its width fills."""
    min_y = min(y for _, y in blocks)
    max_y = max(y for _, y in blocks)
    min_x = min(x for x, _ in blocks)
    max_x = max(x for x, _ in blocks)
    width = max_x - min_x + 1

    start = end = min_y
    for y in range(min_y, max_y + 1):
        covered = sum(1 for x in range(min_x, max_x + 1) if (x, y) in blocks) / width
        if covered >= 0.5:
            end = y
        elif y - end > 6:
            break
    return start * block, min((end + 1) * block, bh * block)


def sleeve_span(img: Image.Image, y0: int, y1: int) -> dict:
    """How far across the picture runs: the columns that are as bright as its brightest part.

    A sleeve is much brighter than the ground it sits on (a wash or the black page), so the
    columns of its own plateau are its left and right edges.
    """
    w, h = img.size
    band = img.crop((0, y0, w, max(y0 + 1, y1))).convert("L")
    bw = max(1, w // BLOCK)
    bh = max(1, band.size[1] // BLOCK)
    small = band.resize((bw, bh), Image.BOX)
    data = list(small.getdata())
    columns = [sum(data[y * bw + x] for y in range(bh)) / bh for x in range(bw)]
    peak = max(columns) if columns else 0
    if peak < 20:
        return {"left": 0, "right": w - 1, "peak_luminance": round(peak, 1)}
    wide = [x for x, value in enumerate(columns) if value >= 0.9 * peak]
    left = min(wide) * BLOCK if wide else 0
    right = min((max(wide) + 1) * BLOCK, w - 1) if wide else w - 1
    return {
        "left": left,
        "right": right,
        "peak_luminance": round(peak, 1),
        "edge_luminance": [round(columns[0], 1), round(columns[-1], 1)],
    }


def block_colour(colours: list, bw: int, x: int, y: int):
    return colours[y * bw + x]


def region_mean(img: Image.Image, box) -> str:
    x0, y0, x1, y1 = [int(v) for v in box]
    if x1 - x0 < 1 or y1 - y0 < 1:
        return "#000000"
    region = img.crop((x0, y0, x1, y1)).resize((12, 12))
    return hexcolor(tuple(sum(region.getpixel((x, y))[c] for x in range(12) for y in range(12)) / 144 for c in range(3)))


def edge_report(img: Image.Image, colours: list, texture: list, bw: int, bh: int, end: int, ground: str) -> dict:
    """What sits at x=0 and x=width inside the artwork's band: the picture itself, or a ground."""
    w, h = img.size
    end = max(end, 1)
    strip = 4  # blocks: 32 px at each side

    def side(xs) -> dict:
        blocks = [(x, y) for y in range(0, end + 1, max(1, end // 20)) for x in xs]
        if not blocks:
            return {}
        rgb = [block_colour(colours, bw, x, y) for x, y in blocks]
        picture = sum(
            1 for (x, y), c in zip(blocks, rgb)
            if (max(c) - min(c)) > COLOUR_SPREAD or luminance(c) > BRIGHT_BLOCK or texture[y * bw + x] >= TEXTURE
        )
        mean = tuple(sum(c[i] for c in rgb) / len(rgb) for i in range(3))
        ground_rgb = tuple(int(ground[i:i + 2], 16) for i in (1, 3, 5))
        distance = sum(abs(mean[i] - ground_rgb[i]) for i in range(3))
        return {
            "mean_colour": hexcolor(mean),
            "picture_share": round(picture / len(blocks), 2),
            "distance_from_ground": round(distance, 1),
        }

    return {
        "left": side(range(min(strip, bw))),
        "right": side(range(max(0, bw - strip), bw)),
    }


def fade_end(img: Image.Image, from_y: int, ground: tuple) -> int:
    """The last row from [from_y] down still coloured differently from the page ground.

    A full-bleed sleeve is drawn under the controls and dissolves into the page; this finds where
    that dissolve is complete, which the plateau alone cannot see.
    """
    w, h = img.size
    ground_rgb = tuple(int(ground[i:i + 2], 16) for i in (1, 3, 5))
    end = from_y
    quiet = 0
    for y in range(from_y, h, BLOCK):
        row = img.crop((0, y, w, min(y + BLOCK, h))).resize((16, 1))
        mean = tuple(sum(row.getpixel((x, 0))[c] for x in range(16)) / 16 for c in range(3))
        distance = sum(abs(mean[c] - ground_rgb[c]) for c in range(3))
        if distance > 30:
            end = min(y + BLOCK, h - 1)
            quiet = 0
        else:
            quiet += 1
            if quiet * BLOCK > 120:
                break
    return end


def blobs(img: Image.Image, box, predicate, min_area: int, scale: int = 2) -> list:
    """Connected regions of pixels satisfying [predicate], as bounding boxes in image coordinates."""
    region = img.crop(box).convert("RGB")
    rw, rh = region.size
    sw, sh = rw // scale, rh // scale
    small = region.resize((sw, sh))
    data = small.load()

    seen = bytearray(sw * sh)
    found = []
    for sy in range(sh):
        for sx in range(sw):
            if seen[sy * sw + sx] or not predicate(data[sx, sy]):
                continue
            queue = deque([(sx, sy)])
            seen[sy * sw + sx] = 1
            min_x = max_x = sx
            min_y = max_y = sy
            count = 0
            r_sum = g_sum = b_sum = 0
            while queue:
                cx, cy = queue.popleft()
                count += 1
                pixel = data[cx, cy]
                r_sum += pixel[0]
                g_sum += pixel[1]
                b_sum += pixel[2]
                min_x, max_x = min(min_x, cx), max(max_x, cx)
                min_y, max_y = min(min_y, cy), max(max_y, cy)
                for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                    if 0 <= nx < sw and 0 <= ny < sh and not seen[ny * sw + nx] and predicate(data[nx, ny]):
                        seen[ny * sw + nx] = 1
                        queue.append((nx, ny))
            area = count * scale * scale
            if area < min_area:
                continue
            found.append({
                "box": [box[0] + min_x * scale, box[1] + min_y * scale, box[0] + (max_x + 1) * scale, box[1] + (max_y + 1) * scale],
                "area": area,
                "colour": hexcolor((r_sum / count, g_sum / count, b_sum / count)),
            })
    found.sort(key=lambda b: b["area"], reverse=True)
    return found


def cluster_rows(blobs_: list, tolerance: int = 12) -> list:
    """Bright scattered glyphs that sit on one line (a control's label) read as one row."""
    rows = []
    for blob in blobs_:
        y0, y1 = blob["box"][1], blob["box"][3]
        for row in rows:
            if not (y1 < row["y0"] - tolerance or y0 > row["y1"] + tolerance):
                row["y0"] = min(row["y0"], y0)
                row["y1"] = max(row["y1"], y1)
                row["x0"] = min(row["x0"], blob["box"][0])
                row["x1"] = max(row["x1"], blob["box"][2])
                row["count"] += 1
                break
        else:
            rows.append({"y0": y0, "y1": y1, "x0": blob["box"][0], "x1": blob["box"][2], "count": 1})
    rows.sort(key=lambda r: r["y0"])
    return rows


def is_bright(pixel) -> bool:
    return min(pixel[0], pixel[1], pixel[2]) >= BRIGHT


def play_control(candidates: list, width: int, height: int) -> dict | None:
    """The play button among the bright blocks: a control-sized block, the largest, then centred."""
    controls = [b for b in candidates if b["box"][3] - b["box"][1] >= CONTROL_HEIGHT]
    if not controls:
        return None

    def score(b):
        x0, y0, x1, y1 = b["box"]
        # A play button sits on the centre line: that matters more than a bigger glyph elsewhere.
        centred = abs((x0 + x1) // 2 - width // 2) < width // 6
        return (centred, b["area"])

    best = max(controls, key=score)
    x0, y0, x1, y1 = best["box"]
    best = dict(best)
    best["shape"] = "capsule" if (x1 - x0) > 2.2 * (y1 - y0) else ("icon" if (x1 - x0) < 1.3 * (y1 - y0) else "block")
    best["centre_x"] = (x0 + x1) // 2
    best["centred"] = abs((x0 + x1) // 2 - width // 2) < width // 6
    best["y_as_fraction"] = round((y0 + y1) / 2 / height, 3)
    return best


def analyse(path: str) -> dict:
    img = Image.open(path).convert("RGB")
    w, h = img.size

    ground = region_mean(img, (0, int(h * 0.94), w, h))
    colours, texture, bw, bh = block_stats(img)
    blocks = artwork_component(colours, texture, bw, bh)

    artwork = None
    if blocks:
        y0, y1 = band_extent(blocks, BLOCK, bh)
        span = sleeve_span(img, y0, y1)
        artwork = {
            "fades_out_y": fade_end(img, y1, ground),
            "starts_y": y0,
            "ends_y": y1,
            "ends_fraction": round(y1 / h, 3),
            "mean_colour": region_mean(img, (span["left"], y0, span["right"], y1)),
            "sleeve_left": span["left"],
            "sleeve_right": span["right"],
            "reaches_left": span["left"] <= 2,
            "reaches_right": span["right"] >= w - 3,
            "peak_luminance": span["peak_luminance"],
            "edge_luminance": span["edge_luminance"],
        }

    white_blocks = blobs(img, (0, 0, w, h), is_bright, MIN_BLOB)
    play = play_control(white_blocks, w, h)

    lower_bright = blobs(img, (0, int(h * 2 / 3), w, h), is_bright, MIN_BLOB)

    return {
        "file": path,
        "size": [w, h],
        "page_ground": ground,
        "artwork": artwork,
        "play_control": play,
        "bright_lower_third": lower_bright[:12],
        "bright_rows_lower_third": cluster_rows(lower_bright)[:12],
    }


def summary(m: dict) -> str:
    w, h = m["size"]
    lines = [f"{m['file']}: {w}×{h}, page ground {m['page_ground']}"]

    art = m["artwork"]
    if art:
        edges = []
        if art["reaches_left"]:
            edges.append("reaches the left edge")
        else:
            edges.append(f"inset {art['sleeve_left']} px from the left")
        if art["reaches_right"]:
            edges.append("reaches the right edge")
        else:
            edges.append(f"inset {w - 1 - art['sleeve_right']} px from the right")
        lines.append(
            f"Artwork: y {art['starts_y']}–{art['ends_y']} ({art['ends_fraction'] * 100:.0f}% of the height down), "
            f"x {art['sleeve_left']}–{art['sleeve_right']}, mean {art['mean_colour']}; {', '.join(edges)}"
        )
        if art["fades_out_y"] > art["ends_y"]:
            lines.append(f"  it dissolves into the page by y {art['fades_out_y']} ({art['fades_out_y'] / h * 100:.0f}% of the height)")
        lines.append(
            f"  brightness of the picture's plateau: {art['peak_luminance']:.0f}/255; "
            f"the screen's own edges read {art['edge_luminance'][0]:.0f} (left) and {art['edge_luminance'][1]:.0f} (right)"
        )
    else:
        lines.append("Artwork: none found at the top of the screen")

    play = m["play_control"]
    if play:
        x0, y0, x1, y1 = play["box"]
        where = "on the centre line" if play["centred"] else f"off centre (middle x {play['centre_x']})"
        lines.append(
            f"Play control: {play['colour']} {play['shape']} at x {x0}–{x1}, y {y0}–{y1} "
            f"({x1 - x0}×{y1 - y0} px, {play['y_as_fraction'] * 100:.0f}% down the screen, {where})"
        )
    else:
        lines.append("Play control: no near-white control-sized block found")

    rows = m["bright_rows_lower_third"]
    if rows:
        lines.append("Bright elements in the lower third (lines of glyphs and blocks, top to bottom):")
        for row in rows:
            lines.append(f"  - y {row['y0']}–{row['y1']}, x {row['x0']}–{row['x1']}, {row['count']} piece(s)")
    else:
        lines.append("Bright elements in the lower third: none")
    return "\n".join(lines)


def main(argv: list) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("images", nargs="+", help="PNG files written by tools/screenshots.sh")
    parser.add_argument("--json", action="store_true", help="print the measurements as JSON instead of a summary")
    args = parser.parse_args(argv)

    failed = False
    for path in args.images:
        try:
            measured = analyse(path)
        except (OSError, ValueError) as error:
            print(f"{path}: {error}", file=sys.stderr)
            failed = True
            continue
        print(json.dumps(measured, indent=2) if args.json else summary(measured))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
