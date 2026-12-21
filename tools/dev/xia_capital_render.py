#!/usr/bin/env python3
"""Offline high-fidelity block-model renderer for the Xia capital blueprint (Minecraft 1.20.1 Forge mod).

Usage:
  python tools/dev/xia_capital_render.py --dump <dump.bin> --config <views.json> --out-dir <dir>
         [--only name1,name2] [--width 1600] [--height 900] [--quality high|fast] [--stats]
         [--client-jar <client.jar>] [--shadow-size N] [--no-shadow] [--supersample S] [--selftest]

Writes ONLY renders + manifest.json into --out-dir (plus selftest fixtures with --selftest).
"""
from __future__ import annotations

import argparse
import glob
import json
import os
import sys
import time
import traceback
from datetime import datetime
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
DEV_DIR = REPO_ROOT / "tools" / "dev"
if str(DEV_DIR) not in sys.path:
    sys.path.insert(0, str(DEV_DIR))
if str(DEV_DIR / ".pydeps") not in sys.path:
    sys.path.insert(0, str(DEV_DIR / ".pydeps"))

import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402

from xia_render.assets import Pack, TextureSet  # noqa: E402
from xia_render.blueprint import BlueprintError, load_blueprint  # noqa: E402
from xia_render.geometry import GeometryBuilder  # noqa: E402
from xia_render.mesher import mesh_blueprint  # noqa: E402

DEFAULT_DUMP = "tools/dev/out/xia_capital/dump.bin"
DEFAULT_CONFIG = "tools/dev/xia_capital_views.json"
DEFAULT_OUT = "tools/dev/out/xia_capital/renders"
DEFAULT_CLIENT_JAR = r"C:\Users\86134\.gradle\caches\forge_gradle\minecraft_repo\versions\1.20.1\client.jar"
DEFAULT_HORIZON = (0.855, 0.885, 0.895)
DEFAULT_ZENITH = (0.49, 0.65, 0.83)
DEFAULT_SUBTITLE = "Minecraft 1.20.1 · forgeborneodyssey · offline block-model render"


def _resolve(path_str: str) -> Path:
    p = Path(path_str)
    if p.is_absolute():
        return p
    return (REPO_ROOT / p).resolve()


def _find_client_jar(explicit: str | None) -> Path:
    cands = []
    if explicit:
        cands.append(Path(explicit))
    env = os.environ.get("XIA_MC_CLIENT_JAR")
    if env:
        cands.append(Path(env))
    cands.append(Path(DEFAULT_CLIENT_JAR))
    for c in cands:
        if c.is_file():
            return c
    pattern = os.path.expanduser(r"~\.gradle\caches\forge_gradle\minecraft_repo\versions\1.20.1\client.jar")
    hits = sorted(glob.glob(pattern))
    if hits:
        return Path(hits[0])
    raise FileNotFoundError(
        "Minecraft 1.20.1 client.jar not found (needed for vanilla blockstates/models/textures). "
        f"Tried: {[str(c) for c in cands]}. Pass --client-jar <path>."
    )


def _vec3(v, what: str):
    try:
        vals = [float(x) for x in v]
    except Exception as exc:
        raise ValueError(f"{what}: expected 3 numbers, got {v!r}") from exc
    if len(vals) != 3:
        raise ValueError(f"{what}: expected 3 numbers, got {v!r}")
    return vals


