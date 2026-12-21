"""夏代聚落 A 期：陶鬲 / 陶豆 / 陶盆 / 窖穴口 的贴图与模型生成器。

产出（全部写进 src/main/resources/assets/forgeborneodyssey）：
  textures/block/pottery_gray.png  灰陶素面
  textures/block/pottery_soot.png  熏黑的鬲足
  textures/block/pottery_inner.png 器口内腔暗面
  textures/block/pit_shadow.png    窖穴口的黑
  textures/item/greenware_li.png / greenware_dou.png / greenware_basin.png  生坯图标
  models/block/pottery_li.json / pottery_dou.json / pottery_basin.json / storage_pit_mouth.json
  models/item/pottery_li.json / pottery_dou.json / pottery_basin.json / storage_pit_mouth.json
  models/item/greenware_li.json / greenware_dou.json / greenware_basin.json
  models/item/pit_lid.json          窖穴木盖（BER 用独立模型，绕北缘铰链翻起）
  blockstates/pottery_li.json / pottery_dou.json / pottery_basin.json / storage_pit_mouth.json

用法：py tools/dev/gen_xia_pottery_phase_a.py
"""
import json
import os
import random

ROOT = os.environ.get("FBO_OUT_ROOT") or os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "..", "..",
    "src", "main", "resources", "assets", "forgeborneodyssey")
MOD = "forgeborneodyssey"


def _write(rel, text):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def _json(rel, obj):
    _write(rel, json.dumps(obj, ensure_ascii=False, indent=1) + "\n")


# ---------------------------------------------------------------- textures
def noise_texture(rel, base, spread, seed, bands=None, edge=None):
    """base=(r,g,b), spread 每像素明暗抖动；bands=(方向, 条数, 幅度) 做轮痕；edge=上下压暗幅度。"""
    from PIL import Image
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        col_shift = 0
        if bands:
            sign, period, amp = bands
            col_shift = int(round(amp * rnd.uniform(-1, 1))) if (y if sign == "h" else 0) % period == 0 else 0
        for x in range(16):
            d = rnd.randint(-spread, spread) + col_shift
            if edge:
                if y == 0:
                    d -= edge
                elif y == 15:
                    d -= edge // 2
            px[x, y] = (max(0, min(255, base[0] + d)), max(0, min(255, base[1] + d)),
                        max(0, min(255, base[2] + d)), 255)
    os.makedirs(os.path.dirname(os.path.join(ROOT, rel)), exist_ok=True)
    img.save(os.path.join(ROOT, rel))


def clay_icon(rel, rows, hi, mid, dark):
    """把 16x16 ASCII 图稿画成生坯图标：h=亮泥色，d=凹槽/中间色，D=轮廓暗色。"""
    from PIL import Image
    pal = {"h": hi, "d": mid, "D": dark}
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    assert len(rows) == 16, rel
    for y, row in enumerate(rows):
        assert len(row) == 16, (rel, y, len(row))
        for x, ch in enumerate(row):
            if ch in pal:
                px[x, y] = pal[ch] + (255,)
    os.makedirs(os.path.dirname(os.path.join(ROOT, rel)), exist_ok=True)
    img.save(os.path.join(ROOT, rel))


LI_ICON = [
    "................",
    "....DDDDDDDD....",
    "...DhhhhhhhhD...",
    "...DhhhhhhhhD...",
    "....DddddddD....",
    "....DhhhhhhD....",
    "...DhhhhhhhhD...",
    "..DhhhhhhhhhhD..",
    "..DhhhhhhhhhhD..",
    "..DhhDhhhhDhhD..",
    "..DhhDhhhhDhhD..",
    "..DhhDhhhhDhhD..",
    "..DhhDhhhhDhhD..",
    "...DD.DhhD.DD...",
    "...D..DhhD..D...",
    "................",
]
DOU_ICON = [
    "................",
    "................",
    "..DDDDDDDDDDDD..",
    ".DhhhhhhhhhhhhD.",
    ".DhhhhhhhhhhhhD.",
    "..DhhhhhhhhhhD..",
    "....DDDhhDDD....",
    "......DhhD......",
    "......DhhD......",
    ".....DDhhDD.....",
    "....DhhhhhhD....",
    "...DhhhhhhhhD...",
    "...DhhhhhhhhD...",
    "..DhhhhhhhhhhD..",
    "..DDDDDDDDDDDD..",
    "................",
]
BASIN_ICON = [
    "................",
    "................",
    "...DDDDDDDDDD...",
    "..DhhhhhhhhhhD..",
    "..DhhhhhhhhhhD..",
    "..DhhhhhhhhhhD..",
    "...DhhhhhhhhD...",
    "....DhhhhhhD....",
    "....DhhhhhhD....",
    ".....DhhhhD.....",
    ".....DhhhhD.....",
    "......DhhD......",
    "......DDDD......",
    "................",
    "................",
    "................",
]


