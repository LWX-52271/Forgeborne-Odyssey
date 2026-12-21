"""一次性清理：删掉陶模/陶范相关的 lang 键，补上母模与雕模 GUI 的键。

用法：py tools/dev/clean_mold_lang.py
"""
import io
import json

LANG_DIR = "src/main/resources/assets/forgeborneodyssey/lang/"

DELETE = [
    "item.forgeborneodyssey.greenware_mold",
    "item.forgeborneodyssey.greenware_mold.named",
    "item.forgeborneodyssey.greenware_mold.tooltip",
    "item.forgeborneodyssey.greenware_pattern",
    "item.forgeborneodyssey.greenware_pattern.named",
    "item.forgeborneodyssey.greenware_pattern.tooltip",
    "item.forgeborneodyssey.red_mold",
    "item.forgeborneodyssey.red_mold.named",
    "item.forgeborneodyssey.red_mold.tooltip",
    "item.forgeborneodyssey.clay_pattern",
    "item.forgeborneodyssey.clay_pattern.named",
    "item.forgeborneodyssey.clay_pattern.tooltip",
    "item.forgeborneodyssey.mold.uncut",
    "item.forgeborneodyssey.mold.unfitted",
    "item.forgeborneodyssey.mold.fitted",
    "message.forgeborneodyssey.anvil.mold_pressed",
    "message.forgeborneodyssey.anvil.pattern_pressed",
    "message.forgeborneodyssey.anvil.pattern_carved",
    "message.forgeborneodyssey.anvil.pattern_blank",
    "message.forgeborneodyssey.anvil.pattern_need_blank",
    "message.forgeborneodyssey.anvil.mold_pulled",
    "message.forgeborneodyssey.anvil.mold_cut",
    "message.forgeborneodyssey.anvil.mold_cut_wet",
    "message.forgeborneodyssey.anvil.mold_fitted",
    "message.forgeborneodyssey.anvil.mold_fit_uncut",
    "message.forgeborneodyssey.smelting.mold_same_part",
    "message.forgeborneodyssey.smelting.mold_uncut",
    "message.forgeborneodyssey.smelting.mold_unfitted",
    "message.forgeborneodyssey.smelting.mold_need_pair",
    "message.forgeborneodyssey.smelting.mold_paired",
]

ADD = {
    "zh_cn": {
        "item.forgeborneodyssey.mold_master": "母模",
        "item.forgeborneodyssey.mold_master.named": "%s母模",
        "item.forgeborneodyssey.mold_master.tooltip":
            "§8刻好型腔的陶模，浇铸时挂在炉口\n§8铜水见过一次火，它就裂了，得重新雕",
        "container.forgeborneodyssey.mold_carving": "雕母模",
        "container.forgeborneodyssey.mold_carving.clay": "§8副手范料：%s",
        "container.forgeborneodyssey.mold_carving.cost": "%s 份",
        "container.forgeborneodyssey.mold_carving.short": "§c范料不够，这一型要 %s 份",
        "container.forgeborneodyssey.mold_carving.no_clay": "§c副手得拿范料，才雕得出母模",
        "container.forgeborneodyssey.mold_carving.carved": "§6雕出一件 %s 的母模，挂到炉口去。",
    },
    "en_us": {
        "item.forgeborneodyssey.mold_master": "Master Mold",
        "item.forgeborneodyssey.mold_master.named": "%s Master Mold",
        "item.forgeborneodyssey.mold_master.tooltip":
            "§8A fired clay master with a cut cavity, hung on the furnace mouth to pour.\n§8It survives one pour, then cracks and has to be cut again.",
        "container.forgeborneodyssey.mold_carving": "Carve a Master Mold",
        "container.forgeborneodyssey.mold_carving.clay": "§8Loam in off hand: %s",
        "container.forgeborneodyssey.mold_carving.cost": "%s loam",
        "container.forgeborneodyssey.mold_carving.short": "§cNot enough loam - this form needs %s",
        "container.forgeborneodyssey.mold_carving.no_clay": "§cHold mold loam in the off hand to carve a master mold",
        "container.forgeborneodyssey.mold_carving.carved": "§6Carved a %s master mold. Hang it on the furnace mouth.",
    },
}

# 插入锚点：新键放在这些键之前，保持原有的字母序观感
ANCHOR_ITEM = "item.forgeborneodyssey.mold.blank"
ANCHOR_CONTAINER = "container.forgeborneodyssey."


def rewrite(path, add):
    with io.open(path, encoding="utf-8") as fp:
        data = json.load(fp)

    dropped = 0
    for key in DELETE:
        if key in data:
            del data[key]
            dropped += 1

    item_keys = [k for k in add if k.startswith("item.")]
    container_keys = [k for k in add if k.startswith("container.")]

    out = {}
    for key, value in data.items():
        if key == ANCHOR_ITEM:
            for nk in item_keys:
                out[nk] = add[nk]
        if key == ANCHOR_CONTAINER and ANCHOR_CONTAINER not in out:
            for nk in container_keys:
                out[nk] = add[nk]
        out[key] = value
    # 锚点不存在时兜底
    for nk, nv in add.items():
        out.setdefault(nk, nv)

    with io.open(path, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(out, fp, ensure_ascii=False, indent=2)
        fp.write("\n")
    print(path, "dropped", dropped, "keys", len(out))


rewrite(LANG_DIR + "zh_cn.json", ADD["zh_cn"])
rewrite(LANG_DIR + "en_us.json", ADD["en_us"])
