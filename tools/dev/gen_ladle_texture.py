"""生成陶制浇勺 / 浇勺生坯的 16x16 物品贴图。

用法： python tools/dev/gen_ladle_texture.py
输出： src/main/resources/assets/forgeborneodyssey/textures/item/{greenware_ladle,ceramic_ladle}.png

像素图用 16 行字符画描述，'.' 为透明；色板取自既有生坯/陶器贴图。
"""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src" / "main" / "resources" / "assets" / "forgeborneodyssey" / "textures" / "item"

# 浇勺：勺斗在左下，勺柄斜向右上
GLYPH = [
    "................",
    "............kkk.",
    "...........kLLk.",
    "..........kMLk..",
    ".........kMLk...",
    "........kMLk....",
    "..kkkkkkkMLk....",
    ".kHHHHHHMLk.....",
    ".kIIIIIIMk......",
    ".kIIIIIIk.......",
    ".kMMMMMMk.......",
    "..kMMMMk........",
    "...kMMk.........",
    "....kk..........",
    "................",
    "................",
]

# 生坯：未烧的泥胎，偏暗的土黄褐（与 greenware_crucible 同调）
GREENWARE = {
    "k": (0x3C, 0x2C, 0x1F),
    "H": (0xDB, 0xA6, 0x7D),
    "I": (0x68, 0x44, 0x32),
    "M": (0x8B, 0x67, 0x55),
    "L": (0xC5, 0x8D, 0x76),
}

# 成品：烧成的红陶，与 ceramic_water_jug 同调
CERAMIC = {
    "k": (0x74, 0x3A, 0x00),
    "H": (0xF8, 0xC3, 0x76),
    "I": (0x90, 0x4C, 0x06),
    "M": (0xE4, 0x80, 0x28),
    "L": (0xF2, 0xA6, 0x63),
}


def build(palette):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(GLYPH):
        if len(row) != 16:
            raise ValueError(f"row {y} has {len(row)} chars")
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            r, g, b = palette[ch]
            px[x, y] = (r, g, b, 255)
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, palette in (("greenware_ladle", GREENWARE), ("ceramic_ladle", CERAMIC)):
        path = OUT / f"{name}.png"
        build(palette).save(path)
        print("wrote", path)


if __name__ == "__main__":
    main()