def gen_textures():
    noise_texture("textures/block/pottery_gray.png", (148, 145, 139), 7, 11,
                  bands=("h", 3, 4), edge=10)
    noise_texture("textures/block/pottery_soot.png", (62, 56, 52), 6, 12, edge=6)
    noise_texture("textures/block/pottery_inner.png", (46, 42, 38), 4, 13, edge=0)
    noise_texture("textures/block/pit_shadow.png", (20, 18, 16), 3, 14, edge=0)
    clay_icon("textures/item/greenware_li.png", LI_ICON,
              (188, 168, 138), (158, 140, 112), (122, 104, 82))
    clay_icon("textures/item/greenware_dou.png", DOU_ICON,
              (188, 168, 138), (158, 140, 112), (122, 104, 82))
    clay_icon("textures/item/greenware_basin.png", BASIN_ICON,
              (188, 168, 138), (158, 140, 112), (122, 104, 82))


# ---------------------------------------------------------------- models
def r2(v):
    return round(v + 0.0, 2)


def box(frm, to, tex, faces=None, name=None):
    """一个元素盒；faces 为 None 时六面都用同一贴图，否则 {面: 贴图键}。缺省 uv 让 MC 自动投影。"""
    f = frm if faces is None else None
    out = {"from": [r2(v) for v in frm], "to": [r2(v) for v in to]}
    faces_json = {}
    dirs = faces if faces is not None else {d: tex for d in
                                            ("down", "up", "north", "south", "west", "east")}
    for d, t in faces_json_items(dirs):
        faces_json[d] = {"texture": t}
    out["faces"] = faces_json
    if name:
        out["name"] = name
    return out


def faces_json_items(d):
    order = ("down", "up", "north", "south", "west", "east")
    return [(k, d[k]) for k in order if k in d]


def _leg_box(cx, cz, half, y0, y1, tex):
    return box([cx - half, y0, cz - half], [cx + half, y1, cz + half], tex)


def _display(factor=1.0):
    """手持/掉落/物品展示框用的七组 display（与 quern_upper 同款基准，factor 按模型大小微调）。"""
    s = lambda v: round(v * factor, 4)
    return {
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [s(0.375)] * 3},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [s(0.375)] * 3},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [s(0.4)] * 3},
        "firstperson_lefthand": {"rotation": [0, -135, 0], "scale": [s(0.4)] * 3},
        "ground": {"translation": [0, 3, 0], "scale": [s(0.25)] * 3},
        "gui": {"rotation": [30, -135, 0], "scale": [s(0.625)] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [s(0.5)] * 3},
    }


