import json, subprocess, sys

BASE = json.load(open("D:/tmp/base_geo.json", encoding="utf8"))
PY = r"C:/Users/86134/.dsh/dsh-runtimes/dsh-primary-runtime/dependencies/python/python.exe"
FACE_ORDER = ["north", "south", "east", "west", "up", "down"]

VARIANTS = [
    dict(key="elder", label="老人", scale=(0.97, 0.93, 0.97),
         pal={"linen": (188, 180, 164), "linen_lt": (202, 195, 180), "linen_dk": (158, 149, 132),
              "skin": (198, 158, 120), "skin_dk": (164, 125, 93), "skin_lt": (215, 180, 144),
              "hair": (172, 168, 160), "eye": (36, 30, 26),
              "scarf": (112, 101, 84), "scarf_lt": (133, 121, 101),
              "ochre": (126, 103, 86), "ochre_dk": (102, 82, 68)},
         add=[dict(name="beard", group="head", mat="hair", frm=(-2.1, 20.9, -3.95), to=(2.1, 22.6, -3.3)),
              dict(name="beard_tip", group="head", mat="hair", frm=(-1.3, 19.9, -3.85), to=(1.3, 21.0, -3.35))],
         mat={"beard": "hair", "beard_tip": "hair"}, flags={"wrinkles": True, "moustache": True}),
    dict(key="woman", label="女性", scale=(0.93, 0.96, 0.96),
         pal={"hair": (26, 21, 17), "eye": (20, 16, 13),
              "skin": (186, 135, 96), "skin_dk": (150, 104, 70), "skin_lt": (204, 153, 112),
              "linen": (212, 204, 187), "linen_lt": (224, 217, 201), "linen_dk": (189, 179, 161),
              "ochre": (150, 112, 84), "ochre_dk": (124, 90, 66),
              "scarf": (26, 21, 17), "scarf_lt": (40, 33, 27)},
         add=[dict(name="hair_tail", group="head", mat="hair", frm=(-2.4, 16.4, 3.05), to=(2.4, 23.6, 4.25))],
         mat={"hair_tail": "hair"}, flags={"feminine": True, "apron_linen": True},
         edit={"skirt": dict(frm=(-4.3, 5.9, -2.85), to=(4.3, 14.75, 2.85))}),
    dict(key="potter", label="陶匠", scale=(1.0, 0.99, 1.0),
         pal={"ochre": (112, 78, 57), "ochre_dk": (96, 66, 48), "clay": (132, 110, 92),
              "linen": (200, 191, 174), "linen_dk": (170, 160, 143),
              "scarf": (120, 92, 64), "scarf_lt": (142, 110, 78)},
         mat={"forearm_left": "clay", "forearm_right": "clay",
              "hand_left_mesh": "clay", "hand_right_mesh": "clay"},
         flags={"clay_smear": True},
         edit={"apron": dict(frm=(-3.15, 8.1, -3.02), to=(3.15, 14.4, -2.72))}),
    dict(key="chief", label="族长", scale=(1.02, 1.0, 1.02), tex=256,
         pal={"trim": (52, 39, 30), "trim_lt": (74, 55, 40),
              "leather": (96, 70, 45), "leather_lt": (118, 88, 56),
              "jade": (86, 158, 140), "jade_dk": (58, 118, 104)},
         add=[dict(name="crown", group="head", frm=(-2.7, 28.05, -2.7), to=(2.7, 30.1, 2.7)),
              dict(name="staff", group="hand_right", frm=(5.2, 3.6, -0.75), to=(6.6, 26.2, 0.65)),
              dict(name="staff_head", group="hand_right", frm=(4.9, 26.2, -1.05), to=(6.9, 28.3, 0.95))],
         mat={"crown": "trim", "staff": "leather", "staff_head": "jade"},
         flags={"chief": True}),
    dict(key="warrior", label="武士", scale=(1.0, 1.0, 1.0), tex=256,
         pal={"linen": (192, 180, 156), "linen_dk": (162, 150, 127),
              "leather": (104, 74, 47), "leather_lt": (128, 95, 60),
              "jade": (86, 158, 140), "jade_dk": (58, 118, 104),
              "bone": (226, 216, 190), "trim": (58, 45, 34)},
         add=[dict(name="vest", group="chest", frm=(-4.25, 15.9, -2.45), to=(4.25, 20.3, 2.45)),
              dict(name="pad_right", group="shoulder_right", frm=(4.1, 19.4, -2.1), to=(7.9, 21.6, 2.1)),
              dict(name="pad_left", group="shoulder_left", frm=(-7.9, 19.4, -2.1), to=(-4.1, 21.6, 2.1)),
              dict(name="spear", group="hand_right", frm=(5.2, 1.0, -0.7), to=(6.6, 26.6, 0.7)),
              dict(name="spear_tip", group="hand_right", frm=(4.8, 26.6, -1.1), to=(7.0, 30.0, 1.1))],
         mat={"vest": "leather", "pad_left": "leather", "pad_right": "leather",
              "spear": "leather", "spear_tip": "bone"},
         flags={"warrior": True}),
    dict(key="child", label="儿童", scale=(0.68, 0.68, 0.68), head_rigid=True,
         pal={"skin": (186, 132, 90), "skin_lt": (203, 152, 110), "skin_dk": (148, 96, 62),
              "linen": (208, 194, 164)},
         flags={"child": True}),
]

