"""Generate the 16x16 block textures for the Xia capital (Erlitou) architectural set.

Outputs (directly into src/main/resources/assets/forgeborneodyssey/textures/block/):
    dark_timber.png       rich dark-brown structural timber, vertical grain
    dark_timber_end.png   dark end-grain rings for the beam ends
    thatch_ridge.png      golden dry-straw ridge thatch (richer than plain thatch.png)
    pale_daub_wall.png    warm pale cream-grey lime/daub plaster
    ridge_rope.png        dark-tan twisted straw rope for the ridge / hip lashings

Also writes an 8x nearest-neighbour contact sheet to tools/dev/out/xia_assets_sheet.png.
Everything is deterministic: pixel layouts are hard-coded / seeded, no runtime randomness.

Usage:  python tools/dev/xia_capital_assets.py
"""
from __future__ import annotations

import os
import random

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", ".."))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "textures", "block")
OUT_DIR = os.path.join(HERE, "out")


def hex_rgb(value: str) -> tuple[int, int, int]:
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def grid_image(rows: list[str], palette: dict[str, str]) -> Image.Image:
    """Build a 16x16 RGBA image from a character grid + palette."""
    assert len(rows) == 16, f"expected 16 rows, got {len(rows)}"
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, f"row {y}: expected 16 columns, got {len(row)}: {row!r}"
        for x, ch in enumerate(row):
            r, g, b = hex_rgb(palette[ch])
            px[x, y] = (r, g, b, 255)
    return img


def columns_to_rows(cols: list[list[int]], palette: list[tuple[int, int, int]]) -> Image.Image:
    """Build a 16x16 image from 16 colour-index columns (top -> bottom)."""
    assert len(cols) == 16
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for x, col in enumerate(cols):
        assert len(col) == 16, f"col {x}: expected 16 entries, got {len(col)}"
        for y, idx in enumerate(col):
            r, g, b = palette[idx]
            px[x, y] = (r, g, b, 255)
    return img


# --------------------------------------------------------------------------------------
# 1. dark_timber.png - saturated dark walnut-brown structural timber, vertical grain.
#    Columns 0..7 read as one complete 8px-wide beam face (the beam model maps its sides to
#    uv [0,0,8,16]); columns 8..15 are a second grain layout so lattice bars / misc slices
#    sample coherent wood.
# --------------------------------------------------------------------------------------
def make_dark_timber() -> Image.Image:
    # index 0..6: deepest pore -> adze highlight
    palette = [
        (34, 19, 12),   # deepest pore / shadow
        (51, 32, 15),   # dark grain line
        (69, 42, 23),   # shaded timber
        (84, 51, 30),   # base dark walnut
        (101, 64, 38),  # lit grain
        (122, 79, 47),  # edge highlight / strong grain
        (143, 96, 58),  # adze highlight
    ]
    # 16 colour-index columns, each 16 px tall. Columns 0..7 = primary beam face with a
    # chamfered left highlight and right shadow edge; columns 8..15 = secondary grain.
    cols = [
        # --- primary 8px face ---
        [4, 4, 5, 4, 4, 4, 3, 4, 4, 5, 4, 4, 4, 3, 4, 4],
        [3, 4, 3, 3, 4, 3, 3, 2, 3, 4, 3, 4, 3, 3, 4, 3],
        [2, 1, 2, 3, 1, 2, 2, 3, 1, 2, 3, 2, 1, 2, 3, 2],
        [4, 5, 4, 4, 3, 4, 5, 4, 4, 3, 4, 4, 5, 4, 4, 4],
        [3, 3, 4, 3, 3, 3, 3, 2, 3, 3, 4, 3, 3, 3, 2, 3],
        [3, 2, 1, 2, 2, 1, 2, 3, 2, 1, 2, 2, 3, 2, 1, 3],
        [4, 4, 3, 5, 4, 4, 3, 4, 5, 4, 4, 3, 4, 5, 4, 4],
        [2, 2, 3, 2, 2, 2, 2, 3, 2, 2, 2, 2, 3, 2, 2, 2],
        # --- secondary 8px face ---
        [3, 4, 3, 3, 4, 3, 3, 3, 4, 3, 3, 4, 3, 3, 3, 4],
        [2, 2, 1, 2, 2, 3, 2, 1, 2, 2, 3, 2, 1, 2, 2, 3],
        [4, 3, 4, 5, 4, 4, 3, 4, 4, 5, 4, 4, 3, 4, 5, 4],
        [3, 3, 2, 3, 3, 4, 3, 3, 2, 3, 3, 4, 3, 3, 2, 3],
        [2, 1, 2, 2, 1, 2, 3, 2, 1, 2, 2, 3, 2, 1, 2, 2],
        [4, 5, 4, 4, 4, 3, 4, 5, 4, 4, 3, 4, 5, 4, 4, 4],
        [3, 2, 3, 3, 3, 3, 2, 3, 3, 4, 3, 3, 2, 3, 3, 3],
        [2, 2, 2, 3, 2, 2, 2, 2, 3, 2, 2, 2, 2, 3, 2, 2],
    ]
    return columns_to_rows(cols, palette)