def gen_pottery_li():
    """陶鬲：三只袋足（前 A、左后 B、右后 C，互成 120°）、圆鼓腹、束颈、折沿。"""
    dirs = [(0.0, -1.0), (-0.866, 0.5), (0.866, 0.5)]
    elements = []
    # 三袋足：每足三段（足尖 → 足腰 → 鼓腹）
    for dx, dz in dirs:
        cx = 8.0 + dx * 4.7
        cz = 8.0 + dz * 4.7
        elements.append(_leg_box(cx, cz, 1.55, 0.0, 2.6, "#soot"))
        cx = 8.0 + dx * 4.15
        cz = 8.0 + dz * 4.15
        elements.append(_leg_box(cx, cz, 2.1, 2.6, 6.2, "#soot"))
        cx = 8.0 + dx * 3.45
        cz = 8.0 + dz * 3.45
        elements.append(_leg_box(cx, cz, 2.75, 6.1, 9.8, "#gray"))
    # 腹、肩、颈
    elements.append(box([2.7, 9.6, 2.7], [13.3, 11.6, 13.3], "#gray", name="belly"))
    elements.append(box([3.9, 11.6, 3.9], [12.1, 12.6, 12.1], "#gray", name="shoulder"))
    elements.append(box([5.3, 12.6, 5.3], [10.7, 13.7, 10.7], "#gray", name="neck"))
    # 折沿：四片口壁围出一圈外侈的沿，内侧铺一层暗面
    elements.append(box([4.1, 13.7, 4.1], [11.9, 14.6, 5.4], "#gray", name="rim_n"))
    elements.append(box([4.1, 13.7, 10.6], [11.9, 14.6, 11.9], "#gray", name="rim_s"))
    elements.append(box([4.1, 13.7, 5.4], [5.4, 14.6, 10.6], "#gray", name="rim_w"))
    elements.append(box([10.6, 13.7, 5.4], [11.9, 14.6, 10.6], "#gray", name="rim_e"))
    # 内口面要高出颈口顶面(13.7)一点，否则会被颈的顶面整个盖住看不见
    elements.append(box([5.4, 13.72, 5.4], [10.6, 13.78, 10.6], "#inner",
                        faces={"up": "#inner"}, name="mouth"))
    model = {
        "textures": {
            "particle": MOD + ":block/pottery_gray",
            "gray": MOD + ":block/pottery_gray",
            "soot": MOD + ":block/pottery_soot",
            "inner": MOD + ":block/pottery_inner",
        },
        "elements": elements,
        "display": _display(1.0),
    }
    _json("models/block/pottery_li.json", model)
    _json("blockstates/pottery_li.json", {"variants": {"": {"model": MOD + ":block/pottery_li"}}})
    _json("models/item/pottery_li.json", {"parent": MOD + ":block/pottery_li"})


def gen_pottery_dou():
    """陶豆：喇叭形圈足、细柄、浅盘、宽折沿。"""
    elements = [
        box([3.9, 0.0, 3.9], [12.1, 1.2, 12.1], "#gray", name="foot_ring"),
        box([4.9, 1.2, 4.9], [11.1, 2.4, 11.1], "#gray", name="foot_mid"),
        box([5.9,2.4,5.9],[10.1,3.6,10.1], "#gray", name="foot_top"),
        box([6.7,3.6,6.7],[9.3,6.6,9.3], "#gray", name="stem"),
        box([6.1,6.6,6.1],[9.9,7.2,9.9], "#gray", name="bowl_base"),
        box([3.6,7.2,3.6],[12.4,8.4,12.4], "#gray", name="bowl_low"),
        box([2.9,8.4,2.9],[13.1,9.6,13.1], "#gray", name="bowl_up"),
        box([2.6,9.6,2.6],[13.4,10.6,3.9], "#gray", name="rim_n"),
        box([2.6,9.6,12.1],[13.4,10.6,13.4], "#gray", name="rim_s"),
        box([2.6,9.6,3.9],[3.9,10.6,12.1], "#gray", name="rim_w"),
        box([12.1,9.6,3.9],[13.4,10.6,12.1], "#gray", name="rim_e"),
        box([3.9,9.62,3.9],[12.1,9.68,12.1], "#inner", faces={"up": "#inner"}, name="mouth"),
    ]
    model = {
        "textures": {
            "particle": MOD + ":block/pottery_gray",
            "gray": MOD + ":block/pottery_gray",
            "inner": MOD + ":block/pottery_inner",
        },
        "elements": elements,
        "display": _display(1.2),
    }
    _json("models/block/pottery_dou.json", model)
    _json("blockstates/pottery_dou.json", {"variants": {"": {"model": MOD + ":block/pottery_dou"}}})
    _json("models/item/pottery_dou.json", {"parent": MOD + ":block/pottery_dou"})


