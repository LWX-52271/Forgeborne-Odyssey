"""Rig the oak tree and author the felling animation in the running Blockbench.

Run from the repository root with Blockbench open on the oak tree project:

    python tools/dev/bb_rig_oak_tree.py --shots
    python tools/dev/bb_rig_oak_tree.py --no-reload --shots

The script starts from the saved *unrigged* project, splits the rig into
tree_fall / wood_trunk / wood_limbs / leaves_crown / acorns, detaches 12 of
the 24 acorns into individual groups and bakes a 3.5 s (84 frames @ 24 fps)
felling animation.  Everything is deterministic; re-running reproduces the
same rig, keys, and export.
"""
import argparse
import base64
import json
import math
import os
import random
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bb  # noqa: E402

ROOT = Path(__file__).resolve().parent
DIR = ROOT / "bb_projects" / "oak_tree"
TMP = ROOT / "_tmp"
TMP.mkdir(exist_ok=True)
BBM = DIR / "oak_tree.bbmodel"
BASE_BBM = DIR / "oak_tree_base.bbmodel"  # clean, unrigged base kept by the builder/rig scripts
GEO = DIR / "oak_tree.geo.json"
ANIM = DIR / "oak_tree.animation.json"
TEX = DIR / "oak_tree_atlas.png"

FPS = 24
FRAMES = 84
LENGTH = FRAMES / FPS
ANIM_NAME = "animation.oak_tree.felled"
GROUP_NAME = "felled"

# ---------------------------------------------------------------------------
# curve helpers (baked at every frame, linear keys -> smooth pixel-identical
# playback in Blockbench, GeckoLib and GIF previews)
# ---------------------------------------------------------------------------


def hermite(points):
    """Catmull-Rom style cubic Hermite through (frame, value) points."""
    xs = [float(p[0]) for p in points]
    ys = [float(p[1]) for p in points]

    def tangent(i):
        if i == 0 or i == len(xs) - 1:
            return 0.0
        return (ys[i + 1] - ys[i - 1]) / (xs[i + 1] - xs[i - 1])

    ms = [tangent(i) for i in range(len(xs))]
    # keep the curve monotone-ish through the quick jitter keys: clamp
    # tangents at local extrema so Catmull-Rom does not exaggerate wobble.
    for i in range(1, len(xs) - 1):
        if (ys[i] - ys[i - 1]) * (ys[i + 1] - ys[i]) <= 0:
            ms[i] = 0.0

    def f(frame):
        if frame <= xs[0]:
            return ys[0]
        if frame >= xs[-1]:
            return ys[-1]
        for i in range(len(xs) - 1):
            if xs[i] <= frame <= xs[i + 1]:
                h = xs[i + 1] - xs[i]
                t = (frame - xs[i]) / h
                h00 = 2 * t**3 - 3 * t**2 + 1
                h10 = t**3 - 2 * t**2 + t
                h01 = -2 * t**3 + 3 * t**2
                h11 = t**3 - t**2
                return (
                    h00 * ys[i]
                    + h10 * h * ms[i]
                    + h01 * ys[i + 1]
                    + h11 * h * ms[i + 1]
                )
        return ys[-1]

    return f


def bake(curve):
    return [round(curve(f), 4) for f in range(FRAMES + 1)]


def r3(values):
    return [[round(v[0], 4), round(v[1], 4), round(v[2], 4)] for v in values]


# ---------------------------------------------------------------------------
# curves
# ---------------------------------------------------------------------------

# tree_fall rotation: rotZ drives the fall, tiny rotX/rotY are wind / axe
# viburnum.  Three axe hits are implied by the +z jolts at f7, f16, f25;
# the final cut releases the hinge at f28 and the tree tips toward +X.
FALL_Z = [
    (0, 0), (4, 0), (7, 1.0), (10, -0.5), (13, 0.6), (16, 1.5),
    (19, -0.7), (22, 0.6), (25, 1.3), (28, -1.2), (31, -3.1),
    (34, -6.5), (37, -11.5), (40, -18.5), (42, -24.5), (44, -32.2),
    (46, -41.2), (48, -50.5), (50, -60.5), (52, -70.5), (54, -80.5),
    (56, -89.4), (57, -93.6), (58, -91.7), (60, -86.8), (62, -88.8),
    (65, -90.4), (68, -89.7), (71, -90.05), (76, -90.0), (84, -90.0),
]
FALL_X = [
    (0, 0), (7, 0.22), (10, -0.14), (16, 0.28), (19, -0.18),
    (25, 0.24), (28, -0.2), (34, 0.4), (40, -0.35), (46, 0.48),
    (52, -0.3), (57, 0.75), (60, -0.55), (65, 0.22), (72, 0), (84, 0),
]
FALL_Y = [
    (0, 0), (10, -0.22), (19, 0.28), (28, -0.28), (38, 0.38),
    (46, -0.45), (52, 0.55), (57, -0.7), (62, 0.35), (70, 0), (84, 0),
]