def normalize_view(v: dict, cfg: dict, index: int, quality: str, args) -> dict:
    if not isinstance(v, dict):
        raise ValueError(f"views[{index}] is not an object")
    name = str(v.get("name") or f"view_{index + 1:02d}")
    if "eye" not in v or "target" not in v:
        raise ValueError(f"view {name!r}: 'eye' and 'target' are required")
    eye = _vec3(v["eye"], f"{name}.eye")
    target = _vec3(v["target"], f"{name}.target")
    up = _vec3(v.get("up", cfg.get("up", [0, 1, 0])), f"{name}.up")
    out: dict = {
        "name": name,
        "eye": eye,
        "target": target,
        "up": up,
        "fov": float(v.get("fov", cfg.get("fov", 50.0))),
        "ortho": float(v.get("ortho", 0.0) or 0.0),
        "caption": str(v.get("caption", "") or ""),
    }
    if v.get("subtitle") is not None:
        out["subtitle"] = str(v["subtitle"])
    elif "subtitle" in cfg:
        out["subtitle"] = str(cfg["subtitle"])
    else:
        out["subtitle"] = DEFAULT_SUBTITLE
    for key in ("ambient", "sun_intensity", "exposure", "shadow_bias", "shadow_normal_offset", "shadow_strength", "zenith"):
        if key in cfg:
            out[key] = cfg[key]
    if "sun" in cfg:
        out["sun"] = _vec3(cfg["sun"], "config.sun")
    if "horizon" in cfg:
        out["horizon"] = _vec3(cfg["horizon"], "config.horizon")
    for key in ("ambient", "sun_intensity", "exposure", "shadow_bias", "shadow_normal_offset", "shadow_strength"):
        if key in v:
            out[key] = v[key]
    for key in ("sun", "horizon", "zenith"):
        if key in v:
            out[key] = _vec3(v[key], f"{name}.{key}")
    if "shadow" in cfg:
        out["shadow"] = bool(cfg["shadow"]) if not isinstance(cfg["shadow"], str) else cfg["shadow"] not in ("off", "false", "0", "no")
    if "shadow" in v:
        out["shadow"] = bool(v["shadow"]) if not isinstance(v["shadow"], str) else v["shadow"] not in ("off", "false", "0", "no")
    # fog: per-view > top-level > auto
    out["fog"] = v.get("fog", cfg.get("fog", "auto"))
    # surround plane: per-view > top-level > renderer default (perspective on, ortho off)
    if "surround_plane" in v:
        out["surround_plane"] = bool(v["surround_plane"])
    elif "surround_plane" in cfg:
        out["surround_plane"] = bool(cfg["surround_plane"])
    if "plane_y" in v:
        out["plane_y"] = float(v["plane_y"])
    elif "plane_y" in cfg:
        out["plane_y"] = float(cfg["plane_y"])
    # supersampling
    if args.supersample is not None:
        out["ss"] = float(args.supersample)
    else:
        out["ss"] = float(v.get("ss", cfg.get("ss", 1.5 if quality == "high" else 1.0)))
    if args.no_shadow:
        out["shadow"] = False
    return out


