"""Asset packs: mod resources + vanilla client jars; texture decoding with pass classification."""
from __future__ import annotations

import io
import os
import zipfile
from dataclasses import dataclass, field

import numpy as np
from PIL import Image


class Pack:
    """Read-only view over the mod assets directory and the vanilla client jars."""

    def __init__(self, mod_assets_dir: str | None, vanilla_jars: list[str]):
        self.mod_assets_dir = mod_assets_dir
        self.jars = [zipfile.ZipFile(j) for j in vanilla_jars if os.path.isfile(j)]
        self._cache: dict[tuple[str, str], bytes | None] = {}

    def read_asset(self, ns: str, rel: str) -> bytes | None:
        """rel is relative to assets/<ns>/, e.g. 'blockstates/oak_stairs.json'."""
        key = (ns, rel)
        if key in self._cache:
            return self._cache[key]
        data: bytes | None = None
        p = os.path.join(self.mod_assets_dir, ns, *rel.split("/")) if self.mod_assets_dir else None
        if p and os.path.isfile(p):
            with open(p, "rb") as f:
                data = f.read()
        if data is None:
            name = f"assets/{ns}/{rel}"
            for z in self.jars:
                try:
                    data = z.read(name)
                    break
                except KeyError:
                    continue
        self._cache[key] = data
        return data


@dataclass
class Texture:
    name: str
    arr: np.ndarray  # (H, W, 4) uint8, straight (non-premultiplied) alpha
    width: int
    height: int
    kind: str  # "opaque" | "cutout" | "translucent"
    pass_id: int  # 0 = alpha-tested opaque/cutout, 1 = blended translucent


def _classify_alpha(a: np.ndarray) -> str:
    if a.size == 0:
        return "opaque"
    if a.min() >= 250:
        return "opaque"
    nz = a[a > 0]
    if nz.size == 0:
        return "cutout"
    semi = float(((nz > 8) & (nz < 235)).mean())
    return "translucent" if semi > 0.5 else "cutout"


def make_liquid_texture(kind: str) -> np.ndarray:
    """Procedural still-liquid tile (water: translucent blue; lava: opaque glow)."""
    n = 16
    rng = np.random.default_rng(23 if kind == "water" else 29)
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float64) / n * 2.0 * np.pi
    wave = (np.sin(xx * 2 + np.sin(yy * 2 + 0.7) * 1.3) + np.sin(yy * 3 - xx * 1.0 + 0.4) * 0.6
            + np.sin((xx + yy) * 4 + 1.1) * 0.35)
    wave = (wave - wave.min()) / (wave.max() - wave.min() + 1e-9)
    grain = rng.normal(0.0, 1.0, (n, n))
    arr = np.empty((n, n, 4), dtype=np.uint8)
    if kind == "water":
        base = np.array([150.0, 190.0, 228.0])
        hi = np.array([196.0, 224.0, 244.0])
        m = np.clip(wave, 0.0, 1.0)[..., None]
        rgb = base[None, None, :] * (1 - m * 0.55) + hi[None, None, :] * (m * 0.55) + grain[..., None] * 4.0
        arr[..., :3] = np.clip(rgb, 0, 255)
        arr[..., 3] = np.clip(178.0 + (wave - 0.5) * 40.0 + grain * 5.0, 110, 225).astype(np.uint8)
    else:
        m = np.clip(wave * 0.6 + 0.35 + grain * 0.06, 0.0, 1.0)
        hot = np.array([255.0, 176.0, 48.0])
        cool = np.array([176.0, 52.0, 16.0])
        rgb = cool[None, None, :] * (1 - m[..., None]) + hot[None, None, :] * m[..., None]
        arr[..., :3] = np.clip(rgb, 0, 255)
        arr[..., 3] = 255
    return arr


class TextureSet:
    """Resolves texture locations to decoded RGBA arrays and indices."""

    def __init__(self, pack: Pack, warnings: list[str]):
        self.pack = pack
        self.warnings = warnings
        self.textures: list[Texture] = []
        self._index: dict[str, int] = {}
        self._missing_warned: set[str] = set()
        self._fallback_idx: int | None = None

    @staticmethod
    def split_loc(loc: str) -> tuple[str, str]:
        loc = loc.strip()
        if ":" in loc:
            ns, path = loc.split(":", 1)
        else:
            ns, path = "minecraft", loc
        return ns or "minecraft", path

    def _fallback(self) -> int:
        if self._fallback_idx is None:
            arr = np.zeros((16, 16, 4), dtype=np.uint8)
            yy, xx = np.mgrid[0:16, 0:16]
            chk = ((xx // 4 + yy // 4) % 2).astype(bool)
            arr[..., 0] = np.where(chk, 255, 0)
            arr[..., 1] = 0
            arr[..., 2] = np.where(chk, 255, 0)
            arr[..., 3] = 255
            idx = len(self.textures)
            self.textures.append(Texture("<missing>", arr, 16, 16, "opaque", 0))
            self._fallback_idx = idx
        return self._fallback_idx

    def get_missing(self, tref: str) -> int:
        if tref not in self._missing_warned:
            self._missing_warned.add(tref)
            self.warnings.append(f"unresolved texture reference: {tref!r} (using magenta/black checker)")
        return self._fallback()

    def synthetic(self, name: str, arr: np.ndarray, kind: str) -> int:
        """Register a procedural texture (e.g. still water) not present as a PNG."""
        if name in self._index:
            return self._index[name]
        idx = len(self.textures)
        self.textures.append(Texture(name=name, arr=arr, width=arr.shape[1], height=arr.shape[0], kind=kind,
                                     pass_id=1 if kind == "translucent" else 0))
        self._index[name] = idx
        return idx

    def get(self, loc: str) -> int:
        """loc like 'minecraft:block/oak_planks' (optionally ending in .png)."""
        norm = loc.strip()
        while norm.startswith("#"):
            norm = norm[1:]
        if norm in self._index:
            return self._index[norm]
        ns, path = self.split_loc(norm)
        if path.endswith(".png"):
            path = path[:-4]
        rel_png = "textures/" + path + ".png"
        data = self.pack.read_asset(ns, rel_png)
        if data is None:
            if loc not in self._missing_warned:
                self._missing_warned.add(loc)
                self.warnings.append(f"missing texture file: {ns}:{path} (using magenta/black checker)")
            idx = self._fallback()
            self._index[norm] = idx
            return idx
        try:
            im = Image.open(io.BytesIO(data))
            im.load()
            w, h = im.size
            # Animated strip textures (16x512 etc. with .mcmeta): use the first square frame.
            if h > w and h % w == 0 and self.pack.read_asset(ns, rel_png + ".mcmeta") is not None:
                im = im.crop((0, 0, w, w))
            im = im.convert("RGBA")
            arr = np.asarray(im, dtype=np.uint8).copy()
        except Exception as exc:  # corrupt texture: fallback, keep going
            if loc not in self._missing_warned:
                self._missing_warned.add(loc)
                self.warnings.append(f"undecodable texture {ns}:{path}: {exc}")
            idx = self._fallback()
            self._index[norm] = idx
            return idx
        kind = _classify_alpha(arr[..., 3])
        idx = len(self.textures)
        self.textures.append(
            Texture(name=f"{ns}:{path}", arr=arr, width=arr.shape[1], height=arr.shape[0], kind=kind,
                    pass_id=1 if kind == "translucent" else 0)
        )
        self._index[norm] = idx
        return idx
