"""XIABP1 crop and chunked state comparison. Coordinates are inclusive."""
import struct
import numpy as np
from build import require


def bounds(bp):
    return (bp.min_x, bp.min_y, bp.min_z, bp.size_x, bp.size_y, bp.size_z)


def compare(old, new, boxes, collect=None):
    require(bounds(old) == bounds(new), "blueprint size or origin changed")
    ids = {k:i for i,k in enumerate(new.palette)}
    lookup = np.array([ids.get(k,-1) for k in old.palette], dtype=np.int32)
    changed = 0
    for i, slab in enumerate(new.grid):
        z, y = np.where(lookup[old.grid[i]] != slab)
        if not len(y):
            continue
        x = i + new.min_x
        changed += len(y)
        if collect is not None:
            collect(x, y + new.min_y, z + new.min_z)
        allowed = np.zeros(len(y), dtype=bool)
        for x1,y1,z1,x2,y2,z2 in boxes:
            if x1 <= x <= x2:
                allowed |= ((y + new.min_y >= y1) & (y + new.min_y <= y2) &
                            (z + new.min_z >= z1) & (z + new.min_z <= z2))
        if not allowed.all():
            j = np.flatnonzero(~allowed)[0]
            a,b = z[j],y[j]
            raise ValueError(f"outside stage at ({x},{b+new.min_y},{a+new.min_z}): "
                             f"{old.palette[old.grid[i,a,b]]} -> {new.palette[slab[a,b]]}")
    return changed


def crop(bp, area, path):
    x,z,x1,z1 = area
    require(bp.min_x <= x <= x1 < bp.min_x+bp.size_x and
            bp.min_z <= z <= z1 < bp.min_z+bp.size_z, "invalid camera crop")
    view = bp.grid[x-bp.min_x:x1-bp.min_x+1,z-bp.min_z:z1-bp.min_z+1,:]
    with path.open("wb") as f:
        f.write(b"XIABP1\0\0"+struct.pack("<7i",x,bp.min_y,z,view.shape[0],bp.size_y,view.shape[1],len(bp.palette)))
        for key in bp.palette:
            data = key.encode()
            f.write(struct.pack("<i",len(data))+data)
        view.astype("<u2",copy=False).tofile(f)