# --------------------------------------------------------------------------------------
# 2. dark_timber_end.png - dark end-grain rings centred on the 16x16 texture. The beam
#    model maps its 8x8 end faces to uv [4,4,12,12] so the rings sit dead centre.
# --------------------------------------------------------------------------------------
def make_dark_timber_end() -> Image.Image:
    # index -> colour: 0 dark bark rim, 1 heartwood shadow, 2 dark ring, 3 mid ring,
    # 4 light growth ring, 5 sapwood highlight
    palette = [
        (30, 19, 12),
        (42, 26, 15),
        (54, 33, 18),
        (68, 42, 23),
        (86, 55, 31),
        (104, 69, 40),
    ]
    rng = random.Random(20261218)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            dx = x - 7.5
            dy = y - 7.5
            # slightly squared rings: squared radial distance blended with circular
            r = ((dx * dx + dy * dy) ** 0.5) * 0.72 + max(abs(dx), abs(dy)) * 0.28
            if r < 1.15:
                idx = 1
            elif r < 2.15:
                idx = 4
            elif r < 3.25:
                idx = 3
            elif r < 4.35:
                idx = 2
            elif r < 5.65:
                idx = 4
            elif r < 6.65:
                idx = 3
            elif r < 7.0:
                idx = 2
            elif r < 7.9:
                idx = 3
            elif r < 8.6:
                idx = 2
            else:
                idx = 0
            # organic variation: nudge some pixels one step, deterministic
            if rng.random() < 0.18:
                idx = max(0, min(5, idx + rng.choice((-1, 1))))
            px[x, y] = (*palette[idx], 255)
    # hand-cut radial checking cracks running outward from just outside the pith
    cracks = [
        (9, 6), (10, 6), (10, 5), (11, 5), (11, 4), (12, 3),
        (6, 9), (6, 10), (5, 10), (5, 11), (4, 12),
        (9, 9), (10, 10), (11, 11),
    ]
    for (x, y) in cracks:
        px[x, y] = (*(palette[0] if (x + y) % 3 else palette[1]), 255)
    # clean dark 2x2 heartwood pith (the beam-end face is mapped to uv [4,4,12,12],
    # so this sits dead centre on the rendered end grain)
    for (x, y) in [(7, 7), (8, 7), (7, 8), (8, 8)]:
        px[x, y] = (*palette[1], 255)
    return img