def gen_pottery_basin():
    """陶盆：平底、斜直腹、折沿宽口。"""
    elements = [
        box([4.2, 0.0, 4.2], [11.8, 0.9, 11.8], "#gray", name="base"),
        box([3.4, 0.9, 3.4], [12.6, 2.8, 12.6], "#gray", name="wall_low"),
        box([2.4, 2.8, 2.4], [13.6, 4.4, 13.6], "#gray", name="wall_up"),
        box([1.6, 4.4, 1.6], [14.4, 5.5, 3.6], "#gray", name="rim_n"),
        box([1.6, 4.4, 12.4], [14.4, 5.5, 14.4], "#gray", name="rim_s"),
        box([1.6, 4.4, 3.6], [3.6, 5.5, 12.4], "#gray", name="rim_w"),
        box([12.4, 4.4, 3.6], [14.4, 5.5, 12.4], "#gray", name="rim_e"),
        box([3.0, 4.46, 3.0], [13.0, 4.52, 13.0], "#inner", faces={"up": "#inner"}, name="floor"),
    ]
    model = {
        "textures": {
            "particle": MOD + ":block/pottery_gray",
            "gray": MOD + ":block/pottery_gray",
            "inner": MOD + ":block/pottery_inner",
        },
        "elements": elements,
        "display": _display(1.2),
    }
    _json("models/block/pottery_basin.json", model)
    _json("blockstates/pottery_basin.json", {"variants": {"": {"model": MOD + ":block/pottery_basin"}}})
    _json("models/item/pottery_basin.json", {"parent": MOD + ":block/pottery_basin"})


def gen_storage_pit_mouth():
    """窖穴口：夯土围埂 + 木框 + 洞内暗面；木盖是独立模型（pit_lid），由 BER 绕北缘翻起。"""
    earth = "#earth"
    elements = [
        box([0, 0, 0], [16, 3.2, 4.2], earth, name="collar_n"),
        box([0, 0, 11.8], [16, 3.2, 16], earth, name="collar_s"),
        box([0, 0, 4.2], [4.2, 3.2, 11.8], earth, name="collar_w"),
        box([11.8, 0, 4.2], [16, 3.2, 11.8], earth, name="collar_e"),
        box([4.3, 0, 4.3], [11.7, 1.6, 11.7], "#dark",
            faces={"up": "#dark", "north": "#dark", "south": "#dark", "west": "#dark", "east": "#dark"},
            name="shaft"),
        box([2.9, 3.2, 2.9], [13.1, 4.6, 4.5], "#wood", name="frame_n"),
        box([2.9, 3.2, 11.5], [13.1, 4.6, 13.1], "#wood", name="frame_s"),
        box([2.9, 3.2, 4.5], [4.5, 4.6, 11.5], "#wood", name="frame_w"),
        box([11.5, 3.2, 4.5], [13.1, 4.6, 11.5], "#wood", name="frame_e"),
    ]
    model = {
        "textures": {
            "particle": MOD + ":block/rammed_earth",
            "earth": MOD + ":block/rammed_earth",
            "wood": "minecraft:block/spruce_planks",
            "dark": MOD + ":block/pit_shadow",
        },
        "elements": elements,
        "display": _display(1.0),
    }
    _json("models/block/storage_pit_mouth.json", model)
    _json("blockstates/storage_pit_mouth.json", {"variants": {
        "open=false": {"model": MOD + ":block/storage_pit_mouth"},
        "open=true": {"model": MOD + ":block/storage_pit_mouth"},
    }})
    _json("models/item/storage_pit_mouth.json", {"parent": MOD + ":block/storage_pit_mouth"})

    # 木盖：盖板 + 两根横撑 + 一道顺水扶手。BER 以 (0.5, 5.0/16, 2.6/16) 为铰链绕 X 轴翻起。
    lid = {
        "textures": {
            "particle": "minecraft:block/spruce_planks",
            "planks": "minecraft:block/spruce_planks",
            "batten": "minecraft:block/dark_oak_planks",
        },
        "elements": [
            box([2.6, 4.6, 2.6], [13.4, 5.4, 13.4], "#planks", name="lid_board"),
            box([2.6, 5.4, 3.8], [13.4, 5.9, 4.8], "#batten", name="batten_n"),
            box([2.6, 5.4, 11.2], [13.4, 5.9, 12.2], "#batten", name="batten_s"),
            box([7.4, 5.4, 4.8], [8.6, 5.9, 11.2], "#batten", name="handle"),
        ],
    }
    _json("models/item/pit_lid.json", lid)


def gen_item_models():
    for n in ("greenware_li", "greenware_dou", "greenware_basin"):
        _json("models/item/%s.json" % n, {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": MOD + ":item/" + n},
        })


def main():
    gen_textures()
    gen_pottery_li()
    gen_pottery_dou()
    gen_pottery_basin()
    gen_storage_pit_mouth()
    gen_item_models()
    print("xia pottery phase A visuals written to", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
