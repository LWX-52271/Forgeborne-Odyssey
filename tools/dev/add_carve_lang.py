# 给雕母模界面补三条文案：雕刻中、取消、进度。
import io, json, collections

FILES = {
    "src/main/resources/assets/forgeborneodyssey/lang/zh_cn.json": {
        "container.forgeborneodyssey.mold_carving.busy": "§e手上这件还没雕完——等进度条走到底",
        "container.forgeborneodyssey.mold_carving.cancelled": "§7不雕了，范料退回到包里",
        "container.forgeborneodyssey.mold_carving.progress": "§e雕着… %s%%",
    },
    "src/main/resources/assets/forgeborneodyssey/lang/en_us.json": {
        "container.forgeborneodyssey.mold_carving.busy": "§eStill carving this one - let the bar fill",
        "container.forgeborneodyssey.mold_carving.cancelled": "§7Stopped carving; the loam went back to your pack",
        "container.forgeborneodyssey.mold_carving.progress": "§eCarving... %s%%",
    },
}

for path, extra in FILES.items():
    with io.open(path, encoding="utf-8") as fh:
        data = json.load(fh, object_pairs_hook=collections.OrderedDict)
    merged = collections.OrderedDict()
    for key, value in data.items():
        merged[key] = value
        if key == "container.forgeborneodyssey.mold_carving.carved":
            for k2, v2 in extra.items():
                merged[k2] = v2
    with io.open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(merged, fh, ensure_ascii=False, indent=2)
        fh.write("\n")
    print(path, len(merged), "keys")
