# -*- coding: utf-8 -*-
"""把熔炼炉模型粗略渲染成等轴测预览图，用来检查比例/开口/火苗位置。"""
import json
import math
import os

from PIL import Image, ImageDraw

def _repo_root(start):
    p = os.path.dirname(os.path.abspath(start))
    while p and not os.path.isdir(os.path.join(p, "src", "main")):
        parent = os.path.dirname(p)
        if parent == p:
            break
        p = parent
    return p


ROOT = _repo_root(__file__)
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")
OUT = os.path.join(ROOT, "build", "furnace_preview.png")

SCALE = 26


def tex_avg(path, uv):
    img = Image.open(path).convert("RGBA")
    w, h = img.size
    u1, v1, u2, v2 = uv
    # uv 是像素单位，16 单位 = 整张图
    x1 = int(round(u1 / 16.0 * w))
    y1 = int(round(v1 / 16.0 * h))
    x2 = int(round(u2 / 16.0 * w))
    y2 = int(round(v2 / 16.0 * h))
    xs = sorted((max(0, min(w - 1, x1)), max(0, min(w, x2))))
    ys = sorted((max(0, min(h - 1, y1)), max(0, min(h, y2))))
    px = img.load()
    r = g = b = a = 0
    n = 0
    for y in range(ys[0], max(ys[0] + 1, ys[1])):
        for x in range(xs[0], max(xs[0] + 1, xs[1])):
            pr, pg, pb, pa = px[x, y]
            if pa < 128:
                continue
            r += pr
            g += pg
            b += pb
            a += pa
            n += 1
    if n == 0:
        return (200, 200, 200, 0)
    return (r // n, g // n, b // n, a // n)


FACE_DEFS = {
    "north": lambda f, t: [((f[0], f[1], f[2])), (t[0], f[1], f[2]), (t[0], t[1], f[2]), (f[0], t[1], f[2])],
    "south": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    "west": lambda f, t: [(f[0], f[1], f[2]), (f[0], f[1], t[2]), (f[0], t[1], t[2]), (f[0], t[1], f[2])],
    "east": lambda f, t: [(t[0], f[1], f[2]), (t[0], f[1], t[2]), (t[0], t[1], t[2]), (t[0], t[1], f[2])],
    "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    "down": lambda f, t: [(f[0], f[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
}

FACE_NORMAL = {
    "north": (0, 0, -1), "south": (0, 0, 1),
    "east": (1, 0, 0), "west": (-1, 0, 0),
    "up": (0, 1, 0), "down": (0, -1, 0),
}

SHADE = {"north": 0.92, "south": 0.92, "east": 1.0, "west": 0.78, "up": 1.08, "down": 0.6}


def project(p, yaw=math.radians(-35), pitch=math.radians(32)):
    x, y, z = p
    cx = x - 8.0
    cz = z - 8.0
    cy = y - 8.0
    # 绕 Y
    rx = cx * math.cos(yaw) - cz * math.sin(yaw)
    rz = cx * math.sin(yaw) + cz * math.cos(yaw)
    # 绕 X
    ry = cy * math.cos(pitch) - rz * math.sin(pitch)
    depth = cy * math.sin(pitch) + rz * math.cos(pitch)
    return rx, ry, depth


def _solve3(m, v):
    """3x3 线性方程组（克拉默法则）。"""
    def det(a):
        return (a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1])
                - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0])
                + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]))
    d = det(m)
    if abs(d) < 1e-9:
        return (0.0, 0.0, 0.0)
    out = []
    for col in range(3):
        mm = [row[:] for row in m]
        for r in range(3):
            mm[r][col] = v[r]
        out.append(det(mm) / d)
    return tuple(out)


def _affine_inv(dst, src):
    """把屏幕坐标映射回贴图坐标的仿射系数（PIL 用 a,b,c,d,e,f）。"""
    p0, p1, p2 = dst[0], dst[1], dst[2]
    m = [[p0[0], p0[1], 1], [p1[0], p1[1], 1], [p2[0], p2[1], 1]]
    a, b, c = _solve3(m, [src[0][0], src[1][0], src[2][0]])
    d, e, f = _solve3(m, [src[0][1], src[1][1], src[2][1]])
    return (a, b, c, d, e, f)


