"""Mesh building: blueprint grid -> per-(pass, texture, tint) interleaved vertex arrays.

Vertex layout: 9 float32 = pos(3) uv(2) normal(3) ao(1); 4 vertices per quad, two triangles via index buffer.
"""
from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

from .blueprint import Blueprint
from .geometry import DIR_VEC, DIRS, FACE_INFO, BakedState, GeometryBuilder

AO_LUT = np.array([0.42, 0.62, 0.82, 1.0], dtype=np.float32)


@dataclass
class MeshGroup:
    pass_id: int
    tex: int
    tint: tuple[float, float, float]
    vertex_count: int
    quad_count: int
    data: np.ndarray  # (vertex_count, 9) float32


@dataclass
class MeshResult:
    groups: list[MeshGroup] = field(default_factory=list)
    total_quads: int = 0
    placed_blocks: int = 0
    drawn_blocks: int = 0
    empty_states: list[tuple[str, int]] = field(default_factory=list)
    state_counts: dict[int, int] = field(default_factory=dict)


def _build_ao_table():
    """Per face dir d and vertex i: three (dx, dz, dy) grid offsets for side1, side2, corner occluders."""
    table = []
    for d in range(6):
        n = DIR_VEC[d]  # world (x, y, z)
        tang = [a for a in range(3) if n[a] == 0]
        per_vertex = []
        for i in range(4):
            o = FACE_INFO[DIRS[d]][i]  # (ox, oy, oz) world fractions
            steps = [1 if o[a] == 1 else -1 for a in tang]
            base = [int(n[0]), int(n[1]), int(n[2])]

            def off(k1: int, k2: int):
                v = base[:]
                v[tang[0]] += k1 * steps[0]
                v[tang[1]] += k2 * steps[1]
                return (v[0], v[2], v[1])  # grid (dx, dz, dy)

            per_vertex.append((off(1, 0), off(0, 1), off(1, 1)))
        table.append(per_vertex)
    return table


AO_TABLE = _build_ao_table()


