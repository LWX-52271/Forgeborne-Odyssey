import json
from zipfile import ZipFile
from build import ROOT, HERE, run, require

def audit_grid(work, artifact):
    prefix="data/forgeborneodyssey/worldgen/"
    def check(read):
        def get(key):
            return json.loads(read(prefix+key+".json"))
        main=get("structure/xia_capital")
        require(get("structure/xia_district")==dict(main,district=True),"district settings")
        require(get("structure_set/xia_district")=={
            "structures":[{"structure":"forgeborneodyssey:xia_district","weight":1}],
            "placement":{"type":"forgeborneodyssey:xia_district"}},"district placement")
        require(get("structure_set/xia_capital")=={
            "structures":[{"structure":"forgeborneodyssey:xia_capital","weight":1}],
            "placement":dict(type="minecraft:random_spread",spacing=80,separation=70,
                             spread_type="linear",salt=63190517,frequency=1.0)},"anchor placement")
    if artifact.is_file():
        with ZipFile(artifact) as jar:
            check(jar.read)
            for name in ["XiaCapitalPiece","XiaCapitalStructure","XiaDistrictPlacement"]:
                code=jar.read("com/lwx/forgeborneodyssey/world/"+name+".class")
                require(b"CapitalGrid" in code,name)
            names=[n[:-6].replace("/",".") for n in jar.namelist() if n.endswith(".class")
                   and b"world/phys/shapes/Shapes" in jar.read(n)]
            bytecode=work/"shapes.log"
            run(bytecode,["javap","-c","-p","-classpath",artifact,*names])
            calls=bytecode.read_bytes()
            require(b"shapes/Shapes.m_83048_:(DDDDDD)" in calls and
                    b"shapes/Shapes.box:(DDDDDD)" not in calls,"Shapes.box mapping")
    else:
        check(lambda p:(ROOT/"src/main/resources"/p).read_bytes())
    log=work/("grid-package.log" if artifact.is_file() else "grid-source.log")
    run(log,["java","-Djava.awt.headless=true","-cp",artifact,HERE/"CapitalCheck.java",work])
    result=log.read_text().strip().splitlines()
    if work.name in ("vegetation1","gate1","gate2","gatecheck1","repair1","repair2","repair3","repair4","repair5","final119"):
        checklog=work/("protection-package.log" if artifact.is_file() else "protection-source.log")
        run(checklog,["java","-Djava.awt.headless=true","-cp",artifact,HERE/"ProtectionCheck.java",work])
        result+=checklog.read_text().splitlines()
    if work.name in ("gatecheck1","repair1","repair2","repair3","repair4","repair5","final119"):
        gate=work/("gate-package.log" if artifact.is_file() else "gate-source.log")
        run(gate,["java","-Djava.awt.headless=true","-cp",artifact,HERE/"GateCheck.java"])
        result+=gate.read_text().splitlines()
    return result