# crown relative rotation, pivot [0, 146, 0]: drag behind the trunk while
# falling (+z), whip past it at impact (negative z), then spring back and
# settle.  x / y add flutter and twist.
CROWN_Z = [
    (0, 0), (8, 0.5), (12, -0.25), (16, 0.85), (20, -0.4), (24, 0.65),
    (28, -0.2), (30, 0.55), (34, 1.15), (38, 2.4), (42, 4.2), (46, 5.2),
    (50, 5.3), (54, 3.6), (55, 1.7), (56, -0.6), (57, -3.0), (58, -5.5),
    (60, -6.8), (62, -4.2), (64, 1.3), (67, 3.4), (70, 1.9), (73, -1.2),
    (76, 0.6), (79, -0.3), (82, 0.1), (84, 0),
]
CROWN_X = [
    (0, 0), (6, 0.4), (10, -0.5), (14, 0.6), (18, -0.4), (22, 0.65),
    (26, -0.5), (30, 0.6), (36, 1.0), (42, -1.2), (48, 1.4), (54, -1.2),
    (57, 1.8), (60, -1.6), (64, 1.1), (68, -0.8), (72, 0.4), (76, -0.2),
    (80, 0.1), (84, 0),
]
CROWN_Y = [
    (0, 0), (8, 0.4), (14, -0.5), (20, 0.6), (26, -0.5), (32, 0.7),
    (38, -0.9), (44, 1.2), (50, -1.4), (55, 1.0), (58, -1.8), (62, 1.2),
    (67, -0.8), (72, 0.4), (78, -0.15), (84, 0),
]

# the acorns group holds the 12 acorns that stay on the tree; pendulum
# counter-swing relative to the crown.
ACORN_Z = [
    (0, 0), (8, 1.2), (12, -0.9), (16, 1.4), (20, -1.1), (24, 1.5),
    (28, -0.9), (32, 1.6), (36, -1.2), (40, 2.0), (44, -1.4), (48, 1.8),
    (52, -1.2), (56, 2.0), (58, -2.8), (61, 2.2), (64, -1.4), (68, 1.0),
    (72, -0.5), (76, 0.25), (80, -0.1), (84, 0),
]
ACORN_X = [
    (0, 0), (9, 0.7), (13, -0.8), (18, 0.9), (23, -0.7), (28, 0.8),
    (34, -1.2), (40, 1.4), (46, -1.3), (52, 1.5), (57, -2.2), (60, 1.8),
    (64, -1.2), (69, 0.7), (74, -0.3), (80, 0.1), (84, 0),
]

# 12 acorns that let go.  desired release frame (will be nudged if the
# sampled world position is too low to be seen).
RELEASES = {
    "east_tip_L": 22,
    "east_tip_R": 24,
    "east_front_L": 26,
    "west_tip_L": 27,
    "west_tip_R": 29,
    "east_front_R": 29,
    "south_front_low_L": 31,
    "south_right_low_R": 33,
    "west_front_low_L": 34,
    "south_front_low_R": 35,
    "south_right_low_L": 37,
    "west_front_low_R": 39,
}

GRAVITY = 260.0  # model units / s^2
GROUND_Y = 3.4  # acorn pivot centre height when it settles on the ground
DT = 1.0 / FPS


# ---------------------------------------------------------------------------
# Blockbench scripts
# ---------------------------------------------------------------------------


def build_rig():
    code = r"""
Group.selected?.unselect?.();
const byName = Object.fromEntries(Group.all.map(g => [g.name, g]));
const fall = new Group({name:'tree_fall', origin:[0, 20, 0]}).init().addTo('root');
fall.origin = [0, 20, 0];
byName.wood_trunk.addTo(fall);
byName.wood_trunk.origin = [0, 20, 0];
byName.wood_limbs.addTo(fall);
byName.wood_limbs.origin = [0, 20, 0];
byName.leaves_crown.addTo(fall);
byName.leaves_crown.origin = [0, 146, 0];
byName.acorns.addTo(byName.leaves_crown);
byName.acorns.origin = [0, 146, 0];
Canvas.updateAll();
return Group.all.map(g => [g.name, g.origin, g.children.length, g.parent.name || g.parent]);
"""
    return bb.call("execute_script", {"code": code}, timeout=60)


