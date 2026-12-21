#!/usr/bin/env python
"""Build several oak silhouettes from the verified oak_tree pipeline.

Run with the bundled Python while Blockbench is open (bridge on 8787):

    python tools/dev/bb_build_oak_variants.py --variants young
    python tools/dev/bb_build_oak_variants.py --variants young,umbrella,twin,leaning --shots hero,front --sheet

Design rules carried over from the ancient oak:
  * wood / roots / acorns / grass stay strictly axis-aligned; only a minority of
    upright leaf cards get a gentle yaw (22-34 degrees);
  * every leaf cluster is four cutout cards (main XY, small XY, YZ, XZ) with no
    opaque core block;
  * card sides always sample the transparent patch of the shared atlas;
  * every cube in the model is generated in Blockbench through the bridge and
    exported with the Bedrock/GeckoLib codec (format_version 1.12.0).
"""
import argparse
import base64
import json
import math
import os
import random
import sys
import zlib
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import bb  # noqa: E402
import bb_build_oak_tree as B  # noqa: E402

ROOT = HERE / "bb_projects" / "oak_tree"
VARIANTS_DIR = ROOT / "variants"
ATLAS = ROOT / "oak_tree.png"
TEX_NAME = "oak_tree.png"
TRANSPARENT_UV = B.TRANSPARENT_UV

DENSE = B.DENSE_LEAVES
SPARSE = B.SPARSE_LEAVES


def reset():
    B.CUBES = []
    B.USED_SWATCHES = set()
    B.REGIONS = B.REGIONS


def box(group, name, x1, x2, y1, y2, z1, z2, sw, ends="auto", end_sw="v_branch"):
    return B.add_box(group, name, round(x1, 2), round(x2, 2), round(y1, 2), round(y2, 2),
                     round(z1, 2), round(z2, 2), sw, ends=ends, end_swatch=end_sw)


def vbox(group, name, cx, cz, y1, y2, hx, hz, sw):
    return box(group, name, cx - hx, cx + hx, y1, y2, cz - hz, cz + hz, sw, ends=())


def quad(a, c, b, t):
    """Quadratic Bezier through a -> (pulled toward c) -> b."""
    u = 1.0 - t
    return (
        u * u * a[0] + 2 * u * t * c[0] + t * t * b[0],
        u * u * a[1] + 2 * u * t * c[1] + t * t * b[1],
        u * u * a[2] + 2 * u * t * c[2] + t * t * b[2],
    )


def add_bough(g, prefix, a, c, b, t0, t1, n, sw, end_sw="v_branch", over=1.6, vertical_sw=None):
    """Axis-aligned stair-stepped bough along a smooth quadratic curve.

    Every segment advances along its dominant horizontal axis (or rises
    vertically when the curve is nearly upright). Cross sections taper from t0
    to t1. No pitched or rolled cubes are produced.
    """
    pts = [quad(a, c, b, i / n) for i in range(n + 1)]
    for i in range(n):
        p, q = pts[i], pts[i + 1]
        tm = (i + 0.45) / n
        t = t0 + (t1 - t0) * tm
        h = t / 2.0
        dx, dy, dz = q[0] - p[0], q[1] - p[1], q[2] - p[2]
        name = "%s_%02d" % (prefix, i + 1)
        if abs(dx) >= abs(dz) and abs(dx) >= 1.2:
            cy = (p[1] + q[1]) / 2.0
            cz = (p[2] + q[2]) / 2.0
            box(g, name, min(p[0], q[0]) - over, max(p[0], q[0]) + over,
                cy - h, cy + h, cz - h, cz + h, sw,
                ends=("east", "west"), end_sw=end_sw)
        elif abs(dz) > abs(dx) and abs(dz) >= 1.2:
            cx = (p[0] + q[0]) / 2.0
            cy = (p[1] + q[1]) / 2.0
            box(g, name, cx - h, cx + h, cy - h, cy + h,
                min(p[2], q[2]) - over, max(p[2], q[2]) + over, sw,
                ends=("north", "south"), end_sw=end_sw)
        else:
            vbox(g, name, (p[0] + q[0]) / 2.0, (p[2] + q[2]) / 2.0,
                 min(p[1], q[1]) - over, max(p[1], q[1]) + over, h, h, vertical_sw or sw)


def snap8(dx, dz):
    """Snap a direction to the nearest 8-point compass direction."""
    ang = math.atan2(dz, dx)
    k = round(ang / (math.pi / 4.0))
    return math.cos(k * math.pi / 4.0), math.sin(k * math.pi / 4.0)


def add_root(g, tag, ox, oz, dx, dz, specs):
    """Buttress root on the ground: boxes start at y=0 with a tapering top.

    specs: [(d0, d1, top, width, swatch), ...] where d is distance along the
    (snapped) compass ray. Diagonal boxes become overlapping square knuckles.
    """
    ux, uz = snap8(dx, dz)
    for i, (d0, d1, top, width, sw) in enumerate(specs):
        dm = (d0 + d1) / 2.0
        halfx = max(width / 2.0, abs((d1 - d0) / 2.0 * ux))
        halfz = max(width / 2.0, abs((d1 - d0) / 2.0 * uz))
        cx = ox + ux * dm
        cz = oz + uz * dm
        box(g, "%s_%d" % (tag, i + 1), cx - halfx, cx + halfx, 0, top,
            cz - halfz, cz + halfz, sw, ends=())


def rng_for(variant, name):
    return random.Random(zlib.crc32(("%s:%s" % (variant, name)).encode("utf-8")))


def add_crown(variant, clusters, tilt_prob=0.30):
    g = "leaves_crown"
    for (name, (cx, cy, cz), hw, hh) in clusters:
        rng = rng_for(variant, name)

        def pick(dense_bias):
            return rng.choice(DENSE if rng.random() < dense_bias else SPARSE)

        tilted = rng.random() < tilt_prob
        yaw = rng.choice((-1, 1)) * rng.uniform(22, 34) if tilted else 0.0
        B.add_card(g, name + "_xy_main",
                   (cx + rng.uniform(-0.05, 0.05) * hw, cy + rng.uniform(-0.03, 0.05) * hh,
                    cz + rng.uniform(-0.06, 0.06) * hw),
                   (2 * hw * rng.uniform(0.80, 0.92), 2 * hh * rng.uniform(0.84, 0.96), B.CARD_T),
                   "xy", pick(0.55), yaw=yaw)
        B.add_card(g, name + "_xy_second",
                   (cx + rng.uniform(-0.14, 0.14) * hw, cy + rng.uniform(0.05, 0.13) * hh,
                    cz + rng.choice((-1, 1)) * hw * rng.uniform(0.22, 0.34)),
                   (2 * hw * rng.uniform(0.58, 0.72), 2 * hh * rng.uniform(0.62, 0.76), B.CARD_T),
                   "xy", pick(0.50))
        # YZ cards are thin in X and wide in Z - keep that slot order exact.
        B.add_card(g, name + "_yz",
                   (cx + rng.choice((-1, 1)) * hw * rng.uniform(0.10, 0.22), cy + rng.uniform(-0.02, 0.06) * hh,
                    cz + rng.uniform(-0.08, 0.08) * hw),
                   (B.CARD_T, 2 * hh * rng.uniform(0.82, 0.94), 2 * hw * rng.uniform(0.72, 0.86)),
                   "yz", pick(0.55))
        B.add_card(g, name + "_xz_top",
                   (cx + rng.uniform(-0.08, 0.08) * hw, cy + rng.choice((0.18, 0.24, 0.30)) * hh,
                    cz + rng.uniform(-0.08, 0.08) * hw),
                   (2 * hw * rng.uniform(0.68, 0.82), B.CARD_T, 2 * hw * rng.uniform(0.62, 0.78)),
                   "xz", pick(0.60))


