# -*- coding: utf-8 -*-
"""给「高粉砂 + 陶水罐淘洗」补双语 lang 键。

用法：py tools/dev/add_silt_lang.py
"""
import io
import json
import os

LANG = "src/main/resources/assets/forgeborneodyssey/lang"

# 键 -> (中文, 英文)
NEW_KEYS = {
    "item.forgeborneodyssey.silt_fines": ("高粉砂", "Fine Silt"),
    "item.forgeborneodyssey.silt_fines.tooltip": (
        "§8把黄土泡进水里反复淘洗，澄出来的细粉砂\n§8颗粒比原土细得多，翻范时用得上",
        "§8Loess washed in water: the fine silt that settles out\n§8Finer than the raw earth, good for pressing molds",
    ),
    "tooltip.forgeborneodyssey.jug.washing": ("§9淘洗中：%s / %s", "§9Washing: %s / %s"),
    "message.forgeborneodyssey.jug.loess_added": (
        "投了一块黄土进罐里，水浑了。",
        "Tossed a loess clod into the jug. The water clouds up.",
    ),
    "message.forgeborneodyssey.jug.loess_already": (
        "罐里已经泡着一块黄土了。",
        "There is already a loess clod soaking in the jug.",
    ),
    "message.forgeborneodyssey.jug.wash_no_water": (
        "罐里的水太少，淘不起来。",
        "Not enough water in the jug to wash it.",
    ),
    "message.forgeborneodyssey.jug.wash_hit": ("淘洗 %s / %s", "Washed %s / %s"),
    "message.forgeborneodyssey.jug.wash_done": (
        "澄出 %s 份高粉砂。",
        "Settled out %s fine silt.",
    ),
}

ANCHORS = {
    "zh_cn.json": "item.forgeborneodyssey.salt",
    "en_us.json": "item.forgeborneodyssey.salt",
}


def load(path):
    with io.open(path, encoding="utf-8") as f:
        return json.load(f)


def dump(path, data):
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def main():
    for name, anchor in ANCHORS.items():
        idx = 1 if name == "en_us.json" else 0
        path = os.path.join(LANG, name)
        data = load(path)
        for key, values in NEW_KEYS.items():
            if key in data:
                continue
            data[key] = values[idx]
        # 重新按字母序排，保持文件一贯的整齐
        ordered = {k: data[k] for k in sorted(data)}
        dump(path, ordered)
        print(name, "keys:", len(ordered))


if __name__ == "__main__":
    main()