def build_drop_groups(names):
    code = r"""
const names = %s;
const inc = r => (typeof r === 'number' ? [r, r, r] : r);
const acorns = Group.all.find(g => g.name === 'acorns');
const made = [];
for (const tag of names) {
  const prefix = 'acorn_' + tag + '_';
  const cubes = Cube.all.filter(c => c.name.startsWith(prefix));
  if (cubes.length !== 3) throw new Error('expected 3 cubes for ' + tag + ', got ' + cubes.length);
  let mn = [1e9,1e9,1e9], mx = [-1e9,-1e9,-1e9];
  for (const c of cubes) {
    const a = c.from.map(Number), b = c.to.map(Number);
    for (let i=0;i<3;i++){ mn[i]=Math.min(mn[i],a[i],b[i]); mx[i]=Math.max(mx[i],a[i],b[i]); }
  }
  const C = [0,1,2].map(i => (mn[i]+mx[i])/2);
  const g = new Group({name:'acorn_drop_' + tag, origin:C}).init().addTo(acorns);
  g.origin = C;
  for (const c of cubes) c.addTo(g);
  g._dropCenter = C;
  made.push({tag, name:g.name, uuid:g.uuid, origin:C});
}
Canvas.updateAll();
return made;
""" % json.dumps(names)
    return bb.call("execute_script", {"code": code}, timeout=60)


def build_base_animation(spec):
    """spec: {groupName: {rotation: {x: [...], y:[...], z:[...]}, ...}}"""
    code = r"""
const spec = %s;
const fps = %d, frames = %d, length = %s, name = %s;
if (Animator.animations.some(a => a.selected || a.name === name)) {
  for (const a of Animator.animations.filter(a => a.name === name)) a.remove(false);
}
const anim = new Animation({name, length, loop:'once'});
anim.add(true);
function put(g, channel, xyz) {
  const a = anim.getBoneAnimator(g);
  if (!a) throw new Error('no animator for ' + g.name);
  for (let f = 0; f <= frames; f++) {
    const k = a.createKeyframe({x: xyz.x[f], y: xyz.y[f], z: xyz.z[f]}, f / fps, channel, false, false);
    if (!k) throw new Error('keyframe failed ' + g.name + ' ' + channel + ' f' + f);
  }
  if (a[channel].length !== frames + 1) throw new Error('key count mismatch ' + g.name + ' ' + channel + ' = ' + a[channel].length);
}
for (const [gname, channels] of Object.entries(spec)) {
  const g = gname === 'root' ? Group.all.find(x => x.name === '__none__') : Group.all.find(x => x.name === gname);
  if (!g) throw new Error('group not found: ' + gname);
  for (const [channel, xyz] of Object.entries(channels)) put(g, channel, xyz);
}
Canvas.updateAll();
return {name: anim.name, length: anim.length, loop: anim.loop, animators: Object.keys(anim.animators).length,
  channels: Object.fromEntries(Object.entries(spec).map(([k,v]) => [k, Object.fromEntries(Object.entries(v).map(([c,x]) => [c, x.x.length]))]))};
""" % (json.dumps(spec), FPS, FRAMES, repr(LENGTH), json.dumps(ANIM_NAME))
    return bb.call("execute_script", {"code": code}, timeout=120)


def sample_drops(names):
    code = r"""
const names = %s, fps = %d, frames = %d;
const gs = {};
for (const tag of names) {
  const g = Group.all.find(x => x.name === 'acorn_drop_' + tag);
  if (!g) throw new Error('missing drop group ' + tag);
  gs[tag] = g;
}
const out = Object.fromEntries(names.map(t => [t, {pos:[], rot:[]}]));
for (let f = 0; f <= frames; f++) {
  Timeline.time = f / fps;
  Animator.preview();
  for (const tag of names) {
    const g = gs[tag];
    g.mesh.updateWorldMatrix(true, false);
    const v = new THREE.Vector3();
    g.mesh.getWorldPosition(v);
    const q = new THREE.Quaternion();
    g.mesh.getWorldQuaternion(q);
    const e = new THREE.Euler().setFromQuaternion(q, 'ZYX');
    out[tag].pos.push([v.x, v.y, v.z]);
    out[tag].rot.push([e.x*180/Math.PI, e.y*180/Math.PI, e.z*180/Math.PI]);
  }
}
Timeline.time = 0;
Animator.preview();
return {samples: out, rests: Object.fromEntries(names.map(t => [t, gs[t].origin])),
  worldAtRest: Object.fromEntries(names.map(t => { const g=gs[t]; g.mesh.updateWorldMatrix(true,false); const v=new THREE.Vector3(); g.mesh.getWorldPosition(v); return [t,[v.x,v.y,v.z]]; }))};
""" % (json.dumps(names), FPS, FRAMES)
    return bb.call("execute_script", {"code": code}, timeout=180)