def add_acorns(variant, clusters, cluster_names, scale=1.0):
    g = "acorns"
    cmap = {n: (c, hw, hh) for (n, c, hw, hh) in clusters}
    for name in cluster_names:
        (cx, cy, cz), hw, hh = cmap[name]
        rng = rng_for(variant, "acorns_" + name)
        for side, sgn in (("L", -1), ("R", 1)):
            ax = cx + sgn * 8.0 * scale + rng.uniform(-1, 1)
            ay = cy - 0.86 * hh + rng.uniform(-2, 0)
            az = cz + rng.uniform(-3, 3)
            tag = "%s_%s" % (name, side)

            def prop(part, x1, x2, y1, y2, z1, z2, sw):
                B.add_full_box(g, "acorn_%s_%s" % (tag, part), round(x1, 2), round(x2, 2),
                               round(y1, 2), round(y2, 2), round(z1, 2), round(z2, 2), sw)

            # Scale the whole acorn (nut, cup, stem) around its hanging point.
            prop("nut", ax - 1.6 * scale, ax + 1.6 * scale,
                 ay - 4.2 * scale, ay - 0.8 * scale, az - 1.6 * scale, az + 1.6 * scale, "acorn_nut")
            prop("cap", ax - 2.3 * scale, ax + 2.3 * scale,
                 ay - 1.3 * scale, ay + 0.5 * scale, az - 2.3 * scale, az + 2.3 * scale, "acorn_cap")
            prop("stem", ax - 0.6 * scale, ax + 0.6 * scale,
                 ay + 0.3 * scale, ay + 10.0 * scale, az - 0.6 * scale, az + 0.6 * scale, "acorn_cap")


def add_grass(positions, seed, hmin, hmax, wmin, wmax, prefix="grass"):
    g = "ground_cover"
    for i, (gx, gz) in enumerate(positions):
        rng = random.Random(seed + i)
        tile = rng.choice(["grass_01", "grass_02", "grass_03", "grass_04"])
        h = rng.uniform(hmin, hmax)
        w = rng.uniform(wmin, wmax)
        for plane, sx, sz in (("xy", w, B.CARD_T), ("yz", B.CARD_T, w * rng.uniform(0.9, 1.1))):
            c = B.base_cube(g, "%s_%02d_%s" % (prefix, i + 1, plane),
                            round(gx - sx / 2, 2), round(gx + sx / 2, 2),
                            0, round(h, 2), round(gz - sz / 2, 2), round(gz + sz / 2, 2))
            c["faces"] = B.grass_faces(tile)
            B.CUBES.append(c)


# ===========================================================================
# 1) YOUNG OAK - tidy straight stem, compact oval crown, fresh and light
# ===========================================================================

YOUNG_CLUSTERS = [
    ("east_low", (48, 95, 6), 23, 18),
    ("east_up", (39, 110, 0), 22, 18),
    ("west_low", (-46, 101, -8), 23, 18),
    ("west_up", (-35, 115, -4), 22, 18),
    ("north_low", (7, 106, -40), 23, 18),
    ("north_up", (-4, 120, -25), 22, 18),
    ("south_low", (-10, 99, 38), 23, 18),
    ("south_up", (8, 113, 26), 22, 18),
    ("top_left", (-17, 125, 4), 22, 18),
    ("top_right", (18, 124, -2), 22, 18),
    ("top_center", (2, 132, 0), 23, 18),
    ("mid_front", (1, 107, 22), 21, 17),
    ("mid_back", (1, 116, -14), 21, 17),
    ("upper_front", (6, 123, 15), 20, 16),
]
YOUNG_ACORN_CLUSTERS = ["east_low", "west_low", "south_low", "north_low"]


def build_young():
    g = "wood_trunk"
    # straight, upright stem: 9 blocks tall, thickest at the root flare
    vbox(g, "stem_base", 0, 0, 0, 17, 9.0, 8.0, "v_base_moss")
    vbox(g, "stem_lower", 0, 0, 12, 54, 8.0, 7.0, "v_trunk")
    vbox(g, "stem_mid", 0, 0, 48, 88, 7.0, 6.3, "v_trunk_b")
    vbox(g, "stem_upper", 0, 0, 82, 113, 5.8, 5.3, "v_trunk")
    vbox(g, "stem_neck", 0, 0, 107, 131, 4.7, 4.5, "v_trunk")
    vbox(g, "stem_top", 1, 0, 126, 143, 3.3, 3.3, "v_trunk_slim")
    # lower flutes (small ribs wrapped around the stem)
    for tag, x1, x2, y1, y2, z1, z2, sw in [
        ("rib_e_low", 5.5, 11.5, 2, 27, -3.2, 3.2, "v_rib_moss"),
        ("rib_w_low", -11.5, -5.5, 3, 30, -2.8, 3.5, "v_rib_b"),
        ("rib_s_low", -3.2, 3.2, 2, 25, 5.2, 10.2, "v_rib_moss"),
        ("rib_n_low", -3.0, 3.0, 3, 28, -10.2, -5.2, "v_rib"),
        ("rib_e_mid", 5.2, 10.2, 28, 58, 0.5, 5.5, "v_rib"),
        ("rib_w_mid", -10.3, -5.2, 30, 62, -5.0, 0.2, "v_rib_b"),
    ]:
        box(g, tag, x1, x2, y1, y2, z1, z2, sw, ends=())

    g = "wood_roots"
    # compact buttress roots: 4 cardinal + 4 shorter diagonals
    card = [
        ("root_e", 1, 0, [(6, 16, 15, 8, "v_trunk"), (14, 24, 8, 7, "v_knuckle_moss"), (22, 31, 4, 5, "h_stump")]),
        ("root_w", -1, 0, [(6, 16, 15, 8, "v_trunk"), (14, 24, 8, 7, "v_knuckle_moss"), (22, 31, 4, 5, "h_root")]),
        ("root_s", 0, 1, [(6, 16, 14, 8, "v_trunk"), (14, 24, 8, 7, "v_knuckle_moss"), (22, 31, 4, 5, "h_stump_moss")]),
        ("root_n", 0, -1, [(6, 16, 14, 8, "v_trunk"), (14, 24, 8, 7, "v_knuckle_moss"), (22, 30, 4, 5, "h_root_b")]),
    ]
    diag = [
        ("root_se", 1, 1, [(7, 15, 12, 7, "v_trunk"), (13, 22, 6, 6, "v_knuckle_moss"), (20, 27, 3.5, 4.5, "h_stump")]),
        ("root_sw", -1, 1, [(7, 15, 12, 7, "v_trunk"), (13, 22, 6, 6, "v_knuckle_moss"), (20, 27, 3.5, 4.5, "h_root")]),
        ("root_ne", 1, -1, [(7, 15, 12, 7, "v_trunk"), (13, 22, 6, 6, "v_knuckle_moss"), (20, 27, 3.5, 4.5, "h_stump_moss")]),
        ("root_nw", -1, -1, [(7, 15, 12, 7, "v_trunk"), (13, 22, 6, 6, "v_knuckle_moss"), (20, 27, 3.5, 4.5, "h_root_b")]),
    ]
    for tag, dx, dz, specs in card + diag:
        add_root(g, tag, 0, 0, dx, dz, specs)

    g = "wood_limbs"
    # a young oak's first heavy boughs: gentle upward curves, slim tapered ends
    add_bough(g, "bough_e", (4, 76, 0), (24, 82, 2), (48, 92, 6), 9.5, 4.4, 5, "h_stump", vertical_sw="v_branch_stout")
    add_bough(g, "bough_e_up", (27, 86, 2), (34, 94, 2), (38, 108, 0), 5.2, 3.0, 4, "h_limb_thin", vertical_sw="v_branch")
    add_bough(g, "bough_w", (-4, 84, -1), (-24, 88, -3), (-46, 100, -8), 9.2, 4.3, 5, "h_stump", vertical_sw="v_branch_stout")
    add_bough(g, "bough_w_up", (-25, 91, -4), (-29, 100, -4), (-34, 113, -4), 5.2, 3.0, 4, "h_limb_thin", vertical_sw="v_branch")
    add_bough(g, "bough_n", (0, 90, -4), (2, 94, -22), (6, 104, -40), 8.6, 4.0, 5, "h_limb_med", vertical_sw="v_branch_stout")
    add_bough(g, "bough_n_up", (3, 97, -25), (-2, 106, -25), (-4, 119, -25), 4.8, 2.8, 4, "h_limb_thin", vertical_sw="v_branch")
    add_bough(g, "bough_s", (0, 81, 4), (-3, 87, 22), (-10, 98, 38), 8.6, 4.0, 5, "h_stump", vertical_sw="v_branch_stout")
    add_bough(g, "bough_s_up", (-6, 92, 24), (1, 104, 25), (8, 112, 26), 4.8, 2.8, 4, "h_limb_thin", vertical_sw="v_branch")
    # small top forks
    add_bough(g, "twig_e", (3, 118, 0), (10, 124, 0), (17, 128, -2), 4.0, 2.4, 3, "h_twig", vertical_sw="v_twig")
    add_bough(g, "twig_w", (-1, 120, 0), (-9, 124, 2), (-15, 128, 4), 4.0, 2.4, 3, "h_twig_b", vertical_sw="v_twig_b")

    add_crown("young", YOUNG_CLUSTERS, tilt_prob=0.28)
    add_acorns("young", YOUNG_CLUSTERS, YOUNG_ACORN_CLUSTERS, scale=0.78)
    add_grass([(15, 8), (20, -8), (-18, 7), (-14, -10), (6, 21), (-9, 18),
               (8, -21), (-10, -18), (25, 12), (-22, -14), (21, 3), (3, 28)],
              7010, 10, 17, 10, 15, prefix="grass")