# --------------------------------------------------------------------------------------
# 3. thatch_ridge.png - golden dry-straw strands running vertically (lengthwise along the
#    ridge). Longer, more deliberate straw runs than plain thatch.png, with a deeper
#    shadowed underside so the ridge caps read as thicker tied bundles.
# --------------------------------------------------------------------------------------
def make_thatch_ridge() -> Image.Image:
    # index 0..6: deep crevice -> sun-bleached straw tip
    palette = [
        (92, 65, 27),   # deep crevice between bundles
        (119, 87, 38),  # shadow strand
        (148, 112, 50), # mid-dark gold
        (172, 131, 60), # base gold
        (195, 154, 74), # lit straw
        (217, 178, 94), # bright straw
        (237, 207, 134),# sun-bleached tip
    ]
    # 16 vertical strand columns; each straw runs a few pixels before slipping under its
    # neighbour (a dark notch), so the grain reads as long dry stalks rather than a weave.
    cols = [
        [4, 4, 5, 4, 4, 3, 4, 4, 5, 4, 4, 4, 3, 4, 4, 5],
        [3, 4, 4, 2, 3, 4, 4, 3, 2, 3, 4, 5, 4, 3, 4, 4],
        [5, 4, 3, 4, 4, 2, 1, 2, 4, 4, 5, 4, 3, 2, 3, 4],
        [3, 3, 2, 1, 3, 4, 4, 3, 4, 5, 4, 3, 4, 4, 2, 3],
        [4, 5, 4, 4, 5, 4, 3, 2, 3, 4, 4, 4, 5, 4, 3, 4],
        [3, 4, 4, 3, 2, 1, 3, 4, 5, 4, 3, 4, 4, 2, 1, 2],
        [4, 4, 3, 2, 4, 5, 4, 4, 3, 4, 5, 4, 3, 3, 4, 4],
        [5, 4, 4, 5, 4, 3, 4, 5, 4, 3, 2, 3, 4, 5, 4, 3],
        [3, 3, 2, 3, 4, 4, 4, 3, 2, 4, 4, 4, 3, 2, 3, 4],
        [4, 5, 4, 4, 3, 4, 5, 4, 4, 3, 4, 3, 2, 4, 5, 4],
        [2, 3, 3, 4, 4, 3, 2, 1, 2, 3, 4, 4, 5, 4, 3, 3],
        [4, 4, 5, 4, 4, 4, 3, 4, 4, 3, 2, 3, 4, 4, 5, 4],
        [3, 2, 1, 2, 3, 4, 5, 4, 4, 4, 5, 4, 3, 2, 4, 4],
        [4, 4, 3, 4, 5, 4, 3, 4, 4, 3, 2, 3, 4, 5, 4, 3],
        [5, 4, 4, 3, 4, 3, 2, 3, 4, 4, 4, 5, 4, 4, 3, 2],
        [3, 4, 4, 5, 4, 3, 4, 4, 3, 2, 1, 2, 3, 4, 4, 4],
    ]
    return columns_to_rows(cols, palette)


# --------------------------------------------------------------------------------------
# 4. pale_daub_wall.png - warm pale cream-grey lime/daub plaster for higher-status walls.
#    Soft low-contrast mottling, two hairline cracks, sparse straw fibres and earth flecks.
# --------------------------------------------------------------------------------------
def make_pale_daub_wall() -> Image.Image:
    palette = {
        "W": "#dcd3c0",  # soft lit patch
        "P": "#d2c8b2",  # pale warm base
        "M": "#cbc0aa",  # base
        "S": "#c4b8a2",  # soft shadow
        "H": "#b9ac95",  # deeper trowel shadow
        "C": "#94866f",  # hairline crack
        "c": "#e2dac9",  # crack lip highlight
        "F": "#ccb88f",  # straw fibre (light)
        "f": "#bba47a",  # straw fibre (dark)
        "E": "#ae9a7e",  # small earthen fleck
    }
    rows = [
        "PPPWPPPMPSPPPPPP",
        "PMPPPPPSPPPPPMPP",
        "MPPPFFMPPPPPPMPP",
        "PPPSPPPMPPMPPPMP",
        "PWPPPPMPSPMPPPPM",
        "SPPMPPPWPPPPPMPS",
        "PPPPSPPPPPPPPPMP",
        "PMPPPPPPPPPFFPPP",
        "PPPPPPMPSPMPPPMP",
        "WPMPPPPPPPPPEPPP",
        "PPPPPSPPPPPPPPPS",
        "PPFFMPPPPPPEPPFP",
        "PSPPPPWPPPPPPPPM",
        "MPPPPMPSPPPPPMPP",
        "PPPWPPPPPSPPPPMP",
        "PPMPPPPMPPPPPPPP",
    ]
    img = grid_image(rows, palette)
    px = img.load()
    # one meandering hairline crack, top-right down toward the centre, with a lit lip
    crack = [(13, 2), (13, 3), (12, 4), (12, 5), (11, 6), (11, 7),
             (10, 8), (10, 9), (11, 10), (11, 11), (12, 12)]
    for (x, y) in crack:
        px[x, y] = (*hex_rgb(palette["C"]), 255)
    for (x, y) in [(14, 2), (13, 4), (13, 5), (12, 6), (12, 7), (11, 8), (11, 9)]:
        px[x, y] = (*hex_rgb(palette["c"]), 255)
    return img


