"""Blockstate / block-model resolution and baking to block-local quads (Minecraft 1.20.1 conventions)."""
from __future__ import annotations

import json
import math
from dataclasses import dataclass, field

import numpy as np

from .assets import Pack, TextureSet, make_liquid_texture

LIQUID_BLOCKS = {"water": "water", "flowing_water": "water", "bubble_column": "water", "lava": "lava", "flowing_lava": "lava"}

# Direction order is shared by meshing, AO and shadow logic.
DIRS = ("down", "up", "north", "south", "west", "east")
DIR_INDEX = {d: i for i, d in enumerate(DIRS)}
# World-space (x, y, z) unit vectors.
DIR_VEC = np.array(
    [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]], dtype=np.float64
)

# FaceInfo vertex order (0..3) as fractions of the element's from/to box.
FACE_INFO = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)],
    "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
    "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}
FACE_NORMAL = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
FACE_VEC = {d: np.array(FACE_NORMAL[d], dtype=np.float64) for d in DIRS}
# Planar UV axes per face direction: (du, dv) as 3-vectors and offsets (cs, ct):
#   s = p.du + cs ; t = p.dv + ct   (block-local p in 0..1)
DEFAULT_AXES = {
    "down": ((1, 0, 0), (0, 0, -1)),
    "up": ((1, 0, 0), (0, 0, 1)),
    "north": ((-1, 0, 0), (0, -1, 0)),
    "south": ((1, 0, 0), (0, -1, 0)),
    "west": ((0, 0, 1), (0, -1, 0)),
    "east": ((0, 0, -1), (0, -1, 0)),
}
PLANAR_DU = np.array([DEFAULT_AXES[d][0] for d in DIRS], dtype=np.float64)
PLANAR_DV = np.array([DEFAULT_AXES[d][1] for d in DIRS], dtype=np.float64)
PLANAR_CS = np.array([0, 0, 1, 0, 0, 1], dtype=np.float64)
PLANAR_CT = np.array([1, 0, 1, 1, 1, 1], dtype=np.float64)

DEFAULT_TEX = "minecraft:block/missingno"
# Biome-tinted blocks (tintindex >= 0 faces only), linear-ish albedo multipliers applied in sRGB space.
TINT_COLORS = {
    "minecraft:grass_block": (0.57, 0.74, 0.35),
    "minecraft:grass": (0.57, 0.74, 0.35),
    "minecraft:tall_grass": (0.57, 0.74, 0.35),
    "minecraft:fern": (0.52, 0.70, 0.32),
    "minecraft:large_fern": (0.52, 0.70, 0.32),
    "minecraft:oak_leaves": (0.42, 0.62, 0.26),
    "minecraft:spruce_leaves": (0.39, 0.56, 0.33),
    "minecraft:birch_leaves": (0.51, 0.64, 0.30),
    "minecraft:jungle_leaves": (0.45, 0.64, 0.24),
    "minecraft:acacia_leaves": (0.53, 0.62, 0.24),
    "minecraft:dark_oak_leaves": (0.36, 0.54, 0.22),
    "minecraft:mangrove_leaves": (0.48, 0.65, 0.26),
    "minecraft:vine": (0.42, 0.60, 0.24),
    "minecraft:water": (0.30, 0.46, 0.90),
    "minecraft:lily_pad": (0.36, 0.56, 0.20),
    "minecraft:sugar_cane": (0.60, 0.75, 0.42),
}


def split_loc(loc: str) -> tuple[str, str]:
    loc = loc.strip()
    if ":" in loc:
        ns, path = loc.split(":", 1)
    else:
        ns, path = "minecraft", loc
    return (ns or "minecraft"), path


def parse_state_key(key: str) -> tuple[str, dict[str, str]]:
    key = key.strip()
    if "[" in key:
        name, rest = key.split("[", 1)
        props_str = rest.rsplit("]", 1)[0] if "]" in rest else rest
        props: dict[str, str] = {}
        for item in props_str.split(","):
            item = item.strip()
            if not item or "=" not in item:
                continue
            k, v = item.split("=", 1)
            props[k.strip()] = v.strip()
        return name.strip(), props
    return key, {}