# ===========================================================================
# 2) UMBRELLA OAK - short massive trunk, low giant boughs, very wide flat crown
# ===========================================================================

UMBRELLA_CLUSTERS = [
    # outer ring
    ("east_tip", (116, 106, 6), 30, 22),
    ("east_n", (94, 110, -54), 29, 22),
    ("east_s", (94, 108, 60), 29, 22),
    ("west_tip", (-122, 104, -8), 30, 22),
    ("west_n", (-92, 110, -60), 29, 22),
    ("west_s", (-96, 106, 58), 29, 22),
    ("north_tip", (4, 110, -108), 30, 22),
    ("north_e", (56, 112, -92), 29, 22),
    ("north_w", (-54, 112, -92), 29, 22),
    ("south_tip", (-4, 110, 104), 30, 22),
    ("south_e", (52, 112, 92), 29, 22),
    ("south_w", (-58, 110, 92), 29, 22),
    # diagonal outer shoulders
    ("ne_outer", (82, 112, -76), 28, 22),
    ("nw_outer", (-82, 110, -76), 28, 22),
    ("se_outer", (82, 110, 76), 28, 22),
    ("sw_outer", (-86, 108, 74), 28, 22),
    # middle ring
    ("east_mid", (66, 123, 4), 30, 23),
    ("west_mid", (-70, 121, -4), 30, 23),
    ("north_mid", (0, 126, -68), 30, 23),
    ("south_mid", (0, 124, 66), 30, 23),
    ("ne_mid", (44, 126, -44), 29, 23),
    ("nw_mid", (-48, 124, -42), 29, 23),
    ("se_mid", (46, 123, 46), 29, 23),
    ("sw_mid", (-46, 124, 46), 29, 23),
    ("east_outer_mid", (88, 120, 2), 30, 23),
    ("west_outer_mid", (-94, 118, 0), 30, 23),
    ("north_outer_mid", (-2, 122, -88), 30, 23),
    ("south_outer_mid", (0, 120, 86), 30, 23),
    # inner crown: the flattened top of the parasol
    ("core", (0, 132, 0), 32, 24),
    ("top_e", (32, 137, 0), 29, 22),
    ("top_w", (-30, 138, 2), 29, 22),
    ("top_n", (2, 140, -30), 29, 22),
    ("top_s", (0, 140, 30), 29, 22),
    ("top_ne", (26, 143, -24), 28, 22),
    ("top_nw", (-26, 142, -22), 28, 22),
    ("top_se", (26, 141, 24), 28, 22),
    ("top_sw", (-26, 142, 24), 28, 22),
    ("top_crown", (0, 150, 0), 30, 22),
    ("top_back_l", (-12, 146, 44), 28, 22),
    ("top_front_r", (14, 145, -42), 28, 22),
    # understory layers: hide the long reaching boughs from below and thicken the rim
    ("east_under_a", (84, 103, -12), 29, 22),
    ("east_under_b", (84, 102, 26), 28, 21),
    ("west_under_a", (-88, 102, 10), 29, 22),
    ("west_under_b", (-84, 104, -24), 28, 21),
    ("north_under_a", (28, 104, -80), 29, 22),
    ("north_under_b", (-28, 102, -72), 28, 21),
    ("south_under_a", (28, 104, 76), 29, 22),
    ("south_under_b", (-28, 104, 68), 28, 21),
    ("ne_under", (56, 110, -48), 28, 22),
    ("nw_under", (-58, 108, -48), 28, 22),
    ("se_under", (58, 108, 50), 28, 22),
    ("sw_under", (-58, 108, 48), 28, 22),
]
UMBRELLA_ACORN_CLUSTERS = [
    "east_tip", "east_s", "west_tip", "west_n", "north_tip",
    "north_e", "south_tip", "south_w", "se_outer", "sw_outer",
    "east_under_b", "west_under_b",
]