def bake_drop_animation(tag, rest, pos_keys, rot_keys):
    code = r"""
const tag = %s, center = %s, pos = %s, rot = %s, fps = %d, frames = %d;
const anim = Animator.animations.find(a => a.name === %s) || Animator.animations.find(a => a.selected);
if (!anim) throw new Error('no animation');
const old = Group.all.find(x => x.name === 'acorn_drop_' + tag);
if (!old) throw new Error('missing group');
const g = old;
if ((g.parent && g.parent.name) !== 'root') g.addTo('root');
g.origin = center;
const a = anim.getBoneAnimator(g);
for (const channel of ['position', 'rotation']) {
  const oldKeys = a[channel].slice();
  for (const k of oldKeys) k.remove?.();
  a[channel].splice(0, a[channel].length);
}
function put(channel, arr) {
  for (let f = 0; f <= frames; f++) {
    const k = a.createKeyframe({x:arr[f][0], y:arr[f][1], z:arr[f][2]}, f / fps, channel, false, false);
    if (!k) throw new Error('createKeyframe failed ' + tag + ' ' + channel + ' f' + f);
  }
  if (a[channel].length !== frames + 1) throw new Error('key count mismatch ' + tag + ' ' + channel + ' = ' + a[channel].length);
}
put('position', pos);
put('rotation', rot);
return {name: g.name, parent: g.parent.name || g.parent, origin: g.origin,
  position: a.position.length, rotation: a.rotation.length};
""" % (json.dumps(tag), json.dumps(rest), json.dumps(r3(pos_keys)), json.dumps(r3(rot_keys)), FPS, FRAMES, json.dumps(ANIM_NAME))
    return bb.call("execute_script", {"code": code}, timeout=60)


def export_geo():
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
        raise SystemExit("geo export failed: %r" % (str(geo_json)[:300],))
    GEO.write_text(geo_json, encoding="utf-8")
    return geo_json


def export_anim():
    code = r"""
const anim = Animator.animations.find(a => a.name === %s) || Animator.animations.find(a => a.selected);
if (!anim) throw new Error('no animation to export');
const co = AnimationCodec.getCodec(anim) || AnimationCodec.codecs.bedrock;
const compiled = co.compileAnimation(anim);
return JSON.stringify({format_version:'1.8.0', animations:{[anim.name]: compiled}});
""" % json.dumps(ANIM_NAME)
    raw = bb.call("execute_script", {"code": code}, timeout=60)
    if not isinstance(raw, str) or "animation.oak_tree" not in raw:
        raise SystemExit("animation export failed: %r" % (str(raw)[:400],))
    ANIM.write_text(raw, encoding="utf-8")
    return json.loads(raw)


def shot_png(frame, out, cam=None, size=(1200, 780)):
    cam = cam or CAMERA
    code = r"""
return (async () => {
const anim = Animator.animations.find(a => a.name === %s);
if (!anim) throw new Error('missing animation');
Timeline.playing = false;
Timeline.setTime(%s / %d);
Animator.preview();
Canvas.scene.updateMatrixWorld(true);
const pv = Preview.selected;
const cam = %s;
pv.controls.target.set(cam.t[0], cam.t[1], cam.t[2]);
pv.camera.position.set(cam.p[0], cam.p[1], cam.p[2]);
pv.camera.lookAt(cam.t[0], cam.t[1], cam.t[2]);
pv.render();
await new Promise(resolve => { const ch = new MessageChannel(); ch.port1.onmessage = () => resolve(); ch.port2.postMessage(0); });
const data = await new Promise(resolve => Screencam.advancedScreenshot(pv, {angle_preset:'view', resolution:[%d,%d], shading:true, anti_aliasing:'msaa', show_gizmos:false, show_errors:false}, resolve));
await new Promise(resolve => { const ch = new MessageChannel(); ch.port1.onmessage = () => resolve(); ch.port2.postMessage(0); });
return data.split(',').pop();
})();
""" % (json.dumps(ANIM_NAME), frame, FPS, json.dumps(cam), size[0], size[1])
    raw = bb.call("execute_script", {"code": code}, timeout=90)
    if not isinstance(raw, str) or len(raw) < 1000:
        raise SystemExit("shot failed for frame %s: %r" % (frame, str(raw)[:160]))
    out.write_bytes(base64.b64decode(raw))
    return out


CAMERA = {"t": [28, 98, 0], "p": [50.2, 117.7, 369.1]}


