"""Rig the new oak shapes and bake the same felling animation for each.

Usage (Blockbench open, one variant at a time is easiest to debug):

    python tools/dev/bb_rig_oak_variants.py --variants young
    python tools/dev/bb_rig_oak_variants.py --variants umbrella,twin,leaning

Input per variant:  variants/<vid>/oak_<vid>.bbmodel  (clean, unrigged base)
Outputs:            oak_<vid>.bbmodel (rigged), oak_<vid>_base.bbmodel,
                    oak_<vid>.geo.json, oak_<vid>.animation.json,
                    frames/f000.png ... composed preview frames.

The geometry builder stays untouched; this script only adds bones, detaches
part of the acorns and bakes the 3.5 s / 84-frame felling clip. The generic
curve, export, simulation and screenshot helpers live in bb_rig_oak_tree.py.
"""
import argparse
import base64
import json
import math
import random
import shutil
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bb  # noqa: E402
import bb_build_oak_variants as V  # noqa: E402
import bb_rig_oak_tree as R  # noqa: E402

VARIANTS_DIR = V.VARIANTS_DIR
FRAME_SET = [0, 32, 42, 57, 84]
CLUSTERS_BY = {
    "young": V.YOUNG_CLUSTERS,
    "umbrella": V.UMBRELLA_CLUSTERS,
    "twin": V.TWIN_CLUSTERS,
    "leaning": V.LEANING_CLUSTERS,
}

# per-variant preview camera (target / position) and preview-only meadow disc
PREVIEW = {
    "young": {
        "cam": {"t": [18, 80, 0], "p": [32.5, 93.4, 246.0]},
        "ground": {"center": [52, -4], "radius": 185, "seed": 20261218},
    },
    "umbrella": {
        "cam": {"t": [22, 84, 0], "p": [39.8, 100.0, 298.5]},
        "ground": {"center": [58, -4], "radius": 255, "seed": 20261219},
    },
    "twin": {
        "cam": {"t": [22, 100, 0], "p": [42.8, 118.6, 348.0]},
        "ground": {"center": [55, -4], "radius": 260, "seed": 20261220},
    },
    "leaning": {
        "cam": {"t": [20, 96, 0], "p": [41.4, 115.2, 358.5]},
        "ground": {"center": [45, -4], "radius": 250, "seed": 20261221},
    },
}


def cfg_for(vid):
    meta = V.VARIANTS[vid]
    clusters = CLUSTERS_BY[vid]
    n = len(clusters)
    pivot = [
        round(sum(c[1][0] for c in clusters) / n, 1),
        round(sum(c[1][1] for c in clusters) / n, 1),
        round(sum(c[1][2] for c in clusters) / n, 1),
    ]
    return {"pivot": pivot}


def pick_releases(vid):
    """Choose a spread of hanging acorns and stagger their release times.

    Tags are sorted by resting world X (east first) so east-side acorns let go
    before the crown swings them into the ground, while west-side acorns can
    leave later as the tree tips toward +X.
    """
    meta = V.VARIANTS[vid]
    clusters = CLUSTERS_BY[vid]
    names = list(meta["acorn_clusters"])
    if vid == "young":
        m = len(names)
    else:
        m = max(4, min(10, math.ceil(len(names) * 0.75)))
    rng = random.Random("oakdrops:" + vid)
    chosen = rng.sample(names, m)
    cmap = {n: (c, hw, hh) for (n, c, hw, hh) in clusters}
    chosen.sort(key=lambda name: -cmap[name][0][0])
    tags = []
    for i, name in enumerate(chosen):
        side = "L" if i % 2 == 0 else "R"
        tags.append((name + "_" + side, name, cmap[name][0]))
    drops = {}
    for i, (tag, name, c) in enumerate(tags):
        # east-most release first, at f21, then spread to f38
        frac = i / max(1, len(tags) - 1)
        drops[tag] = int(round(20 + frac * 18))
    order = [t for t, _, _ in tags]
    return drops, order