def build_umbrella():
    g = "wood_trunk"
    vbox(g, "base_flare", 0, 0, 0, 23, 21, 18, "v_base_moss")
    vbox(g, "base_lower", 0, 0, 14, 53, 19, 16, "v_trunk")
    vbox(g, "fork_hub", 0, 0, 42, 65, 16, 14, "v_trunk_b")
    vbox(g, "leader_low", 0, 0, 58, 97, 11, 9.5, "v_trunk")
    vbox(g, "leader_up", 0, 0, 90, 125, 8.5, 8.0, "v_trunk_b")
    vbox(g, "leader_top", 0, 0, 118, 147, 6.0, 6.0, "v_trunk_slim")
    for tag, x1, x2, y1, y2, z1, z2, sw in [
        ("rib_e1", 15, 25, 3, 40, -8, 0, "v_rib_moss"),
        ("rib_e2", 14, 23, 6, 36, 2, 10, "v_rib_b"),
        ("rib_w1", -25, -15, 2, 42, -6, 3, "v_rib"),
        ("rib_w2", -23, -14, 5, 38, 4, 12, "v_rib_moss"),
        ("rib_s1", -5, 3, 3, 42, 13, 23, "v_rib_b"),
        ("rib_s2", 3, 11, 4, 38, 12, 21, "v_rib"),
        ("rib_n1", -6, 3, 3, 40, -23, -13, "v_rib_moss"),
        ("rib_n2", 2, 10, 5, 36, -21, -12, "v_rib_b"),
    ]:
        box(g, tag, x1, x2, y1, y2, z1, z2, sw, ends=())

    g = "wood_roots"
    roots = [
        ("root_e", 1, 0, [(10, 28, 28, 18, "v_trunk"), (25, 45, 16, 15, "v_knuckle_moss"),
                          (42, 58, 9, 11, "h_stump"), (55, 68, 5, 7, "h_root")]),
        ("root_w", -1, 0, [(10, 28, 27, 18, "v_trunk"), (25, 45, 16, 15, "v_knuckle_moss"),
                           (42, 58, 9, 11, "h_stump"), (55, 68, 5, 7, "h_root_b")]),
        ("root_s", 0, 1, [(10, 27, 26, 18, "v_trunk"), (24, 43, 15, 15, "v_knuckle_moss"),
                          (41, 56, 9, 11, "h_stump_moss"), (54, 66, 5, 7, "h_root")]),
        ("root_n", 0, -1, [(10, 27, 26, 18, "v_trunk"), (24, 43, 15, 15, "v_knuckle_moss"),
                           (41, 56, 9, 11, "h_stump"), (54, 66, 5, 7, "h_root_b")]),
        ("root_se", 1, 1, [(10, 22, 22, 15, "v_trunk"), (20, 34, 12, 12, "v_knuckle_moss"),
                           (32, 44, 7, 9, "h_stump_moss"), (42, 50, 4, 6, "h_root_b")]),
        ("root_sw", -1, 1, [(10, 22, 22, 15, "v_trunk"), (20, 34, 12, 12, "v_knuckle_moss"),
                            (32, 44, 7, 9, "h_stump"), (42, 50, 4, 6, "h_root")]),
        ("root_nw", -1, -1, [(10, 22, 22, 15, "v_trunk"), (20, 34, 12, 12, "v_knuckle_moss"),
                             (32, 44, 7, 9, "h_stump_moss"), (42, 50, 4, 6, "h_root_b")]),
        ("root_ne", 1, -1, [(10, 22, 22, 15, "v_trunk"), (20, 34, 12, 12, "v_knuckle_moss"),
                            (32, 44, 7, 9, "h_stump"), (42, 50, 4, 6, "h_root")]),
    ]
    for tag, dx, dz, specs in roots:
        add_root(g, tag, 0, 0, dx, dz, specs)

    g = "wood_limbs"
    # four colossal low boughs
    add_bough(g, "east_bough", (10, 50, 0), (58, 54, 0), (116, 90, 6), 21, 8.5, 7, "h_limb_big", vertical_sw="v_branch_stout")
    add_bough(g, "west_bough", (-10, 48, 2), (-62, 54, 2), (-122, 86, -8), 21, 8.5, 7, "h_limb_big", vertical_sw="v_branch_stout")
    add_bough(g, "north_bough", (0, 50, -8), (0, 54, -56), (4, 94, -108), 21, 8.5, 7, "h_limb_big_moss", vertical_sw="v_branch_stout")
    add_bough(g, "south_bough", (0, 52, 8), (0, 56, 56), (-4, 94, 104), 21, 8.5, 7, "h_limb_big", vertical_sw="v_branch_stout")
    # four diagonal shoulders
    add_bough(g, "ne_bough", (8, 54, -4), (38, 58, -34), (78, 86, -70), 14, 5.5, 5, "h_limb_fat")
    add_bough(g, "nw_bough", (-8, 54, -4), (-42, 58, -34), (-82, 84, -72), 14, 5.5, 5, "h_limb_fat_b")
    add_bough(g, "se_bough", (8, 54, 4), (38, 58, 36), (80, 86, 72), 14, 5.5, 5, "h_limb_fat_moss")
    add_bough(g, "sw_bough", (-8, 54, 4), (-42, 58, 36), (-84, 84, 70), 14, 5.5, 5, "h_limb_fat")
    # forks: east
    add_bough(g, "east_up", (102, 82, 4), (102, 92, 2), (114, 116, 8), 7.5, 3.5, 4, "h_limb_med")
    add_bough(g, "east_front", (86, 76, 5), (94, 82, 40), (92, 96, 66), 8.5, 3.5, 4, "h_limb_med_b")
    add_bough(g, "east_back", (88, 78, 4), (92, 84, -32), (88, 96, -58), 8.5, 3.5, 4, "h_limb_med")
    # forks: west
    add_bough(g, "west_up", (-108, 79, -8), (-108, 92, -6), (-112, 114, -2), 7.5, 3.5, 4, "h_limb_med_b")
    add_bough(g, "west_front", (-90, 76, -4), (-94, 82, 34), (-94, 98, 64), 8.5, 3.5, 4, "h_limb_med")
    add_bough(g, "west_back", (-92, 74, -8), (-94, 84, -40), (-90, 98, -64), 8.5, 3.5, 4, "h_limb_med_b")
    # forks: north
    add_bough(g, "north_up", (4, 90, -96), (4, 100, -82), (4, 120, -78), 7.5, 3.5, 4, "h_limb_med")
    add_bough(g, "north_e", (3, 84, -84), (34, 90, -88), (62, 104, -82), 8.5, 3.5, 4, "h_limb_med_b")
    add_bough(g, "north_w", (3, 84, -84), (-30, 92, -86), (-56, 106, -82), 8.5, 3.5, 4, "h_limb_med")
    # forks: south
    add_bough(g, "south_up", (-4, 90, 92), (-2, 102, 78), (-2, 122, 74), 7.5, 3.5, 4, "h_limb_med_b")
    add_bough(g, "south_e", (-3, 84, 82), (30, 92, 86), (58, 104, 80), 8.5, 3.5, 4, "h_limb_med")
    add_bough(g, "south_w", (-3, 84, 82), (-34, 92, 84), (-62, 106, 80), 8.5, 3.5, 4, "h_limb_med_b")
    # short central crown twist
    add_bough(g, "leader_e", (4, 120, 0), (22, 124, 0), (40, 134, 4), 7.0, 3.5, 3, "h_limb_fat")
    add_bough(g, "leader_w", (-2, 122, 0), (-20, 126, 2), (-38, 136, 2), 7.0, 3.5, 3, "h_limb_fat_b")
    add_bough(g, "leader_n", (2, 124, -2), (2, 130, -18), (0, 140, -32), 6.0, 3.2, 3, "h_limb_med")
    add_bough(g, "leader_s", (2, 122, 2), (2, 128, 18), (2, 138, 32), 6.0, 3.2, 3, "h_limb_med_b")

    add_crown("umbrella", UMBRELLA_CLUSTERS, tilt_prob=0.30)
    add_acorns("umbrella", UMBRELLA_CLUSTERS, UMBRELLA_ACORN_CLUSTERS, scale=0.95)
    add_grass([(44, 10), (38, -20), (-48, 12), (-42, -18), (12, 52), (-22, 46),
               (16, -54), (-20, -50), (36, 38), (28, -40), (-40, 38), (-38, -34),
               (60, 4), (-62, -2)], 8200, 14, 21, 13, 18, prefix="grass")


# ===========================================================================
# 3) TWIN-STEM OAK - two fused trunks parting in a V, two crowns merging
# ===========================================================================

TWIN_CLUSTERS = [
    # west crown
    ("w_tip", (-118, 140, -6), 29, 23),
    ("w_front_low", (-64, 126, 48), 29, 23),
    ("w_back_low", (-68, 128, -50), 28, 23),
    ("w_front_up", (-90, 144, 38), 28, 23),
    ("w_back_up", (-92, 142, -40), 28, 23),
    ("w_mid_low", (-78, 120, 0), 30, 23),
    ("w_inner_low", (-42, 130, 24), 28, 22),
    ("w_inner_back", (-44, 132, -26), 28, 22),
    ("w_top_a", (-54, 164, 2), 30, 23),
    ("w_top_b", (-86, 156, 4), 29, 23),
    ("w_top_c", (-76, 160, 24), 28, 22),
    ("w_top_d", (-74, 158, -24), 28, 22),
    # east crown
    ("e_tip", (116, 142, 8), 29, 23),
    ("e_front_low", (60, 126, 46), 29, 23),
    ("e_back_low", (64, 130, -50), 28, 23),
    ("e_front_up", (86, 146, 36), 28, 23),
    ("e_back_up", (88, 146, -40), 28, 23),
    ("e_mid_low", (74, 122, 2), 30, 23),
    ("e_inner_low", (40, 130, 22), 28, 22),
    ("e_inner_back", (42, 132, -24), 28, 22),
    ("e_top_a", (50, 166, 4), 30, 23),
    ("e_top_b", (82, 158, 6), 29, 23),
    ("e_top_c", (72, 162, 26), 28, 22),
    ("e_top_d", (70, 160, -24), 28, 22),
    # bridge over the V crotch
    ("center_low", (-2, 132, 24), 28, 22),
    ("center_back", (0, 134, -26), 28, 22),
    ("center_mid", (0, 148, 0), 32, 24),
    ("center_top", (0, 166, 2), 30, 23),
    ("center_front_up", (-10, 152, 36), 28, 22),
    ("center_back_up", (10, 152, -36), 28, 22),
    ("center_ne", (26, 156, -18), 29, 22),
    ("center_nw", (-28, 156, -18), 29, 22),
    ("center_se", (28, 154, 22), 29, 22),
    ("center_sw", (-26, 154, 22), 29, 22),
    ("center_top_l", (-20, 172, 0), 29, 23),
    ("center_top_r", (20, 172, 0), 29, 23),
    ("center_top_f", (4, 178, 18), 28, 22),
    ("center_top_b", (-4, 178, -16), 28, 22),
    ("center_top_cap", (2, 188, 0), 29, 22),
    ("center_front_mid", (12, 130, 42), 28, 22),
]
TWIN_ACORN_CLUSTERS = [
    "w_tip", "w_front_low", "w_back_up", "w_mid_low", "e_tip",
    "e_front_low", "e_back_up", "e_mid_low", "center_low", "center_front_mid",
]


