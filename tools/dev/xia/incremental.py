"""Only reuse pure blueprint checks. Generation, model and package checks stay live."""
import json
import sys
from zipfile import ZipFile

import numpy as np

from build import ASSETS, CACHE, DEV, HERE, digest, fingerprint, require
from receipts import key, read, save

LIMIT = 32768


class Positions:
    """Bound both memory and the on-disk receipt for city-wide work."""
    def __init__(self):
        self.points = []

    def __call__(self, x, y, z):
        if self.points is None:
            return
        if len(self.points) + len(y) > LIMIT:
            self.points = None
            return
        self.points.extend([int(x), int(b), int(c)] for b,c in zip(y,z))


def checks_signature():
    scripts = [*(HERE/name for name in ("pipeline.py","build.py","incremental.py","compare.py",
               "receipts.py","validate.py","regression.py","gate_check.py","refine_check.py","support_check.py")),
               DEV/"xia_hall_check.py", DEV/"xia_render/blueprint.py"]
    return key([fingerprint(scripts), sys.version, np.__version__])


def seed_key(stage, seed, cfg, old, new, signature):
    # These checks read the exported states, QA metrics, stage policies and scripts only.
    rules = {k:v for k,v in cfg.items() if k not in ("title","views","labels","crop")}
    return key([stage, seed, rules, old, new, signature])


def seed_checks(stage, seed, work, cfg, before, after, signature, allow_cache, report):
    from xia_render.blueprint import load_blueprint
    from compare import compare
    import validate

    old_path, old_stats = before
    path, stats = after
    identity = seed_key(stage, seed, cfg, old_stats, stats, signature)
    receipt = CACHE/"qa-v2"/(identity + ".json")
    result = read(receipt, identity) if allow_cache else None
    if result is not None:
        report["qa_hits"].append(seed)
        return result
    old, new = load_blueprint(old_path), load_blueprint(path)
    if stage == "refine1":
        from refine_check import check_changes
        check_changes(old, new)
    projected = new
    if cfg.get("gates"):
        from gate_check import audit
        if cfg.get("repairs"):
            from gate_check import legacy_view, repair_checks
            repair_checks(old,new,cfg.get("support_repairs",False))
            projected = audit(legacy_view(new),new,stage)
        else:
            projected = audit(old, new, stage)
    positions = Positions()
    count = compare(old, new, cfg["boxes"], positions)
    result = {"count":count, "points":positions.points}
    if cfg.get("ridge_support"):
        ridge_ids=[i for i,k in enumerate(new.palette) if k.startswith("forgeborneodyssey:field_ridge[")]
        farmland_ids=[i for i,k in enumerate(new.palette) if k.startswith("minecraft:farmland[")]
        x,z,y=np.where(np.isin(new.grid,ridge_ids))
        require(len(x)>0 and np.all(y>0), "missing field ridges or base layer")
        require(np.all(np.isin(new.grid[x,z,y-1],farmland_ids)), "field ridge without farmland")
        result["field_ridges"]=len(x)
    if cfg.get("support_repairs"):
        from support_check import audit, plant_moves
        result["support_audit"]=audit(new)
        result["plant_moves"]=plant_moves(old,new)
    if cfg.get("pottery"):
        validate.preserved_positions(old, new if cfg.get("repairs") else projected, stage)
    validate.check(work, seed, projected, path, stats, cfg)
    save(receipt, identity, result)
    return result


def source_grid(work, classes, allow_cache, report):
    """The Java harnesses produce deterministic text plus two or three map images."""
    import shutil
    from build import ROOT, jdk
    from check_grid import audit_grid
    root = ROOT/"src/main/resources/data/forgeborneodyssey/worldgen"
    inputs = [*classes.rglob("*.class"), *HERE.glob("*.java"), HERE/"check_grid.py",
              HERE/"incremental.py", HERE/"receipts.py", HERE/"build.py",
              *(root/section/(name+".json") for section in ("structure","structure_set")
                for name in ("xia_capital","xia_district"))]
    identity = key([work.name, fingerprint(inputs), jdk("java")])
    folder = CACHE/"grid-v2"/identity
    stamp = folder/"ok.json"
    result = read(stamp, identity) if allow_cache else None
    if result and all((folder/f).is_file() and digest(folder/f)==sha for f,sha in result["maps"].items()):
        for f in result["maps"]:
            shutil.copyfile(folder/f,work/f)
        report["grid_hit"] = True
        return result["lines"]
    report["grid_hit"] = False
    lines = audit_grid(work, classes)
    maps = ["grade-42.png","grade-2026.png"]
    if work.name in ("vegetation1","gate1","gate2","gatecheck1","repair1","repair2","repair3","repair4","repair5","final119"):
        maps.append("protection.png")
    folder.mkdir(parents=True,exist_ok=True)
    for f in maps:
        shutil.copyfile(work/f,folder/f)
    save(stamp,identity,{"lines":lines,"maps":{f:digest(work/f) for f in maps}})
    return lines


