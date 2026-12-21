#!/usr/bin/env python3
"""Synthetic selftest fixture for the Xia capital renderer.

Writes tools/dev/out/xia_render_selftest/dump.bin + views.json and (by default) runs
    python tools/dev/xia_capital_render.py --selftest --stats
so the renderer can be validated without the real blueprint dump.

Fixture scene: a small thatched timber hall (wattle-and-daub walls, timber pillars, beams,
thatched gable roof with eaves/upper courses/ridge, straw door, timber lattice windows, water pool,
oak tree) plus a specimen row of blocks, stairs, slab, oak door, beams, pillars, wall pieces,
doors, roof parts, a cross plant and grass.
"""
from __future__ import annotations

import json
import struct
import subprocess
import sys
from pathlib import Path

import numpy as np

DEV_DIR = Path(__file__).resolve().parent
REPO_ROOT = DEV_DIR.parents[1]
OUT_DIR = DEV_DIR / "out" / "xia_render_selftest"


class Scene:
    def __init__(self, sx: int, sy: int, sz: int, min_x: int = 0, min_y: int = 0, min_z: int = 0):
        self.sx, self.sy, self.sz = sx, sy, sz
        self.min_x, self.min_y, self.min_z = min_x, min_y, min_z
        self.palette = ["<untouched>", "minecraft:air"]
        self._ids = {s: i for i, s in enumerate(self.palette)}
        self.grid = np.zeros((sx, sz, sy), dtype=np.uint16)  # 0 = untouched
        self.grid[:] = 1  # air
        self.set_count = 0

    def pid(self, key: str) -> int:
        if key not in self._ids:
            self._ids[key] = len(self.palette)
            self.palette.append(key)
        return self._ids[key]

    def set(self, x: int, y: int, z: int, key: str | None) -> None:
        if not (0 <= x < self.sx and 0 <= y < self.sy and 0 <= z < self.sz):
            raise ValueError(f"cell out of range: {(x, y, z)}")
        self.grid[x, z, y] = 1 if key is None else self.pid(key)
        self.set_count += 1

    def write_dump(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        with open(path, "wb") as f:
            f.write(b"XIABP1\x00\x00")
            f.write(struct.pack("<7i", self.min_x, self.min_y, self.min_z, self.sx, self.sy, self.sz, len(self.palette)))
            for s in self.palette:
                b = s.encode("utf-8")
                f.write(struct.pack("<i", len(b)))
                f.write(b)
            f.write(np.ascontiguousarray(self.grid, dtype="<u2").tobytes())


def build_scene() -> Scene:
    sc = Scene(28, 13, 22)  # x 0..27, y 0..12, z 0..21
    M = "minecraft:"
    F = "forgeborneodyssey:"

    # ---------------- ground layer y=0: rammed earth platform, grass border + patches, plank floor
    for x in range(1, 27):
        for z in range(1, 21):
            sc.set(x, 0, z, F + "rammed_earth")
    for x in range(0, 28):
        for z in range(0, 22):
            if x in (0, 27) or z in (0, 21):
                sc.set(x, 0, z, M + "grass_block[snowy=false]")
    patches = [(2, 1), (3, 2), (4, 14), (2, 16), (3, 17), (21, 14), (22, 15), (24, 14), (25, 16), (26, 5), (26, 6),
               (1, 8), (1, 9), (20, 16), (6, 16), (7, 17), (17, 15), (18, 16), (1, 19), (26, 19)]
    for x, z in patches:
        sc.set(x, 0, z, M + "grass_block[snowy=false]")

    # ---------------- hall shell x 5..19, z 4..12, walls y 1..4
    X0, X1, Z0, Z1 = 5, 19, 4, 12
    for x in range(6, 19):
        for z in range(5, 12):
            sc.set(x, 0, z, M + "oak_planks")
    WALL = F + "wattle_daub_wall[north=true,east=true,south=true,west=true]"
    pillars = {(X0, Z0): "east=true,north=false,south=true,west=false",
               (X1, Z0): "east=false,north=false,south=true,west=true",
               (X0, Z1): "east=true,north=true,south=false,west=false",
               (X1, Z1): "east=false,north=true,south=false,west=true"}
    for y in range(1, 5):
        for x in range(X0, X1 + 1):
            for z in range(Z0, Z1 + 1):
                if not (x in (X0, X1) or z in (Z0, Z1)):
                    continue
                if (x, z) in pillars:
                    sc.set(x, y, z, F + f"timber_pillar[axis=y,{pillars[(x, z)]}]")
                else:
                    sc.set(x, y, z, WALL)
    # south wall details (z = Z1): straw door at x=12, timber lattice windows at x=9 & 15
    sc.set(12, 1, Z1, F + "straw_door[facing=south,half=lower,hinge=left,open=false]")
    sc.set(12, 2, Z1, F + "straw_door[facing=south,half=upper,hinge=left,open=false]")
    for wx in (9, 15):
        sc.set(wx, 2, Z1, F + "timber_lattice[facing=south]")
        sc.set(wx, 1, Z1, WALL)
    # north wall (z = Z0): a closed straw door at x=12 + two lattice windows
    sc.set(12, 1, Z0, F + "straw_door[facing=north,half=lower,hinge=right,open=false]")
    sc.set(12, 2, Z0, F + "straw_door[facing=north,half=upper,hinge=right,open=false]")
    for wx in (8, 16):
        sc.set(wx, 2, Z0, F + "timber_lattice[facing=north]")
    # east/west walls: lattice windows
    sc.set(X1, 2, 8, F + "timber_lattice[facing=east]")
    sc.set(X0, 2, 6, F + "timber_lattice[facing=west]")
    sc.set(X0, 2, 10, F + "timber_lattice[facing=west]")
    # top wall plate (dark timber beams) at y=5
    for x in range(X0, X1 + 1):
        sc.set(x, 5, Z0, F + "dark_timber_beam[axis=x]")
        sc.set(x, 5, Z1, F + "dark_timber_beam[axis=x]")
    for z in range(Z0 + 1, Z1):
        sc.set(X0, 5, z, F + "dark_timber_beam[axis=z]")
        sc.set(X1, 5, z, F + "dark_timber_beam[axis=z]")

    # ---------------- thatched gable roof, ridge along X at z=8, half-block rise per course
    # thatch_roof_lower/upper: blockstate facing points UP-SLOPE (model high half on that side);
    # eave strip lies on the block edge named by its facing.  lower courses use cell y = base,
    # upper courses use cell y = base-1 (they occupy the top half 8..16px of that cell).
    roof_courses = [
        # (z, cell_y, key)  -- north slope ascends toward +z (facing=south), eave faces north
        (2, 6, "thatch_eave[facing=north]"),
        (3, 6, "thatch_roof_upper[facing=south,shape=straight]"),
        (4, 7, "thatch_roof[facing=south,shape=straight]"),
        (5, 7, "thatch_roof_upper[facing=south,shape=straight]"),
        (6, 8, "thatch_roof[facing=south,shape=straight]"),
        (7, 8, "thatch_roof_upper[facing=south,shape=straight]"),
        (8, 9, "thatch_roof_ridge[facing=east]"),
        # south slope ascends toward -z (facing=north), eave faces south
        (9, 8, "thatch_roof_upper[facing=north,shape=straight]"),
        (10, 8, "thatch_roof[facing=north,shape=straight]"),
        (11, 7, "thatch_roof_upper[facing=north,shape=straight]"),
        (12, 7, "thatch_roof[facing=north,shape=straight]"),
        (13, 6, "thatch_roof_upper[facing=north,shape=straight]"),
        (14, 6, "thatch_eave[facing=south]"),
    ]
    for z, y, key in roof_courses:
        for x in range(X0, X1 + 1):
            sc.set(x, y, z, F + key)
    # gable infill under the roof shell at the two ends (x = X0, X1)
    gable_fill = {4: [6], 5: [6], 6: [6, 7], 7: [6, 7], 8: [6, 7, 8], 9: [6, 7], 10: [6, 7], 11: [6], 12: [6]}
    for gz, ys in gable_fill.items():
        for gx in (X0, X1):
            for gy in ys:
                if gz == 8 and gy == 8:
                    sc.set(gx, gy, gz, F + "dark_timber_beam[axis=y]")
                else:
                    sc.set(gx, gy, gz, WALL)
    # raise the north / south wall top one more course (y=6) so the roof rests on the plate
    for x in range(X0 + 1, X1):
        for gz in (Z0, Z1):
            sc.set(x, 6, gz, WALL)

    # ---------------- courtyard props: water pool, oak tree, flowers
    for x in (8, 9):
        for z in (15, 16):
            sc.set(x, 1, z, M + "water[level=0]")
    sc.set(3, 1, 15, M + "oak_log[axis=y]")
    for x, y, z in [(3, 2, 15), (3, 3, 15), (2, 3, 15), (4, 3, 15), (3, 3, 14), (3, 3, 16), (3, 4, 15)]:
        sc.set(x, y, z, M + "oak_leaves[persistent=true,distance=1,waterlogged=false]")
    sc.set(1, 1, 16, M + "poppy")
    sc.set(2, 1, 17, M + "dandelion")
    sc.set(22, 1, 16, M + "poppy")

    # ---------------- specimen row (z = 18), from west to east
    ZS = 18
    row = {
        2: M + "grass_block[snowy=false]",
        3: F + "rammed_earth",
        4: F + "thatch_block",
        5: M + "oak_log[axis=y]",
        6: M + "oak_planks",
        7: M + "oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
        8: M + "oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]",
        9: M + "oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]",
        10: M + "oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]",
        11: M + "oak_slab[type=bottom,waterlogged=false]",
    }
    for x, key in row.items():
        sc.set(x, 1, ZS, key)
    # oak door (lower + upper)
    sc.set(12, 1, ZS, M + "oak_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
    sc.set(12, 2, ZS, M + "oak_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
    # dark timber beams: vertical stack + x + z
    for y in (1, 2, 3):
        sc.set(14, y, ZS, F + "dark_timber_beam[axis=y]")
    sc.set(15, 1, ZS, F + "dark_timber_beam[axis=x]")
    sc.set(16, 1, ZS, F + "dark_timber_beam[axis=z]")
    # timber pillars: plain y, y with east arm, x axis
    sc.set(17, 1, ZS, F + "timber_pillar[axis=y,east=false,north=false,south=false,west=false]")
    sc.set(17, 2, ZS, F + "timber_pillar[axis=y,east=false,north=false,south=false,west=false]")
    sc.set(18, 1, ZS, F + "timber_pillar[axis=y,east=true,north=false,south=false,west=false]")
    sc.set(19, 1, ZS, F + "timber_pillar[axis=x,east=false,north=false,south=false,west=false]")
    # wattle & daub wall: single east side + full post with all sides
    sc.set(20, 1, ZS, F + "wattle_daub_wall[north=false,east=true,south=false,west=false]")
    sc.set(21, 1, ZS, F + "wattle_daub_wall[north=true,east=true,south=true,west=true]")
    sc.set(21, 2, ZS, F + "wattle_daub_wall[north=true,east=true,south=true,west=true]")
    # straw door + wooden double door
    sc.set(22, 1, ZS, F + "straw_door[facing=south,half=lower,hinge=left,open=false]")
    sc.set(22, 2, ZS, F + "straw_door[facing=south,half=upper,hinge=left,open=false]")
    sc.set(23, 1, ZS, F + "wooden_double_door[facing=south,half=lower,open=false]")
    sc.set(23, 2, ZS, F + "wooden_double_door[facing=south,half=upper,open=false]")
    # roof specimens: east straight lower+upper, east corner lower+upper
    sc.set(24, 1, ZS, F + "thatch_roof[facing=east,shape=straight]")
    sc.set(24, 2, ZS, F + "thatch_roof_upper[facing=east,shape=straight]")
    sc.set(25, 1, ZS, F + "thatch_roof[facing=east,shape=corner]")
    sc.set(25, 2, ZS, F + "thatch_roof_upper[facing=east,shape=corner]")
    # eave facing variants on the north lawn
    for i, facing in enumerate(("north", "east", "south", "west")):
        sc.set(2 + i, 1, 2, F + f"thatch_eave[facing={facing}]")
    # extra specimen column west of the hall: thatch roof corner inner/outer + ridge cap + hip cap
    sc.set(1, 1, 12, F + "thatch_roof[facing=north,shape=inner]")
    sc.set(1, 2, 12, F + "thatch_roof_upper[facing=north,shape=inner]")
    sc.set(1, 1, 11, F + "thatch_ridge_cap[facing=east]")
    sc.set(1, 1, 10, F + "thatch_hip_cap[facing=east]")
    sc.set(1, 1, 13, F + "thatch_roof_ridge[facing=east]")
    return sc


def build_views() -> dict:
    return {
        "width": 1600,
        "height": 900,
        "views": [
            {"name": "01_overview_perspective", "eye": [44.0, 27.0, 44.0], "target": [13.5, 5.0, 10.5], "up": [0, 1, 0],
             "fov": 40, "caption": "自检场景 · 透视总览（茅草屋面 / 夯土 / 编笆抹灰 / 木构）"},
            {"name": "02_specimens_closeup", "eye": [13.8, 7.0, 37.5], "target": [13.8, 3.1, 17.5], "up": [0, 1, 0],
             "fov": 44, "caption": "构件近景 · 楼梯 / 门 / 木梁 / 立柱 / 屋脊 / 水池"},
            {"name": "03_house_northwest", "eye": [-8.0, 15.0, -10.0], "target": [11.5, 6.0, 8.5], "up": [0, 1, 0],
             "fov": 40, "caption": "西北视角 · 北坡屋面 / 屋脊 / 檐口 / 树荫"},
            {"name": "04_layout_top_ortho", "eye": [14.0, 80.0, 11.0], "target": [14.0, 0.0, 11.0], "up": [0, 0, -1],
             "ortho": 14.0, "surround_plane": True, "caption": "总平面 · 正交投影（北上）"},
        ],
    }


def build_fixture(root: Path = OUT_DIR) -> dict:
    root = Path(root)
    root.mkdir(parents=True, exist_ok=True)
    sc = build_scene()
    dump_path = root / "dump.bin"
    sc.write_dump(dump_path)
    views_path = root / "views.json"
    with open(views_path, "w", encoding="utf-8") as f:
        json.dump(build_views(), f, ensure_ascii=False, indent=2)
    return {"dump": str(dump_path), "config": str(views_path), "out_dir": str(root / "renders"), "scene": sc}


def main(argv: list[str] | None = None) -> int:
    args = argv if argv is not None else sys.argv[1:]
    fixture = build_fixture(OUT_DIR)
    sc: Scene = fixture["scene"]
    print(f"[selftest] fixture written: {fixture['dump']} ({sc.sx}x{sc.sy}x{sc.sz}, {len(sc.palette)} palette states)")
    cmd = [sys.executable, str(DEV_DIR / "xia_capital_render.py"), "--selftest", "--stats", *args]
    print("[selftest] running:", " ".join(cmd))
    proc = subprocess.run(cmd)
    return proc.returncode


if __name__ == "__main__":
    sys.exit(main())
