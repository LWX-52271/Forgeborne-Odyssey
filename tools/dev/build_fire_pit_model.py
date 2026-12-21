# -*- coding: utf-8 -*-
"""重做火塘三态模型（empty / unlit / lit）并出等轴测预览。

用法:
    py tools/dev/build_fire_pit_model.py            # 生成模型 + 预览
    py tools/dev/build_fire_pit_model.py check      # 只做校验

模型思路：一圈不规则卵石围着浅灰坑，坑里十字交叉两根烧黑的柴；
lit 态在柴堆上方加十字火苗（campfire_fire）。所有元素 y 不超过 5.5，
与 FirePitBlock.SHAPE 的碰撞箱高度一致。
"""
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")
MODEL_DIR = os.path.join(ASSETS, "models", "block")
TEX_DIR = os.path.join(ASSETS, "textures", "block")
OUT_DIR = os.path.join(HERE, "_tmp")

MAX_Y = 5.5
NS = "forgeborneodyssey"
TEX = {
    "particle": f"{NS}:block/fire_pit_stone",
    "stone": f"{NS}:block/fire_pit_stone",
    "stonedark": f"{NS}:block/fire_pit_stone_sooted",
    "ash": f"{NS}:block/fire_pit_ash",
    "char": f"{NS}:block/fire_pit_charred_log",
    "fire": "minecraft:block/campfire_fire",
}


def r2(v):
    return round(v * 20.0) / 20.0


def snip(v, lo, hi):
    return max(lo, min(hi, v))


class Builder:
    def __init__(self, seed):
        self.rng = random.Random(seed)
        self.elements = []

    def plane(self, frm, to, tex, face_names, uv=(0, 0, 16, 16), angle=45.0):
        """零厚度贴片（火苗用），绕中心 y 轴旋转，仿原版营火。"""
        el = {
            "from": [r2(v) for v in frm],
            "to": [r2(v) for v in to],
            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": angle,
                         "rescale": True},
            "shade": False,
            "faces": {n: {"uv": list(uv), "texture": tex} for n in face_names},
            "_plane": True,
        }
        self.elements.append(el)
        return el

    def cube(self, frm, to, tex, faces=None, uv_override=None, uv_scale=1.0):
        frm = [r2(v) for v in frm]
        to = [r2(v) for v in to]
        dx, dy, dz = to[0] - frm[0], to[1] - frm[1], to[2] - frm[2]
        dims = {
            "north": (dx, dy), "south": (dx, dy),
            "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz),
        }
        out = {"from": frm, "to": to, "faces": {}}
        names = faces or ["north", "south", "east", "west", "up", "down"]
        for name in names:
            w, h = dims[name]
            w = max(1, min(16, int(round(w * uv_scale))))
            h = max(1, min(16, int(round(h * uv_scale))))
            if uv_override and name in uv_override:
                u1, v1, u2, v2 = uv_override[name]
            else:
                ox = self.rng.randrange(0, 17 - w)
                oy = self.rng.randrange(0, 17 - h)
                u1, v1, u2, v2 = ox, oy, ox + w, oy + h
            out["faces"][name] = {
                "uv": [u1, v1, u2, v2],
                "texture": tex,
            }
        self.elements.append(out)
        return out


def ring_stone(b, cx, cz, angle, radius, half_w, half_d, y0, height, tex="#stone"):
    """在 (cx,cz) 周围按角度放一块轴对齐卵石。"""
    x = cx + math.cos(angle) * radius
    z = cz + math.sin(angle) * radius
    return b.cube(
        [x - half_w, y0, z - half_d],
        [x + half_w, y0 + height, z + half_d],
        tex,
        uv_scale=1.6,
    )


