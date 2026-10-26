"""Ore texture redraw (vanilla style): grey stone matrix + compact mineral clusters.

Usage:
    python gen_ore_textures.py            # preview only -> _geo_preview/ore_sheet_new.png
    python gen_ore_textures.py --install  # overwrite textures/block/<name>.png (backup in backup_ore/)

Each ore = stone base (fbm grey, mottled, few cracks) + 3-5 mineral clusters
(core + rim, 1px highlight top-left, 1px shadow bottom-right) + specks.
"""
import math
import os
import random

from PIL import Image, ImageDraw

W = 16
OUT_DIR = "src/main/resources/assets/forgeborneodyssey/textures/block"
BACKUP_DIR = "_geo_preview/backup_ore"
PREVIEW = "_geo_preview/ore_sheet_new.png"

# name -> (base mineral rgb, deep rgb, highlight rgb, clusters, specks)
ORES = {
    "azurite_ore":        ((52, 92, 178), (26, 48, 108), (122, 164, 230), 4, 2),
    "bornite_ore":        ((156, 88, 56), (84, 44, 30), (206, 136, 92), 4, 3),
    "brochantite_ore":    ((62, 148, 112), (28, 76, 58), (128, 200, 168), 4, 2),
    "chalcanthite_ore":   ((44, 116, 190), (20, 60, 104), (110, 178, 236), 4, 2),
    "chalcocite_ore":     ((74, 78, 84), (38, 40, 44), (140, 146, 152), 4, 3),
    "chalcopyrite_ore":   ((186, 146, 62), (112, 82, 30), (232, 198, 116), 4, 3),
    "chrysocolla_ore":    ((66, 168, 148), (28, 96, 84), (128, 214, 196), 5, 2),
    "coal_seam":          ((34, 32, 34), (16, 15, 17), (86, 84, 88), 4, 3),
    "covellite_ore":      ((60, 70, 132), (28, 34, 72), (120, 134, 196), 4, 2),
    "cubanite_ore":       ((176, 132, 58), (102, 72, 26), (224, 186, 108), 4, 2),
    "cuprite_ore":        ((158, 76, 58), (88, 36, 28), (208, 124, 96), 4, 3),
    "cuprovanadite_ore":  ((88, 66, 56), (46, 34, 30), (140, 116, 100), 3, 3),
    "galena_ore":         ((148, 154, 168), (78, 84, 96), (204, 210, 222), 4, 3),
    "magnetite_ore":      ((62, 62, 68), (30, 30, 34), (116, 118, 126), 4, 3),
    "malachite_ore":      ((60, 146, 96), (26, 82, 52), (120, 196, 148), 4, 2),
    "massive_skarn_ore":  ((122, 106, 82), (64, 54, 40), (176, 158, 128), 4, 3),
    "mixed_copper_ore":   ((118, 138, 88), (62, 74, 44), (170, 190, 132), 4, 2),
    "molybdenite_ore":    ((108, 112, 118), (54, 56, 60), (168, 172, 178), 4, 3),
    "native_copper_ore":  ((196, 106, 66), (112, 52, 28), (238, 158, 112), 4, 3),
    "scheelite_ore":      ((214, 194, 142), (130, 112, 74), (244, 232, 192), 4, 2),
    "sphalerite_ore":     ((128, 120, 102), (64, 58, 48), (180, 172, 150), 4, 3),
    "tennantite_ore":     ((112, 104, 96), (56, 50, 44), (164, 156, 146), 4, 3),
    "tenorite_ore":       ((74, 66, 78), (36, 30, 40), (128, 120, 136), 4, 3),
    "tetrahedrite_ore":   ((96, 96, 100), (46, 46, 50), (150, 150, 158), 4, 3),
    "torbernite_ore":     ((112, 196, 108), (56, 118, 52), (176, 232, 168), 4, 2),
}


def lattice(rng, n, seed):
    return [[rng.random() for _ in range(n)] for _ in range(n)]


def sample(lat, x, y, n):
    x0, y0 = int(math.floor(x)), int(math.floor(y))
    fx, fy = x - x0, y - y0
    a = lat[y0 % n][x0 % n]
    b = lat[y0 % n][(x0 + 1) % n]
    c = lat[(y0 + 1) % n][x0 % n]
    d = lat[(y0 + 1) % n][(x0 + 1) % n]
    sx = fx * fx * (3 - 2 * fx)
    sy = fy * fy * (3 - 2 * fy)
    return (a * (1 - sx) + b * sx) * (1 - sy) + (c * (1 - sx) + d * sx) * sy


def fbm(rng, octaves, freq, n=8):
    total, amp, norm = 0.0, 1.0, 0.0
    lat = lattice(rng, n, 0)
    for _ in range(octaves):
        total += amp * sample(lat, 0, 0, n) if False else 0  # placeholder
        amp *= 0.5
    return total


