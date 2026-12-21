"""Build contact sheets from the final high-quality Xia capital renders (development helper)."""
from __future__ import annotations
import json
import os
import sys
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "tools", "dev", "out", "xia_capital")
MAIN = os.path.join(OUT, "renders_final")
SEC = os.path.join(OUT, "sections_final")

def font(size: int):
    for path in ("C:/Windows/Fonts/msyhbd.ttc", "C:/Windows/Fonts/msyh.ttc", "C:/Windows/Fonts/arialbd.ttf"):
        try:
            return ImageFont.truetype(path, size)
        except Exception:
            pass
    return ImageFont.load_default()

def sheet(items, cols, rows, cell_w, cell_h, dest):
    label_h = 30
    img = Image.new("RGB", (cols * cell_w, rows * (cell_h + label_h)), (16, 18, 22))
    draw = ImageDraw.Draw(img)
    f = font(18)
    for idx, (label, path) in enumerate(items):
        r, c = divmod(idx, cols)
        x, y = c * cell_w, r * (cell_h + label_h)
        draw.text((x + 10, y + 5), label, font=f, fill=(236, 236, 232))
        src = Image.open(path).convert("RGB").resize((cell_w, cell_h), Image.Resampling.LANCZOS)
        img.paste(src, (x, y + label_h))
    img.save(dest)
    print("wrote", os.path.relpath(dest, ROOT), img.size)

manifest = json.load(open(os.path.join(MAIN, "manifest.json"), encoding="utf-8"))
names = [v["name"] for v in manifest["views"]]
if len(names) != 36:
    raise SystemExit(f"expected 36 main views, got {len(names)}")

main_items = [(n, os.path.join(MAIN, n + ".png")) for n in names]
sheet(main_items[:12], 4, 3, 480, 270, os.path.join(OUT, "contact_final_overview.png"))
sheet(main_items[12:24], 4, 3, 480, 270, os.path.join(OUT, "contact_final_human_1.png"))
sheet(main_items[24:36], 4, 3, 480, 270, os.path.join(OUT, "contact_final_human_2.png"))

sec_names = sorted(f[:-4] for f in os.listdir(SEC) if f.endswith(".png"))
if len(sec_names) != 6:
    raise SystemExit(f"expected 6 section renders, got {len(sec_names)}: {sec_names}")
sec_items = [(n, os.path.join(SEC, n + ".png")) for n in sec_names]
sheet(sec_items, 3, 2, 640, 360, os.path.join(OUT, "contact_final_sections.png"))
