"""生成 bellows_bag_tubed（带管鼓风皮囊）16x16 物品贴图。

跑法：
  C:\\Users\\86134\\.dsh\\dsh-runtimes\\dsh-primary-runtime\\dependencies\\python\\python.exe tools/dev/gen_bellows_bag_tubed_texture.py

输出：src/main/resources/assets/forgeborneodyssey/textures/item/bellows_bag_tubed.png
     tools/dev/_bellows_bag_tubed_preview.png（8 倍预览）

造型：底子跟 bellows_bag 一样（梨形皮囊、麻绳扎口、两道缝线），
只是扎口那根木管换成了烧出来的陶吹管——颜色按 ceramic_blowpipe 那根陶管的暖橙陶色，
管身斜着伸得更长，接口处用纤维绳绕两道捆死。
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/main/resources/assets/forgeborneodyssey/textures/item/bellows_bag_tubed.png"
PREVIEW = Path(__file__).resolve().parent / "_bellows_bag_tubed_preview.png"

OUTLINE = (48, 32, 18, 255)
DARK = (104, 70, 38, 255)
MID = (146, 102, 58, 255)
LIGHT = (182, 134, 82, 255)
HI = (214, 172, 116, 255)
CORD = (206, 178, 122, 255)

# 陶吹管：照 ceramic_blowpipe 的暖橙陶色
CLAY_DARK = (107, 58, 30, 255)
CLAY_MID = (224, 145, 95, 255)
CLAY_LIGHT = (255, 201, 119, 255)

S = 16
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# —— 袋身：梨形，上窄下宽（与 bellows_bag 同一副身子） ——
BODY = [
    (5, 4), (9, 4), (10, 5), (11, 7), (12, 8),
    (13, 10), (13, 11), (12, 13), (10, 14), (9, 15),
    (6, 15), (5, 14), (3, 13), (2, 11), (2, 10),
    (3, 8), (4, 7), (5, 5),
]
d.polygon(BODY, fill=MID)

px = img.load()


def solid(x, y):
    return 0 <= x < S and 0 <= y < S and px[x, y][3] > 0


# 描边 + 左上受光 / 右下背光
for y in range(S):
    for x in range(S):
        if not solid(x, y):
            continue
        edge = any(not solid(x + dx, y + dy)
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            px[x, y] = OUTLINE
        elif not solid(x + 1, y) or not solid(x, y + 1):
            px[x, y] = DARK
        elif not solid(x - 1, y) or not solid(x, y - 1):
            px[x, y] = LIGHT

# 左上一道高光，让囊身鼓起来
for p in ((3, 9), (3, 10), (4, 8), (4, 9), (4, 10), (4, 11), (5, 7),
          (5, 8), (5, 12), (6, 13), (7, 13), (7, 14)):
    if px[p][3] > 0 and px[p] != OUTLINE:
        px[p] = HI

# —— 缝线：两道路缝 ——
for p in ((6, 9), (6, 10), (6, 11), (6, 12), (5, 13)):
    px[p] = DARK
for p in ((9, 9), (10, 10), (10, 11), (9, 12)):
    px[p] = DARK
for p in ((7, 10), (8, 11), (7, 12)):
    px[p] = HI

# —— 底部褶 ——
for x in range(6, 10):
    px[x, 14] = DARK if x % 2 == 0 else MID

# —— 扎口的麻绳 ——
d.rectangle([5, 6, 9, 7], fill=OUTLINE)
d.rectangle([5, 6, 9, 6], fill=CORD)
d.point([(6, 7), (8, 7)], fill=CORD)

# —— 陶吹管：3px 宽的管身，从扎口往上右斜伸五格 ——
for y in range(1, 6):
    x = 13 - y
    px[x, y] = CLAY_LIGHT
    px[x + 1, y] = CLAY_MID
    px[x + 2, y] = CLAY_DARK
px[14, 1] = CLAY_DARK  # 管口
px[12, 0] = OUTLINE
px[13, 0] = OUTLINE
px[14, 0] = OUTLINE

# —— 接口处绕一道纤维绳，绳头垂在囊身左侧 ——
for p in ((8, 4), (9, 5), (10, 6)):
    px[p] = CORD
for p in ((7, 4), (10, 4), (11, 6)):
    px[p] = OUTLINE
for p in ((6, 6), (6, 7), (6, 8)):
    px[p] = CORD
px[5, 9] = OUTLINE

img.save(OUT)
img.resize((S * 8, S * 8), Image.NEAREST).save(PREVIEW)
print("wrote", OUT)
print("wrote", PREVIEW)