def stone_base(rng):
    """Grey stone with mottling and a couple of hairline cracks."""
    lat = lattice(rng, 8, 0)
    lat2 = lattice(rng, 8, 1)
    img = Image.new("RGBA", (W, W), (0, 0, 0, 255))
    px = img.load()
    for y in range(W):
        for x in range(W):
            v = sample(lat, x / 4.0, y / 4.0, 8) * 0.65 + sample(lat2, x / 2.0, y / 2.0, 8) * 0.35
            g = int(112 + v * 34)
            px[x, y] = (g, g - 2, g - 4, 255)
    # fine speckle
    for _ in range(26):
        x, y = rng.randrange(W), rng.randrange(W)
        r, g, b, a = px[x, y]
        d = rng.choice([-14, -10, 10, 14])
        px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a)
    # hairline cracks
    for _ in range(rng.randint(1, 2)):
        x, y = rng.randrange(2, W - 2), rng.randrange(2, W - 2)
        for _ in range(rng.randint(4, 7)):
            r, g, b, a = px[x, y]
            px[x, y] = (r - 26, g - 26, b - 24, a)
            x += rng.choice([-1, 0, 1])
            y += rng.choice([0, 1])
            x = max(0, min(W - 1, x))
            y = max(0, min(W - 1, y))
    return img


def draw_cluster(px, cx, cy, base, deep, hi, rng, size):
    """Compact mineral blob: 1px rim of `deep`, core of `base`, one highlight."""
    cells = [(cx, cy)]
    guard = 0
    while len(cells) < size and guard < 80:
        guard += 1
        bx, by = rng.choice(cells)
        dx, dy = rng.choice([(-1, 0), (1, 0), (0, -1), (0, 1)])
        nx, ny = bx + dx, by + dy
        if not (1 <= nx < W - 1 and 1 <= ny < W - 1) or (nx, ny) in cells:
            continue
        # compactness: a new cell should touch at least two existing cells
        touch = sum(1 for ax, ay in cells
                    if abs(ax - nx) + abs(ay - ny) == 1)
        if touch >= 2 or (len(cells) <= 2 and touch >= 1):
            cells.append((nx, ny))
    # rim pass
    rim = set()
    for x, y in cells:
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            p = (x + dx, y + dy)
            if p not in cells and 0 <= p[0] < W and 0 <= p[1] < W:
                rim.add(p)
    for x, y in rim:
        r, g, b, a = px[x, y]
        px[x, y] = (int(r * 0.45 + deep[0] * 0.55), int(g * 0.45 + deep[1] * 0.55),
                    int(b * 0.45 + deep[2] * 0.55), a)
    core = tuple(min(255, int((c * 0.72 + h * 0.28) * 1.18)) for c, h in zip(base, hi))
    for x, y in cells:
        px[x, y] = (core[0], core[1], core[2], 255)
    # one bright specular pixel per cluster keeps the mineral reading as crystal
    gx, gy = rng.choice(cells)
    px[gx, gy] = (hi[0], hi[1], hi[2], 255)
    # highlight on the top-left-most cell, shadow on the bottom-right-most
    hx, hy = min(cells, key=lambda c: c[0] + c[1])
    px[hx, hy] = (hi[0], hi[1], hi[2], 255)
    sx, sy = max(cells, key=lambda c: c[0] + c[1])
    px[sx, sy] = (deep[0], deep[1], deep[2], 255)


def build(name):
    base, deep, hi, clusters, specks = ORES[name]
    rng = random.Random("ore:" + name)
    img = stone_base(rng)
    px = img.load()
    for _ in range(clusters):
        cx = rng.randrange(2, W - 2)
        cy = rng.randrange(2, W - 2)
        draw_cluster(px, cx, cy, base, deep, hi, rng, rng.randint(4, 6))
    for _ in range(specks):
        x, y = rng.randrange(1, W - 1), rng.randrange(1, W - 1)
        px[x, y] = (base[0], base[1], base[2], 255)
    return img


def main(install):
    os.makedirs("_geo_preview", exist_ok=True)
    imgs = {n: build(n) for n in ORES}
    names = list(ORES)
    S = 8
    cols = 8
    rows = (len(names) + cols - 1) // cols
    cw, ch = W * S + 10, W * S + 24
    sheet = Image.new("RGB", (cols * cw, rows * ch), (28, 28, 30))
    d = ImageDraw.Draw(sheet)
    for i, n in enumerate(names):
        p = imgs[n].resize((W * S, W * S), Image.NEAREST)
        sheet.paste(p, ((i % cols) * cw + 5, (i // cols) * ch + 4), p)
        d.text(((i % cols) * cw + 5, (i // cols) * ch + W * S + 3), n, fill=(225, 225, 225))
    sheet.save(PREVIEW)
    print("preview:", PREVIEW, sheet.size, "| ores:", len(names))

    if install:
        os.makedirs(BACKUP_DIR, exist_ok=True)
        for n, im in imgs.items():
            dst = os.path.join(OUT_DIR, n + ".png")
            if os.path.exists(dst) and not os.path.exists(os.path.join(BACKUP_DIR, n + ".png")):
                Image.open(dst).save(os.path.join(BACKUP_DIR, n + ".png"))
            im.save(dst)
        print("installed:", len(imgs), "->", OUT_DIR)


if __name__ == "__main__":
    import sys
    main("--install" in sys.argv)
