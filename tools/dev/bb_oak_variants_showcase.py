"""Build the variant showcase assets from already rendered frames.

Run after bb_rig_oak_variants.py has rendered the frames:

    python tools/dev/bb_oak_variants_showcase.py

Outputs (tools/dev/bb_projects/oak_tree/variants/):
    oak_variants_lineup.png       five growth forms side by side
    oak_variants_felling_sheet.png four new shapes x four animation beats
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))
import bb_rig_oak_tree as R  # noqa: E402

TREE = ROOT / "bb_projects" / "oak_tree"
VAR = TREE / "variants"

BG = (16, 23, 30)
CARD = (24, 34, 42)
FG = (232, 239, 236)
MUTED = (146, 166, 158)
ACCENT = (170, 203, 128)
LINE = (52, 68, 64)


def font(name, size):
    for fn in (name, "segoeui.ttf", "msyh.ttc", "arial.ttf"):
        try:
            return ImageFont.truetype("C:/Windows/Fonts/" + fn, size)
        except Exception:
            continue
    return ImageFont.load_default()


def f_en(size, bold=False):
    return font("segoeuib.ttf" if bold else "segoeui.ttf", size)


def f_zh(size, bold=False):
    return font("msyhbd.ttc" if bold else "msyh.ttc", size)


def f_mono(size, bold=False):
    return font("consolab.ttf" if bold else "consola.ttf", size)


def header(sheet, title, subtitle, w, h=136):
    d = ImageDraw.Draw(sheet)
    d.text((44, 28), title, font=f_en(36, True), fill=FG)
    sw = d.textlength(subtitle, font=f_mono(17))
    d.text((w - 44 - sw, 42), subtitle, font=f_mono(17), fill=MUTED)
    d.line([(44, h - 16), (w - 44, h - 16)], fill=LINE, width=2)
    return d


def lineup():
    import random
    W, H = 1200, 780
    # ancient oak standing frame: the final rigged preview (already includes the
    # preview-only meadow disc in its raw frame, so just compose the sky).
    raw = ROOT / "_tmp" / "oak_anim_final" / "f000.png"
    if raw.exists():
        ancient = R.compose_frame(raw, R.make_sky(W, H))
    else:
        ancient = Image.open(VAR / "ancient_f000.jpg").convert("RGB")
    cards = [
        ("01", "ANCIENT OAK", "古橡", "400 cubes · 13.4 blocks", ancient),
    ]
    meta = [
        ("02", "YOUNG OAK", "青年橡树", "182 cubes · 9.2 blocks · 11 bones", "young"),
        ("03", "UMBRELLA OAK", "华盖橡树", "462 cubes · 10.7 blocks · 16 bones", "umbrella"),
        ("04", "TWIN-STEM OAK", "连理双生橡", "363 cubes · 13.0 blocks · 15 bones", "twin"),
        ("05", "WIND-SWEPT OAK", "临风斜橡", "347 cubes · 13.6 blocks · 13 bones", "leaning"),
    ]
    for num, en, zh, stats, vid in meta:
        im = Image.open(VAR / vid / "felling_f000.jpg").convert("RGB")
        cards.append((num, en, zh, stats, im))

    cols, rows = 3, 2
    pad, gap = 44, 24
    cw, ch, cap = 652, 424, 74
    header_h = 136
    sheet_w = pad * 2 + cols * cw + (cols - 1) * gap
    sheet_h = header_h + pad + rows * (ch + cap) + (rows - 1) * gap + pad
    sheet = Image.new("RGB", (sheet_w, sheet_h), BG)
    d = header(sheet, "OAK TREES — FIVE GROWTH FORMS",
               "1 SPECIES · 5 SILHOUETTES · SHARED ATLAS · FELLABLE RIGS", sheet_w, header_h)
    for i, (num, en, zh, stats, im) in enumerate(cards):
        r, c = divmod(i, cols)
        x = pad + c * (cw + gap)
        y = header_h + pad + r * (ch + cap + gap)
        sheet.paste(im.resize((cw, ch), Image.LANCZOS), (x, y))
        d.rectangle([x, y + ch, x + cw - 1, y + ch + cap - 1], fill=CARD)
        # number badge
        d.rectangle([x, y, x + 46, y + 34], fill=(16, 23, 30))
        d.text((x + 11, y + 6), num, font=f_mono(18, True), fill=ACCENT)
        d.text((x + 16, y + ch + 9), en, font=f_en(23, True), fill=FG)
        d.text((x + 16, y + ch + 41), zh, font=f_zh(18, True), fill=(196, 211, 202))
        sw = d.textlength(stats, font=f_mono(15))
        d.text((x + cw - 14 - sw, y + ch + 45), stats, font=f_mono(15), fill=MUTED)

    # sixth cell: legend / info panel
    r, c = 1, 2
    x = pad + c * (cw + gap)
    y = header_h + pad + r * (ch + cap + gap)
    d.rectangle([x, y, x + cw - 1, y + ch + cap - 1], fill=CARD)
    d.text((x + 26, y + 26), "ONE WOOD · FIVE WAYS TO GROW", font=f_en(25, True), fill=ACCENT)
    d.line([(x + 26, y + 70), (x + cw - 26, y + 70)], fill=LINE, width=2)
    lines = [
        ("Bark, cut-out leaf cards, acorns and meadow ground cover", f_en(19), FG, 22),
        ("are shared by every shape; only trunk, boughs and crown change.", f_en(19), FG, 22),
        ("同一套树皮、叶片、橡子与地表植被，只改变树干、大枝与树冠。", f_zh(18), (200, 214, 205), 38),
        ("Every new oak ships with a 3.5 s felling clip @ 24 fps:", f_en(19), FG, 40),
        ("rigged .bbmodel  ·  .geo.json  ·  .animation.json", f_mono(18, True), ACCENT, 24),
        ("树干、大枝、树冠随树倾倒；部分橡子脱落、翻滚并按重力落地。", f_zh(18), (200, 214, 205), 38),
        ("All previews use Blockbench + a preview-only meadow, never exported.", f_en(17), MUTED, 40),
    ]
    ty = y + 88
    for text, fnt, color, lh in lines:
        d.text((x + 26, ty), text, font=fnt, fill=color)
        ty += lh
    out = VAR / "oak_variants_lineup.png"
    sheet.save(out, optimize=True)
    print("lineup:", out, out.stat().st_size)
    return out


def felling_sheet():
    rows = [
        ("young", "YOUNG OAK / 青年橡树", (124, 184, 98)),
        ("umbrella", "UMBRELLA OAK / 华盖橡树", (180, 190, 86)),
        ("twin", "TWIN-STEM OAK / 连理双生橡", (168, 168, 118)),
        ("leaning", "WIND-SWEPT OAK / 临风斜橡", (198, 164, 100)),
    ]
    beats = [(0, "standing"), (42, "tipping"), (57, "impact"), (84, "settled")]
    pad, gap = 40, 18
    tw, th, cap_h = 500, 325, 44
    header_h = 128
    row_h = th + cap_h
    sheet_w = pad * 2 + 4 * tw + 3 * gap
    sheet_h = header_h + pad + len(rows) * row_h + (len(rows) - 1) * gap + pad
    sheet = Image.new("RGB", (sheet_w, sheet_h), BG)
    d = header(sheet, "NEW OAKS — FELLING ANIMATION",
               "3.5 s · 24 fps · 84 frames · shared rig: tree_fall / leaves_crown / acorns", sheet_w, header_h)
    for ri, (vid, name, accent) in enumerate(rows):
        y = header_h + pad + ri * (row_h + gap)
        for ci, (frame, note) in enumerate(beats):
            x = pad + ci * (tw + gap)
            im = Image.open(VAR / vid / ("felling_f%03d.jpg" % frame)).convert("RGB")
            sheet.paste(im.resize((tw, th), Image.LANCZOS), (x, y))
            # first tile carries a small title plaque for the whole row
            if ci == 0:
                nf = f_zh(17, True)
                pw = int(d.textlength(name, font=nf)) + 30
                d.rectangle([x, y, x + pw, y + 34], fill=(16, 23, 30))
                d.rectangle([x, y, x + 4, y + 34], fill=accent)
                d.text((x + 14, y + 6), name, font=nf, fill=FG)
            d.rectangle([x, y + th, x + tw - 1, y + th + cap_h - 1], fill=CARD)
            label = "f%02d · %.2f s · %s" % (frame, frame / 24.0, note)
            d.text((x + 12, y + th + 10), label, font=f_mono(19, True), fill=FG)
            # small progress bar on the right of caption: shows beat position
            bar_w = 94
            bx = x + tw - 14 - bar_w
            by = y + th + 21
            d.rectangle([bx, by, bx + bar_w, by + 5], fill=(48, 62, 68))
            d.rectangle([bx, by, bx + int(bar_w * frame / 84), by + 5], fill=accent)
    out = VAR / "oak_variants_felling_sheet.png"
    sheet.save(out, optimize=True)
    print("storyboard:", out, out.stat().st_size)
    return out


if __name__ == "__main__":
    lineup()
    felling_sheet()
