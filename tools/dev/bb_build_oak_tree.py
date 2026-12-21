#!/usr/bin/env python
"""Build the custom oak tree in Blockbench (GeckoLib model format) and export it.

Run with the bundled python (needs Pillow for the contact sheet):
    python tools/dev/bb_build_oak_tree.py --stage wood
    python tools/dev/bb_build_oak_tree.py --stage full

The tree is built from axis-aligned boxes / cards. Only a minority of the crown
clusters get ONE gently yawed upright leaf card; all wood, roots, acorns and the
other foliage cards are strictly axis-aligned.
"""
import argparse
import base64
import json
import math
import os
import random
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import bb  # noqa: E402

PROJECT_DIR = os.path.join(HERE, "bb_projects", "oak_tree")
ATLAS_JSON = os.path.join(PROJECT_DIR, "oak_tree_atlas.json")
TEXTURE_PATH = os.path.join(PROJECT_DIR, "oak_tree.png")
BBMODEL_PATH = os.path.join(PROJECT_DIR, "oak_tree.bbmodel")
GEO_PATH = os.path.join(PROJECT_DIR, "oak_tree.geo.json")
# import_texture names the texture after the file ("oak_tree.png"); findTexture()
# must match that exact name or every face silently gets texture=false.
TEX_NAME = "oak_tree.png"

with open(ATLAS_JSON, "r", encoding="utf-8") as f:
    REGIONS = {k: (v["x"], v["y"], v["w"], v["h"]) for k, v in json.load(f)["regions"].items()}

GROUPS = ["wood_trunk", "wood_roots", "wood_limbs", "leaves_crown", "acorns", "ground_cover"]

CUBES = []
USED_SWATCHES = set()
# Foliage cards are razor-thin so their side slivers never read as dark frames
# around the cutout leaves.
CARD_T = 0.02
# Fully transparent 8x8 patch in the unused bottom part of the atlas. Thin card
# sides point here so anti-aliased slivers cannot draw ghost rectangles.
TRANSPARENT_UV = [400, 1000, 408, 1008]


def rect(sw):
    if sw not in REGIONS:
        raise KeyError("swatch %r missing from atlas" % sw)
    USED_SWATCHES.add(sw)
    x, y, w, h = REGIONS[sw]
    return [x, y, x + w, y + h]


def base_cube(group, name, x1, x2, y1, y2, z1, z2):
    return {
        "name": name,
        "parent": group,
        "from": [x1, y1, z1],
        "to": [x2, y2, z2],
        "origin": [0, 0, 0],
        "rotation": [0, 0, 0],
        "box_uv": False,
        "autouv": 0,
        "faces": {},
    }


def add_box(group, name, x1, x2, y1, y2, z1, z2, swatch, ends="auto", end_swatch="end_weathered"):
    """Axis-aligned bark box. Vertical boxes keep bark on all six faces; horizontal
    boxes (X or Z long axis) show growth rings on their two end faces."""
    c = base_cube(group, name, x1, x2, y1, y2, z1, z2)
    full = rect(swatch)
    dx, dy, dz = x2 - x1, y2 - y1, z2 - z1
    end_dirs = ()
    if ends == "auto":
        if dy >= dx and dy >= dz:
            end_dirs = ()
        elif dx >= dz:
            end_dirs = ("east", "west")
        else:
            end_dirs = ("north", "south")
    elif ends:
        end_dirs = tuple(ends)
    er = rect(end_swatch) if end_dirs else None
    for d in ("north", "east", "south", "west", "up", "down"):
        c["faces"][d] = {"uv": list(er if d in end_dirs else full), "texture": TEX_NAME}
    CUBES.append(c)
    return c


def add_full_box(group, name, x1, x2, y1, y2, z1, z2, swatch):
    """Small prop box textured with one swatch on every face (acorns, stems)."""
    c = base_cube(group, name, x1, x2, y1, y2, z1, z2)
    full = rect(swatch)
    for d in ("north", "east", "south", "west", "up", "down"):
        c["faces"][d] = {"uv": list(full), "texture": TEX_NAME}
    CUBES.append(c)
    return c


def leaf_edge(sw):
    # Thin sides of a cutout card share the atlas' fully transparent patch.
    return list(TRANSPARENT_UV)


def card_faces(sw, big_dirs):
    full = rect(sw)
    edge = leaf_edge(sw)
    faces = {}
    for d in ("north", "east", "south", "west", "up", "down"):
        faces[d] = {"uv": list(full if d in big_dirs else edge), "texture": TEX_NAME}
    return faces