def mesh_blueprint(bp: Blueprint, builder: GeometryBuilder, log=print) -> MeshResult:
    grid = bp.grid
    sx, sz, sy = grid.shape
    flat = grid.reshape(-1)
    palette_count = len(bp.palette)
    counts = np.bincount(flat, minlength=palette_count)
    air = bp.air_mask()
    air_eff = air.copy()
    # Treat any palette id the reader did not flag as air but which is out of range defensively as air.
    states: list[BakedState | None] = [None] * palette_count
    full_lut = np.zeros(palette_count, dtype=bool)
    empty_states: list[tuple[str, int]] = []
    for pid in range(1, palette_count):
        if counts[pid] == 0:
            continue
        key = bp.palette[pid]
        if air_eff[pid]:
            continue
        st = builder.bake_state(key)
        states[pid] = st
        if st.empty:
            empty_states.append((key, int(counts[pid])))
        elif st.full_opaque:
            full_lut[pid] = True

    # Padded grid of solid (full opaque cube) cells for neighbor culling + AO sampling.
    pad = np.zeros((sx + 4, sz + 4, sy + 4), dtype=bool)
    pad[2:-2, 2:-2, 2:-2] = full_lut[grid]

    nz = np.flatnonzero(~air_eff[flat])
    vals = flat[nz]
    placed = int(nz.size)
    if placed == 0:
        return MeshResult()
    order = np.argsort(vals, kind="stable")
    sv = vals[order]
    uniq, starts = np.unique(sv, return_index=True)
    ends = np.r_[starts[1:], len(sv)]

    parts: dict[tuple, list[np.ndarray]] = {}
    total_quads = 0
    drawn_blocks = 0
    min_x, min_y, min_z = bp.min_x, bp.min_y, bp.min_z
    n_groups = len(uniq)
    for gi in range(n_groups):
        pid = int(uniq[gi])
        st = states[pid]
        if st is None or st.empty:
            continue
        s0, e0 = int(starts[gi]), int(ends[gi])
        fi = nz[order[s0:e0]]
        n = int(fi.size)
        y = (fi % sy).astype(np.int64)
        t = fi // sy
        z = (t % sz).astype(np.int64)
        x = (t // sz).astype(np.int64)
        origin = np.empty((n, 3), dtype=np.float32)
        origin[:, 0] = (x + min_x).astype(np.float32)
        origin[:, 1] = (y + min_y).astype(np.float32)
        origin[:, 2] = (z + min_z).astype(np.float32)
        drawn_blocks += n
        if st.full_opaque:
            for q in st.quads:
                d = q.face
                if d < 0:
                    continue
                dx, dy, dz = int(DIR_VEC[d][0]), int(DIR_VEC[d][1]), int(DIR_VEC[d][2])
                solid_nb = pad[x + 2 + dx, z + 2 + dz, y + 2 + dy]
                m = ~solid_nb
                if not m.any():
                    continue
                xm = x[m]
                zm = z[m]
                ym = y[m]
                orgm = origin[m]
                cnt = int(xm.size)
                ao_vals = np.empty((cnt, 4), dtype=np.float32)
                for vi in range(4):
                    o1, o2, oc = AO_TABLE[d][vi]
                    s1 = pad[xm + 2 + o1[0], zm + 2 + o1[1], ym + 2 + o1[2]]
                    s2 = pad[xm + 2 + o2[0], zm + 2 + o2[1], ym + 2 + o2[2]]
                    sc = pad[xm + 2 + oc[0], zm + 2 + oc[1], ym + 2 + oc[2]]
                    ao = np.where(s1 & s2, 0, 3 - (s1.astype(np.int8) + s2.astype(np.int8) + sc.astype(np.int8)))
                    ao_vals[:, vi] = AO_LUT[ao]
                arr = np.empty((cnt, 4, 9), dtype=np.float32)
                arr[:, :, 0:3] = orgm[:, None, :] + q.pos[None, :, :]
                arr[:, :, 3:5] = q.uv[None, :, :]
                arr[:, :, 5:8] = q.normal[None, None, :]
                arr[:, :, 8] = ao_vals
                key = (q.pass_id, q.tex, tuple(round(float(c), 3) for c in q.tint))
                parts.setdefault(key, []).append(arr.reshape(-1, 9))
                total_quads += cnt
        else:
            for q in st.quads:
                arr = np.empty((n, 4, 9), dtype=np.float32)
                arr[:, :, 0:3] = origin[:, None, :] + q.pos[None, :, :]
                arr[:, :, 3:5] = q.uv[None, :, :]
                arr[:, :, 5:8] = q.normal[None, None, :]
                arr[:, :, 8] = 1.0
                key = (q.pass_id, q.tex, tuple(round(float(c), 3) for c in q.tint))
                parts.setdefault(key, []).append(arr.reshape(-1, 9))
                total_quads += n
        if (gi + 1) % 25 == 0 or gi + 1 == n_groups:
            log(f"    meshed palette group {gi + 1}/{n_groups} (blocks so far {drawn_blocks}, quads so far {total_quads})")

    groups: list[MeshGroup] = []
    for key in sorted(parts.keys()):
        arrs = parts.pop(key)
        if len(arrs) == 1:
            data = arrs[0]
        else:
            data = np.concatenate(arrs, axis=0)
        arrs.clear()
        pass_id, tex, tint = key
        vcount = int(data.shape[0])
        groups.append(MeshGroup(pass_id=int(pass_id), tex=int(tex), tint=tuple(float(c) for c in tint),
                                vertex_count=vcount, quad_count=vcount // 4, data=data))
    state_counts = {int(pid): int(counts[pid]) for pid in uniq}
    return MeshResult(groups=groups, total_quads=int(total_quads), placed_blocks=placed, drawn_blocks=drawn_blocks,
                      empty_states=empty_states, state_counts=state_counts)