def build(kind):
    rng = random.Random(hash(kind) & 0xFFFF)
    b = Builder(seed=hash(kind) & 0xFFFF)

    # 灰坑：底盘略低于石圈，边缘缩到石圈里面一点，避免和石块侧壁共面
    b.cube(
        [2.9, 0.0, 2.9], [13.1, 0.55, 13.1], "#ash",
        uv_override={
            "up": [0, 0, 10, 10],
            "down": [0, 0, 10, 10],
            "north": [0, 0, 10, 1], "south": [0, 0, 10, 1],
            "east": [0, 0, 10, 1], "west": [0, 0, 10, 1],
        },
    )

    # 底层石圈：12 块拳头大的卵石，半径 6.25，高 1.5~2.2
    for i in range(12):
        angle = math.radians(15 + i * 30 + rng.uniform(-5, 5))
        hw = rng.uniform(0.9, 1.2)
        hd = rng.uniform(0.9, 1.2)
        h = 2.0 + (i % 4) * 0.2 + rng.uniform(0.0, 0.06)
        ring_stone(b, 8.0, 8.0, angle, 6.25, hw, hd, 0.0, h)

    # 上层压石：6 块压在两块之间，只补高处，形成参差
    for i in range(6):
        angle = math.radians(45 + i * 60 + rng.uniform(-6, 6))
        hw = rng.uniform(0.72, 0.95)
        hd = rng.uniform(0.72, 0.95)
        h0 = 2.02 + (i % 3) * 0.16
        h1 = 1.1 + (i % 4) * 0.15
        ring_stone(b, 8.0, 8.0, angle, 6.15, hw, hd, h0, h1, tex="#stonedark")

    # 缝隙里塞几块小石，压住石圈之间的空洞
    for i in range(6):
        angle = math.radians(0 + i * 60 + rng.uniform(-8, 8))
        hw = rng.uniform(0.4, 0.58)
        hd = rng.uniform(0.4, 0.58)
        h = rng.uniform(0.55, 0.95)
        ring_stone(b, 8.0, 8.0, angle, 6.3, hw, hd, 0.0, h, tex="#stonedark")

    if kind == "empty":
        # 空塘：坑底只留一点炭灰堆
        b.cube([6.4, 0.55, 6.4], [9.6, 0.85, 9.6], "#char")
        return b

    # 两根柴十字交叉（压在灰上）
    b.cube(
        [3.2, 0.55, 6.7], [12.8, 1.45, 9.3], "#char",
        uv_override={
            "north": [0, 0, 10, 1], "south": [0, 0, 10, 1],
            "up": [0, 4, 10, 7], "down": [0, 4, 10, 7],
            "east": [0, 0, 3, 1], "west": [0, 0, 3, 1],
        },
    )
    b.cube(
        [6.7, 0.65, 3.2], [9.3, 1.55, 12.8], "#char",
        uv_override={
            "east": [0, 0, 10, 1], "west": [0, 0, 10, 1],
            "up": [0, 4, 3, 14], "down": [0, 4, 3, 14],
            "north": [0, 0, 3, 1], "south": [0, 0, 3, 1],
        },
    )
    # 一小段压在柴堆下的细枝
    b.cube([4.6, 0.55, 7.35], [9.0, 0.95, 8.25], "#char")

    if kind == "unlit":
        return b

    # lit：十字火苗（两片零厚度贴片，仿原版营火；整帧 uv、shade=false 不吃明暗）
    b.plane([5.6, 0.65, 8.0], [10.4, 5.35, 8.0], "#fire", ("north", "south"))
    b.plane([8.0, 0.65, 5.6], [8.0, 5.35, 10.4], "#fire", ("west", "east"))
    return b


