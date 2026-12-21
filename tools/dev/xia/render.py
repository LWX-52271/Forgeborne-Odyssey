"""Reuse renders only when camera, blueprint, renderer and assets still match."""
import json
import re
import sys
from build import ROOT, CACHE, DEV, PY, digest, fingerprint, require, run, write_json


def render(work, cfg, side, resources, jar=None):
    from xia_capital_render import _find_client_jar
    client = _find_client_jar(None)
    config = DEV/cfg["views"]
    names = [v["name"] for v in json.loads(config.read_text("utf8"))["views"]]
    require(len(names)==len(set(names))==len(cfg["labels"]) and names, "views/labels mismatch")
    require(all(re.fullmatch(r"[a-zA-Z0-9_-]+", n) for n in names), "invalid view name")
    dump = work/(side+".bin")
    dest = work/side
    manifest = dest/"manifest.json"
    script = DEV/"xia_capital_render.py"
    deps = [config,script,*sorted((DEV/"xia_render").glob("*.py"))]
    vanilla = [client,client.with_name("client-extra.jar")]
    key = [digest(dump),resources,fingerprint(deps),*[digest(p) for p in vanilla if p.is_file()]]
    key.append(digest(DEV/"xia/render.py"))
    stamp = dest/"cache.json"
    files = [manifest,*[dest/(n+".png") for n in names]]
    if stamp.exists() and all(p.is_file() for p in files):
        if json.loads(stamp.read_text()) == [key,fingerprint(files)]:
            return names
    stamp.unlink(missing_ok=True)
    cmd = [*PY, __file__, "--dump",dump,"--config",config,"--out-dir",dest,
           "--quality","fast","--client-jar",client]
    if jar:
        cmd += ["--mod-jar",jar]
    run(work/(side+"-render.log"),cmd)
    report=json.loads(manifest.read_text("utf8"))
    require([v["name"] for v in report["views"]]==names,"renderer did not emit all views")
    assets=report["assets"]
    require(not (assets["models_missing"] or assets["blockstates_missing"]),str(manifest))
    for warning in assets["warnings"]:
        core = re.fullmatch(r"no geometry for state 'forgeborneodyssey:village_core' \((\d+) blocks skipped\)",warning)
        if core:
            # VillageCoreBlock inherits RenderShape.INVISIBLE from SettlementCoreBlock.
            from zipfile import ZipFile
            from xia_render.blueprint import load_blueprint
            import numpy as np
            bp = load_blueprint(str(dump))
            key_id = next(i for i,k in enumerate(bp.palette) if k=="forgeborneodyssey:village_core")
            require(np.count_nonzero(bp.grid == key_id)==int(core[1])==1,"unexpected village core count")
            def asset(rel):
                path="assets/forgeborneodyssey/"+rel+".json"
                if jar:
                    with ZipFile(jar) as archive:
                        return json.loads(archive.read(path))
                return json.loads((ROOT/"src/main/resources"/path).read_text("utf8"))
            require(asset("blockstates/village_core")=={"variants":{"":{"model":"forgeborneodyssey:block/settlement_core"}}}
                    and asset("models/block/settlement_core")=={"textures":{},"elements":[]},
                    "unexpected village core model")
            continue
        if not re.fullmatch(r"no geometry for state 'forgeborneodyssey:(settlement_core|xia_furnace_bellows\[facing=north,part=1\])' \(\d+ blocks skipped\)", warning):
            raise ValueError(warning)
    write_json(stamp,[key,fingerprint(files)])
    return names


if __name__ == "__main__":
    # Load the matching native extensions before the legacy .pydeps directory.
    import runpy
    local = CACHE.parent.parent / ("py%d%d" % sys.version_info[:2])
    if local.is_dir():
        sys.path.append(str(local))
    import moderngl, glcontext
    sys.argv[0] = str(DEV/"xia_capital_render.py")
    runpy.run_path(sys.argv[0],run_name="__main__")
