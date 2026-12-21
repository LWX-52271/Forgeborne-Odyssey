"""把浸灰池的水面从一张静止的 16x16 贴图换成 32 帧动画贴图。

做法：拿仓库里那份灰度、半透明的 water_still.png（16x512 = 32 帧 16x16，形状是原版
水面涟漪）当运动底子，按亮度线性映射到浸灰池自己那套深青色（原有的 36,53,56 底、
63,90,92 亮），输出不透明的 16x512，配上 .mcmeta 的 frametime/interpolate 就能慢慢晃。

亮度的两端取自原 lime_pit_water.png 的最暗/最亮两档，均值也对得上，所以不动整体色调。

用法（在仓库根目录）：
    python tools/dev/gen_lime_pit_water_anim.py
    python tools/dev/gen_lime_pit_water_anim.py --preview   # 另出 tools/dev/_lime_pit_water_preview.png
"""

from __future__ import annotations

import argparse
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TEX_DIR = ROOT / "src/main/resources/assets/forgeborneodyssey/textures/block"
SOURCE = TEX_DIR / "water_still.png"      # 16x512，灰度 + alpha 180，32 帧
TARGET = TEX_DIR / "lime_pit_water.png"   # 输出：16x512，不透明
PREVIEW = ROOT / "tools/dev/_lime_pit_water_preview.png"

FRAME = 16
DARK = (30, 44, 47)    # 比原底 36,53,56 再暗一档，给涟漪留出下压的余地
LIGHT = (63, 90, 92)   # 原贴图最亮的一档
LO, HI = 145.0, 255.0  # 源贴图灰度的实际范围


def recolor(frame: Image.Image) -> Image.Image:
    """灰度 -> 深青：按亮度插值，alpha 一律拉满（池水不透明，底下是泥）。"""
    out = Image.new("RGBA", frame.size)
    src = frame.convert("RGBA")
    pixels = []
    for r, _g, _b, _a in src.getdata():
        t = min(1.0, max(0.0, (r - LO) / (HI - LO)))
        color = tuple(round(DARK[i] + (LIGHT[i] - DARK[i]) * t) for i in range(3))
        pixels.append((*color, 255))
    out.putdata(pixels)
    return out


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview", action="store_true", help="另出放大预览图")
    args = parser.parse_args()

    sheet = Image.open(SOURCE).convert("RGBA")
    frames = sheet.size[1] // FRAME
    print(f"source {SOURCE.name}: {sheet.size[0]}x{sheet.size[1]} -> {frames} frames")

    strip = Image.new("RGBA", (FRAME, FRAME * frames))
    for i in range(frames):
        box = (0, i * FRAME, FRAME, (i + 1) * FRAME)
        strip.paste(recolor(sheet.crop(box)), (0, i * FRAME))

    old = Image.open(TARGET).convert("RGBA").copy()  # 换之前先留一张旧样张，预览要对照
    strip.save(TARGET)
    mean = [round(sum(c) / len(c)) for c in zip(*[p[:3] for p in strip.getdata()])]
    print(f"wrote {TARGET.relative_to(ROOT)}: {strip.size[0]}x{strip.size[1]}, mean rgb {tuple(mean)}")

    if args.preview:
        scale = 8
        picks = [0, 4, 8, 12, 16, 20, 24, 28]
        tile_old = old.crop((0, 0, FRAME, FRAME)).resize((FRAME * scale, FRAME * scale), Image.NEAREST)
        canvas = Image.new("RGBA", (FRAME * scale * (len(picks) + 1) + 8 * len(picks), FRAME * scale), (20, 20, 20, 255))
        canvas.paste(tile_old, (0, 0))
        for n, idx in enumerate(picks):
            x = (n + 1) * (FRAME * scale + 8)
            tile = strip.crop((0, idx * FRAME, FRAME, (idx + 1) * FRAME)).resize(
                (FRAME * scale, FRAME * scale), Image.NEAREST
            )
            canvas.paste(tile, (x, 0))
        canvas.save(PREVIEW)
        print(f"wrote {PREVIEW.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
