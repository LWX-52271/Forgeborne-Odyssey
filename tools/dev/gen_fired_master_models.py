# -*- coding: utf-8 -*-
"""烧成陶模后的五个变体模型 + 给 mold_master.json 补 6..10 号 overrides。"""
import io
import json
import os

MODELS = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey", "models", "item")
FORMS = ("chisel", "knife", "arrowhead", "awl", "axe")


def dump(path, data):
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


# 1) 五个新变体模型
for form in FORMS:
    name = "mold_master_fired_%s" % form
    dump(os.path.join(MODELS, name + ".json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "forgeborneodyssey:item/" + name},
    })

# 2) 主模型补 overrides：1..5 泥模、6..10 陶模
main_path = os.path.join(MODELS, "mold_master.json")
main = json.loads(io.open(main_path, encoding="utf-8").read())
existing = {o["predicate"]["custom_model_data"]: o["model"] for o in main.get("overrides", [])}
for i, form in enumerate(FORMS, start=1):
    existing[i] = "forgeborneodyssey:item/mold_master_" + form
    existing[i + 5] = "forgeborneodyssey:item/mold_master_fired_" + form
main["overrides"] = [
    {"predicate": {"custom_model_data": k}, "model": existing[k]} for k in sorted(existing)
]
dump(main_path, main)
print("overrides now", len(main["overrides"]))