def add_card(group, name, center, size, plane, sw, yaw=0.0):
    """Leaf/grass card. plane 'xy' faces north/south, 'yz' faces east/west, 'xz' faces up/down."""
    big_dirs = {"xy": ("north", "south"), "yz": ("east", "west"), "xz": ("up", "down")}[plane]
    cx, cy, cz = (round(v, 2) for v in center)
    sx, sy, sz = (round(v, 2) for v in size)
    c = base_cube(group, name, round(cx - sx / 2, 2), round(cx + sx / 2, 2),
                  round(cy - sy / 2, 2), round(cy + sy / 2, 2),
                  round(cz - sz / 2, 2), round(cz + sz / 2, 2))
    c["origin"] = [cx, cy, cz]
    if yaw:
        c["rotation"] = [0, round(yaw, 2), 0]
    c["faces"] = card_faces(sw, big_dirs)
    CUBES.append(c)
    return c


def add_core(group, name, cx, cy, cz, hx, hy, hz, sw):
    return add_full_box(group, name,
                        round(cx - hx, 2), round(cx + hx, 2),
                        round(cy - hy, 2), round(cy + hy, 2),
                        round(cz - hz, 2), round(cz + hz, 2), sw)


# ---------------------------------------------------------------------------
# Wood: trunk + ribs
# ---------------------------------------------------------------------------

def build_trunk():
    g = "wood_trunk"
    boxes = [
        ("trunk_base", -16, 16, 0, 22, -13, 13, "v_base_moss"),
        ("trunk_lower", -15, 15, 12, 62, -12, 12, "v_trunk"),
        ("trunk_mid", -14, 14, 50, 94, -11, 11, "v_trunk_b"),
        ("trunk_upper", -11, 12, 82, 116, -9, 10, "v_trunk"),
        ("trunk_neck", -8, 10, 108, 130, -7, 8, "v_trunk"),
        # fluted ribs, lower + upper segments
        ("rib_e1_low", 10, 20, 4, 42, -8, 2, "v_rib_moss"),
        ("rib_e1_up", 10, 18, 38, 74, -7, 1, "v_rib"),
        ("rib_e2_low", 12, 21, 8, 38, 3, 12, "v_rib_b"),
        ("rib_e2_up", 11, 18, 34, 66, 3, 10, "v_rib_b"),
        ("rib_w1_low", -21, -11, 2, 40, -4, 5, "v_rib_moss"),
        ("rib_w1_up", -19, -11, 36, 72, -3, 4, "v_rib_b"),
        ("rib_w2_low", -20, -10, 6, 42, -12, -4, "v_rib"),
        ("rib_w2_up", -18, -11, 38, 64, -10, -4, "v_rib"),
        ("rib_n1_low", -5, 3, 4, 42, -21, -10, "v_rib_b"),
        ("rib_n1_up", -4, 3, 38, 72, -19, -11, "v_rib"),
        ("rib_n2_low", 3, 10, 10, 44, -19, -11, "v_rib"),
        ("rib_n2_up", 4, 10, 40, 66, -18, -11, "v_rib_b"),
        ("rib_s1_low", -5, 3, 4, 44, 10, 21, "v_rib_moss"),
        ("rib_s1_up", -5, 3, 40, 76, 10, 19, "v_rib_b"),
        ("rib_s2_low", -16, -8, 2, 36, 9, 18, "v_rib"),
        ("rib_s2_up", -15, -8, 32, 62, 9, 16, "v_rib_b"),
    ]
    for name, x1, x2, y1, y2, z1, z2, sw in boxes:
        add_box(g, name, x1, x2, y1, y2, z1, z2, sw)


# ---------------------------------------------------------------------------
# Wood: buttress roots (stepped, axis-aligned)
# ---------------------------------------------------------------------------

