"""Reader for the Xia capital blueprint binary dump (the single source of truth for the format)."""
from __future__ import annotations

import struct
from dataclasses import dataclass

import numpy as np

MAGIC = b"XIABP1\x00\x00"
MAGIC_PREFIX = b"XIABP1"


class BlueprintError(RuntimeError):
    pass


@dataclass
class Blueprint:
    min_x: int
    min_y: int
    min_z: int
    size_x: int
    size_y: int
    size_z: int
    palette: list[str]
    grid: np.ndarray  # uint16, shape (size_x, size_z, size_y), index = (x*size_z + z)*size_y + y

    @property
    def block_count(self) -> int:
        return int(self.grid.size)

    def air_mask(self) -> np.ndarray:
        """Per palette id: True when the state is air / untouched."""
        mask = np.zeros(len(self.palette), dtype=bool)
        for i, s in enumerate(self.palette):
            if i == 0:
                mask[i] = True
                continue
            name = s.split("[", 1)[0].strip()
            if name in ("", "air", "minecraft:air"):
                mask[i] = True
        return mask


def load_blueprint(path: str) -> Blueprint:
    with open(path, "rb") as f:
        data = f.read()
    if len(data) < 8 or data[:6] != MAGIC_PREFIX:
        raise BlueprintError(f"{path}: bad magic {data[:8]!r}, expected {MAGIC!r} (or XIABP1 padded)")
    off = 8
    if len(data) < off + 28:
        raise BlueprintError(f"{path}: truncated header")
    min_x, min_y, min_z, size_x, size_y, size_z, palette_count = struct.unpack_from("<7i", data, off)
    off += 28
    if min(size_x, size_y, size_z) <= 0 or palette_count <= 0 or palette_count > 65535:
        raise BlueprintError(
            f"{path}: implausible header min=({min_x},{min_y},{min_z}) size=({size_x},{size_y},{size_z}) palette={palette_count}"
        )
    palette: list[str] = []
    for i in range(palette_count):
        if off + 4 > len(data):
            raise BlueprintError(f"{path}: truncated palette length at entry {i}")
        (n,) = struct.unpack_from("<i", data, off)
        off += 4
        if n < 0 or off + n > len(data):
            raise BlueprintError(f"{path}: bad palette string length {n} at entry {i}")
        palette.append(data[off:off + n].decode("utf-8"))
        off += n
    count = size_x * size_y * size_z
    need = count * 2
    if len(data) - off < need:
        raise BlueprintError(f"{path}: truncated voxel payload, have {len(data) - off} need {need} bytes")
    raw = np.frombuffer(data, dtype="<i2", count=count, offset=off)
    ids = raw.astype(np.int32)
    max_id = int(ids.max()) if ids.size else 0
    if ids.min() < 0 or max_id >= palette_count:
        raise BlueprintError(f"{path}: voxel id out of range 0..{palette_count - 1} (min={int(ids.min())}, max={max_id})")
    grid = ids.astype(np.uint16).reshape(size_x, size_z, size_y)
    return Blueprint(min_x, min_y, min_z, size_x, size_y, size_z, palette, grid)