def _parse_prop_key(k: str) -> dict[str, str]:
    k = k.strip()
    if k in ("", "normal"):
        return {}
    props: dict[str, str] = {}
    for item in k.split(","):
        if "=" in item:
            a, b = item.split("=", 1)
            props[a.strip()] = b.strip()
    return props


def _norm_axis_face(n: np.ndarray) -> int:
    """Return the DIRS index for an axis-aligned normal, else -1."""
    a = int(np.argmax(np.abs(n)))
    if abs(abs(float(n[a])) - 1.0) > 1e-3:
        return -1
    comps = [0.0, 0.0, 0.0]
    comps[a] = 1.0 if n[a] > 0 else -1.0
    for i, v in enumerate(DIR_VEC):
        if np.allclose(v, comps):
            return i
    return -1


def rot_x(deg: float) -> np.ndarray:
    t = math.radians(deg)
    c, s = math.cos(t), math.sin(t)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y_mc(deg: float) -> np.ndarray:
    """Minecraft blockstate y rotation (positive: +X -> +Z at 90)."""
    t = math.radians(deg)
    c, s = math.cos(t), math.sin(t)
    return np.array([[c, 0, -s], [0, 1, 0], [s, 0, c]], dtype=np.float64)


def rot_z(deg: float) -> np.ndarray:
    t = math.radians(deg)
    c, s = math.cos(t), math.sin(t)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def _snap_angle(deg: float, step: float = 22.5) -> float:
    return round(deg / step) * step


def _element_rotation_matrix(axis: str, angle: float) -> np.ndarray:
    """Element rotation handedness as in vanilla FaceBakery.applyElementRotation (Y is standard RH)."""
    angle = _snap_angle(angle, 0.5) if abs(angle / 22.5 - round(angle / 22.5)) < 1e-3 else angle
    if axis == "x":
        return rot_x(angle)
    if axis == "z":
        return rot_z(angle)
    # standard right-handed Y = rot_y_mc(-angle)
    return rot_y_mc(-angle)


@dataclass
class QuadTemplate:
    pos: np.ndarray  # (4,3) float32 block-local 0..1 (after element rotation)
    uv: np.ndarray  # (4,2) float32 normalized (1 = whole texture frame)
    normal: np.ndarray  # (3,) float32
    tex: int
    pass_id: int
    tintindex: int
    face: int  # DIRS index or -1 (non axis-aligned)
    planar: tuple[float, float, float, float, float, float, float, float] | None  # smin,smax,tmin,tmax,umin,umax,vmin,vmax


@dataclass
class Quad:
    pos: np.ndarray  # (4,3) float32, block-local 0..1 after blockstate rotation
    uv: np.ndarray  # (4,2) float32
    normal: np.ndarray  # (3,) float32
    tex: int
    pass_id: int
    face: int  # DIRS index or -1
    tint: tuple[float, float, float] = (1.0, 1.0, 1.0)


@dataclass
class BakedState:
    key: str
    quads: list[Quad] = field(default_factory=list)
    full_cube: bool = False
    full_opaque: bool = False
    empty: bool = False


