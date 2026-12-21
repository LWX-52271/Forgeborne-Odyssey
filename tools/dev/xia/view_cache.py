"""Reuse individual verified camera renders; batch only misses through the original worker."""
from pathlib import Path
import json
import shutil
import sys
import tempfile

from build import CACHE, DEV, HERE, OUT, digest, fingerprint, require, write_json
from receipts import key, read, save
from render import render


def prepare_crop(path, area, out):
    from compare import crop
    from xia_render.blueprint import load_blueprint
    identity = key([digest(path),area,digest(HERE/"compare.py"),digest(DEV/"xia_render/blueprint.py")])
    stamp = out.with_suffix(".crop.json")
    if out.is_file() and read(stamp,identity)==digest(out):
        return
    crop(load_blueprint(path),area,out)
    save(stamp,identity,digest(out))


def assemble(work, names, labels, title, baseline, stage):
    from preview import preview
    inputs = [digest(work/side/"cache.json") for side in ("before","after")]
    identity = key([inputs,names,labels,title,baseline,stage,digest(HERE/"preview.py")])
    stamp = work/"comparison.json"
    files = [work/"overview.jpg",work/"compare.html"]
    if all(p.is_file() for p in files) and read(stamp,identity)==[digest(p) for p in files]:
        return
    preview(work,names,labels,title,baseline,stage)
    save(stamp,identity,[digest(p) for p in files])


def identities(scene, camera):
    defaults = {k:v for k,v in camera.items() if k != "views"}
    return {v["name"]:key([scene, defaults, v]) for v in camera["views"]}


def load_view(folder, identity):
    item = read(folder/"ok.json", identity)
    image = folder/"view.png"
    if item and image.is_file() and digest(image) == item["png"]:
        return item
    return None


def store_view(folder, identity, image, view, header):
    folder.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=folder) as scratch:
        tmp = Path(scratch)/"view.png"
        shutil.copyfile(image,tmp)
        item = {"png":digest(tmp),"view":view,"header":header}
        tmp.replace(folder/"view.png")
        save(folder/"ok.json",identity,item)
    return item


def legacy(work, side, cfg, names, scene, scripts, jars):
    """Read a v1 stage only when its full original render key AND every output still match."""
    config = DEV/cfg["views"]
    expected = [scene[0],scene[1],fingerprint([config,*scripts]),*jars,digest(HERE/"render.py")]
    # Restrict lookup to the original stage, never traverse all historical previews.
    dest = OUT/work.name/side
    try:
        stamp = json.loads((dest/"cache.json").read_text("utf8"))
        if not isinstance(stamp,list) or len(stamp)!=2 or stamp[0]!=expected:
            return None
        files = [dest/"manifest.json",*[dest/(n+".png") for n in names]]
        if fingerprint(files)!=stamp[1]:
            return None
        manifest = json.loads(files[0].read_text("utf8"))
        if [v["name"] for v in manifest["views"]]!=names or manifest.get("errors"):
            return None
        return dest, manifest
    except (ValueError, OSError, KeyError, TypeError):
        return None


def batch(work, cfg, camera, side, resources, jar, missing, scratch):
    only = {**camera,"views":[v for v in camera["views"] if v["name"] in missing]}
    config = scratch/"cameras.json"
    write_json(config,only)
    shutil.copyfile(work/(side+".bin"),scratch/(side+".bin"))
    try:
        names = render(scratch,{**cfg,"views":str(config),"labels":missing},side,resources,jar)
        require(names==missing,"camera order changed")
        manifest = json.loads((scratch/side/"manifest.json").read_text("utf8"))
        require(not manifest.get("errors"),"renderer errors")
        return scratch/side, manifest
    finally:
        log = scratch/(side+"-render.log")
        if log.is_file():
            shutil.copyfile(log,work/log.name)


def cached_render(work,cfg,camera,names,side,resources,jar=None):
    from xia_capital_render import _find_client_jar
    client = _find_client_jar(None)
    jars = [digest(p) for p in [client,client.with_name("client-extra.jar")] if p.is_file()]
    scripts = [DEV/"xia_capital_render.py",*sorted(DEV.glob("xia_render/*.py"))]
    dump = work/(side+".bin")
    scene = [digest(dump),resources,side,"fast",jars,sys.version,
             fingerprint([*scripts,HERE/"render.py",HERE/"view_cache.py",HERE/"receipts.py"])]
    ids = identities(scene,camera)
    root = CACHE/"views-v2"
    items = {n:load_view(root/ids[n],ids[n]) for n in names}
    missing = [n for n in names if items[n] is None]
    hits = len(names)-len(missing)
    if missing:
        with tempfile.TemporaryDirectory(dir=work) as tmp:
            seed = legacy(work,side,cfg,list(ids),scene,scripts,jars)
            if seed is not None:
                hits += len(missing)
                source,manifest = seed
            else:
                source,manifest = batch(work,cfg,camera,side,resources,jar,missing,Path(tmp))
            rows = {v["name"]:v for v in manifest["views"]}
            header = {k:v for k,v in manifest.items() if k not in ("views","config","dump")}
            for n in missing:
                items[n] = store_view(root/ids[n],ids[n],source/(n+".png"),rows[n],header)
    dest = work/side
    dest.mkdir(exist_ok=True)
    for n in names:
        path = dest/(n+".png")
        if not path.is_file() or digest(path)!=items[n]["png"]:
            shutil.copyfile(root/ids[n]/"view.png",path)
            require(digest(path)==items[n]["png"],f"render changed during copy: {n}")
    manifest = dict(items[names[0]]["header"],dump=str(dump),config=str(DEV/cfg["views"]),
                    views=[items[n]["view"] for n in names],assembled=True)
    write_json(dest/"manifest.json",manifest)
    write_json(dest/"cache.json",{n:[ids[n],items[n]["png"]] for n in names})
    return hits

