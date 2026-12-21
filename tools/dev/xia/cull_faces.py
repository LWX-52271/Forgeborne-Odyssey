"""Only outward faces flush with the cell can use the vanilla neighbour test."""
import json
from zipfile import ZipFile

SOLID = {"hall_beam", "hall_lintel", "hall_coping", "hall_plinth"}
DIRECTIONS = ("west", "east", "down", "up", "north", "south")


def mark(model):
    count = 0
    for element in model["elements"]:
        lo, hi = element["from"], element["to"]
        if element.get("rotation", {}).get("angle") or not all(0 <= a < b <= 16 for a, b in zip(lo, hi)):
            continue
        for index, direction in enumerate(DIRECTIONS):
            face = element["faces"].get(direction)
            if face is None or "cullface" in face:
                continue
            side = index % 2
            if (lo, hi)[side][index // 2] == side * 16:
                face["cullface"] = direction
                count += 1
    return count


def audit(base, cfg):
    from pathlib import Path
    from PIL import Image
    from build import ROOT, ASSETS, JAVA, require
    registry = (JAVA/"core/registration/ModBlocks.java").read_text("utf8")
    require(registry.count("DirectionalShapeBlock.solidCube(") == len(SOLID), "solid registrations")
    checked = set()
    count = 0
    with ZipFile(base) as jar:
        for path in cfg["extra_resources"]:
            name = Path(path).stem
            model = json.loads(jar.read(path))
            added = mark(model)
            require(added and model == json.loads((ROOT/"src/main/resources"/path).read_bytes()), path)
            count += added
            if name not in SOLID:
                continue
            checked.add(name)
            entry = registry.split(f'BLOCKS.register("{name}",')[1].split(";")[0]
            require("DirectionalShapeBlock.solidCube(Block.box(0, 0, 0, 16, 16, 16)," in entry, name)
            core = model["elements"][0]
            require(core["from"] == [0]*3 and core["to"] == [16]*3 and "rotation" not in core, name)
            for direction in DIRECTIONS:
                face = core["faces"][direction]
                require(face.get("cullface") == direction, name)
                texture = model["textures"][face["texture"].lstrip("#")].split(":")[1]
                with Image.open(ASSETS/"textures"/(texture+".png")) as image:
                    require(image.convert("RGBA").getextrema()[3] == (255, 255), texture)
    require(checked == SOLID and count == cfg["boundary_culling"], "boundary coverage")
    return dict(models=len(cfg["extra_resources"]), faces=count, solid=sorted(checked))
