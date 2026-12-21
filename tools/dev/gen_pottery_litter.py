"""碎陶片贴图（16x16 图集）。重画前的旧图是一整块平铺的陶土色，看不出"碎陶"。
本图集分 5 个小片：大片腹片(0..7,0..5)、带口沿彩带的口沿片(8..15,0..5)、
小碎块(0..5,6..9)、器底片(6..11,6..10)、另一小块(12..15,6..9)；
粘土侧面取右下一个暗陶土像素 (15,15)。 运行：py -X utf8 tools/dev/gen_pottery_litter.py"""
from pathlib import Path
from PIL import Image

PALETTE = {
    ".": (0, 0, 0, 0),
    "o": (63, 42, 32, 255),      # 暗轮廓
    "B": (154, 95, 67, 255),     # 陶土基色
    "b": (184, 122, 87, 255),    # 受光面
    "s": (122, 73, 52, 255),     # 暗侧面/阴影
    "C": (216, 195, 154, 255),   # 口沿彩带（米黄陶衣）
    "k": (46, 33, 27, 255),      # 彩绘横纹
    "g": (107, 74, 58, 255),     # 拍印绳纹/刻划纹
}

# 16 行 x 16 列
ART = [
    ".ooo...." + "..oooo..",
    "oBBBo..." + ".oCCCCo.",
    "obgBo..." + "oCkkkkCo",
    "oBBgbBo." + "oBBBBBBo",
    ".osBBbo." + ".osBgso.",
    "..osso.." + "..osso..",
    ".ooo.." + ".oooo." + ".oo.",
    "oBbo.." + "oBBbso" + "obBo",
    "obso.." + "oBssBo" + "osoo",
    ".ooo.." + ".osBo." + ".oo.",
    "......" + "..oo.." + "....",
    "................",
    "................",
    "................",
    "................",
    "...............s",
]

OUT = Path("src/main/resources/assets/forgeborneodyssey/textures/block/pottery_litter.png")


def main():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    assert len(ART) == 16
    for y, row in enumerate(ART):
        assert len(row) == 16, (y, len(row), row)
        for x, ch in enumerate(row):
            img.putpixel((x, y), PALETTE[ch])
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT)
    print("wrote", OUT, OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