def build_roots():
    g = "wood_roots"
    boxes = [
        # east
        ("root_e_a", 12, 26, 0, 30, -8, 7, "v_trunk"),
        ("root_e_b", 24, 40, 0, 18, -7, 6, "v_knuckle_moss"),
        ("root_e_c", 38, 54, 0, 11, -6, 5, "h_stump"),
        ("root_e_d", 52, 66, 0, 6, -4, 3, "h_root"),
        # west
        ("root_w_a", -27, -12, 0, 28, -6, 8, "v_trunk"),
        ("root_w_b", -42, -25, 0, 17, -5, 7, "v_knuckle_moss"),
        ("root_w_c", -56, -40, 0, 10, -4, 6, "h_stump"),
        ("root_w_d", -68, -54, 0, 5, -3, 4, "h_root_b"),
        # south
        ("root_s_a", -8, 7, 0, 28, 11, 25, "v_trunk"),
        ("root_s_b", -7, 6, 0, 17, 23, 39, "v_knuckle_moss"),
        ("root_s_c", -5, 4, 0, 10, 37, 53, "h_stump"),
        ("root_s_d", -4, 2, 0, 5, 51, 66, "h_root_b"),
        # north
        ("root_n_a", -9, 6, 0, 27, -26, -11, "v_trunk"),
        ("root_n_b", -8, 4, 0, 16, -41, -24, "v_knuckle_moss"),
        ("root_n_c", -6, 3, 0, 9, -55, -39, "h_stump"),
        ("root_n_d", -5, 1, 0, 5, -69, -53, "h_root_b"),
        # south-east
        ("root_se_a", 8, 22, 0, 24, 8, 19, "v_trunk"),
        ("root_se_b", 20, 34, 0, 14, 16, 26, "v_knuckle_moss"),
        ("root_se_c", 32, 47, 0, 8, 22, 31, "h_stump_moss"),
        ("root_se_d", 45, 57, 0, 4, 27, 33, "h_root_b"),
        # south-west
        ("root_sw_a", -26, -9, 0, 23, 8, 19, "v_trunk"),
        ("root_sw_b", -40, -23, 0, 13, 16, 26, "v_knuckle_moss"),
        ("root_sw_c", -55, -38, 0, 8, 21, 30, "h_stump"),
        ("root_sw_d", -66, -53, 0, 4, 25, 31, "h_root"),
        # north-west
        ("root_nw_a", -24, -8, 0, 24, -25, -13, "v_trunk"),
        ("root_nw_b", -38, -21, 0, 13, -36, -25, "v_knuckle_moss"),
        ("root_nw_c", -53, -36, 0, 8, -43, -33, "h_stump_moss"),
        ("root_nw_d", -64, -51, 0, 4, -48, -41, "h_root_b"),
        # north-east
        ("root_ne_a", 5, 18, 0, 24, -26, -13, "v_trunk"),
        ("root_ne_b", 16, 30, 0, 13, -37, -26, "v_knuckle_moss"),
        ("root_ne_c", 28, 43, 0, 8, -45, -36, "h_stump"),
        ("root_ne_d", 41, 53, 0, 4, -50, -44, "h_root"),
    ]
    for name, x1, x2, y1, y2, z1, z2, sw in boxes:
        add_box(g, name, x1, x2, y1, y2, z1, z2, sw)


# ---------------------------------------------------------------------------
# Wood: limbs
# ---------------------------------------------------------------------------