def install_preview_ground(center=(50, -6), radius=205, seed=20261217):
    """Preview-only meadow disc so the rigid fall is occluded below y=0.

    It is added to Canvas.scene *after* export and removed before the project
    is saved again, so it never becomes a cube, a bone or part of the export.
    """
    code = r"""
const old = Canvas.scene.getObjectByName('__oak_preview_ground');
if (old) { Canvas.scene.remove(old); old.geometry?.dispose?.(); old.material?.map?.dispose?.(); old.material?.dispose?.(); }
const c = document.createElement('canvas'); c.width = 768; c.height = 768;
const ctx = c.getContext('2d');
const grad = ctx.createRadialGradient(360, 390, 20, 384, 384, 384);
grad.addColorStop(0.00, 'rgba(163,184,132,1)');
grad.addColorStop(0.35, 'rgba(147,170,117,1)');
grad.addColorStop(0.70, 'rgba(128,152,102,1)');
grad.addColorStop(0.86, 'rgba(113,137,93,1)');
grad.addColorStop(0.95, 'rgba(101,124,85,0.55)');
grad.addColorStop(1.00, 'rgba(93,114,80,0)');
ctx.fillStyle = grad; ctx.fillRect(0, 0, 768, 768);
let s = %d;
const rnd = () => { s = (s * 1664525 + 1013904223) >>> 0; return s / 4294967296; };
for (let i = 0; i < 4600; i++) {
  const a = rnd() * Math.PI * 2, r = Math.sqrt(rnd()) * 360;
  const x = 384 + Math.cos(a) * r, y = 384 + Math.sin(a) * r;
  const fade = Math.max(0, 1 - r / 374);
  const kind = rnd();
  if (kind < 0.52) {
    ctx.fillStyle = 'rgba(188,203,152,' + (0.045 + 0.10 * rnd()) * fade + ')';
  } else if (kind < 0.9) {
    ctx.fillStyle = 'rgba(78,102,68,' + (0.05 + 0.10 * rnd()) * fade + ')';
  } else {
    ctx.fillStyle = 'rgba(162,133,84,' + (0.05 + 0.08 * rnd()) * fade + ')';
  }
  ctx.beginPath();
  ctx.ellipse(x, y, 1.2 + rnd() * 4.2, 0.5 + rnd() * 1.6, rnd() * 3.14, 0, 6.283);
  ctx.fill();
}
for (let i = 0; i < 140; i++) {
  const a = rnd() * Math.PI * 2, r = Math.sqrt(rnd()) * 330;
  const x = 384 + Math.cos(a) * r, y = 384 + Math.sin(a) * r;
  ctx.strokeStyle = 'rgba(83,112,70,0.23)';
  ctx.lineWidth = 1.6;
  ctx.beginPath(); ctx.moveTo(x, y); ctx.quadraticCurveTo(x + 2, y - 6, x + (rnd() - 0.5) * 8, y - 9 - rnd() * 5); ctx.stroke();
  ctx.strokeStyle = 'rgba(184,205,148,0.22)';
  ctx.beginPath(); ctx.moveTo(x + 2, y - 2); ctx.quadraticCurveTo(x + 5, y - 6, x + 4 + (rnd() - 0.5) * 8, y - 8 - rnd() * 4); ctx.stroke();
}
const tex = new THREE.CanvasTexture(c);
tex.flipY = false;
tex.colorSpace = THREE.SRGBColorSpace;
const mat = new THREE.MeshBasicMaterial({map: tex, transparent: true, depthWrite: true, side: THREE.DoubleSide});
const disc = new THREE.Mesh(new THREE.CircleGeometry(%s, 128), mat);
disc.rotation.x = -Math.PI / 2;
disc.position.set(%s, -0.5, %s);
disc.name = '__oak_preview_ground';
disc.renderOrder = -1;
Canvas.scene.add(disc);
return {added: true, radius: %s, y: -0.5};
""" % (seed, radius, center[0], center[1], radius)
    return bb.call("execute_script", {"code": code})


def remove_preview_ground():
    code = r"""
const old = Canvas.scene.getObjectByName('__oak_preview_ground');
if (old) {
  Canvas.scene.remove(old);
  old.geometry?.dispose?.();
  old.material?.map?.dispose?.();
  old.material?.dispose?.();
}
return !Canvas.scene.getObjectByName('__oak_preview_ground');
"""
    return bb.call("execute_script", {"code": code})


# ---------------------------------------------------------------------------
# preview composition (sky, contact sheet, GIF)
# ---------------------------------------------------------------------------

SHEET_FRAMES = [
    (0, "standing"),
    (7, "axe hit 1"),
    (16, "axe hit 2"),
    (25, "axe hit 3"),
    (32, "hinge releases"),
    (38, "tipping over"),
    (42, "picking up speed"),
    (46, "crown drags behind"),
    (50, "acorns raining"),
    (54, "about to land"),
    (57, "ground impact"),
    (60, "first bounce"),
    (64, "crown whips forward"),
    (70, "settling"),
    (76, "acorns at rest"),
    (84, "settled"),
]