def configure(vid):
    out_dir = VARIANTS_DIR / vid
    R.DIR = out_dir
    R.BBM = out_dir / ("oak_%s.bbmodel" % vid)
    R.BASE_BBM = out_dir / ("oak_%s_base.bbmodel" % vid)
    R.GEO = out_dir / ("oak_%s.geo.json" % vid)
    R.ANIM = out_dir / ("oak_%s.animation.json" % vid)
    R.ANIM_NAME = "animation.oak_tree.%s.felled" % vid
    R.CAMERA = PREVIEW[vid]["cam"]
    return out_dir


def build_variant_rig(pivot):
    code = r"""
Group.selected?.unselect?.();
const pivot = %s;
const byName = Object.fromEntries(Group.all.map(g => [g.name, g]));
for (const n of ['tree_fall','acorn_drop_*']) {
  // drop groups do not exist yet; tree_fall is freshly made below
}
const fall = new Group({name:'tree_fall', origin:[0, 20, 0]}).init().addTo('root');
fall.origin = [0, 20, 0];
for (const n of ['wood_trunk', 'wood_limbs']) {
  byName[n].addTo(fall);
  byName[n].origin = [0, 20, 0];
}
byName.leaves_crown.addTo(fall);
byName.leaves_crown.origin = pivot.slice();
byName.acorns.addTo(byName.leaves_crown);
byName.acorns.origin = pivot.slice();
Canvas.updateAll();
return Group.all.map(g => [g.name, g.origin, g.children.length, g.parent.name || g.parent]);
""" % json.dumps(pivot)
    return bb.call("execute_script", {"code": code}, timeout=60)


def bake_base_spec():
    spec = {
        "tree_fall": {"rotation": {
            "x": R.bake(R.hermite(R.FALL_X)),
            "y": R.bake(R.hermite(R.FALL_Y)),
            "z": R.bake(R.hermite(R.FALL_Z)),
        }},
        "leaves_crown": {"rotation": {
            "x": R.bake(R.hermite(R.CROWN_X)),
            "y": R.bake(R.hermite(R.CROWN_Y)),
            "z": R.bake(R.hermite(R.CROWN_Z)),
        }},
        "acorns": {"rotation": {
            "x": R.bake(R.hermite(R.ACORN_X)),
            "y": [0.0] * (R.FRAMES + 1),
            "z": R.bake(R.hermite(R.ACORN_Z)),
        }},
    }
    return spec


def render_frames(vid, frame_set):
    from PIL import Image
    cfg = PREVIEW[vid]
    out_dir = R.DIR
    fdir = out_dir / "frames"
    fdir.mkdir(exist_ok=True)
    for old in fdir.glob("f*.png"):
        old.unlink()
    res = bb.call("load_project", {"path": R.BBM.as_posix()}, timeout=60)
    print("[%s] reloaded rigged project: %s" % (vid, res))
    bb.call("execute_script", {"code": r"""
Timeline.playing = false;
const _anim = Animator.animations.find(a => a.name === %s);
if (_anim) { _anim.select(); _anim.showInTimeline?.(); }
else throw new Error('rigged project has no felling animation');
for (const f of [0, 21, 42, 60, 84]) {
    Timeline.setTime(f / 24);
    Animator.preview();
    Canvas.scene.updateMatrixWorld(true);
}
""" % json.dumps(R.ANIM_NAME)})
    print("[%s] preview meadow:" % vid, R.install_preview_ground(**cfg["ground"]))
    rawdir = R.TMP / "oak_var_anim" / vid
    rawdir.mkdir(parents=True, exist_ok=True)
    sky = R.make_sky(1200, 780)
    try:
        for f in frame_set:
            raw = rawdir / ("f%03d.png" % f)
            R.shot_png(f, raw)
            im = R.compose_frame(raw, sky)
            im.save(out_dir / ("felling_f%03d.jpg" % f), quality=92)
            print("[%s] frame %3d -> felling_f%03d.jpg" % (vid, f, f))
    finally:
        print("[%s] meadow removed:" % vid, R.remove_preview_ground())
    return out_dir