def build_twin():
    g = "wood_trunk"
    vbox(g, "base_fused", 0, 0, 0, 25, 24, 16, "v_base_moss")
    vbox(g, "base_crotch", 0, 0, 15, 50, 10.5, 10.5, "v_trunk")
    # west stem (leaning west as it rises)
    vbox(g, "w1", -11, -1, 8, 52, 11.0, 10.0, "v_trunk")
    vbox(g, "w2", -16, -2, 44, 86, 10.2, 9.2, "v_trunk_b")
    vbox(g, "w3", -23, -1, 78, 118, 9.0, 8.2, "v_trunk")
    vbox(g, "w4", -32, 0, 108, 146, 7.3, 6.8, "v_trunk")
    vbox(g, "w5", -41, 1, 136, 164, 5.6, 5.4, "v_trunk_slim")
    vbox(g, "w6", -50, 1, 156, 182, 4.2, 4.2, "v_trunk_slim")
    # east stem (leaning east)
    vbox(g, "e1", 11, 1, 8, 54, 11.0, 10.0, "v_trunk")
    vbox(g, "e2", 15, 1, 46, 88, 10.2, 9.2, "v_trunk_b")
    vbox(g, "e3", 21, 1, 80, 118, 9.0, 8.2, "v_trunk")
    vbox(g, "e4", 29, 2, 108, 146, 7.3, 6.8, "v_trunk")
    vbox(g, "e5", 36, 2, 136, 166, 5.6, 5.4, "v_trunk_slim")
    vbox(g, "e6", 43, 2, 158, 186, 4.2, 4.2, "v_trunk_slim")
    for tag, x1, x2, y1, y2, z1, z2, sw in [
        ("rib_e1", 15, 25, 2, 36, -5, 4, "v_rib_moss"),
        ("rib_w1", -25, -15, 3, 32, -4, 5, "v_rib_b"),
        ("rib_s1", -5, 3, 3, 34, 12, 21, "v_rib"),
        ("rib_n1", -4, 4, 4, 36, -21, -12, "v_rib_b"),
        ("rib_e_low2", 11, 21, 10, 42, 5, 12, "v_rib"),
        ("rib_w_low2", -22, -12, 8, 40, -12, -5, "v_rib_moss"),
        ("rib_e2_outer", 18, 27, 50, 78, -2, 5, "v_rib"),
        ("rib_w2_outer", -28, -18, 46, 76, -5, 2, "v_rib_b"),
        ("rib_w3_inner", -17, -9, 84, 112, 0, 7, "v_rib_moss"),
        ("rib_e3_inner", 9, 17, 86, 114, -5, 2, "v_rib"),
    ]:
        box(g, tag, x1, x2, y1, y2, z1, z2, sw, ends=())

    g = "wood_roots"
    roots = [
        ("root_e", 1, 0, [(12, 30, 30, 19, "v_trunk"), (28, 48, 18, 16, "v_knuckle_moss"),
                          (46, 62, 10, 12, "h_stump"), (60, 76, 5, 8, "h_root")]),
        ("root_w", -1, 0, [(12, 30, 30, 19, "v_trunk"), (28, 48, 18, 16, "v_knuckle_moss"),
                           (46, 62, 10, 12, "h_stump_moss"), (60, 76, 5, 8, "h_root_b")]),
        ("root_s", 0, 1, [(11, 28, 28, 19, "v_trunk"), (26, 45, 17, 16, "v_knuckle_moss"),
                          (43, 59, 9, 12, "h_stump"), (57, 72, 5, 8, "h_root")]),
        ("root_n", 0, -1, [(11, 28, 28, 19, "v_trunk"), (26, 45, 17, 16, "v_knuckle_moss"),
                           (43, 59, 9, 12, "h_stump_moss"), (57, 70, 5, 8, "h_root_b")]),
        ("root_se", 1, 1, [(10, 24, 24, 16, "v_trunk"), (22, 38, 13, 13, "v_knuckle_moss"),
                           (36, 50, 7, 10, "h_stump"), (48, 58, 4, 6, "h_root_b")]),
        ("root_sw", -1, 1, [(10, 24, 24, 16, "v_trunk"), (22, 38, 13, 13, "v_knuckle_moss"),
                            (36, 50, 7, 10, "h_stump_moss"), (48, 58, 4, 6, "h_root")]),
        ("root_nw", -1, -1, [(10, 24, 24, 16, "v_trunk"), (22, 38, 13, 13, "v_knuckle_moss"),
                             (36, 50, 7, 10, "h_stump"), (48, 58, 4, 6, "h_root_b")]),
        ("root_ne", 1, -1, [(10, 24, 24, 16, "v_trunk"), (22, 38, 13, 13, "v_knuckle_moss"),
                            (36, 50, 7, 10, "h_stump_moss"), (48, 58, 4, 6, "h_root")]),
    ]
    for tag, dx, dz, specs in roots:
        add_root(g, tag, 0, 0, dx, dz, specs)

    g = "wood_limbs"
    # outer boughs of each crown
    add_bough(g, "w_out", (-36, 134, 1), (-76, 140, 0), (-112, 142, -6), 11.5, 5.0, 5, "h_limb_fat", vertical_sw="v_branch_stout")
    add_bough(g, "w_front", (-32, 126, 2), (-46, 136, 26), (-62, 142, 52), 10.0, 4.8, 4, "h_limb_med")
    add_bough(g, "w_back", (-34, 130, 0), (-50, 140, -28), (-66, 142, -54), 10.0, 4.8, 4, "h_limb_med_b")
    add_bough(g, "w_up", (-48, 160, 1), (-55, 168, 2), (-64, 174, 4), 6.5, 3.5, 3, "h_limb_fat_b", vertical_sw="v_branch")
    add_bough(g, "e_out", (34, 138, 2), (72, 144, 2), (108, 146, 8), 11.5, 5.0, 5, "h_limb_fat", vertical_sw="v_branch_stout")
    add_bough(g, "e_front", (29, 128, 2), (42, 138, 26), (56, 144, 50), 10.0, 4.8, 4, "h_limb_med_b")
    add_bough(g, "e_back", (31, 132, 1), (46, 142, -28), (62, 144, -54), 10.0, 4.8, 4, "h_limb_med")
    add_bough(g, "e_up", (41, 164, 2), (47, 170, 2), (54, 176, 2), 6.5, 3.5, 3, "h_limb_fat_b", vertical_sw="v_branch")
    # inward crossing boughs make one shared roof rather than two lollipops
    add_bough(g, "inner_w", (-23, 120, 0), (-10, 134, 2), (2, 150, 2), 9.5, 4.2, 4, "h_limb_fat_b", vertical_sw="v_branch_stout")
    add_bough(g, "inner_e", (21, 122, 1), (10, 136, -2), (-2, 152, -2), 9.5, 4.2, 4, "h_limb_fat", vertical_sw="v_branch_stout")
    add_bough(g, "center_up", (0, 148, 0), (0, 160, 0), (0, 176, 0), 9.0, 4.5, 3, "h_limb_fat_b", vertical_sw="v_trunk_slim")
    add_bough(g, "inner_se", (8, 134, 8), (18, 142, 20), (22, 148, 38), 8.0, 4.0, 3, "h_limb_med")
    add_bough(g, "inner_sw", (-8, 132, -6), (-20, 140, -22), (-26, 146, -40), 8.0, 4.0, 3, "h_limb_med_b")
    add_bough(g, "inner_ne", (16, 138, -6), (24, 148, -18), (30, 156, -32), 7.0, 3.5, 3, "h_limb_med")
    add_bough(g, "inner_nw", (-14, 138, 4), (-28, 148, 14), (-36, 156, 28), 7.0, 3.5, 3, "h_limb_med_b")

    add_crown("twin", TWIN_CLUSTERS, tilt_prob=0.30)
    add_acorns("twin", TWIN_CLUSTERS, TWIN_ACORN_CLUSTERS, scale=0.98)
    add_grass([(50, 12), (44, -16), (-52, 14), (-46, -14), (12, 58), (-18, 54),
               (15, -58), (-20, -54), (38, 40), (30, -42), (-40, 40), (-36, -34),
               (62, 2), (-64, -4), (4, 66), (-4, -66)], 8300, 14, 21, 13, 18, prefix="grass")