def validate(elements):
    problems = []
    conflicts = []
    for i, e in enumerate(elements):
        frm, to = e["from"], e["to"]
        if min(frm) < 0 or max(to) > 16:
            problems.append(f"#{i} 超出 0..16: {frm}->{to}")
        if to[1] > MAX_Y + 1e-6:
            problems.append(f"#{i} 高度 {to[1]} 超过碰撞箱 {MAX_Y}")
        if not e.get("_plane") and min(to[k] - frm[k] for k in range(3)) <= 0:
            problems.append(f"#{i} 厚度为 0: {frm}->{to}")
        if "rotation" in e:
            ang = e["rotation"].get("angle", 0)
            if abs(ang) not in (0, 22.5, 45):
                problems.append(f"#{i} 旋转角 {ang} 不是 22.5 的倍数")
        for fname, f in e["faces"].items():
            u = f["uv"]
            if min(u) < 0 or max(u) > 16:
                problems.append(f"#{i}.{fname} uv 越界 {u}")
            if u[2] - u[0] <= 0 or u[3] - u[1] <= 0:
                problems.append(f"#{i}.{fname} uv 空 {u}")

    # 共面：同轴同侧、同坐标、投影面积重叠
    def faces_of(e):
        frm, to = e["from"], e["to"]
        return [
            ("x", 0, frm[0], (1, 2)), ("x", 1, to[0], (1, 2)),
            ("y", 0, frm[1], (0, 2)), ("y", 1, to[1], (0, 2)),
            ("z", 0, frm[2], (1, 0)), ("z", 1, to[2], (0, 1)),
        ]

    for i, a in enumerate(elements):
        if a.get("_plane") or a.get("rotation"):
            continue
        for j in range(i + 1, len(elements)):
            b = elements[j]
            if b.get("_plane") or b.get("rotation"):
                continue
            for axis, side, coord, plane in faces_of(a):
                for axis2, side2, coord2, plane2 in faces_of(b):
                    if axis != axis2 or side != side2:
                        continue
                    # 两个面同轴、同朝向、同坐标且投影重叠 → 共面闪烁
                    if abs(coord - coord2) > 1e-6:
                        continue
                    k1, k2 = plane
                    lo1 = max(a["from"][k1], b["from"][k1])
                    hi1 = min(a["to"][k1], b["to"][k1])
                    lo2 = max(a["from"][k2], b["from"][k2])
                    hi2 = min(a["to"][k2], b["to"][k2])
                    if hi1 - lo1 > 1e-6 and hi2 - lo2 > 1e-6:
                        conflicts.append((i, j, axis, side, coord))
    return problems, conflicts


COS30 = math.cos(math.radians(30))
SIN30 = math.sin(math.radians(30))