def _font(name, size):
    from PIL import ImageFont
    for fn in (name, "consola.ttf", "arial.ttf"):
        try:
            return ImageFont.truetype("C:/Windows/Fonts/" + fn, size)
        except Exception:
            continue
    return ImageFont.load_default()


def make_sky(width, height):
    from PIL import Image, ImageDraw
    im = Image.new("RGB", (width, height))
    draw = ImageDraw.Draw(im)
    top = (196, 222, 240)
    bot = (246, 240, 228)
    for y in range(height):
        t = y / max(1, height - 1)
        draw.line([(0, y), (width, y)], fill=tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)))
    return im


def compose_frame(raw_path, sky):
    from PIL import Image
    im = Image.open(raw_path).convert("RGBA")
    out = sky.copy().convert("RGBA")
    out.alpha_composite(im)
    return out.convert("RGB")


def build_contact_sheet(frame_dir, out_path):
    from PIL import Image, ImageDraw
    W, H = 1200, 780
    cols, rows = 4, 4
    tw, th = 540, 351
    pad, gap, cap_h, header = 24, 14, 40, 92
    sheet_w = pad * 2 + cols * tw + (cols - 1) * gap
    sheet_h = header + pad + rows * (th + cap_h) + (rows - 1) * gap + pad
    bg = (16, 23, 30)
    fg = (232, 239, 236)
    muted = (150, 168, 160)
    sheet = Image.new("RGB", (sheet_w, sheet_h), bg)
    d = ImageDraw.Draw(sheet)
    f_title = _font("segoeuib.ttf", 34)
    f_sub = _font("segoeui.ttf", 19)
    f_cap = _font("consolab.ttf", 22)
    d.text((pad, 20), "OAK TREE  /  FELLED", font=f_title, fill=fg)
    sub = "3.5 s  ·  24 fps  ·  84 frames  ·  GeckoLib animation"
    w_sub = d.textlength(sub, font=f_sub)
    d.text((sheet_w - pad - w_sub, 30), sub, font=f_sub, fill=muted)
    d.line([(pad, header - 4), (sheet_w - pad, header - 4)], fill=(52, 68, 64), width=2)
    sky = make_sky(W, H)
    for i, (frame, note) in enumerate(SHEET_FRAMES):
        r, c = divmod(i, cols)
        x = pad + c * (tw + gap)
        y = header + pad + r * (th + cap_h + gap)
        im = compose_frame(frame_dir / ("f%03d.png" % frame), sky).resize((tw, th), Image.LANCZOS)
        sheet.paste(im, (x, y))
        d.rectangle([x, y + th, x + tw - 1, y + th + cap_h - 1], fill=(24, 34, 42))
        label = "f%02d · %.2f s · %s" % (frame, frame / FPS, note)
        d.text((x + 12, y + th + 8), label, font=f_cap, fill=fg)
    sheet.save(out_path, optimize=True)
    return out_path


