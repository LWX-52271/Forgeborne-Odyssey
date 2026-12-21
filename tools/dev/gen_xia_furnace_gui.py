"""生成竖炉 GUI 底图 assets/forgeborneodyssey/textures/gui/xia_furnace.png。

面板 176x196，但画布必须是 256x256：1.20.1 的 `blit(loc, x, y, u, v, w, h)`
是按 256x256 贴图换算 UV 的，图小了会被放大裁切（只看到一角）。

风格：陶土工艺面板——深棕外框 + 竖向渐变的陶底 + 凹陷的炉膛内板、
凹陷格子（左上阴影、右下高光）、带刻度孔的陶管火窗、四角铆钉。
配色沿用陶罐界面那套暖木色，压暗一档换来质感：
    panel 顶 (201,150,104) → 底 (172,120,77)
    mid (163,105,62)   light (238,212,184)   dark (63,38,20)
    socket 内 (139,92,54)
槽位坐标必须和 XiaFurnaceMenu / XiaFurnaceScreen 里的常量一致。
"""
from PIL import Image, ImageDraw

W, H = 176, 196
CANVAS = 256

PANEL_TOP = (201, 150, 104)
PANEL_BOTTOM = (172, 120, 77)
MID = (163, 105, 62)
LIGHT = (238, 212, 184)
DARK = (63, 38, 20)
PLATE = (168, 116, 74)
PLATE_SHADOW = (118, 79, 47)
PLATE_LIGHT = (214, 165, 120)
SOCKET = (139, 92, 54)
SOCKET_SHADOW = (74, 46, 26)
SOCKET_LIGHT = (192, 142, 98)
CAVITY = (42, 26, 14)
TICK = (156, 114, 78)

# 燃料 / 铜焙砂 / 吹管 / 炉渣 / 坩埚
MACHINE_SLOTS = [(24, 22), (24, 46), (24, 70), (136, 22), (136, 70)]
PLAYER_SLOTS = [(8 + c * 18, 116 + r * 18) for r in range(3) for c in range(9)]
HOTBAR_SLOTS = [(8 + c * 18, 174) for c in range(9)]

PLATE_BOX = (6, 16, 169, 98)      # 炉膛内板
FIRE_BOX = (72, 20, 96, 88)       # 陶管火窗外框
FIRE_BACK = (74, 22, 94, 86)      # 陶管外圈暗部
FIRE_CAVITY = (77, 25, 91, 83)    # 火窗内腔（Java 侧 BAR_* 与这里对齐）


def socket(d, x, y):
    # 槽位坐标是物品要贴的位置；凹陷一格：外扩一圈暗框，左上再压一条阴影、右下点一条高光
    d.rectangle([x - 1, y - 1, x + 16, y + 16], fill=DARK)
    d.rectangle([x, y, x + 15, y + 15], fill=SOCKET)
    d.line([(x, y), (x + 15, y)], fill=SOCKET_SHADOW)
    d.line([(x, y), (x, y + 15)], fill=SOCKET_SHADOW)
    d.line([(x + 15, y + 1), (x + 15, y + 15)], fill=SOCKET_LIGHT)
    d.line([(x + 1, y + 15), (x + 15, y + 15)], fill=SOCKET_LIGHT)


def fire_window(d):
    x1, y1, x2, y2 = FIRE_BOX
    d.rectangle([x1, y1, x2, y2], fill=DARK)
    d.rectangle([x1 + 1, y1 + 1, x2 - 1, y2 - 1], fill=FIRE_BACK)
    d.line([(x1 + 1, y1 + 1), (x1 + 1, y2 - 1)], fill=LIGHT)
    d.line([(x1 + 1, y1 + 1), (x2 - 1, y1 + 1)], fill=LIGHT)
    # 陶管上下圆口
    cx = (x1 + x2) // 2
    d.ellipse([x1 + 2, y1 - 1, x2 - 2, y1 + 5], fill=DARK)
    d.ellipse([x1 + 2, y2 - 5, x2 - 2, y2 + 1], fill=DARK)
    # 内腔
    cx1, cy1, cx2, cy2 = FIRE_CAVITY
    d.rectangle([cx1, cy1, cx2, cy2], fill=CAVITY)
    # 刻度孔：四道横槽
    for i in range(1, 5):
        ty = cy1 + (cy2 - cy1) * i // 5
        d.line([(cx1 + 1, ty), (cx1 + 4, ty)], fill=TICK)
        d.line([(cx2 - 4, ty), (cx2 - 1, ty)], fill=TICK)


def main(path):
    im = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    # 陶底：竖向渐变 + 极轻的横向纹理
    for y in range(H):
        t = y / (H - 1)
        col = tuple(int(PANEL_TOP[i] + (PANEL_BOTTOM[i] - PANEL_TOP[i]) * t) for i in range(3))
        d.line([(0, y), (W - 1, y)], fill=col + (255,))
    for y in range(4, H - 4, 3):
        d.line([(4, y), (W - 5, y)], fill=(0, 0, 0, 10))

    # 外框：暗描边 + 内侧高光
    d.rectangle([0, 0, W - 1, H - 1], outline=DARK, width=2)
    d.rectangle([2, 2, W - 3, H - 3], outline=LIGHT)
    d.rectangle([3, 3, W - 4, H - 4], outline=MID)

    # 炉膛内板（凹陷）
    px1, py1, px2, py2 = PLATE_BOX
    d.rectangle([px1, py1, px2, py2], fill=PLATE)
    d.line([(px1, py1), (px2, py1)], fill=PLATE_SHADOW)
    d.line([(px1, py1), (px1, py2)], fill=PLATE_SHADOW)
    d.line([(px1, py2), (px2, py2)], fill=PLATE_LIGHT)
    d.line([(px2, py1), (px2, py2)], fill=PLATE_LIGHT)
    # 四角铆钉
    for bx, by in ((px1 + 3, py1 + 3), (px2 - 5, py1 + 3), (px1 + 3, py2 - 5), (px2 - 5, py2 - 5)):
        d.rectangle([bx, by, bx + 2, by + 2], fill=LIGHT)
        d.point([(bx + 1, by + 1)], fill=PLATE_SHADOW)

    for x, y in MACHINE_SLOTS:
        socket(d, x, y)
    fire_window(d)

    # 背包分隔线
    d.line([(px1, 102), (px2, 102)], fill=DARK)
    d.line([(px1, 103), (px2, 103)], fill=PLATE_LIGHT)

    for x, y in PLAYER_SLOTS + HOTBAR_SLOTS:
        socket(d, x, y)

    im.save(path)


if __name__ == "__main__":
    main(r"D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey\textures\gui\xia_furnace.png")
    print("ok")