HEAD_CUBES = {"head_mesh", "nose", "hood_cap", "hood_back", "bun", "hairpin"}


def build(v):
    sx, sy, sz = v["scale"]
    T = lambda p: [round(p[0] * sx, 4), round(p[1] * sy, 4), round(p[2] * sz, 4)]
    bones = [dict(name=b["name"], parent=b["parent"], pivot=T(b["pivot"]), rotation=b["rotation"])
             for b in BASE["bones"]]
    head_shift = round(21.7 * sy + 0.12 - 21.6, 4) if v.get("head_rigid") else 0
    if head_shift:
        for b in bones:
            if b["name"] in ("head", "hair_bun"):
                b["pivot"][1] = round(b["pivot"][1] + head_shift, 4)
    cubes = []
    for c in BASE["cubes"]:
        frm, to = T(c["from"]), T(c["to"])
        if v.get("edit") and c["name"] in v["edit"]:
            frm, to = T(v["edit"][c["name"]]["frm"]), T(v["edit"][c["name"]]["to"])
        if head_shift and c["name"] in HEAD_CUBES:
            frm = [c["from"][0], round(c["from"][1] + head_shift, 4), c["from"][2]]
            to = [c["to"][0], round(c["to"][1] + head_shift, 4), c["to"][2]]
        cubes.append(dict(name=c["name"], group=c["group"], frm=frm, to=to))
    for a in v.get("add", []):
        cubes.append(dict(name=a["name"], group=a["group"], frm=T(a["frm"]), to=T(a["to"])))
    return bones, cubes


def pack(cubes, TEX=128, pad=1):
    y_used = 0
    x_start = 0
    items = []
    for c in cubes:
        dx, dy, dz = (round(c["to"][i] - c["frm"][i], 4) for i in range(3))
        dims = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy),
                "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
        for d in FACE_ORDER:
            wu, hu = dims[d]
            items.append((c["name"], d, max(1, int(round(wu * 2))), max(1, int(round(hu * 2)))))
    items.sort(key=lambda t: (-t[3], -t[2]))
    rects, rows, rowh = {}, [], 0
    for name, d, w, h in items:
        placed = False
        for row in rows:
            if h <= row[1] and row[2] + w <= TEX:
                rects[(name, d)] = [row[2], row[0], row[2] + w, row[0] + h]
                row[2] += w + pad
                placed = True
                break
        if not placed:
            if y_used + h > TEX:
                raise SystemExit("atlas overflow at %s/%s" % (name, d))
            rows.append([y_used, h, x_start])
            rects[(name, d)] = [x_start, y_used, x_start + w, y_used + h]
            rows[-1][2] = x_start + w + pad
            y_used += h + pad
    return rects, y_used


def main():
    out = []
    for v in VARIANTS:
        bones, cubes = build(v)
        TEX = v.get("tex", 128)
        rects, used = pack(cubes, TEX=TEX)
        spec = dict(name="xia_villager_" + v["key"], label=v["label"], tex=TEX,
                    bones=bones,
                    cubes=[dict(name=c["name"], group=c["group"], frm=c["frm"], to=c["to"],
                                uv={d: rects[(c["name"], d)] for d in FACE_ORDER}) for c in cubes])
        json.dump(spec, open("D:/tmp/spec_%s.json" % v["key"], "w", encoding="utf8"), ensure_ascii=False)
        faces = [dict(cube=c["name"], dir=d, x=rects[(c["name"], d)][0], y=rects[(c["name"], d)][1],
                      rw=rects[(c["name"], d)][2] - rects[(c["name"], d)][0],
                      rh=rects[(c["name"], d)][3] - rects[(c["name"], d)][1])
                 for c in cubes for d in FACE_ORDER]
        json.dump(dict(faces=faces), open("D:/tmp/atlas_%s.json" % v["key"], "w", encoding="utf8"))
        ov = dict(pal={k: list(x) for k, x in v.get("pal", {}).items()},
                  mat=v.get("mat", {}), flags=v.get("flags", {}))
        subprocess.run([PY, "D:/tmp/paint_var.py", "D:/tmp/atlas_%s.json" % v["key"],
                        "D:/tmp/xia_villager_%s.png" % v["key"], json.dumps(ov), str(TEX)], check=True,
                       cwd="D:/tmp")
        out.append((v["key"], len(bones), len(cubes), used))
    for k, nb, nc, used in out:
        print("%-8s bones %d cubes %d atlas_rows %d" % (k, nb, nc, used))


main()