def render(model_name, textures_dir, yaw_deg=-35, out=None):
    names = model_name if isinstance(model_name, (list, tuple)) else [model_name]
    merged = {"textures": {}, "elements": []}
    for n in names:
        mm = json.load(open(os.path.join(ASSETS, "models", "block", n + ".json"), encoding="utf-8"))
        for k, v in mm["textures"].items():
            merged["textures"][k] = v
        merged["elements"].extend(mm["elements"])
    model = merged
    tex_map = model["textures"]
    faces = []
    for el in model["elements"]:
        f, t = el["from"], el["to"]
        for face_name, data in el["faces"].items():
            pts3 = FACE_DEFS[face_name](f, t)
            tex = data["texture"].lstrip("#")
            path = os.path.join(textures_dir, tex_map[tex].split("/")[-1] + ".png")
            pc = [project(p, yaw=math.radians(yaw_deg)) for p in pts3]
            depth = sum(p[2] for p in pc) / 4.0
            scr = [(p[0] * SCALE, -p[1] * SCALE) for p in pc]
            faces.append((depth, scr, path, data.get("uv", [0, 0, 16, 16]), SHADE[face_name]))
    faces.sort(key=lambda x: x[0])  # 远的先画，近的后画（painter）

    W = H = 420
    img = Image.new("RGBA", (W, H), (28, 30, 34, 255))
    ox, oy = 210, 300
    for _, poly, path, uv, shade in faces:
        pts = [(ox + px, oy + py) for px, py in poly]
        tex_img = Image.open(path).convert("RGBA")
        tw, th = tex_img.size
        u1, v1, u2, v2 = uv
        # 贴图角点（像素）与多边形角点一一对应（左上、右上、右下、左下）
        src = [(u1 / 16.0 * tw, v1 / 16.0 * th), (u2 / 16.0 * tw, v1 / 16.0 * th),
               (u2 / 16.0 * tw, v2 / 16.0 * th), (u1 / 16.0 * tw, v2 / 16.0 * th)]
        coef = _affine_inv(pts, src)
        warped = tex_img.transform((W, H), Image.AFFINE, coef, resample=Image.NEAREST)
        if shade != 1.0:
            r, g, b, a = warped.split()
            r = r.point(lambda v: min(255, int(v * shade)))
            g = g.point(lambda v: min(255, int(v * shade)))
            b = b.point(lambda v: min(255, int(v * shade)))
            warped = Image.merge("RGBA", (r, g, b, a))
        # 只保留这个面多边形以内的像素再合成
        mask = Image.new("L", (W, H), 0)
        ImageDraw.Draw(mask).polygon(pts, fill=255)
        keep = Image.composite(warped.split()[3], Image.new("L", (W, H), 0), mask)
        layered = warped.copy()
        layered.putalpha(keep)
        img = Image.alpha_composite(img, layered)
    img.save(out or OUT)
    print("wrote", out or OUT)


if __name__ == "__main__":
    tex = os.path.join(ASSETS, "textures", "block")
    # 装满料、正在烧的炉子：炉体 + 坩埚 + 焙砂 + 熔剂 + 木炭
    full = ["smelting_furnace_lit2", "smelting_furnace_crucible",
            "smelting_furnace_ore_pot_4", "smelting_furnace_flux_pot_2",
            "smelting_furnace_charcoal_3"]
    render(full, tex, yaw_deg=-35, out=os.path.join(ROOT, "build", "furnace_preview.png"))
    render(full, tex, yaw_deg=0, out=os.path.join(ROOT, "build", "furnace_front.png"))
    render("smelting_furnace", tex, yaw_deg=-25, out=os.path.join(ROOT, "build", "furnace_cold.png"))
    render(full, tex, yaw_deg=250, out=os.path.join(ROOT, "build", "furnace_east.png"))