def tex_avg(tex, uv):
    path = tex.replace("minecraft:", "")
    local = tex.replace(f"{NS}:block/", "")
    candidates = [
        os.path.join(TEX_DIR, os.path.basename(local) + ".png"),
    ]
    img = None
    for c in candidates:
        if os.path.isfile(c):
            img = Image.open(c).convert("RGBA")
            break
    if img is None:
        return (250, 150, 40, 255)
    w, h = img.size
    x1 = int(round(uv[0] / 16.0 * w))
    y1 = int(round(uv[1] / 16.0 * h))
    x2 = max(x1 + 1, int(round(uv[2] / 16.0 * w)))
    y2 = max(y1 + 1, int(round(uv[3] / 16.0 * h)))
    x1, y1 = max(0, min(w - 1, x1)), max(0, min(h - 1, y1))
    x2, y2 = max(x1 + 1, min(w, x2)), max(y1 + 1, min(h, y2))
    px = img.load()
    r = g = b = a = n = 0
    for y in range(y1, y2):
        for x in range(x1, x2):
            pr, pg, pb, pa = px[x, y]
            r += pr
            g += pg
            b += pb
            a += pa
            n += 1
    return (r // n, g // n, b // n, a // n)


def resolve(elements):
    """把共面的面推开 0.05，直到没有可修的共面（底面贴地的不算）。"""
    axis_idx = {"x": 0, "y": 1, "z": 2}
    for _ in range(80):
        _, conflicts = validate(elements)
        moved = False
        for i, j, axis, side, coord in conflicts:
            if axis == "y" and side == 0 and abs(coord) < 1e-6:
                continue  # 贴地的底面，看不见
            e = elements[j]
            k = axis_idx[axis]
            if side == 1:
                limit = MAX_Y if axis == "y" else 16.0
                new = r2(min(limit, e["to"][k] + 0.05))
                if new <= e["to"][k]:
                    new = r2(max(e["from"][k] + 0.05, e["to"][k] - 0.05))
                    e["from"][k] = new
                else:
                    e["to"][k] = new
            else:
                new = r2(max(0.0, e["from"][k] - 0.05))
                if new >= e["from"][k]:
                    e["to"][k] = r2(min(16.0, e["to"][k] + 0.05))
                else:
                    e["from"][k] = new
            moved = True
        if not moved:
            break
    problems, conflicts = validate(elements)
    return problems, conflicts


def render(elements, out_path, scale=30):
    """极简等轴测预览：只画朝向相机(+x,+y,+z)的三个面，按 x+y+z 由远到近叠。"""
    quads = []
    for e in elements:
        frm, to = e["from"], e["to"]
        specs = [
            ("up", [(frm[0], to[1], frm[2]), (to[0], to[1], frm[2]),
                    (to[0], to[1], to[2]), (frm[0], to[1], to[2])], 1.0),
            ("east", [(to[0], frm[1], frm[2]), (to[0], frm[1], to[2]),
                      (to[0], to[1], to[2]), (to[0], to[1], frm[2])], 0.72),
            ("south", [(frm[0], frm[1], to[2]), (to[0], frm[1], to[2]),
                       (to[0], to[1], to[2]), (frm[0], to[1], to[2])], 0.55),
        ]
        for name, pts, shade in specs:
            if name not in e["faces"]:
                continue
            f = e["faces"][name]
            tex = TEX_REF.get(f["texture"], f["texture"])
            col = tex_avg(tex, f["uv"])
            cx = sum(p[0] for p in pts) / 4.0
            cy = sum(p[1] for p in pts) / 4.0
            cz = sum(p[2] for p in pts) / 4.0
            quads.append((cx + cy + cz, pts, col, shade))

    raw = []
    for depth, pts, col, shade in quads:
        proj = []
        for x, y, z in pts:
            sx = (x - z) * COS30
            sy = (x + z) * SIN30 - y
            proj.append((sx, sy))
        raw.append((depth, proj, col, shade))
    xs = [p[0] for _, poly, _, _ in raw for p in poly]
    ys = [p[1] for _, poly, _, _ in raw for p in poly]
    pad = 24
    minx, maxx, miny, maxy = min(xs), max(xs), min(ys), max(ys)
    w = int((maxx - minx) * scale) + pad * 2
    h = int((maxy - miny) * scale) + pad * 2
    canvas = Image.new("RGBA", (w, h), (22, 24, 26, 255))
    draw = ImageDraw.Draw(canvas)

    def to_px(p):
        return ((p[0] - minx) * scale + pad, (p[1] - miny) * scale + pad)

    for depth, poly, col, shade in sorted(raw, key=lambda t: t[0]):
        pts = [to_px(p) for p in poly]
        c = (int(col[0] * shade), int(col[1] * shade), int(col[2] * shade), 255)
        draw.polygon(pts, fill=c)
    canvas.save(out_path)
    print("wrote", out_path)


TEX_REF = {f"#{k}": v for k, v in TEX.items()}


def main():
    only_check = len(sys.argv) > 1 and sys.argv[1] == "check"
    os.makedirs(OUT_DIR, exist_ok=True)
    failed = False
    for kind in ("empty", "unlit", "lit"):
        b = build(kind)
        resolve(b.elements)
        problems, conflicts = validate(b.elements)
        print(f"[{kind}] elements={len(b.elements)} problems={len(problems)} conflicts={len(conflicts)}")
        for p in problems:
            print("   ", p)
            failed = True
        visible = [c for c in conflicts
                   if not (c[2] == "y" and c[3] == 0 and abs(c[4]) < 1e-6)]
        ground = len(conflicts) - len(visible)
        print(f"    贴地底面重叠 {ground} 处（不可见，忽略）")
        for c in visible:
            print("    可见共面", c)
            failed = True
        if only_check:
            continue
        elements = []
        for el in b.elements:
            clean = {k: v for k, v in el.items() if not k.startswith("_")}
            elements.append(clean)
        model = {
            "format_version": "1.12.0",
            "credit": "Forgeborne Odyssey",
            "textures": TEX,
            "elements": elements,
        }
        path = os.path.join(MODEL_DIR, f"fire_pit_{kind}.json")
        with open(path, "w", encoding="utf-8", newline="\n") as fp:
            json.dump(model, fp, indent=2, ensure_ascii=False)
            fp.write("\n")
        print("wrote", path)
        render(b.elements, os.path.join(OUT_DIR, f"fire_pit_{kind}.png"))
    if failed:
        sys.exit(1)


if __name__ == "__main__":
    main()