def build_gif(frame_dir, out_path, size=(960, 624)):
    from PIL import Image
    W, H = 1200, 780
    sky = make_sky(W, H)
    frames = []
    for f in range(FRAMES + 1):
        im = compose_frame(frame_dir / ("f%03d.png" % f), sky).resize(size, Image.LANCZOS)
        frames.append(im.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
    frames[0].save(
        out_path, save_all=True, append_images=frames[1:], duration=42, loop=0,
        optimize=True, disposal=2,
    )
    return out_path


def render_preview_assets(frame_dir):
    from PIL import Image
    frame_dir.mkdir(exist_ok=True)
    for old in frame_dir.glob("f*.png"):
        old.unlink()
    # Capture from a cleanly reloaded copy of the saved rig. Rendering in the
    # same session that just created the bones can leave newly-created mesh
    # transforms stale in the offscreen screenshot for a short while.
    res = bb.call("load_project", {"path": BBM.as_posix()}, timeout=60)
    print("reloaded rigged project for preview:", res)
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
""" % json.dumps(ANIM_NAME)})
    print("installing preview meadow:", install_preview_ground())
    try:
        for f in range(FRAMES + 1):
            shot_png(f, frame_dir / ("f%03d.png" % f))
    finally:
        print("preview meadow removed:", remove_preview_ground())
    print("rendered", FRAMES + 1, "raw frames")
    sky = make_sky(1200, 780)
    poster = compose_frame(frame_dir / "f042.png", sky)
    poster.save(DIR / "oak_tree_felling_poster.png", optimize=True)
    sheet = build_contact_sheet(frame_dir, DIR / "oak_tree_felling_sheet.png")
    print("sheet:", sheet, sheet.stat().st_size)
    gif = build_gif(frame_dir, DIR / "oak_tree_felling.gif")
    print("gif:", gif, gif.stat().st_size)


# ---------------------------------------------------------------------------
# physics for detached acorns
# ---------------------------------------------------------------------------


def simulate(name, samples, rest):
    rng = random.Random("oak:" + name)
    desired = RELEASES[name]
    # choose a release frame at/near desired with enough height
    fr = desired
    best = None
    for cand in range(max(1, desired - 8), min(desired + 9, 56)):
        y = samples["pos"][cand][1]
        if y < 22:
            continue
        # prefer frames where the tree is not yet too tilted (y > 40)
        score = abs(cand - desired) + (0 if y > 45 else 3)
        if best is None or score < best[0]:
            best = (score, cand)
    if best is not None:
        fr = best[1]

    P = samples["pos"]
    C_rest = rest
    pos_keys = []
    for f in range(fr + 1):
        Pw = P[f]
        pos_keys.append([Pw[0] - C_rest[0], Pw[1] - C_rest[1], Pw[2] - C_rest[2]])

    p = list(P[fr])
    # inherit a portion of the branch's velocity at the moment of release
    f0 = max(0, fr - 1)
    f1 = min(FRAMES, fr + 1)
    pv = [(P[f1][k] - P[f0][k]) / ((f1 - f0) * DT) for k in range(3)]
    v = [
        0.34 * pv[0] + rng.uniform(-14, 14),
        min(22.0, 0.22 * pv[1] + rng.uniform(2, 16)),
        0.34 * pv[2] + rng.uniform(-14, 14),
    ]
    # horizontal drift keeps drops from falling through the trunk line
    radial = [p[0] - 0, p[2] - 0]
    rn = math.hypot(radial[0], radial[1]) or 1.0
    push = rng.uniform(8, 20)
    v[0] += radial[0] / rn * push
    v[2] += radial[1] / rn * push

    landed = None
    land_vy = 0.0
    land_frame = None
    baked_world = list(pos_keys)
    for f in range(fr + 1, FRAMES + 1):
        if landed is None:
            v[1] -= GRAVITY * DT
            p[0] += v[0] * DT
            p[1] += v[1] * DT
            p[2] += v[2] * DT
            if p[1] <= GROUND_Y and v[1] < 0:
                p[1] = GROUND_Y
                landed = f
                land_frame = f
                land_vy = -v[1]
                if land_vy > 58:
                    v[1] = land_vy * 0.24
                else:
                    v[1] = 0.0
                v[0] *= 0.5
                v[2] *= 0.5
        else:
            if abs(v[1]) > 1e-6 or p[1] > GROUND_Y:
                v[1] -= GRAVITY * DT
                p[0] += v[0] * DT
                p[1] += v[1] * DT
                p[2] += v[2] * DT
                if p[1] <= GROUND_Y and v[1] < 0:
                    p[1] = GROUND_Y
                    v[1] = -v[1] * 0.24 if -v[1] > 28 else 0.0
                    v[0] *= 0.45
                    v[2] *= 0.45
            else:
                p[1] = GROUND_Y
                v = [0.0, 0.0, 0.0]
        pos_keys.append([p[0] - C_rest[0], p[1] - C_rest[1], p[2] - C_rest[2]])

    # rotation: while attached, bake the sampled world orientation.  After
    # release, tumble smoothly to a resting orientation with the stem lying
    # roughly sideways so nothing pokes into the ground.
    R = samples["rot"]
    rot_keys = []
    for f in range(fr + 1):
        rot_keys.append(list(R[f]))
    # landing time for spin progress (estimated fall if never lands by end)
    t_land = (land_frame if land_frame is not None else min(FRAMES, fr + 22)) / FPS
    t_rel = fr / FPS
    span = max(t_land - t_rel, 0.15)
    rx_final = rng.choice([-1, 1]) * rng.uniform(62, 108)
    ry_final = rng.uniform(0, 360) + 360 * rng.choice([0, 1])
    rz_final = rng.uniform(-28, 28)
    start_rot = R[fr]
    for f in range(fr + 1, FRAMES + 1):
        u = min(1.0, max(0.0, ((f / FPS) - t_rel) / span))
        # ease-out spin (fast at first, slower near landing)
        e = 1.0 - (1.0 - u) ** 1.7
        rot_keys.append([
            start_rot[0] + (rx_final - start_rot[0]) * e,
            start_rot[1] + (ry_final - start_rot[1]) * e,
            start_rot[2] + (rz_final - start_rot[2]) * e,
        ])
    return {
        "tag": name,
        "fr": fr,
        "pos_keys": pos_keys,
        "rot_keys": rot_keys,
        "land_frame": land_frame,
        "start": P[fr],
    }


# ---------------------------------------------------------------------------
# main
# ---------------------------------------------------------------------------


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-reload", action="store_true", help="use the currently loaded project")
    ap.add_argument("--shots", action="store_true", help="render preview frames and contact sheet")
    ap.add_argument("--gif", action="store_true", help="also render a GIF preview")
    args = ap.parse_args()

    if not args.no_reload:
        res = bb.call("load_project", {"path": (BASE_BBM if BASE_BBM.exists() else BBM).as_posix()}, timeout=60)
        print("loaded clean base:", res)
        st = bb.call("execute_script", {"code": "return Group.all.map(g => [g.name, g.children.length]);"})
        print("base groups:", st)

    rig = build_rig()
    print("rig:", rig)

    drops = build_drop_groups(list(RELEASES))
    print("drop groups:", [(d["tag"], [round(x, 2) for x in d["origin"]]) for d in drops])

    spec = {
        "tree_fall": {"rotation": {"x": bake(hermite(FALL_X)), "y": bake(hermite(FALL_Y)), "z": bake(hermite(FALL_Z))}},
        "leaves_crown": {"rotation": {"x": bake(hermite(CROWN_X)), "y": bake(hermite(CROWN_Y)), "z": bake(hermite(CROWN_Z))}},
        "acorns": {"rotation": {"x": bake(hermite(ACORN_X)), "y": [0.0] * (FRAMES + 1), "z": bake(hermite(ACORN_Z))}},
    }
    print("base animation:", build_base_animation(spec))

    sample_res = sample_drops(list(RELEASES))
    samples = sample_res["samples"]
    rests = sample_res["rests"]
    # sanity: at rest, localToWorld(C) == C
    for tag, C in rests.items():
        wr = sample_res["worldAtRest"][tag]
        if max(abs(wr[i] - C[i]) for i in range(3)) > 1e-3:
            raise SystemExit("rest transform mismatch %s: %s vs %s" % (tag, wr, C))
    print("rest transforms validated")
    for tag in RELEASES:
        sm = samples[tag]["pos"]
        print("  attached %-18s rest y=%.1f  y@f0=%.1f y@f20=%.1f y@f30=%.1f y@f40=%.1f" % (
            tag, rests[tag][1], sm[0][1], sm[20][1], sm[30][1], sm[40][1]))

    baked = {}
    for name in RELEASES:
        r = simulate(name, samples[name], rests[name])
        baked[name] = r
        start = r["start"]
        lands = r["land_frame"]
        end = r["pos_keys"][-1]
        print("  drop %-18s release f%02d t=%.2fs start=(%.1f,%.1f,%.1f) land=%s rest_pos=(%.1f,%.1f,%.1f)" % (
            name, r["fr"], r["fr"] / FPS, start[0], start[1], start[2],
            ("f%02d" % lands) if lands is not None else "still-air",
            end[0] + rests[name][0], end[1] + rests[name][1], end[2] + rests[name][2]))
        info = bake_drop_animation(name, rests[name], r["pos_keys"], r["rot_keys"])
        if info["position"] != FRAMES + 1 or info["rotation"] != FRAMES + 1 or info["parent"] != "root":
            raise SystemExit("drop bake mismatch %s: %s" % (name, info))
    print("baked %d detached acorns" % len(baked))

    # final selection, save and export
    bb.call("save_project", {"path": BBM.as_posix()}, timeout=180)
    print("saved", BBM)
    geo_json = export_geo()
    print("exported geo bytes:", len(geo_json))
    anim_json = export_anim()
    print("exported anim bytes:", ANIM.stat().st_size)
    b = anim_json["animations"][ANIM_NAME].get("bones", {})
    print("animation bones:", {k: {c: len(v.get(c, {})) for c in v if c in ("rotation", "position", "scale")} for k, v in b.items()})

    # preview frames / poster / sheet / gif (preview-only meadow is removed
    # before the project is saved again)
    if args.shots or args.gif:
        render_preview_assets(TMP / "oak_anim_final")

    # leave the project in animate mode with the felling animation selected
    code = r"""
if (Modes && Modes.options && Modes.options.animate) Modes.options.animate.select();
const anim = Animator.animations.find(a => a.name === %s);
if (anim) { anim.select(); anim.showInTimeline?.(); }
Timeline.setTime(0);
Animator.preview();
Canvas.updateAll();
return {mode: Format.id, anim: anim && anim.name, keys: anim && Object.values(anim.animators).reduce((n,a)=>n+a.rotation.length+a.position.length+a.scale.length,0)};
""" % json.dumps(ANIM_NAME)
    print("final state:", bb.call("execute_script", {"code": code}))
    bb.call("save_project", {"path": BBM.as_posix()}, timeout=180)


if __name__ == "__main__":
    main()