class GeometryBuilder:
    def __init__(self, pack: Pack, textures: TextureSet, warnings: list[str]):
        self.pack = pack
        self.tex = textures
        self.warnings = warnings
        self._warned: set[str] = set()
        self._json_cache: dict[tuple[str, str], dict | None] = {}
        self._model_cache: dict[tuple[str, str], list[QuadTemplate] | None] = {}
        self._state_cache: dict[str, BakedState] = {}
        self.stats = {"blockstates_loaded": 0, "blockstates_missing": 0, "models_loaded": 0, "models_missing": 0}

    def warn(self, msg: str) -> None:
        if msg not in self._warned:
            self._warned.add(msg)
            self.warnings.append(msg)

    def _load_json(self, ns: str, rel: str) -> dict | None:
        key = (ns, rel)
        if key in self._json_cache:
            return self._json_cache[key]
        data = self.pack.read_asset(ns, rel)
        obj = None
        if data is not None:
            try:
                obj = json.loads(data.decode("utf-8-sig"))
            except Exception as exc:
                self.warn(f"invalid JSON {ns}:{rel}: {exc}")
        self._json_cache[key] = obj
        return obj

    # ------------------------------------------------------------------ model templates
    def _resolve_tex_var(self, tref, textures: dict) -> str | None:
        seen: set[str] = set()
        while isinstance(tref, str) and tref.startswith("#"):
            key = tref[1:]
            if key in seen:
                return None
            seen.add(key)
            if key not in textures:
                return None
            tref = textures[key]
        if isinstance(tref, str) and tref.strip():
            return tref.strip()
        return None

    def _bake_model(self, loc: str) -> list[QuadTemplate] | None:
        key = split_loc(loc)
        if key in self._model_cache:
            return self._model_cache[key]
        cache_key = key
        ns, path = key
        chain: list[dict] = []
        seen: set[tuple[str, str]] = set()
        cur: tuple[str, str] | None = (ns, path)
        builtin_parent: str | None = None
        while cur is not None:
            if cur in seen:
                self.warn(f"model parent cycle at {cur[0]}:{cur[1]}")
                break
            seen.add(cur)
            j = self._load_json(cur[0], f"models/{cur[1]}.json")
            if j is None:
                self.warn(f"unresolved model: {cur[0]}:{cur[1]}")
                break
            chain.append(j)
            parent = j.get("parent")
            if not parent:
                cur = None
            else:
                pns, ppath = split_loc(parent)
                if ppath.startswith("builtin/"):
                    builtin_parent = parent
                    cur = None
                else:
                    cur = (pns, ppath)
        if not chain:
            self._model_cache[cache_key] = None
            self.stats["models_missing"] += 1
            return None
        self.stats["models_loaded"] += 1
        roots = chain if builtin_parent is None else chain  # chain excludes the builtin pseudo-model
        # textures: root -> child
        textures: dict = {}
        for j in reversed(roots):
            t = j.get("textures")
            if isinstance(t, dict):
                textures.update(t)
        elements = None
        for j in chain:
            if "elements" in j and j["elements"] is not None:
                elements = j["elements"]
                break
        quads: list[QuadTemplate] = []
        if elements:
            for el in elements:
                try:
                    self._bake_element(el, textures, quads)
                except Exception as exc:
                    self.warn(f"bad element in model {loc}: {exc}")
        result = quads
        self._model_cache[cache_key] = result
        return result

    def _bake_element(self, el: dict, textures: dict, out: list[QuadTemplate]) -> None:
        frm = np.array(el.get("from", [0, 0, 0]), dtype=np.float64)
        tov = np.array(el.get("to", [16, 16, 16]), dtype=np.float64)
        faces = el.get("faces") or {}
        if not isinstance(faces, dict):
            return
        er = el.get("rotation")
        R = None
        origin = None
        rescale = False
        axis = "y"
        angle = 0.0
        if isinstance(er, dict) and float(er.get("angle", 0.0)) != 0.0:
            axis = str(er.get("axis", "y")).lower()
            angle = float(er.get("angle", 0.0))
            origin = np.array(er.get("origin", [8.0, 8.0, 8.0]), dtype=np.float64)
            R = _element_rotation_matrix(axis, angle)
            rescale = bool(er.get("rescale", False))
        for fname, fdata in faces.items():
            if fname not in FACE_INFO or not isinstance(fdata, dict):
                continue
            tref = fdata.get("texture", "")
            resolved = self._resolve_tex_var(tref, textures)
            if resolved:
                tex_idx = self.tex.get(resolved)
            else:
                self.warn(f"unresolved texture variable {tref!r} in model element (substituting {DEFAULT_TEX})")
                tex_idx = self.tex.get(DEFAULT_TEX)
            texture = self.tex.textures[tex_idx]
            pass_id = texture.pass_id
            face_idx = DIR_INDEX[fname]
            idx = np.array(FACE_INFO[fname], dtype=np.float64)
            p16 = frm[None, :] + (tov - frm)[None, :] * idx  # (4,3) in 0..16
            n = FACE_VEC[fname].copy()
            if R is not None:
                rel = p16 - origin
                if rescale:
                    f = 1.0 / math.cos(math.radians(angle))
                    if axis == "x":
                        rel[:, 1] *= f
                        rel[:, 2] *= f
                    elif axis == "z":
                        rel[:, 0] *= f
                        rel[:, 1] *= f
                    else:
                        rel[:, 0] *= f
                        rel[:, 2] *= f
                p16 = rel @ R.T + origin
                n = n @ R.T
            pos = (p16 / 16.0).astype(np.float32)
            # UV
            uvdata = fdata.get("uv")
            if uvdata is None:
                # Planar extents of the element on its own face (0..16 units), before element rotation.
                orig16 = frm[None, :] + (tov - frm)[None, :] * idx
                s_all = orig16 @ np.array(DEFAULT_AXES[fname][0], dtype=np.float64) + (16.0 if PLANAR_CS[face_idx] else 0.0)
                t_all = orig16 @ np.array(DEFAULT_AXES[fname][1], dtype=np.float64) + (16.0 if PLANAR_CT[face_idx] else 0.0)
                smin, smax = float(s_all.min()), float(s_all.max())
                tmin, tmax = float(t_all.min()), float(t_all.max())
                uv4 = np.array([smin, tmin, smax, tmax], dtype=np.float64)
                # FaceInfo vertex order maps to rect corners: 0:(u1,v1) 1:(u1,v2) 2:(u2,v2) 3:(u2,v1)
                uv = np.empty((4, 2), dtype=np.float64)
                for i in range(4):
                    uv[i, 0] = uv4[0] if i in (0, 1) else uv4[2]
                    uv[i, 1] = uv4[1] if i in (0, 3) else uv4[3]
                uv = uv / 16.0
            else:
                uv4 = np.array([float(x) for x in uvdata], dtype=np.float64)
                rot = int(round(float(fdata.get("rotation", 0)))) % 360
                shift = (rot // 90) % 4
                uv = np.empty((4, 2), dtype=np.float64)
                for i in range(4):
                    si = (i + shift) % 4
                    uv[i, 0] = uv4[0] if si in (0, 1) else uv4[2]
                    uv[i, 1] = uv4[1] if si in (0, 3) else uv4[3]
                uv = uv / 16.0
            # normalize uv values (no clamp: explicit uv may exceed 16 in odd models; keep as is)
            n_len = float(np.linalg.norm(n))
            if n_len < 1e-9:
                continue
            n = n / n_len
            face1 = _norm_axis_face(n)
            planar = None
            if face1 >= 0:
                du = PLANAR_DU[face1]
                dv = PLANAR_DV[face1]
                s = pos @ du + PLANAR_CS[face1]
                t = pos @ dv + PLANAR_CT[face1]
                planar = (float(s.min()), float(s.max()), float(t.min()), float(t.max()),
                          float(uv[:, 0].min()), float(uv[:, 0].max()), float(uv[:, 1].min()), float(uv[:, 1].max()))
            tintindex = int(fdata.get("tintindex", -1)) if fdata.get("tintindex") is not None else -1
            out.append(QuadTemplate(pos=pos, uv=uv.astype(np.float32), normal=n.astype(np.float32), tex=tex_idx,
                                    pass_id=pass_id, tintindex=tintindex, face=face1, planar=planar))

    # ------------------------------------------------------------------ blockstates
    @staticmethod
    def _select_variants(bs: dict, props: dict[str, str]):
        variants = bs.get("variants")
        if isinstance(variants, dict) and variants:
            parsed = [(_parse_prop_key(k), v) for k, v in variants.items()]
            # exact match first
            for kd, v in parsed:
                if kd == props:
                    return v
            # subset match (variant key specifies a subset of the state's properties); most specific wins
            best = None
            best_score = -1
            for kd, v in parsed:
                if kd and all(props.get(k) == val for k, val in kd.items()):
                    if len(kd) > best_score:
                        best_score = len(kd)
                        best = v
            if best is not None:
                return best
            # default / normal fallback
            for kd, v in parsed:
                if not kd:
                    return v
            return None
        return "MULTIPART"

    @staticmethod
    def _infer_defaults(bs: dict) -> dict[str, str]:
        """Default property values for states whose key omits optional properties.

        Minecraft fills omitted properties from the block's default state. The blueprint keys
        are often written without default-valued properties (e.g. ``minecraft:grass_block``
        instead of ``[snowy=false]``), so derive a sensible default per property from the
        blockstate JSON itself.
        """
        vals: dict[str, list[str]] = {}

        def add(k: str, v) -> None:
            if isinstance(v, bool):
                items = ["true" if v else "false"]
            elif isinstance(v, (list, tuple)):
                items = [("true" if x is True else "false" if x is False else str(x)) for x in v]
            else:
                items = [s.strip() for s in str(v).split("|")]
            for item in items:
                lst = vals.setdefault(k, [])
                if item not in lst:
                    lst.append(item)

        variants = bs.get("variants")
        if isinstance(variants, dict):
            for k in variants.keys():
                for pk, pv in _parse_prop_key(k).items():
                    add(pk, pv)
        parts = bs.get("multipart")
        if isinstance(parts, list):
            def scan(c) -> None:
                if isinstance(c, dict):
                    for k, v in c.items():
                        if k == "OR" and isinstance(v, list):
                            for alt in v:
                                scan(alt)
                        else:
                            add(k, v)
            for p in parts:
                if isinstance(p, dict):
                    scan(p.get("when"))
        preferred = {
            "facing": ("north", "south", "west", "east", "up", "down"),
            "axis": ("y", "x", "z"),
            "half": ("lower", "upper"),
            "type": ("bottom", "top", "double"),
            "shape": ("straight", "north_south", "east_west", "inner_left", "inner_right", "outer_left", "outer_right"),
            "part": ("foot", "head"),
        }
        defaults: dict[str, str] = {}
        for k, options in vals.items():
            chosen = None
            if "false" in options:
                chosen = "false"
            elif k in preferred:
                for p in preferred[k]:
                    if p in options:
                        chosen = p
                        break
            elif "true" in options and len(options) == 1:
                chosen = "true"
            defaults[k] = chosen if chosen is not None else options[0]
        return defaults

    @staticmethod
    def _match_condition(cond, props: dict[str, str]) -> bool:
        if cond is None:
            return True
        if isinstance(cond, list):
            return any(GeometryBuilder._match_condition(c, props) for c in cond)
        if isinstance(cond, str):
            return True
        if not isinstance(cond, dict):
            return False
        for k, v in cond.items():
            if k == "OR":
                alts = v if isinstance(v, list) else [v]
                if not any(GeometryBuilder._match_condition(a, props) for a in alts):
                    return False
                continue
            if isinstance(v, bool):
                allowed = ["true" if v else "false"]
            elif isinstance(v, (list, tuple)):
                allowed = [("true" if x is True else "false" if x is False else str(x)) for x in v]
            else:
                allowed = [s.strip() for s in str(v).split("|")]
            if props.get(k) not in allowed:
                return False
        return True

    @staticmethod
    def _variant_entries(v) -> list[dict]:
        if isinstance(v, list):
            # A list in a blockstate variant is a weighted random-variant set (same state,
            # different rotations/mirrors); the renderer draws exactly one of them.
            for e in v:
                if isinstance(e, dict):
                    return [e]
            return []
        if isinstance(v, dict):
            return [v]
        return []

    def bake_state(self, key: str) -> BakedState:
        if key in self._state_cache:
            return self._state_cache[key]
        state = self._bake_state_impl(key)
        self._state_cache[key] = state
        return state

    def _bake_state_impl(self, key: str) -> BakedState:
        name, props = parse_state_key(key)
        if not name or name == "minecraft:air" or name == "air" or "[" in name:
            return BakedState(key=key, empty=True)
        ns, bid = split_loc(name)
        bs = self._load_json(ns, f"blockstates/{bid}.json")
        if bs is None:
            self.stats["blockstates_missing"] += 1
            self.warn(f"unresolved blockstate: {key} (blockstate JSON missing → skipped)")
            return BakedState(key=key, empty=True)
        self.stats["blockstates_loaded"] += 1
        defaults = self._infer_defaults(bs)
        if defaults:
            merged = dict(defaults)
            merged.update(props)
            props = merged
        entries: list[dict] = []
        sel = self._select_variants(bs, props)
        if sel == "MULTIPART":
            for part in bs.get("multipart") or []:
                if not isinstance(part, dict):
                    continue
                if self._match_condition(part.get("when"), props):
                    entries.extend(self._variant_entries(part.get("apply")))
            if not entries and not (bs.get("multipart") or []):
                self.warn(f"blockstate {key}: multipart blockstate is empty")
        elif sel is None:
            self.warn(f"no variant match for {key} (→ skipped)")
            return BakedState(key=key, empty=True)
        else:
            entries = self._variant_entries(sel)
            if isinstance(sel, dict) and not entries:
                # {"model": ...} handled; empty dict -> nothing
                entries = []
        bid_full = name.lower()
        tint = TINT_COLORS.get(bid_full, (1.0, 1.0, 1.0))
        quads: list[Quad] = []
        for entry in entries:
            model_loc = entry.get("model")
            if not model_loc:
                continue
            tpl = self._bake_model(model_loc)
            if not tpl:
                continue
            x = float(entry.get("x", 0) or 0)
            y = float(entry.get("y", 0) or 0)
            uvlock = bool(entry.get("uvlock", False))
            quads.extend(self._transform_quads(tpl, x, y, uvlock, tint))
        if not quads and ns == "minecraft" and bid in LIQUID_BLOCKS:
            # Vanilla fluids have particle-only models; draw a procedural liquid surface instead.
            quads = self._liquid_quads(LIQUID_BLOCKS[bid], props)
        if not quads:
            return BakedState(key=key, quads=[], empty=True)
        full_cube = _is_full_cube(quads)
        full_opaque = full_cube and all(q.pass_id == 0 for q in quads)
        return BakedState(key=key, quads=quads, full_cube=full_cube, full_opaque=full_opaque, empty=False)

    def _liquid_quads(self, kind: str, props: dict[str, str]) -> list[Quad]:
        """Single top-surface quad for water/lava (height follows the vanilla fluid level)."""
        try:
            level = int(props.get("level", "0"))
        except ValueError:
            level = 0
        if level >= 8:
            height = 8.0 / 9.0
        else:
            height = (8 - max(0, level)) / 9.0
        height = float(min(0.95, max(0.12, height)))
        tex = self.tex.synthetic(f"<procedural:{kind}_still>", make_liquid_texture(kind),
                                      "translucent" if kind == "water" else "opaque")
        pos = np.array([[0.0, height, 0.0], [0.0, height, 1.0], [1.0, height, 1.0], [1.0, height, 0.0]], dtype=np.float32)
        uv = np.array([[0.0, 0.0], [0.0, 1.0], [1.0, 1.0], [1.0, 0.0]], dtype=np.float32)
        normal = np.array([0.0, 1.0, 0.0], dtype=np.float32)
        tint = (0.36, 0.54, 0.90) if kind == "water" else (1.0, 1.0, 1.0)
        return [Quad(pos=pos, uv=uv, normal=normal, tex=tex, pass_id=1 if kind == "water" else 0, face=1, tint=tint)]

    @staticmethod
    def _transform_quads(tpl: list[QuadTemplate], x: float, y: float, uvlock: bool, tint) -> list[Quad]:
        if x == 0 and y == 0:
            R = np.eye(3)
        else:
            R = rot_y_mc(y) @ rot_x(x)
        out: list[Quad] = []
        for q in tpl:
            p = (q.pos.astype(np.float64) - 0.5) @ R.T + 0.5
            n = q.normal.astype(np.float64) @ R.T
            nl = float(np.linalg.norm(n))
            if nl < 1e-9:
                continue
            n = n / nl
            face1 = _norm_axis_face(n)
            uv = q.uv.astype(np.float64).copy()
            if uvlock and q.planar is not None and q.face >= 0 and face1 >= 0 and (x != 0 or y != 0):
                du0 = np.array(DEFAULT_AXES[DIRS[q.face]][0], dtype=np.float64)
                dv0 = np.array(DEFAULT_AXES[DIRS[q.face]][1], dtype=np.float64)
                du1 = PLANAR_DU[face1]
                dv1 = PLANAR_DV[face1]
                TU = R @ du0
                TV = R @ dv0
                m00 = float(du1 @ TU)
                m01 = float(du1 @ TV)
                m10 = float(dv1 @ TU)
                m11 = float(dv1 @ TV)
                s1 = p @ du1 + PLANAR_CS[face1]
                t1 = p @ dv1 + PLANAR_CT[face1]
                ds = s1 - 0.5
                dt = t1 - 0.5
                s0 = m00 * ds + m10 * dt + 0.5
                t0 = m01 * ds + m11 * dt + 0.5
                smin, smax, tmin, tmax, umin, umax, vmin, vmax = q.planar
                den_s = smax - smin
                den_t = tmax - tmin
                a = (s0 - smin) / den_s if abs(den_s) > 1e-9 else np.zeros_like(s0)
                b = (t0 - tmin) / den_t if abs(den_t) > 1e-9 else np.zeros_like(t0)
                uv[:, 0] = umin + (umax - umin) * a
                uv[:, 1] = vmin + (vmax - vmin) * b
            t = tint if (q.tintindex >= 0 and tint != (1.0, 1.0, 1.0)) else (1.0, 1.0, 1.0)
            out.append(Quad(pos=p.astype(np.float32), uv=uv.astype(np.float32), normal=n.astype(np.float32),
                            tex=q.tex, pass_id=q.pass_id, face=face1, tint=t))
        return out


def _is_full_cube(quads: list[Quad]) -> bool:
    if len(quads) != 6:
        return False
    faces = [q.face for q in quads]
    if sorted(faces) != [0, 1, 2, 3, 4, 5]:
        return False
    for q in quads:
        if q.pass_id != 0 or q.face < 0:
            return False
        nv = DIR_VEC[q.face]
        a = int(np.argmax(np.abs(nv)))
        p = q.pos.astype(np.float64)
        target = 1.0 if nv[a] > 0 else 0.0
        if not np.allclose(p[:, a], target, atol=1e-4):
            return False
        others = [k for k in range(3) if k != a]
        if not (np.allclose(p[:, others].min(axis=0), 0.0, atol=1e-4) and np.allclose(p[:, others].max(axis=0), 1.0, atol=1e-4)):
            return False
        # all four corners of the face must be present
        corners = {(round(float(v[others[0]]), 3), round(float(v[others[1]]), 3)) for v in p}
        if corners != {(0.0, 0.0), (0.0, 1.0), (1.0, 0.0), (1.0, 1.0)}:
            return False
    return True