# ===========================================================================
# 4) WIND-SWEPT LEANING OAK - stepped bending trunk, lopsided bonsai-like crown
# ===========================================================================

LEANING_CLUSTERS = [
    ("w_far_tip", (-124, 172, 4), 28, 22),
    ("w_far_front", (-106, 160, 28), 28, 22),
    ("w_far_back", (-108, 158, -26), 28, 22),
    ("w_mid_high", (-90, 170, 4), 29, 23),
    ("w_mid_low", (-98, 132, -6), 29, 23),
    ("w_mid_front", (-82, 130, 34), 28, 22),
    ("w_mid_back", (-86, 128, -34), 28, 22),
    ("w_upper_front", (-74, 154, 26), 29, 23),
    ("w_upper_back", (-74, 152, -26), 29, 23),
    ("w_south_mid", (-64, 140, 46), 28, 22),
    ("w_north_mid", (-62, 146, -46), 28, 22),
    ("w_inner_low", (-56, 118, 8), 29, 23),
    ("w_low_tip", (-100, 114, 10), 28, 22),
    ("w_back_low", (-82, 122, -34), 27, 22),
    ("top_a", (-84, 187, 2), 27, 22),
    ("top_b", (-66, 188, 15), 26, 21),
    ("top_c", (-68, 186, -16), 26, 21),
    ("top_d", (-48, 198, 0), 28, 22),
    ("top_e", (-108, 183, 0), 26, 21),
    ("upper_east", (-42, 176, 6), 29, 23),
    ("upper_front", (-38, 164, 30), 28, 22),
    ("upper_back", (-38, 164, -28), 28, 22),
    ("c_top", (-34, 194, 2), 27, 22),
    ("e_tip", (58, 101, 4), 27, 21),
    ("e_up", (47, 116, 8), 26, 21),
    ("e_front", (31, 106, 32), 24, 19),
    ("e_back", (35, 108, -26), 24, 19),
    ("e_mid", (22, 124, 10), 25, 21),
    ("e_high", (12, 150, 16), 26, 21),
    ("e_high_front", (4, 158, 30), 24, 20),
    ("c_front_mid", (-12, 140, 34), 26, 21),
    ("c_back_mid", (-18, 144, -30), 26, 21),
    ("c_upper_front", (-18, 166, 22), 27, 22),
    ("c_upper_back", (-20, 168, -18), 27, 22),
]
LEANING_ACORN_CLUSTERS = [
    "w_far_front", "w_mid_low", "w_mid_front", "w_mid_back",
    "w_south_mid", "w_north_mid", "e_tip", "e_mid",
]


