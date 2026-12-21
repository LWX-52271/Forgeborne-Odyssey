# -*- coding: utf-8 -*-
"""给熔炼炉的模型图集补一块"铜水液面"：坩埚里金属多了，液面就从埚底往上爬。

图集 src/main/resources/assets/forgeborneodyssey/textures/block/smelting_furnace.png
是 256x128，但模型 geo 只声明了 128x128，uv 也只用到 u<=127.63 —— 模型能采到的
只是左边 128x128 那一方。那一方里 y>=112 整条是透明的，正好空出位置。

落点（geo 里的 uv 与像素一一对应，必须落在 128x128 以内）：
  up    [114,116] 3.2x3.2   —— 液面朝上的那面
  down  [118,116] 3.2x3.2   —— 从下往上看（几乎看不见，给个暗面）
  side  [114,120] 3.2x0.4   —— 液面那薄薄的一条边

用法：py -3 tools/dev/gen_furnace_molten_patch.py
"""
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ATLAS = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/block/smelting_furnace.png")
PREVIEW = os.path.join(ROOT, "build/molten_patch_preview.png")

# 老版本曾画在 x=200 一带（模型采不到），重画时先擦掉
OLD_BOX = (198, 114, 212, 124)

# 熔铜的色阶：锅底暗、中心发白，边上带一圈冷却的壳
CRUST = (122, 51, 16, 255)
DARK = (156, 66, 19, 255)
MID = (194, 92, 28, 255)
LIGHT = (232, 135, 58, 255)
GLOW = (251, 192, 122, 255)
WHITE = (255, 224, 170, 255)

# 朝上的液面：四角是壳，中间泛白
TOP_A = [
    [CRUST, DARK, DARK, CRUST],
    [DARK, LIGHT, GLOW, DARK],
    [DARK, WHITE, LIGHT, DARK],
    [CRUST, DARK, DARK, CRUST],
]
# 另一面：多两个暗点，像浮着的渣
TOP_B = [
    [CRUST, DARK, CRUST, CRUST],
    [DARK, LIGHT, DARK, DARK],
    [DARK, GLOW, LIGHT, DARK],
    [CRUST, DARK, DARK, CRUST],
]
SIDE = [DARK, MID, LIGHT, MID, DARK, MID, LIGHT, DARK]

UP_X, DOWN_X, SIDE_Y = 114, 118, 120
TOP_Y = 116


def main():
    img = Image.open(ATLAS).convert("RGBA")
    px = img.load()

    # 擦掉旧位置
    for y in range(OLD_BOX[1], OLD_BOX[3]):
        for x in range(OLD_BOX[0], OLD_BOX[2]):
            px[x, y] = (0, 0, 0, 0)

    for y, row in enumerate(TOP_A):
        for x, c in enumerate(row):
            px[UP_X + x, TOP_Y + y] = c
    for y, row in enumerate(TOP_B):
        for x, c in enumerate(row):
            px[DOWN_X + x, TOP_Y + y] = c
    for x, c in enumerate(SIDE):
        px[UP_X + x, SIDE_Y] = c

    img.save(ATLAS)
    print("patched", ATLAS)

    # 放大样张：先看这一块本身，再看它贴在埚口里的大概样子
    scale = 18
    tile = img.crop((UP_X - 2, TOP_Y - 2, DOWN_X + 8, SIDE_Y + 5))
    tile = tile.resize((tile.width * scale, tile.height * scale), Image.NEAREST)
    sheet = Image.new("RGBA", (tile.width + 40, tile.height + 20), (24, 24, 26, 255))
    sheet.paste(tile, (20, 10), tile)
    sheet.save(PREVIEW)
    print("preview", PREVIEW)


if __name__ == "__main__":
    main()
