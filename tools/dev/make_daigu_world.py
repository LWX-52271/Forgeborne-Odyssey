"""由 real_terrain 派生一个“真实地形·岱崮样片”世界预设。

读数：data/forgeborneodyssey/worldgen/noise_settings/real_terrain.json
改写：final_density / initial_density_without_jaggedness → forgeborneodyssey:dem_height
产出：
  noise_settings/daigu_2km.json
  world_preset/daigu.json
  并在 data/minecraft/tags/worldgen/world_preset/normal.json 里追加
"""
import json
import os

ROOT = os.path.join("src", "main", "resources")
DATA = os.path.join(ROOT, "data")
NS = os.path.join(DATA, "forgeborneodyssey", "worldgen")

HEIGHTMAP = "forgeborneodyssey:daigu_2km"
WORLD_ID = "forgeborneodyssey:daigu"
SETTINGS_ID = "forgeborneodyssey:daigu_2km"


def main():
    with open(os.path.join(NS, "noise_settings", "real_terrain.json"), encoding="utf-8") as f:
        ns = json.load(f)

    dem = {"type": "forgeborneodyssey:dem_height", "heightmap": HEIGHTMAP, "scale": 0.0625}
    # 群系用的 depth：整张世界都是 DEM，所以 depth 必须完全来自高度图（(h-y)/128），
    # 否则省份 depth 与真实地表脱节，深暗群系的幽匿块会漏到地表。
    dem_depth = {"type": "forgeborneodyssey:dem_height", "heightmap": HEIGHTMAP, "scale": 1.0 / 128.0}
    router = ns["noise_router"]
    router["final_density"] = dem
    router["initial_density_without_jaggedness"] = dem
    router["depth"] = dem_depth

    out_ns = os.path.join(NS, "noise_settings", "daigu_2km.json")
    with open(out_ns, "w", encoding="utf-8") as f:
        json.dump(ns, f, ensure_ascii=False, indent=2)
    print("写出", out_ns)

    with open(os.path.join(NS, "world_preset", "real_terrain.json"), encoding="utf-8") as f:
        preset = json.load(f)
    overworld = preset["dimensions"]["minecraft:overworld"]
    overworld["generator"]["settings"] = SETTINGS_ID

    out_preset = os.path.join(NS, "world_preset", "daigu.json")
    with open(out_preset, "w", encoding="utf-8") as f:
        json.dump(preset, f, ensure_ascii=False, indent=2)
    print("写出", out_preset)

    tag_path = os.path.join(DATA, "minecraft", "tags", "worldgen", "world_preset", "normal.json")
    with open(tag_path, encoding="utf-8") as f:
        tag = json.load(f)
    values = tag.setdefault("values", [])
    if WORLD_ID not in values:
        values.append(WORLD_ID)
        with open(tag_path, "w", encoding="utf-8") as f:
            json.dump(tag, f, ensure_ascii=False, indent=2)
        print("追加世界类型标签:", WORLD_ID)
    else:
        print("标签已包含", WORLD_ID)


if __name__ == "__main__":
    main()