def cameras(cfg):
    camera = json.loads((DEV/cfg["views"]).read_text("utf-8-sig"))
    names = [v["name"] for v in camera["views"]]
    import re
    require(names and len(set(n.lower() for n in names)) == len(names) == len(cfg["labels"]),
            "views/labels mismatch or duplicate view name")
    require(all(re.fullmatch("[a-zA-Z0-9_-]+", n) for n in names), "invalid view name")
    return camera


def assets_changed(base):
    # A changed texture/model may be shared by blocks outside the edit boxes.
    root = ASSETS.parent
    current = {p.relative_to(root.parent).as_posix():p for p in root.rglob("*") if p.is_file()}
    with ZipFile(base) as jar:
        names = {k for k in jar.namelist() if k.startswith("assets/") and not k.endswith("/")}
        return names != current.keys() or any(jar.read(k) != p.read_bytes() for k,p in current.items())


def in_frame(points, view, cfg):
    # Preview hint only. Pad by two blocks for adjacent faces, foundations and eaves.
    eye = np.asarray(view["eye"], float)
    f = np.asarray(view["target"], float) - eye
    up = np.asarray(view.get("up", cfg.get("up", [0,1,0])), float)
    right = np.cross(f, up)
    if not np.isfinite([eye, f, up]).all() or min(np.linalg.norm(right),np.linalg.norm(f)) < 1e-8:
        return True
    f /= np.linalg.norm(f)
    right /= np.linalg.norm(right)
    local = (points + .5 - eye) @ np.stack((right,np.cross(right,f),f)).T
    depth = local[:,2]
    aspect = cfg.get("width",1600) / cfg.get("height",900)
    ortho = float(view.get("ortho",0) or 0)
    if ortho > 0:
        height, valid = ortho, True
    else:
        fov = float(view.get("fov",cfg.get("fov",50)))
        if not 0 < fov < 180:
            return True
        height = np.maximum(0, depth+2) * np.tan(np.deg2rad(fov*.5))
        valid = depth >= -2
    return bool(np.any(valid & (abs(local[:,0]) <= height*aspect+2) & (abs(local[:,1]) <= height+2)))


def priorities(camera, results, names):
    # Close-up review order only. Never use target distance to suppress a camera.
    if not names or any(r["points"] is None for r in results):
        return []
    points = np.asarray([p for r in results for p in r["points"]],float)
    if not points.size:
        return []
    ranked = []
    for view in camera["views"]:
        if view["name"] in names and in_frame(points,view,camera):
            target = np.asarray(view["target"])
            score = np.min(np.linalg.norm(points+.5-target,axis=1))
            score += .12*np.linalg.norm(np.asarray(view["eye"])-target)
            ranked.append((score,view["name"]))
    return [name for _,name in sorted(ranked)[:3]]


def select(camera, results, crop, base):
    views = camera["views"]
    names = [v["name"] for v in views]
    if any(v["points"] is None for v in results):
        return names, "大范围变更，全部机位"
    if assets_changed(base):
        return names, "渲染资源变化，全部机位"
    points = np.asarray([p for r in results for p in r["points"]], float)
    if not points.size:
        return [], "蓝图与渲染资源均无变化，跳过建筑预览"
    x,z,xx,zz = crop
    if np.any((points[:,0]<x)|(points[:,0]>xx)|(points[:,2]<z)|(points[:,2]>zz)):
        return names, "存在裁剪区外变更，需复核机位覆盖"
    hits = [v["name"] for v in views if in_frame(points,v,camera)]
    if not hits:
        return names, "没有机位直接覆盖变动，需复核机位覆盖"
    return hits, "两种子变动格视锥筛选，未模拟间接光影"

