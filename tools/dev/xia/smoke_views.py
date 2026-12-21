"""Optional local GPU smoke check, using a small crop of a real approved preview."""
import json
import sys
import tempfile
from pathlib import Path
from unittest.mock import patch

from build import ASSETS, CACHE, DEV, OUT, digest, fingerprint, require
from compare import crop
from view_cache import cached_render

sys.path.insert(0, str(DEV))
from xia_render.blueprint import load_blueprint


def main():
    source = OUT/"gatecheck1"/"after.bin"
    original = load_blueprint(source)
    config = json.loads((DEV/"xia_gate_all_views.json").read_text("utf8"))
    views = [v for v in config["views"] if v["name"] in ("palace_pair","palace_back")]
    require(len(views)==2,"missing palace views")
    camera = dict(config,views=views,width=384,height=216)
    resources = fingerprint(p for p in ASSETS.parent.rglob("*") if p.is_file())
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp, patch("view_cache.CACHE",Path(tmp)/"pool"):
        def check(stage, hits):
            work = Path(tmp)/stage
            work.mkdir(exist_ok=True)
            crop(original,[-78,-150,-58,-129],work/"after.bin")
            names = [v["name"] for v in views]
            actual = cached_render(work,{"views":"xia_gate_all_views.json"},camera,names,"after",resources)
            require(actual==hits,(stage,actual,hits))
            return [digest(work/"after"/(n+".png")) for n in names]
        cold = check("cold",0)
        require(check("reuse",2)==cold,"cross-stage pixel drift")
        views[0]["fov"] += 9
        edited = check("edit",1)
        require(edited[0]!=cold[0] and edited[1]==cold[1],"wrong view invalidated")
        files=list((Path(tmp)/"pool").glob("views-v2/*/view.png"))
        require(len(files)==3,"unexpected cache contents")
        image=next(p for p in files if digest(p)==edited[0])
        image.write_bytes(b"truncated")
        require(check("repair",1)==edited,"failed to restore the damaged view")
    print("PASS two cameras | cold 0/2 | reuse 2/2 | edited 1/2 | damaged 1/2")


if __name__=="__main__":
    main()