def build_limbs():
    g = "wood_limbs"
    boxes = [
        # ---- east limb (A) ----
        ("A1", 8, 36, 62, 82, -3, 12, "h_stump"),
        ("A2", 30, 62, 68, 85, 1, 16, "h_limb_fat"),
        ("A3", 56, 85, 76, 90, 5, 18, "h_limb_fat"),
        ("A4", 80, 100, 84, 97, 7, 18, "h_limb_fat_b"),
        ("A5", 96, 112, 91, 100, 6, 15, "h_stump"),
        ("A_a_vert", 61, 72, 83, 104, 7, 17, "v_branch_stout"),
        ("A_a_x1", 69, 91, 100, 111, 8, 17, "h_limb_fat"),
        ("A_a_x2", 87, 102, 106, 115, 9, 18, "h_stump"),
        ("A_b_vert", 50, 62, 78, 102, 4, 14, "v_branch_stout"),
        ("A_b_z1", 52, 64, 98, 109, 12, 30, "h_stump"),
        ("A_b_z2", 54, 65, 104, 113, 28, 42, "h_stump"),
        ("A_c_z1", 68, 80, 80, 92, -14, 12, "h_limb_fat"),
        ("A_c_z2", 70, 80, 88, 97, -32, -12, "h_limb_fat"),
        ("A_d_z1", 82, 92, 90, 100, -8, 10, "h_limb_fat"),
        ("A_d_z2", 84, 93, 96, 105, -26, -6, "h_stump"),
        # ---- west limb (B) ----
        ("B1", -36, -10, 56, 72, -15, 1, "h_limb_fat_moss"),
        ("B2", -62, -32, 61, 76, -30, -13, "h_limb_fat"),
        ("B3", -86, -58, 68, 82, -42, -27, "h_limb_fat_b"),
        ("B4", -104, -82, 76, 88, -54, -40, "h_limb_fat"),
        ("B5", -114, -100, 83, 92, -62, -50, "h_stump"),
        ("B_a_vert", -74, -63, 76, 99, -38, -27, "v_branch_stout"),
        ("B_a_x", -88, -70, 95, 106, -41, -30, "h_stump"),
        ("B_a_z", -88, -77, 101, 111, -55, -37, "h_stump"),
        ("B_a_twig", -82, -73, 103, 122, -50, -40, "v_branch"),
        ("B_b_vert", -52, -41, 72, 96, -25, -15, "v_branch_stout"),
        ("B_b_z", -53, -42, 92, 103, -24, -2, "h_limb_fat"),
        ("B_b_x", -48, -32, 98, 108, -12, 0, "h_stump"),
        ("B_c_vert", -100, -89, 82, 104, -55, -45, "v_branch_stout"),
        ("B_c_x", -110, -98, 100, 110, -58, -47, "h_stump"),
        ("B_c_twig", -108, -100, 108, 126, -56, -48, "v_branch"),
        ("B_d_z1", -76, -65, 70, 82, -54, -32, "h_limb_fat"),
        ("B_d_z2", -75, -66, 77, 88, -68, -50, "h_stump"),
        ("B_e_z1", -58, -46, 66, 78, -18, 4, "h_limb_fat"),
        ("B_e_z2", -56, -47, 72, 83, 2, 16, "h_stump"),
        # ---- north back-high limb (C) ----
        ("C1", -7, 8, 82, 100, -36, -4, "h_limb_fat"),
        ("C2", -4, 10, 90, 106, -62, -30, "h_limb_fat"),
        ("C3", 2, 15, 99, 113, -84, -58, "h_limb_fat_b"),
        ("C4", 8, 19, 107, 119, -98, -80, "h_stump"),
        ("C_a_vert", -1, 10, 100, 126, -60, -50, "v_branch_stout"),
        ("C_a_x", 6, 28, 122, 134, -63, -52, "h_limb_fat"),
        ("C_a_twig", 18, 27, 128, 146, -62, -53, "v_branch"),
        ("C_b_vert", 4, 15, 104, 132, -82, -72, "v_branch_stout"),
        ("C_b_x", 12, 34, 128, 140, -85, -74, "h_limb_fat"),
        ("C_b_twig", 24, 33, 135, 150, -83, -74, "v_branch"),
        ("C_c_x", -26, -2, 94, 105, -56, -44, "h_limb_fat"),
        ("C_c_z", -24, -13, 101, 112, -70, -50, "h_limb_fat"),
        ("C_c_twig", -23, -14, 104, 124, -68, -58, "v_branch"),
        ("C_d_vert", 5, 15, 112, 142, -78, -68, "v_branch"),
        ("C_d_z", 5, 16, 138, 149, -92, -72, "h_limb_fat"),
        # ---- south front limb (D) ----
        ("D1", -15, 2, 70, 88, 4, 28, "h_stump"),
        ("D2", -28, -8, 76, 92, 24, 48, "h_stump"),
        ("D3", -44, -22, 84, 97, 44, 64, "h_stump"),
        ("D4", -54, -39, 92, 102, 60, 76, "h_stump"),
        ("D_a_vert", -27, -16, 86, 110, 36, 46, "v_branch_stout"),
        ("D_a_x", -40, -22, 105, 117, 36, 48, "h_stump"),
        ("D_a_z", -38, -27, 112, 124, 44, 60, "h_stump"),
        ("D_b_vert", -42, -31, 92, 116, 50, 60, "v_branch_stout"),
        ("D_b_x", -30, -8, 111, 123, 50, 62, "h_limb_fat"),
        ("D_b_twig", -20, -11, 117, 136, 52, 61, "v_branch"),
        ("D_c_x", -10, 14, 80, 92, 30, 42, "h_limb_fat"),
        ("D_c_vert", 4, 15, 88, 112, 32, 42, "v_branch_stout"),
        ("D_c_x2", 10, 28, 107, 118, 33, 44, "h_stump"),
        ("D_d_z", -52, -41, 96, 106, 72, 86, "h_stump"),
        ("D_d_x", -62, -44, 99, 108, 74, 85, "h_stump"),
        # ---- central top leader (E) ----
        ("E1", -9, 8, 100, 144, -8, 8, "v_trunk_slim"),
        ("E2", -6, 11, 138, 176, -9, 6, "v_trunk_slim"),
        ("E3", -2, 12, 170, 198, -7, 7, "v_trunk_slim"),
        ("E_a_x1", -28, -2, 146, 158, -8, 4, "h_limb_fat"),
        ("E_a_x2", -46, -24, 153, 164, -12, 0, "h_limb_fat"),
        ("E_a_x3", -60, -42, 159, 168, -10, 2, "h_stump"),
        ("E_b_x1", 6, 32, 153, 165, -6, 6, "h_limb_fat"),
        ("E_b_x2", 28, 52, 160, 170, -8, 4, "h_limb_fat"),
        ("E_b_vert", 40, 50, 166, 184, -7, 3, "v_branch"),
        ("E_g_x", 46, 68, 176, 187, -8, 2, "h_limb_fat"),
        ("E_c_z1", -7, 6, 152, 164, -32, -4, "h_limb_fat"),
        ("E_c_z2", -5, 8, 158, 169, -56, -28, "h_limb_fat"),
        ("E_c_vert", 0, 10, 165, 184, -50, -40, "v_branch"),
        ("E_d_z1", -8, 5, 160, 172, 4, 28, "h_limb_fat"),
        ("E_d_z2", -6, 7, 166, 176, 26, 48, "h_limb_fat"),
        ("E_d_vert", -5, 5, 172, 190, 32, 42, "v_branch"),
        ("E_f_vert", -44, -35, 158, 182, -10, 0, "v_branch"),
        ("E_f_x1", -64, -34, 175, 186, -8, 4, "h_limb_fat"),
        ("E_f_x2", -40, -18, 170, 181, 0, 12, "h_limb_fat"),
    ]
    for name, x1, x2, y1, y2, z1, z2, sw in boxes:
        # Limb ends show bark, not pale growth rings: sawn-off rings on every joint
        # made the boughs read as stacked lumber beams.
        # Slim each bough's cross-section around its own axis by ~15-18%. Length and
        # attachment centres stay put, so forks/roots keep overlapping like real
        # limbs instead of sitting together as chunky planks.
        dx, dy, dz = x2 - x1, y2 - y1, z2 - z1
        cx, cy, cz = (x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2
        if dy >= dx and dy >= dz:          # upright branch
            x1, x2 = cx - dx * 0.42, cx + dx * 0.42
            z1, z2 = cz - dz * 0.42, cz + dz * 0.42
        elif dx >= dz:                     # east-west bough
            y1, y2 = cy - dy * 0.41, cy + dy * 0.41
            z1, z2 = cz - dz * 0.44, cz + dz * 0.44
        else:                              # north-south bough
            x1, x2 = cx - dx * 0.44, cx + dx * 0.44
            y1, y2 = cy - dy * 0.41, cy + dy * 0.41
        add_box(g, name, round(x1, 2), round(x2, 2), round(y1, 2), round(y2, 2),
                round(z1, 2), round(z2, 2), sw, end_swatch="v_branch")


# ---------------------------------------------------------------------------
# Crown: leaf clusters
# ---------------------------------------------------------------------------

CLUSTERS = [
    # east lower / middle limb
    ("east_tip", (106, 105, 10), 30, 24),
    ("east_back", (84, 110, -23), 29, 24),
    ("east_back_high", (87, 119, -6), 27, 22),
    ("east_front", (64, 120, 33), 30, 24),
    ("east_upper", (96, 122, 13), 30, 25),
    ("east_inner", (72, 128, 5), 27, 22),
    ("east_top_bridge", (72, 151, 2), 29, 24),
    # west lower / middle limb
    ("west_tip", (-106, 100, -55), 30, 24),
    ("west_back_top", (-104, 134, -51), 29, 24),
    ("west_upper", (-80, 129, -46), 31, 25),
    ("west_back_low", (-73, 99, -62), 28, 23),
    ("west_front_low", (-57, 95, 12), 29, 23),
    ("west_front_high", (-38, 119, -3), 29, 24),
    ("west_mid", (-64, 117, -32), 29, 24),
    ("west_inner", (-45, 106, -24), 26, 22),
    # north
    ("north_end", (16, 128, -92), 30, 24),
    ("north_up_back", (33, 151, -80), 30, 25),
    ("north_up_right", (25, 146, -57), 30, 25),
    ("north_up_left", (-20, 133, -62), 29, 24),
    ("north_center", (4, 145, -71), 32, 26),
    ("north_high", (6, 164, -64), 30, 25),
    # south
    ("south_front_low", (-52, 113, 77), 30, 24),
    ("south_front_left", (-65, 118, 72), 27, 22),
    ("south_left_mid", (-35, 131, 58), 30, 25),
    ("south_mid", (-14, 139, 55), 30, 25),
    ("south_right_low", (24, 124, 40), 29, 24),
    ("south_inner", (-8, 118, 38), 27, 22),
    # core fill
    ("inner_center", (0, 140, 8), 32, 26),
    ("upper_east", (28, 166, 8), 30, 25),
    ("upper_west", (-24, 163, 12), 30, 25),
    ("upper_front", (6, 161, 30), 28, 23),
    ("upper_back", (0, 173, -20), 29, 24),
    # top
    ("top_center", (5, 196, 0), 33, 26),
    ("top_west", (-37, 183, 2), 31, 25),
    ("top_west_far", (-64, 185, 0), 29, 24),
    ("top_west_mid", (-57, 173, -4), 29, 24),
    ("top_east", (47, 187, -2), 31, 25),
    ("top_east_far", (68, 173, 0), 29, 24),
    ("top_north", (4, 179, -44), 31, 25),
    ("top_south", (0, 190, 39), 31, 25),
    ("top_south_inner", (2, 176, 22), 28, 23),
]

DENSE_LEAVES = ["leaf_01", "leaf_02", "leaf_04", "leaf_06", "leaf_08", "leaf_09", "leaf_11"]
SPARSE_LEAVES = ["leaf_03", "leaf_05", "leaf_07", "leaf_10", "leaf_12"]
CORE_TILES = ["core_01", "core_02", "core_03", "core_04", "core_05", "core_06", "core_07", "core_08"]
ACORN_CLUSTERS = [
    "east_tip", "east_front", "east_back", "west_tip", "west_front_low", "west_back_low",
    "south_front_low", "south_right_low", "north_end", "north_up_left", "east_upper", "west_upper",
]


def cluster_rng(name):
    return random.Random(zlib.crc32(name.encode("utf-8")))


def build_crown():
    g = "leaves_crown"
    for (name, (cx, cy, cz), hw, hh) in CLUSTERS:
        rng = cluster_rng(name)

        def pick(dense_bias):
            return rng.choice(DENSE_LEAVES if rng.random() < dense_bias else SPARSE_LEAVES)

        # This iteration is deliberately AIRY: four cutout cards per cluster, no
        # opaque core cube. Overlapping 7-card shells + cores turned the crown into
        # solid wall-to-wall panels; the gaps are what make it read as foliage.
        #
        # 1) main upright card (north/south). Roughly one cluster in three gets a
        # gentle yaw instead - the only tilted cubes in the whole model.
        tilted = rng.random() < 0.32
        yaw = rng.choice((-1, 1)) * rng.uniform(22, 34) if tilted else 0.0
        add_card(g, name + "_xy_main",
                 (cx + rng.uniform(-0.05, 0.05) * hw, cy + rng.uniform(-0.03, 0.05) * hh,
                  cz + rng.uniform(-0.06, 0.06) * hw),
                 (2 * hw * rng.uniform(0.80, 0.92), 2 * hh * rng.uniform(0.84, 0.96), CARD_T),
                 "xy", pick(0.55), yaw=yaw)
        # 2) second, smaller XY card offset in depth (front or back)
        add_card(g, name + "_xy_second",
                 (cx + rng.uniform(-0.14, 0.14) * hw, cy + rng.uniform(0.05, 0.13) * hh,
                  cz + rng.choice((-1, 1)) * hw * rng.uniform(0.22, 0.34)),
                 (2 * hw * rng.uniform(0.58, 0.72), 2 * hh * rng.uniform(0.62, 0.76), CARD_T),
                 "xy", pick(0.50))
        # 3) upright cross card (east/west). A YZ card is thin along X and wide
        # along Z - passing the width in the X slot turns the big north/south faces
        # into an upscaled edge patch (the old source of giant opaque leaf panels).
        add_card(g, name + "_yz",
                 (cx + rng.choice((-1, 1)) * hw * rng.uniform(0.10, 0.22), cy + rng.uniform(-0.02, 0.06) * hh,
                  cz + rng.uniform(-0.08, 0.08) * hw),
                 (CARD_T, 2 * hh * rng.uniform(0.82, 0.94), 2 * hw * rng.uniform(0.72, 0.86)),
                 "yz", pick(0.55))
        # 4) horizontal XZ card, slightly above the cluster centre
        add_card(g, name + "_xz_top",
                 (cx + rng.uniform(-0.08, 0.08) * hw, cy + rng.choice((0.18, 0.24, 0.30)) * hh,
                  cz + rng.uniform(-0.08, 0.08) * hw),
                 (2 * hw * rng.uniform(0.68, 0.82), CARD_T, 2 * hw * rng.uniform(0.62, 0.78)),
                 "xz", pick(0.60))


def build_acorns():
    g = "acorns"
    cluster_map = {n: (c, hw, hh) for (n, c, hw, hh) in CLUSTERS}
    for name in ACORN_CLUSTERS:
        (cx, cy, cz), hw, hh = cluster_map[name]
        rng = cluster_rng("acorns_" + name)
        for side, sgn in (("L", -1), ("R", 1)):
            ax = cx + sgn * 8 + rng.uniform(-1, 1)
            ay = cy - 0.86 * hh + rng.uniform(-2, 0)
            az = cz + rng.uniform(-3, 3)
            add_full_box(g, "acorn_%s_%s_nut" % (name, side), round(ax - 1.6, 2), round(ax + 1.6, 2),
                         round(ay - 4.2, 2), round(ay - 0.8, 2), round(az - 1.6, 2), round(az + 1.6, 2), "acorn_nut")
            add_full_box(g, "acorn_%s_%s_cap" % (name, side), round(ax - 2.3, 2), round(ax + 2.3, 2),
                         round(ay - 1.3, 2), round(ay + 0.5, 2), round(az - 2.3, 2), round(az + 2.3, 2), "acorn_cap")
            add_full_box(g, "acorn_%s_%s_stem" % (name, side), round(ax - 0.6, 2), round(ax + 0.6, 2),
                         round(ay + 0.3, 2), round(ay + 10, 2), round(az - 0.6, 2), round(az + 0.6, 2), "acorn_cap")


GRASS_POS = [
    (48, 10), (43, -14), (-58, 10), (-50, -10), (12, 55), (-18, 48), (14, -58),
    (-20, -52), (34, 36), (22, -45), (-36, 36), (-42, -28), (-36, 14), (50, -8),
]


def grass_faces(sw):
    x, y, w, h = REGIONS[sw]
    full = [x, y, x + w, y + h]
    # transparent atlas patch for the razor-thin sides of the grass cards
    patch = list(TRANSPARENT_UV)
    out = {}
    for d in ("north", "east", "south", "west", "up", "down"):
        out[d] = {"uv": list(full if d in ("north", "south") else patch), "texture": TEX_NAME}
    return out


def build_grass():
    g = "ground_cover"
    for i, (gx, gz) in enumerate(GRASS_POS):
        rng = random.Random(9000 + i)
        tile = rng.choice(["grass_01", "grass_02", "grass_03", "grass_04"])
        h = rng.uniform(14, 21)
        w = rng.uniform(13, 18)
        for plane, sx, sz in (("xy", w, CARD_T), ("yz", CARD_T, w * rng.uniform(0.9, 1.1))):
            cy = h / 2
            c = base_cube(g, "grass_%02d_%s" % (i + 1, plane), round(gx - sx / 2, 2), round(gx + sx / 2, 2),
                          0, round(h, 2), round(gz - sz / 2, 2), round(gz + sz / 2, 2))
            c["faces"] = grass_faces(tile)
            CUBES.append(c)


# ---------------------------------------------------------------------------
# Blockbench build / export / previews
# ---------------------------------------------------------------------------

SHOTS = {
    "hero": ((150, 128, 190), (0, 102, 0)),
    "front": ((0, 108, 272), (0, 103, 0)),
    "back": ((0, 112, -278), (0, 103, 0)),
    "left": ((-276, 112, 0), (0, 103, 0)),
    "right": ((276, 112, 0), (0, 103, 0)),
    "top": ((118, 250, 168), (0, 108, 0)),
}


def fwd(path):
    return os.path.abspath(path).replace("\\", "/")


def shot(name, out_path, pos, target, width=1400, height=1400):
    res = bb.call("screenshot_views", {
        "views": [{"name": name, "position": list(pos), "target": list(target)}],
        "width": width, "height": height, "annotate": False,
    }, timeout=180)
    s = res["shots"][0]
    raw = base64.b64decode(s["base64"])
    with open(out_path, "wb") as f:
        f.write(raw)
    print("  shot %-9s -> %s (%d bytes)" % (name, os.path.basename(out_path), len(raw)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--stage", choices=("wood", "full"), default="full")
    ap.add_argument("--shots", default="all", help="'none', 'all', or comma separated names")
    ap.add_argument("--sheet", action="store_true", help="compose a contact sheet of the shots")
    args = ap.parse_args()

    build_trunk()
    build_roots()
    build_limbs()
    if args.stage == "full":
        build_crown()
        build_acorns()
        build_grass()

    names = [c["name"] for c in CUBES]
    if len(names) != len(set(names)):
        dup = sorted({n for n in names if names.count(n) > 1})
        raise SystemExit("duplicate cube names: %s" % dup)

    missing = sorted(s for s in USED_SWATCHES if s not in REGIONS)
    if missing:
        raise SystemExit("missing atlas regions: %s" % missing)

    from collections import Counter
    counts = Counter(c["parent"] for c in CUBES)
    print("cubes: %d  %s" % (len(CUBES), dict(counts)))
    print("swatches used: %d" % len(USED_SWATCHES))
    print("rotated cubes: %d / %d" % (sum(1 for c in CUBES if any(abs(v) > 1e-6 for v in c["rotation"])), len(CUBES)))
    print("yaw cubes: %d" % sum(1 for c in CUBES if abs(c["rotation"][1]) > 1e-6 and c["rotation"][0] == 0 and c["rotation"][2] == 0))

    print("creating Blockbench project ...")
    bb.call("new_project", {"format": "geckolib_model", "name": "oak_tree", "texture_width": 1024, "texture_height": 1024}, timeout=60)
    bb.call("add_groups", {"groups": [{"name": g, "origin": [0, 0, 0]} for g in GROUPS]}, timeout=60)
    bb.call("import_texture", {"path": fwd(TEXTURE_PATH), "name": TEX_NAME}, timeout=60)
    # split into chunks so every bridge request stays small
    CHUNK = 90
    for i in range(0, len(CUBES), CHUNK):
        bb.call("add_cubes", {"cubes": CUBES[i:i + CHUNK]}, timeout=180)
        print("  added cubes %d..%d" % (i, min(i + CHUNK, len(CUBES)) - 1))
    state = bb.call("execute_script", {"code": "return {cubes: Cube.all.length, groups: Group.all.map(g => [g.name, g.children.length]).sort((a,b)=>a[0].localeCompare(b[0])), tex: Texture.all.map(t => [t.name, t.width, t.height, t.uv_width, t.uv_height]), format: Format.name};"}, timeout=60)
    print("blockbench state:", json.dumps(state, ensure_ascii=False))

    bb.call("save_project", {"path": fwd(BBMODEL_PATH)}, timeout=180)
    print("saved", BBMODEL_PATH)
    # export_project only dumps the raw Blockbench project. The GeckoLib format
    # exports through the Bedrock Model codec (format_version 1.12.0), whose
    # action normally opens a save dialog. Stub Blockbench.export for the duration
    # of the trigger so the compiled geo JSON is captured and written here.
    geo_json = bb.call("execute_script", {"code": r"""
window.__oakOrigExport = window.__oakOrigExport || Blockbench.export;
let __oakCaptured = null;
Blockbench.export = function(opts) {
  if (typeof opts.content === 'string') __oakCaptured = opts.content;
  return Promise.resolve();
};
try {
  BarItems.export_geckolib_model.trigger();
} finally {
  Blockbench.export = window.__oakOrigExport;
}
return __oakCaptured;
"""}, timeout=180)
    if not isinstance(geo_json, str) or '"minecraft:geometry"' not in geo_json:
        raise SystemExit("GeckoLib export did not return bedrock geometry JSON: %r" % str(geo_json)[:200])
    with open(GEO_PATH, "w", encoding="utf-8", newline="\n") as f:
        f.write(geo_json)
    print("exported geo:", GEO_PATH, len(geo_json), "chars")

    if args.shots != "none":
        chosen = list(SHOTS) if args.shots == "all" else [s.strip() for s in args.shots.split(",") if s.strip()]
        prefix = "wood_" if args.stage == "wood" else ""
        out_files = []
        for s in chosen:
            pos, target = SHOTS[s]
            out = os.path.join(PROJECT_DIR, "%sview_%s.png" % (prefix, s))
            shot(s, out, pos, target)
            out_files.append(out)
        if args.sheet:
            from PIL import Image
            # quick 3-column contact sheet, no labels
            cols = 3
            rows = (len(out_files) + cols - 1) // cols
            tw, th = 720, 720
            sheet = Image.new("RGB", (cols * tw, rows * th), (196, 210, 220))
            # soft daylight backdrop so the RGBA viewport shots read clearly
            grad = Image.new("L", (1, th))
            for yy in range(th):
                grad.putpixel((0, yy), int(226 - 34 * yy / th))
            grad = grad.resize((tw, th))
            bg = Image.merge("RGB", (grad.point(lambda v: int(v * 0.86)), grad.point(lambda v: int(v * 0.93)), grad))
            for i, f in enumerate(out_files):
                im = Image.open(f).convert("RGBA").resize((tw, th), Image.LANCZOS)
                cell = bg.copy().convert("RGBA")
                cell.alpha_composite(im)
                sheet.paste(cell.convert("RGB"), ((i % cols) * tw, (i // cols) * th))
            sp = os.path.join(PROJECT_DIR, "%soak_tree_views.png" % prefix)
            sheet.save(sp)
            print("  sheet ->", sp)
            if args.stage == "full" and "hero" in chosen:
                # showcase: hero cutout over a warm daytime sky with a soft ground shadow
                hero = Image.open(out_files[chosen.index("hero")]).convert("RGBA")
                bbox = hero.getchannel("A").getbbox()
                hero = hero.crop(bbox)
                S = 1600
                scale = min(1520 / hero.width, 1240 / hero.height)
                hero = hero.resize((int(hero.width * scale), int(hero.height * scale)), Image.LANCZOS)
                bg = Image.new("RGB", (S, S))
                px = bg.load()
                for yy in range(S):
                    t = yy / (S - 1)
                    # cool sky blue at the top fading into warm haze at the horizon
                    r = int(168 + (242 - 168) * t)
                    g = int(205 + (232 - 205) * t)
                    b = int(226 + (212 - 226) * t)
                    for xx in range(S):
                        # gentle sun glow from the upper right
                        d = ((xx - 1260) ** 2 + (yy - 250) ** 2) ** 0.5
                        glow = max(0.0, 1 - d / 780) ** 2 * 26
                        px[xx, yy] = (min(255, int(r + glow)), min(255, int(g + glow * 0.85)), min(255, int(b + glow * 0.55)))
                canvas = bg.convert("RGBA")
                ground_y = S - 60
                x0 = (S - hero.width) // 2
                y0 = ground_y - hero.height
                # soft contact shadow under the buttress roots
                shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
                from PIL import ImageDraw, ImageFilter
                d = ImageDraw.Draw(shadow)
                d.ellipse((S // 2 - 380, ground_y - 26, S // 2 + 380, ground_y + 38), fill=(28, 30, 22, 92))
                d.ellipse((S // 2 - 190, ground_y - 20, S // 2 + 190, ground_y + 22), fill=(22, 24, 18, 95))
                canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(22)))
                canvas.alpha_composite(hero, (x0, y0))
                scp = os.path.join(PROJECT_DIR, "oak_tree_showcase.png")
                canvas.convert("RGB").save(scp)
                print("  showcase ->", scp)


if __name__ == "__main__":
    main()