def build_leaning():
    g = "wood_trunk"
    vbox(g, "base", 0, 0, 0, 26, 13.2, 11.2, "v_base_moss")
    vbox(g, "l1", -1.2, 0, 16, 58, 12.4, 10.4, "v_trunk")
    vbox(g, "l2", -4.4, -1, 48, 88, 11.2, 9.6, "v_trunk_b")
    vbox(g, "l3", -9, 0, 78, 116, 10.0, 8.6, "v_trunk")
    vbox(g, "l4", -16, 1, 106, 144, 8.8, 7.4, "v_trunk")
    vbox(g, "l5", -25, 2, 134, 170, 7.4, 6.4, "v_trunk")
    # horizontal knee bridges the offset steps so the sweep reads as one bent trunk
    box(g, "bend_keel", -39, -17, 156, 172, -4, 6, "v_trunk_slim", ends=())
    vbox(g, "l6", -34, 2, 160, 192, 5.8, 5.2, "v_trunk_slim")
    vbox(g, "l7", -41, 1, 184, 208, 4.2, 4.0, "v_trunk_slim")
    for tag, x1, x2, y1, y2, z1, z2, sw in [
        ("rib_e1", 10, 19, 2, 34, -4, 3, "v_rib_moss"),
        ("rib_w1", -19, -10, 3, 38, -3, 4, "v_rib"),
        ("rib_s1", -4, 4, 2, 34, 10, 19, "v_rib_b"),
        ("rib_n1", -4, 4, 3, 36, -19, -10, "v_rib_moss"),
        ("rib_w2", -19, -9, 50, 80, -3, 3, "v_rib"),
        ("rib_s2", -6, 2, 52, 82, 6, 12, "v_rib_b"),
        ("rib_n3", -15, -7, 84, 110, -4, 3, "v_rib_moss"),
        ("rib_s4", -22, -14, 112, 140, 5, 11, "v_rib"),
    ]:
        box(g, tag, x1, x2, y1, y2, z1, z2, sw, ends=())

    g = "wood_roots"
    roots = [
        ("root_w", -1, 0, [(10, 30, 30, 20, "v_trunk"), (27, 48, 18, 17, "v_knuckle_moss"),
                           (45, 64, 10, 13, "h_stump"), (61, 80, 5, 9, "h_root")]),
        ("root_e", 1, 0, [(10, 28, 27, 20, "v_trunk"), (25, 42, 16, 16, "v_knuckle_moss"),
                          (39, 52, 8, 11, "h_stump"), (49, 58, 4, 7, "h_root_b")]),
        ("root_s", 0, 1, [(11, 29, 27, 19, "v_trunk"), (27, 45, 16, 16, "v_knuckle_moss"),
                          (42, 58, 9, 12, "h_stump_moss"), (55, 68, 5, 8, "h_root")]),
        ("root_n", 0, -1, [(11, 28, 26, 19, "v_trunk"), (26, 44, 16, 15, "v_knuckle_moss"),
                           (41, 56, 9, 11, "h_stump"), (53, 66, 5, 8, "h_root_b")]),
        ("root_sw", -1, 1, [(10, 24, 23, 16, "v_trunk"), (22, 38, 13, 13, "v_knuckle_moss"),
                            (36, 50, 7, 10, "h_stump_moss"), (48, 60, 4, 7, "h_root")]),
        ("root_se", 1, 1, [(10, 22, 20, 15, "v_trunk"), (20, 34, 11, 12, "v_knuckle_moss"),
                           (32, 44, 6, 9, "h_stump"), (42, 52, 4, 6, "h_root_b")]),
        ("root_nw", -1, -1, [(10, 24, 22, 16, "v_trunk"), (22, 38, 12, 13, "v_knuckle_moss"),
                             (36, 50, 7, 10, "h_stump"), (48, 60, 4, 7, "h_root")]),
        ("root_ne", 1, -1, [(10, 22, 19, 15, "v_trunk"), (20, 34, 10, 12, "v_knuckle_moss"),
                            (32, 44, 6, 9, "h_stump_moss"), (42, 52, 4, 6, "h_root")]),
    ]
    for tag, dx, dz, specs in roots:
        add_root(g, tag, 0, 0, dx, dz, specs)

    g = "wood_limbs"
    # windward counterweight bough on the east side of the lower trunk
    add_bough(g, "east_bough", (-5, 78, 0), (24, 78, 2), (58, 96, 4), 12.0, 5.2, 5, "h_limb_fat", vertical_sw="v_branch_stout")
    add_bough(g, "east_up", (36, 86, 2), (44, 98, 4), (46, 114, 8), 6.8, 3.2, 4, "h_limb_med")
    add_bough(g, "east_front", (40, 86, 3), (36, 94, 20), (30, 104, 36), 6.0, 3.0, 3, "h_limb_med_b")
    add_bough(g, "east_back", (42, 88, 2), (40, 96, -14), (36, 106, -30), 6.0, 3.0, 3, "h_stump")
    # heavy low west bough reaching out like a weathered arm
    add_bough(g, "west_bough", (-18, 80, 1), (-58, 80, 4), (-96, 106, 10), 13.0, 6.0, 6, "h_limb_fat", vertical_sw="v_branch_stout")
    add_bough(g, "west_up", (-76, 94, 8), (-88, 106, 8), (-92, 124, 4), 7.4, 3.6, 4, "h_limb_med")
    add_bough(g, "west_front", (-72, 91, 8), (-72, 100, 26), (-68, 116, 42), 6.8, 3.2, 4, "h_stump")
    add_bough(g, "west_back", (-78, 92, 6), (-82, 102, -20), (-80, 116, -38), 6.8, 3.2, 4, "h_limb_med_b")
    # limbs carried by the leaning upper trunk
    add_bough(g, "nw_bough", (-25, 120, 2), (-40, 128, -24), (-48, 142, -50), 9.5, 4.2, 4, "h_limb_fat_b")
    add_bough(g, "nw_north", (-38, 134, -28), (-56, 140, -32), (-70, 148, -34), 5.2, 3.0, 3, "h_limb_med_b")
    add_bough(g, "nw_west", (-34, 134, -18), (-46, 144, -10), (-54, 154, -4), 5.2, 3.0, 3, "h_limb_thin")
    add_bough(g, "sw_bough", (-29, 106, 4), (-42, 116, 30), (-50, 132, 52), 9.5, 4.2, 4, "h_limb_fat_b")
    add_bough(g, "sw_west", (-40, 120, 30), (-58, 130, 32), (-72, 140, 34), 5.4, 3.0, 3, "h_limb_med")
    add_bough(g, "sw_south", (-34, 116, 26), (-32, 130, 34), (-28, 142, 42), 5.0, 2.8, 3, "h_limb_med_b")
    # top swoop to the west with two drooping side twigs
    add_bough(g, "top_sweep", (-36, 172, 0), (-82, 180, 2), (-122, 176, 2), 10.0, 4.5, 5, "h_limb_fat")
    add_bough(g, "top_w_front", (-78, 178, 2), (-88, 184, 18), (-100, 184, 34), 5.2, 2.8, 3, "h_limb_med")
    add_bough(g, "top_w_back", (-78, 179, 2), (-86, 184, -14), (-96, 184, -30), 5.2, 2.8, 3, "h_limb_med_b")
    add_bough(g, "top_tip", (-112, 178, 2), (-122, 184, 6), (-130, 182, 12), 4.4, 2.6, 2, "h_twig")
    add_bough(g, "top_twig", (-40, 190, 1), (-50, 196, 2), (-58, 200, 4), 5.2, 2.8, 3, "h_limb_med")
    # sparse east-upper foliage bridge
    add_bough(g, "upper_east_bough", (-25, 138, 4), (-4, 148, 10), (12, 160, 16), 8.0, 3.6, 4, "h_limb_med")
    add_bough(g, "upper_east_twig", (0, 150, 12), (4, 158, 18), (4, 166, 24), 4.6, 2.6, 3, "h_limb_thin")
    add_bough(g, "upper_south_twig", (-18, 150, 8), (-10, 158, 22), (-8, 166, 34), 4.8, 2.6, 3, "h_limb_thin")
    add_bough(g, "upper_north_twig", (-24, 156, -4), (-28, 164, -18), (-30, 174, -28), 4.8, 2.6, 3, "h_limb_thin")

    add_crown("leaning", LEANING_CLUSTERS, tilt_prob=0.30)
    add_acorns("leaning", LEANING_CLUSTERS, LEANING_ACORN_CLUSTERS, scale=1.0)
    add_grass([(46, 10), (38, -14), (-62, 12), (-52, -16), (12, 48), (-24, 50),
               (14, -48), (-22, -46), (34, 34), (24, -36), (-44, 38), (-40, -34),
               (-74, 0), (64, 4), (0, 62), (-6, -60)], 8400, 14, 21, 13, 18, prefix="grass")


VARIANTS = {
    "young": {
        "title": "青年橡树",
        "subtitle": "YOUNG OAK",
        "build": build_young,
        "acorn_clusters": YOUNG_ACORN_CLUSTERS,
        "acorn_scale": 0.78,
    },
    "umbrella": {
        "title": "华盖橡树",
        "subtitle": "UMBRELLA OAK",
        "build": build_umbrella,
        "acorn_clusters": UMBRELLA_ACORN_CLUSTERS,
        "acorn_scale": 0.95,
    },
    "twin": {
        "title": "连理双生橡",
        "subtitle": "TWIN-STEM OAK",
        "build": build_twin,
        "acorn_clusters": TWIN_ACORN_CLUSTERS,
        "acorn_scale": 0.98,
    },
    "leaning": {
        "title": "临风斜橡",
        "subtitle": "WIND-SWEPT OAK",
        "build": build_leaning,
        "acorn_clusters": LEANING_ACORN_CLUSTERS,
        "acorn_scale": 1.0,
    },
}


def variant_cubes(vid):
    reset()
    VARIANTS[vid]["build"]()
    return list(B.CUBES)


def bounds(cubes):
    xs = [v for c in cubes for v in (c["from"][0], c["to"][0])]
    ys = [v for c in cubes for v in (c["from"][1], c["to"][1])]
    zs = [v for c in cubes for v in (c["from"][2], c["to"][2])]
    return (min(xs), max(xs)), (min(ys), max(ys)), (min(zs), max(zs))


def validate(vid, cubes):
    names = [c["name"] for c in cubes]
    if len(names) != len(set(names)):
        dup = sorted({n for n in names if names.count(n) > 1})
        raise SystemExit("[%s] duplicate cube names: %s" % (vid, dup[:8]))
    rotated = [c for c in cubes if any(abs(v) > 1e-6 for v in c["rotation"])]
    bad = [c["name"] for c in rotated if c["rotation"][0] != 0 or c["rotation"][2] != 0]
    if bad:
        raise SystemExit("[%s] non-yaw rotations: %s" % (vid, bad[:8]))
    missing = [k for k in B.USED_SWATCHES if k not in B.REGIONS]
    if missing:
        raise SystemExit("[%s] unknown swatches: %s" % (vid, missing))
    for c in cubes:
        if set(c["faces"]) != {"north", "south", "east", "west", "up", "down"}:
            raise SystemExit("[%s] cube missing faces: %s" % (vid, c["name"]))
        for d, f in c["faces"].items():
            if f.get("texture") != TEX_NAME:
                raise SystemExit("[%s] unbound texture: %s/%s" % (vid, c["name"], d))


