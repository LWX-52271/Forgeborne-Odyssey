import json
from zipfile import ZipFile
from build import ASSETS, ROOT, export, require


def resources(old, new, cfg):
    prefix="assets/forgeborneodyssey/"
    parts=cfg["blocks"]
    allowed=set(cfg.get("extra_resources",[]))
    allowed.update(prefix+folder+part+".json" for folder in ("blockstates/","models/block/") for part in parts)
    if parts:
        for lang in ("zh_cn","en_us"):
            path=prefix+f"lang/{lang}.json"
            allowed.add(path)
            labels=json.loads(new.read(path))
            require(labels==json.loads((ASSETS/f"lang/{lang}.json").read_text("utf8")),path)
            for part in parts:
                labels.pop("block.forgeborneodyssey."+part)
            require(labels==json.loads(old.read(path)),f"unrelated translations changed: {lang}")
    actual={k for k in set(old.namelist())|set(new.namelist())
            if k.startswith(("assets/","data/")) and
            (k not in old.NameToInfo or k not in new.NameToInfo or old.read(k)!=new.read(k))}
    require(actual==allowed,f"unexpected or missing asset changes: {sorted(actual ^ allowed)[:5]}")
    for path in allowed:
        require(new.read(path)==(ROOT/"src/main/resources"/path).read_bytes(),f"stale resource: {path}")
    return len(actual)


def verify(base, target, cfg, work, classes, records):
    package="com/lwx/forgeborneodyssey/"
    with ZipFile(base) as old, ZipFile(target) as new:
        require(new.testzip() is None,"bad JAR checksum")
        for name in cfg["protected"]:
            key=package+"world/xia/"+name+".class"
            require(new.read(key)==old.read(key),f"protected class changed: {name}")
        if "runtime_changes" in cfg:
            expected={package+name+".class" for name in cfg["runtime_changes"]}
            actual={k for k in set(old.namelist())|set(new.namelist())
                    if k.startswith(package) and k.endswith(".class") and
                    (k not in old.NameToInfo or k not in new.NameToInfo or old.read(k)!=new.read(k))}
            require(actual==expected,f"unexpected or missing runtime changes: {sorted(actual ^ expected)}")
        if cfg.get("generation_protection"):
            mixins=json.loads(new.read("forgeborneodyssey.mixins.json"))["mixins"]
            refmap=new.read("forgeborneodyssey.refmap.json")
            for name in ("XiaSurfaceMixin","XiaStructureMixin"):
                require(name in mixins and name.encode() in refmap,f"missing generation mixin mapping: {name}")
        for part in cfg["blocks"]:
            require(part.encode() in new.read(package+"core/registration/ModBlocks.class"),part)
        if cfg.get("gates"):
            for name in ("blocks/XiaGateBlock","blocks/XiaGateBlock$Controller","blocks/XiaGateEntity",
                    "blocks/XiaGateItem","blocks/XiaGateWing","blocks/GateRemovalQueue","client/render/XiaGateRenderer",
                    "client/render/XiaGateRenderer$Model","mixin/XiaTreeMixin","world/xia/CapitalProtection","world/xia/GateLayout"):
                require(package+name+".class" in new.namelist(),name)
            mix="forgeborneodyssey.mixins.json"
            require(new.read(mix)==(ROOT/"src/main/resources"/mix).read_bytes(),"mixins")
            require("XiaTreeMixin" in json.loads(new.read(mix))["mixins"],"missing tree mixin")
            require(b"XiaTreeMixin" in new.read("forgeborneodyssey.refmap.json"),"tree refmap")
            for tag in ("lang/en_us.json","lang/zh_cn.json"):
                path="assets/forgeborneodyssey/"+tag
                a,b=json.loads(old.read(path)),json.loads(new.read(path))
                require((a==b if cfg.get("repairs") else len(b)==len(a)+6 and a.items()<=b.items()),tag)
            tag="data/minecraft/tags/blocks/wooden_doors.json"
            a,b=json.loads(old.read(tag)),json.loads(new.read(tag))
            if cfg.get("repairs"):
                require(b"XiaSurfaceMixin" in new.read("forgeborneodyssey.refmap.json"),"surface refmap")
                for name in ("world/CapitalGuard","mixin/XiaSurfaceMixin","world/xia/CapitalRepairs"):
                    require(package+name+".class" in new.namelist(),name)
                for path in cfg["extra_resources"]:
                    model=json.loads(old.read(path))
                    if cfg.get("boundary_culling"):
                        from cull_faces import mark
                        require(mark(model) > 0, path)
                    else:
                        model["ambientocclusion"]=True
                    require(model==json.loads(new.read(path)),path)
            else: a["values"]+=["forgeborneodyssey:xia_gate","forgeborneodyssey:xia_gate_part"]
            require(a==b,tag)
        count=resources(old,new,cfg)
    for seed,record in records.items():
        _, packed=export(classes,target,seed,work,"package")
        require(packed==record,f"JAR differs from audited source for seed {seed}")
    return count