# --------------------------------------------------------------------------------------
# 5. ridge_rope.png - dark-tan two-ply twisted straw rope (used for ridge / hip lashings).
# --------------------------------------------------------------------------------------
def make_ridge_rope() -> Image.Image:
    palette = [
        (74, 52, 28),   # 0 shadow between plies
        (96, 69, 37),   # 1 dark tan
        (118, 87, 48),  # 2 base tan
        (139, 104, 60), # 3 lit twist
        (160, 123, 74), # 4 bright fibre
    ]
    rng = random.Random(4107)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            # two interleaved diagonal twists (period 4 px)
            t = (x + y) % 8
            if t in (0, 4):
                idx = 0
            elif t in (1, 5):
                idx = 1
            elif t in (2, 6):
                idx = 2
            elif t == 3:
                idx = 4
            else:
                idx = 3
            if rng.random() < 0.16:
                idx = max(0, min(4, idx + rng.choice((-1, 1))))
            px[x, y] = (*palette[idx], 255)
    return img


TEXTURES = {
    "dark_timber.png": make_dark_timber,
    "dark_timber_end.png": make_dark_timber_end,
    "thatch_ridge.png": make_thatch_ridge,
    "pale_daub_wall.png": make_pale_daub_wall,
    "ridge_rope.png": make_ridge_rope,
}


def write_contact_sheet(images: dict[str, Image.Image], scale: int = 12) -> str:
    os.makedirs(OUT_DIR, exist_ok=True)
    pad = 12
    label_h = 18
    cell_w = 16 * scale
    cell_h = 16 * scale + label_h
    cols = len(images)
    sheet = Image.new("RGBA", (pad + cols * (cell_w + pad), pad * 2 + cell_h), (38, 38, 42, 255))
    draw = ImageDraw.Draw(sheet)
    for i, (name, img) in enumerate(images.items()):
        x0 = pad + i * (cell_w + pad)
        y0 = pad
        big = img.resize((cell_w, cell_h - label_h), Image.NEAREST)
        sheet.alpha_composite(big, (x0, y0))
        draw.text((x0, y0 + cell_h - label_h + 3), name, fill=(230, 230, 230, 255))
    path = os.path.join(OUT_DIR, "xia_assets_sheet.png")
    sheet.convert("RGB").save(path)
    return path


def main() -> None:
    os.makedirs(TEX_DIR, exist_ok=True)
    images: dict[str, Image.Image] = {}
    for filename, factory in TEXTURES.items():
        img = factory()
        assert img.size == (16, 16) and img.mode == "RGBA", filename
        path = os.path.join(TEX_DIR, filename)
        img.save(path)
        images[filename] = img
        print(f"wrote {os.path.relpath(path, ROOT)}  ({len(img.getcolors(256) or [])} colours)")
    sheet = write_contact_sheet(images)
    print(f"wrote {os.path.relpath(sheet, ROOT)}")


if __name__ == "__main__":
    main()