def export_geo_file(out_path):
    code = r"""
window.__oakOrigExport = window.__oakOrigExport || Blockbench.export;
let __oakCaptured = null;
Blockbench.export = function(opts) {
  if (opts && typeof opts.content === 'string') __oakCaptured = opts.content;
  return Promise.resolve();
};
try {
  BarItems.export_geckolib_model.trigger();
} finally {
  Blockbench.export = window.__oakOrigExport;
}
return __oakCaptured;
"""
    geo_json = bb.call("execute_script", {"code": code}, timeout=180)
    if not isinstance(geo_json, str) or '"minecraft:geometry"' not in geo_json:
        raise SystemExit("GeckoLib export did not return bedrock geometry: %r" % str(geo_json)[:200])
    out_path.write_text(geo_json, encoding="utf-8", newline="\n")
    return geo_json


def build_in_blockbench(vid, cubes, save=True):
    out_dir = VARIANTS_DIR / vid
    out_dir.mkdir(parents=True, exist_ok=True)
    counts = Counter(c["parent"] for c in cubes)
    xr, yr, zr = bounds(cubes)
    print("[%s] cubes=%d %s" % (vid, len(cubes), dict(sorted(counts.items()))))
    print("[%s] bounds x %.1f..%.1f y %.1f..%.1f z %.1f..%.1f -> %.2f blocks tall, %.2f x %.2f wide" % (
        vid, xr[0], xr[1], yr[0], yr[1], zr[0], zr[1],
        (yr[1] - yr[0]) / 16.0, (xr[1] - xr[0]) / 16.0, (zr[1] - zr[0]) / 16.0))
    groups = ["wood_trunk", "wood_roots", "wood_limbs", "leaves_crown", "acorns", "ground_cover"]
    bb.call("new_project", {"format": "geckolib_model", "name": vid, "texture_width": 1024, "texture_height": 1024}, timeout=60)
    bb.call("add_groups", {"groups": [{"name": g, "origin": [0, 0, 0]} for g in groups]}, timeout=60)
    bb.call("import_texture", {"path": ATLAS.as_posix(), "name": TEX_NAME}, timeout=60)
    chunk = 90
    for i in range(0, len(cubes), chunk):
        bb.call("add_cubes", {"cubes": cubes[i:i + chunk]}, timeout=180)
    state = bb.call("execute_script", {"code": (
        "return {cubes: Cube.all.length, groups: Group.all.map(g => [g.name, g.children.length]).sort((a,b)=>a[0].localeCompare(b[0])),"
        " tex: Texture.all.map(t => [t.name, t.width, t.height]), format: Format.name,"
        " untextured: Cube.all.filter(c => Object.values(c.faces).some(f => f.texture === false || f.texture === null)).length};"
    )}, timeout=60)
    print("[%s] blockbench:" % vid, json.dumps(state, ensure_ascii=False))
    bbm = out_dir / ("oak_%s.bbmodel" % vid)
    geo = out_dir / ("oak_%s.geo.json" % vid)
    if save:
        bb.call("save_project", {"path": bbm.as_posix()}, timeout=180)
        geo_json = export_geo_file(geo)
        # save again after export so Blockbench's project is left clean
        bb.call("save_project", {"path": bbm.as_posix()}, timeout=180)
        print("[%s] saved %s (%d bytes) + %s (%d chars)" % (vid, bbm.name, bbm.stat().st_size, geo.name, len(geo_json)))
    return bbm, geo


def shot(vid, name, out_path, pos, target, width=1400, height=1400):
    res = bb.call("screenshot_views", {
        "views": [{"name": name, "position": list(pos), "target": list(target)}],
        "width": width, "height": height, "annotate": False,
    }, timeout=180)
    raw = base64.b64decode(res["shots"][0]["base64"])
    out_path.write_bytes(raw)
    print("[%s] shot %-8s -> %s (%d bytes)" % (vid, name, out_path.name, len(raw)))
    return out_path


def auto_cameras(cubes):
    (x0, x1), (y0, y1), (z0, z1) = bounds(cubes)
    H = y1 - y0
    W = max(x1 - x0, z1 - z0)
    cx, cy, cz = (x0 + x1) / 2.0, y0 + 0.48 * H, (z0 + z1) / 2.0
    # hero 3/4; distance generous enough for the widest crown
    dist = max(H * 1.28, W * 1.02)
    d = math.sqrt(0.55 ** 2 + 0.14 ** 2 + 0.82 ** 2)
    hero = ((cx + 0.55 / d * dist, cy + 0.14 / d * dist, cz + 0.82 / d * dist), (cx, cy, cz))
    front = ((cx + 0.12 * H, cy + 0.10 * H, cz + 1.30 * max(H, W * 1.25)), (cx, cy, cz))
    side = ((cx - 1.30 * max(H, W * 1.25), cy + 0.10 * H, cz + 0.18 * H), (cx, cy, cz))
    return {"hero": hero, "front": front, "left": side}


def render_static(vid, shots_wanted, sheet=False):
    cubes = variant_cubes(vid)
    out_dir = VARIANTS_DIR / vid
    cams = auto_cameras(cubes)
    outs = []
    for s in shots_wanted:
        pos, target = cams[s]
        p = out_dir / ("view_%s.png" % s)
        shot(vid, s, p, pos, target)
        outs.append((s, p))
    if sheet and len(outs) > 1:
        from PIL import Image
        cols = 3 if len(outs) > 2 else len(outs)
        rows = (len(outs) + cols - 1) // cols
        tw, th = 720, 720
        sheet_im = Image.new("RGB", (cols * tw, rows * th), (196, 210, 220))
        grad = Image.new("L", (1, th))
        for yy in range(th):
            grad.putpixel((0, yy), int(226 - 34 * yy / th))
        grad = grad.resize((tw, th))
        bg = Image.merge("RGB", (grad.point(lambda v: int(v * 0.86)), grad.point(lambda v: int(v * 0.93)), grad))
        for i, (s, f) in enumerate(outs):
            im = Image.open(f).convert("RGBA").resize((tw, th), Image.LANCZOS)
            cell = bg.copy().convert("RGBA")
            cell.alpha_composite(im)
            sheet_im.paste(cell.convert("RGB"), ((i % cols) * tw, (i // cols) * th))
        sp = out_dir / ("oak_%s_views.png" % vid)
        sheet_im.save(sp)
        print("[%s] sheet -> %s" % (vid, sp))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--variants", default="young", help="comma separated: young,umbrella,twin,leaning")
    ap.add_argument("--shots", default="none", help="'none', 'all' or comma separated: hero,front,left")
    ap.add_argument("--sheet", action="store_true")
    ap.add_argument("--rebuild", action="store_true", help="rebuild geometry in Blockbench (default: only render loaded)")
    ap.add_argument("--list", action="store_true")
    args = ap.parse_args()
    if args.list:
        for k, v in VARIANTS.items():
            print(k, v["title"], v["subtitle"])
        return
    vids = [v.strip() for v in args.variants.split(",") if v.strip()]
    for vid in vids:
        if vid not in VARIANTS:
            raise SystemExit("unknown variant %r (available: %s)" % (vid, ", ".join(VARIANTS)))
        cubes = variant_cubes(vid)
        validate(vid, cubes)
        print("[%s] validated: %d cubes, %d rotated (all yaw), %d swatches" % (
            vid, len(cubes), sum(1 for c in cubes if any(abs(v) > 1e-6 for v in c["rotation"])), len(B.USED_SWATCHES)))
        if args.rebuild or True:
            build_in_blockbench(vid, cubes)
        if args.shots != "none":
            wanted = ["hero", "front", "left"] if args.shots == "all" else [s.strip() for s in args.shots.split(",") if s.strip()]
            render_static(vid, wanted, args.sheet)


if __name__ == "__main__":
    main()
