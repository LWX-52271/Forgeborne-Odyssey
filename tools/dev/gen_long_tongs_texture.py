"""生成 long_wooden_tongs 16x16 物品贴图（长柄木夹钳）。

跑法：
  C:\\Users\\86134\\.dsh\\dsh-runtimes\\dsh-primary-runtime\\dependencies\\python\\python.exe tools/dev/gen_long_tongs_texture.py

输出：src/main/resources/assets/forgeborneodyssey/textures/item/long_wooden_tongs.png
     tools/dev/_long_tongs_preview.png（8 倍预览）

造型：两根长柄从下端并拢处向上张开成 V（钳口大张），底端用麻绳捆死。
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/main/resources/assets/forgeborneodyssey/textures/item/long_wooden_tongs.png"
PREVIEW = Path(__file__).resolve().parent / "_long_tongs_preview.png"

OUTLINE = (44, 32, 20, 255)
CORE = (128, 96, 58, 255)
LIGHT = (170, 132, 82, 255)
BAND = (206, 178, 124, 255)

S = 16
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)


def box(x0, y0, x1, y1, color):
    d.rectangle([x0, y0, x1, y1], fill=color)


LEFT = [(6, 14), (3, 4)]      # 左柄：下→上，向外张
RIGHT = [(9, 14), (12, 4)]    # 右柄
TOOTH_L = [(3, 4), (5, 4)]    # 左钳齿：顶端向内一钩
TOOTH_R = [(12, 4), (10, 4)]  # 右钳齿

for pts in (LEFT, RIGHT, TOOTH_L, TOOTH_R):
    d.line(pts, fill=OUTLINE, width=3)
for pts in (LEFT, RIGHT, TOOTH_L, TOOTH_R):
    d.line(pts, fill=CORE, width=1)

# —— 高光：左柄靠上的一段亮边 ——
d.point([(5, 11), (5, 9), (4, 8), (4, 6)], fill=LIGHT)

# —— 握把处的捆绳 ——
box(4, 12, 11, 13, OUTLINE)
box(5, 12, 10, 12, BAND)
for x in (7, 9):
    box(x, 12, x, 12, OUTLINE)
box(4, 14, 11, 14, BAND)
box(4, 15, 11, 15, OUTLINE)

img.save(OUT)
img.resize((S * 8, S * 8), Image.NEAREST).save(PREVIEW)
print("wrote", OUT)
print("wrote", PREVIEW)