def rig_one(vid, frame_set, render=True):
    out_dir = configure(vid)
    cfg = cfg_for(vid)
    drops, order = pick_releases(vid)
    R.RELEASES = drops
    print("\n=== [%s] pivot=%s  drops=%d ===" % (vid, cfg["pivot"], len(drops)))
    for tag in order:
        print("   release %-20s desired f%02d" % (tag, drops[tag]))

    if not R.BASE_BBM.exists():
        shutil.copyfile(R.BBM, R.BASE_BBM)
        print("[%s] saved clean base copy %s" % (vid, R.BASE_BBM.name))
    res = bb.call("load_project", {"path": R.BASE_BBM.as_posix()}, timeout=60)
    print("[%s] loaded clean base: %s" % (vid, res))
    print("[%s] rig:" % vid, build_variant_rig(cfg["pivot"]))
    made = R.build_drop_groups(order)
    print("[%s] detached groups: %d" % (vid, len(made)))
    print("[%s] base animation:" % vid, R.build_base_animation(bake_base_spec()))

    sample_res = R.sample_drops(order)
    samples = sample_res["samples"]
    rests = sample_res["rests"]
    for tag, C in rests.items():
        wr = sample_res["worldAtRest"][tag]
        if max(abs(wr[i] - C[i]) for i in range(3)) > 1e-3:
            raise SystemExit("rest transform mismatch %s: %s vs %s" % (tag, wr, C))
    print("[%s] rest transforms validated" % vid)

    for tag in order:
        sm = samples[tag]["pos"]
        r = R.simulate(tag, samples[tag], rests[tag])
        start = r["start"]
        end = r["pos_keys"][-1]
        print("  drop %-20s release=f%02d start=(%.1f,%.1f,%.1f) land=%s rest_world=(%.1f,%.1f,%.1f)" % (
            tag, r["fr"], start[0], start[1], start[2],
            ("f%02d" % r["land_frame"]) if r["land_frame"] is not None else "STILL-AIR",
            end[0] + rests[tag][0], end[1] + rests[tag][1], end[2] + rests[tag][2]))
        info = R.bake_drop_animation(tag, rests[tag], r["pos_keys"], r["rot_keys"])
        if info["position"] != R.FRAMES + 1 or info["rotation"] != R.FRAMES + 1 or info["parent"] != "root":
            raise SystemExit("drop bake mismatch %s: %s" % (tag, info))

    bb.call("save_project", {"path": R.BBM.as_posix()}, timeout=180)
    print("[%s] saved rigged %s" % (vid, R.BBM.name))
    geo_json = R.export_geo()
    print("[%s] exported geo chars=%d bones=%d" % (vid, len(geo_json), geo_json.count('"name": "')))
    anim_json = R.export_anim()
    bones = anim_json["animations"][R.ANIM_NAME].get("bones", {})
    print("[%s] exported anim bytes=%d bones=%d" % (vid, R.ANIM.stat().st_size, len(bones)))

    code = r"""
if (Modes && Modes.options && Modes.options.animate) Modes.options.animate.select();
const anim = Animator.animations.find(a => a.name === %s);
if (anim) { anim.select(); anim.showInTimeline?.(); }
Timeline.setTime(0);
Animator.preview();
Canvas.updateAll();
return {anim: anim && anim.name, animators: anim ? Object.keys(anim.animators).length : 0};
""" % json.dumps(R.ANIM_NAME)
    print("[%s] final state:" % vid, bb.call("execute_script", {"code": code}))
    bb.call("save_project", {"path": R.BBM.as_posix()}, timeout=180)
    bb.call("load_project", {"path": R.BBM.as_posix()}, timeout=60)

    if render:
        render_frames(vid, frame_set)
    else:
        print("[%s] no preview frames requested" % vid)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--variants", default="young,umbrella,twin,leaning")
    ap.add_argument("--frames", default=",".join(str(f) for f in FRAME_SET))
    ap.add_argument("--no-render", action="store_true")
    args = ap.parse_args()
    vids = [v.strip() for v in args.variants.split(",") if v.strip()]
    frames = [int(x) for x in args.frames.split(",") if x.strip()]
    for vid in vids:
        if vid not in V.VARIANTS:
            raise SystemExit("unknown variant %r" % vid)
        rig_one(vid, frames, render=not args.no_render)


if __name__ == "__main__":
    main()