def build_arg_parser() -> argparse.ArgumentParser:
    ap = argparse.ArgumentParser(description="Offline GPU block-model renderer for the Xia capital blueprint")
    ap.add_argument("--dump", default=None, help=f"blueprint dump.bin (default {DEFAULT_DUMP})")
    ap.add_argument("--config", default=None, help=f"views JSON (default {DEFAULT_CONFIG})")
    ap.add_argument("--out-dir", default=None, help=f"output directory (default {DEFAULT_OUT})")
    ap.add_argument("--only", default=None, help="comma-separated view names to render")
    ap.add_argument("--width", type=int, default=None, help="output width override (config value otherwise; default 1600)")
    ap.add_argument("--height", type=int, default=None, help="output height override (config value otherwise; default 900)")
    ap.add_argument("--quality", choices=["high", "fast", "off"], default="high", help="high: 4096 shadow + 1.5x SSAA; fast: 2048 shadow, no SSAA")
    ap.add_argument("--stats", action="store_true", help="print detailed statistics")
    ap.add_argument("--client-jar", default=None, help="path to Minecraft 1.20.1 client.jar")
    ap.add_argument("--mod-jar", help="use this release's assets instead of the working tree")
    ap.add_argument("--shadow-size", type=int, default=None, help="override shadow map resolution (power of two, e.g. 4096)")
    ap.add_argument("--no-shadow", action="store_true", help="disable shadow mapping")
    ap.add_argument("--supersample", type=float, default=None, help="override supersampling factor (e.g. 1.5, 2.0, 1.0)")
    ap.add_argument("--clip", default=None,
                    help="section plane px,py,pz,nx,ny,nz (world coords): keep cells with (p-p0).n <= 0, cut away the rest before meshing")
    ap.add_argument("--clip-label", default=None, help="short label stored in manifest for a clipped run")
    ap.add_argument("--selftest", action="store_true", help="generate the synthetic selftest fixture and render it")
    return ap


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)
    t_all = time.time()
    try:
        # ---------------- paths / fixture
        if args.selftest:
            import xia_render_selftest as st
            fixture = st.build_fixture(DEV_DIR / "out" / "xia_render_selftest")
            dump_path = Path(fixture["dump"])
            config_path = Path(fixture["config"])
            out_dir = Path(fixture["out_dir"])
        else:
            dump_path = _resolve(args.dump or DEFAULT_DUMP)
            config_path = _resolve(args.config or DEFAULT_CONFIG)
            out_dir = _resolve(args.out_dir or DEFAULT_OUT)
        if not dump_path.is_file():
            raise FileNotFoundError(f"blueprint dump not found: {dump_path}")
        if not config_path.is_file():
            raise FileNotFoundError(f"views config not found: {config_path}")
        out_dir.mkdir(parents=True, exist_ok=True)

        # ---------------- config
        with open(config_path, "r", encoding="utf-8-sig") as f:
            cfg = json.load(f)
        if not isinstance(cfg, dict) or not isinstance(cfg.get("views"), list) or not cfg["views"]:
            raise ValueError(f"{config_path}: config needs a non-empty 'views' array")
        width = int(args.width if args.width is not None else cfg.get("width", 1600))
        height = int(args.height if args.height is not None else cfg.get("height", 900))
        if not (32 <= width <= 8192 and 32 <= height <= 8192):
            raise ValueError(f"invalid output size {width}x{height}")
        quality = args.quality
        views = [normalize_view(v, cfg, i, quality, args) for i, v in enumerate(cfg["views"])]
        if args.only:
            wanted = [s.strip() for s in args.only.split(",") if s.strip()]
            missing = [w for w in wanted if w not in {v["name"] for v in views}]
            if missing:
                raise ValueError(f"--only names not found in config: {missing}; available: {[v['name'] for v in views]}")
            views = [v for v in views if v["name"] in set(wanted)]
            order = {w: i for i, w in enumerate(wanted)}
            views.sort(key=lambda v: order[v["name"]])
        print(f"[xia-render] blueprint: {dump_path}")
        print(f"[xia-render] config:    {config_path} ({len(views)} view(s), {width}x{height}, quality={quality})")
        print(f"[xia-render] out dir:   {out_dir}")

        from xia_render.gpu import Renderer

        t0 = time.time()
        bp = load_blueprint(str(dump_path))
        t_bp = time.time() - t0
        print(f"[1/6] blueprint loaded in {t_bp:.2f}s: min=({bp.min_x},{bp.min_y},{bp.min_z}) size=({bp.size_x},{bp.size_y},{bp.size_z}) = {bp.block_count:,} cells, palette={len(bp.palette)} states")
        clip_info = None
        if args.clip:
            vals = [float(x) for x in args.clip.split(",")]
            if len(vals) != 6:
                raise ValueError("--clip expects px,py,pz,nx,ny,nz")
            px, py, pz, nx, ny, nz = vals
            xs = (bp.min_x + np.arange(bp.size_x, dtype=np.float32))[:, None, None]
            zs = (bp.min_z + np.arange(bp.size_z, dtype=np.float32))[None, :, None]
            ys = (bp.min_y + np.arange(bp.size_y, dtype=np.float32))[None, None, :]
            removed = ((xs - px) * nx + (ys - py) * ny + (zs - pz) * nz) > 0.0001
            removed_count = int(np.count_nonzero(removed & (bp.grid > 1)))
            bp.grid[removed] = 0
            clip_info = {"plane": vals, "label": args.clip_label or "", "cut_cells": removed_count}
            print(f"      clip section '{clip_info['label']}': plane p=({px},{py},{pz}) n=({nx},{ny},{nz}), cut {removed_count:,} non-air cells")

        # ---------------- asset pack
        t0 = time.time()
        client_jar = _find_client_jar(args.client_jar)
        jars = [str(client_jar)]
        extra = client_jar.with_name("client-extra.jar")
        if extra.is_file():
            jars.append(str(extra))
        mod_assets = str(REPO_ROOT / "src" / "main" / "resources" / "assets")
        if args.mod_jar:
            archive = _resolve(args.mod_jar)
            if not archive.is_file():
                raise FileNotFoundError(archive)
            jars.insert(0, str(archive))
            mod_assets = None
        pack = Pack(mod_assets, jars)
        warnings: list[str] = []
        texset = TextureSet(pack, warnings)
        builder = GeometryBuilder(pack, texset, warnings)
        used_ids = np.unique(bp.grid)
        air = bp.air_mask()
        counts = np.bincount(bp.grid.reshape(-1), minlength=len(bp.palette))
        air_ids = [int(i) for i in used_ids if air[int(i)]]
        state_ids = [int(i) for i in used_ids if not air[int(i)] and counts[int(i)] > 0]
        palette_states_used = len(state_ids)
        print(f"[2/6] assets: client.jar={client_jar.name}, mod assets={mod_assets or args.mod_jar}; resolving {palette_states_used} non-air palette state(s)...")
        for pid in state_ids:
            builder.bake_state(bp.palette[pid])
        t_assets = time.time() - t0
        tex_kinds = {"opaque": 0, "cutout": 0, "translucent": 0}
        for t in texset.textures:
            tex_kinds[t.kind] = tex_kinds.get(t.kind, 0) + 1
        print(f"      resolved in {t_assets:.2f}s: blockstates loaded={builder.stats['blockstates_loaded']} missing={builder.stats['blockstates_missing']}, "
              f"models loaded={builder.stats['models_loaded']} missing={builder.stats['models_missing']}, textures={len(texset.textures)} "
              f"(opaque {tex_kinds['opaque']}, cutout {tex_kinds['cutout']}, translucent {tex_kinds['translucent']})")

        # ---------------- mesh
        t0 = time.time()
        print("[3/6] meshing...")
        mesh = mesh_blueprint(bp, builder, log=print)
        t_mesh = time.time() - t0
        vbytes = sum(g.vertex_count for g in mesh.groups) * 9 * 4
        print(f"      mesh done in {t_mesh:.2f}s: placed(block)={mesh.placed_blocks:,} drawn={mesh.drawn_blocks:,} "
              f"quads={mesh.total_quads:,} groups={len(mesh.groups)} CPU vertex bytes={vbytes / 1e6:.1f} MB")
        for key, cnt in mesh.empty_states:
            msg = f"no geometry for state {key!r} ({cnt:,} blocks skipped)"
            if msg not in warnings and not any(key in w for w in warnings):
                warnings.append(msg)

        # ---------------- scene info
        nonair_mask = ~air[bp.grid]
        layer_any = nonair_mask.any(axis=(0, 1))
        ys = np.flatnonzero(layer_any)
        lowest_y = int(ys[0]) if ys.size else 0
        auto_plane_y = float(bp.min_y + lowest_y + 1.0 - 0.04)
        diag = float((bp.size_x ** 2 + bp.size_y ** 2 + bp.size_z ** 2) ** 0.5)
        scene = {
            "center": [bp.min_x + bp.size_x / 2.0, bp.min_y + bp.size_y / 2.0, bp.min_z + bp.size_z / 2.0],
            "radius": diag / 2.0,
            "diag": diag,
            "auto_plane_y": auto_plane_y,
            "min": [bp.min_x, bp.min_y, bp.min_z],
            "max": [bp.min_x + bp.size_x, bp.min_y + bp.size_y, bp.min_z + bp.size_z],
        }
        if mesh.placed_blocks == 0:
            raise RuntimeError("blueprint contains no placed blocks (all air/untouched) — nothing to render")

        # ---------------- GPU render
        t0 = time.time()
        print("[4/6] uploading to GPU...")
        try:
            renderer = Renderer(texset, mesh.groups, quality=quality, shadow_size=args.shadow_size, log=print)
        except Exception as exc:
            raise RuntimeError(f"GPU context / upload failed: {exc}") from exc
        print(f"      GL: {renderer.renderer_info['gl_renderer']} | {renderer.renderer_info['gl_version']} | "
              f"shadow map {renderer.shadow_size}px; upload {renderer.upload_seconds:.2f}s")

        print(f"[5/6] rendering {len(views)} view(s)...")
        manifest_views = []
        render_errors = []
        for i, v in enumerate(views):
            name = v["name"]
            safe = "".join(ch if ch.isalnum() or ch in "-_." else "_" for ch in name)
            fname = f"{safe}.png"
            fpath = out_dir / fname
            tv = time.time()
            try:
                # cap supersampling to GL limits
                max_dim = renderer.renderer_info["max_texture_size"]
                ss = float(v.get("ss", 1.0))
                if max(width, height) * ss > max_dim:
                    v["ss"] = max(1.0, max_dim / max(width, height))
                im, info = renderer.render_view(v, width, height, scene, log=print)
                im.save(fpath, format="PNG", optimize=False)
                dt = time.time() - tv
                print(f"      [{i + 1}/{len(views)}] {name} -> {fpath.name} ({im.size[0]}x{im.size[1]}, {info['render_size'][0]}x{info['render_size'][1]} internal, "
                      f"{info['gpu_seconds']:.2f}s gpu / {dt:.2f}s total){' [shadow off]' if not info['shadow'] else ''}")
                manifest_views.append({
                    "name": name, "file": fname, "caption": v.get("caption", ""),
                    "eye": v["eye"], "target": v["target"], "up": v["up"], "fov": v["fov"], "ortho": v["ortho"],
                    "width": width, "height": height, "seconds": round(dt, 3), **info,
                })
            except Exception as exc:
                render_errors.append(f"{name}: {exc}")
                print(f"      [{i + 1}/{len(views)}] {name} FAILED: {exc}", file=sys.stderr)
                traceback.print_exc()

        # ---------------- summary / manifest
        print("[6/6] summary")
        print(f"      palette: {len(bp.palette)} entries; used ids: air/untouched {len(air_ids)}, states {palette_states_used}; "
              f"states with no geometry: {len(mesh.empty_states)}")
        print(f"      mesh: {mesh.total_quads:,} quads, {sum(g.vertex_count for g in mesh.groups):,} vertices, {len(mesh.groups)} draw groups")
        print(f"      timings: blueprint {t_bp:.2f}s, assets {t_assets:.2f}s, mesh {t_mesh:.2f}s, total {time.time() - t_all:.2f}s")
        if warnings:
            print(f"      WARNINGS ({len(warnings)}):")
            for w in warnings[:25]:
                print(f"        - {w}")
            if len(warnings) > 25:
                print(f"        ... and {len(warnings) - 25} more (see manifest.json)")
        else:
            print("      WARNINGS: none — all blockstates, models and textures resolved")
        if render_errors:
            print(f"      RENDER ERRORS: {len(render_errors)}")
            for e in render_errors:
                print(f"        - {e}")

        if args.stats:
            print("      --- detailed stats ---")
            print(f"      textures: total {len(texset.textures)} " + ", ".join(f"{k}={v}" for k, v in tex_kinds.items()))
            print(f"      models: loaded={builder.stats['models_loaded']} missing={builder.stats['models_missing']}; blockstates: loaded={builder.stats['blockstates_loaded']} missing={builder.stats['blockstates_missing']}")
            print(f"      auto ground plane y={auto_plane_y:.2f}; scene center={scene['center']} diag={diag:.1f}")
            per_pass = {0: 0, 1: 0}
            for g in mesh.groups:
                per_pass[g.pass_id] = per_pass.get(g.pass_id, 0) + g.quad_count
            print(f"      quads by pass: opaque/cutout={per_pass.get(0, 0):,}, translucent={per_pass.get(1, 0):,}")
            top = sorted(((counts[pid], pid) for pid in state_ids), reverse=True)[:20]
            print("      top palette states by block count:")
            for cnt, pid in top:
                st = builder._state_cache.get(bp.palette[pid])
                nq = len(st.quads) if st else 0
                flags = ""
                if st is not None:
                    flags = f" full_opaque={st.full_opaque}" if st.full_opaque else (" full_cube(non-opaque)" if st.full_cube else "")
                print(f"        {cnt:>8,}  id={pid:<3} quads/model={nq:<2}{flags}  {bp.palette[pid]}")
            print("      draw groups:")
            for gg in renderer.gl_groups:
                tname = texset.textures[gg["tex"]].name
                print(f"        pass={gg['pass_id']} quads={gg['quad_count']:>8,} tex={tname} tint={gg['tint']}")

        manifest = {
            "generated_at": datetime.now().isoformat(timespec="seconds"),
            "generator": "tools/dev/xia_capital_render.py",
            "dump": str(dump_path), "config": str(config_path),
            "width": width, "height": height, "quality": quality,
            "clip": clip_info,
            "blueprint": {"min": [bp.min_x, bp.min_y, bp.min_z], "size": [bp.size_x, bp.size_y, bp.size_z], "cells": bp.block_count,
                          "palette_entries": len(bp.palette), "palette_states_used": palette_states_used,
                          "states_without_geometry": len(mesh.empty_states)},
            "mesh": {"placed_blocks": mesh.placed_blocks, "drawn_blocks": mesh.drawn_blocks, "quads": mesh.total_quads,
                     "vertices": sum(g.vertex_count for g in mesh.groups), "draw_groups": len(mesh.groups),
                     "empty_states": [{"state": k, "blocks": c} for k, c in mesh.empty_states]},
            "assets": {"textures": len(texset.textures), "texture_kinds": tex_kinds,
                       "blockstates_loaded": builder.stats["blockstates_loaded"], "blockstates_missing": builder.stats["blockstates_missing"],
                       "models_loaded": builder.stats["models_loaded"], "models_missing": builder.stats["models_missing"],
                       "warnings": warnings},
            "timings": {"blueprint_s": round(t_bp, 3), "assets_s": round(t_assets, 3), "mesh_s": round(t_mesh, 3),
                        "upload_s": round(renderer.upload_seconds, 3), "total_s": round(time.time() - t_all, 3)},
            "gpu": renderer.renderer_info,
            "scene": scene,
            "views": manifest_views,
            "errors": render_errors,
        }
        with open(out_dir / "manifest.json", "w", encoding="utf-8") as f:
            json.dump(manifest, f, ensure_ascii=False, indent=2)
        print(f"[xia-render] manifest: {out_dir / 'manifest.json'}")
        print(f"[xia-render] done in {time.time() - t_all:.2f}s" + (f" with {len(render_errors)} view error(s)" if render_errors else ""))
        return 1 if render_errors else 0
    except BlueprintError as exc:
        print(f"FATAL: blueprint format error: {exc}", file=sys.stderr)
        return 2
    except Exception as exc:
        print(f"FATAL: {type(exc).__name__}: {exc}", file=sys.stderr)
        traceback.print_exc()
        return 1


if __name__ == "__main__":
    sys.exit(main())
