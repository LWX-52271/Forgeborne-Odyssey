"""从大肥鱼模型预览图抠出竖炉的物品图标（32x32）。

用法：python tools/dev/gen_xia_furnace_item_icon.py [预览图]

默认拿 `D:\\大肥鱼\\models\\xia_furnace\\preview\\hero_3q.png`：
预览图底色是纯色不透明背景，先从四边 flood fill 抠掉，再按“最宽的一行”
（炉缸最鼓处）取一个正方形框，贴底、居中，最后 LANCZOS 缩到 32。
模型改了（通口、改形）之后重跑一遍即可。
"""
import sys
from collections import deque

from PIL import Image

DEFAULT_SRC = r"D:\大肥鱼\models\xia_furnace\preview\hero_3q.png"
DST = r"D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey\textures\item\xia_furnace.png"
SIZE = 32
TOLERANCE = 26
SIDE_FACTOR = 1.45


def cut_background(im):
    """从四条边向内 flood fill，把接近角落颜色的像素清成透明。"""
    w, h = im.size
    px = im.load()
    bg = px[0, 0][:3]
    seen = bytearray(w * h)
    queue = deque()

    def close(color):
        return all(abs(color[i] - bg[i]) < TOLERANCE for i in range(3))

    def seed(x, y):
        if not seen[y * w + x] and close(px[x, y][:3]):
            seen[y * w + x] = 1
            queue.append((x, y))

    for x in range(w):
        seed(x, 0)
        seed(x, h - 1)
    for y in range(h):
        seed(0, y)
        seed(w - 1, y)

    while queue:
        x, y = queue.popleft()
        px[x, y] = (0, 0, 0, 0)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h:
                seed(nx, ny)
    return im


def main(src, dst):
    im = cut_background(Image.open(src).convert("RGBA"))
    w, h = im.size
    alpha = im.getchannel("A")
    bbox = alpha.getbbox()
    rows = [sum(1 for x in range(w) if alpha.getpixel((x, y)) > 0) for y in range(h)]
    widest = max(rows)
    side = max(int(widest * SIDE_FACTOR), 1)
    bottom = bbox[3]
    top = max(bottom - side, 0)
    left = max(min(bbox[0] + (bbox[2] - bbox[0]) // 2 - side // 2, w - side), 0)
    crop = im.crop((left, top, min(left + side, w), min(top + side, h)))
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    canvas.paste(crop, ((side - crop.width) // 2, side - crop.height))
    canvas.resize((SIZE, SIZE), Image.LANCZOS).save(dst)
    print("bbox", bbox, "widest", widest, "crop", (left, top, left + side, top + side))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else DEFAULT_SRC, DST)
