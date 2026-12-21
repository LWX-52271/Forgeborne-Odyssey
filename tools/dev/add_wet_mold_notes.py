# -*- coding: utf-8 -*-
"""雕出来的母模是湿的：补 JEI 晾晒架说明、补手册两处、把 4 份 casting.json 一起改。"""
import io
import json
import os
import shutil

ROOT = os.path.join("src", "main", "resources")
DATA = os.path.join(ROOT, "data", "forgeborneodyssey", "patchouli_books", "tutorial_guide")
ASSETS = os.path.join(ROOT, "assets", "forgeborneodyssey", "patchouli_books", "tutorial_guide")
LANG = os.path.join(ROOT, "assets", "forgeborneodyssey", "lang")

JEI_NOTE = {
    "zh_cn": "\n\u00a78- \u6bcd\u6a21\uff1a300\u79d2\uff08\u5e72\u900f\u4e86\u624d\u80fd\u6302\u7089\u53e3\uff09",
    "en_us": "\n\u00a78- Master Mold: 300s (dry it before the furnace)",
}

PAGE1_NOTE = {
    "zh_cn": "$(br2)\u00a78\u96d5\u51fa\u6765\u7684\u6bcd\u6a21\u8fd8\u662f\u6e7f\u7684\uff1a\u6ce5\u8f6f\uff0c\u4e00\u8fdb\u7089\u5c31\u70b8\u3002\u5148\u6401\u667e\u6652\u67b6\u4e0a\u9634\u5e72\uff0c\u5e72\u900f\u4e86\u624d\u80fd\u6302\u7089\u53e3\u3002",
    "en_us": "$(br2)\u00a78A freshly carved mold is wet. Soft clay bursts in the heat, so set it on a drying rack until it is dry before it goes on the furnace.",
}

PAGE4_NOTE = {
    "zh_cn": "$(br2)\u00a7c\u6e7f\u6a21\u522b\u6302\uff1a\u00a7r\u6ce5\u91cc\u8fd8\u542b\u7740\u6c34\uff0c\u4e00\u8fdb\u7089\u5c31\u70b8\u6210\u51e0\u5757\u3002",
    "en_us": "$(br2)\u00a7cDo not hang a wet mold:\u00a7r the water still in the clay bursts it apart in the heat.",
}


def load(path):
    with io.open(path, encoding="utf-8") as f:
        return json.loads(f.read())


def dump(path, data, sort_keys=False):
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2, sort_keys=sort_keys)
        f.write("\n")


def bump_pages(path, notes, indices):
    book = load(path)
    for idx, note in zip(indices, notes):
        page = book["pages"][idx]
        text = page.get("text", "")
        if "300" in note or True:
            if note.strip() in text:
                continue
        page["text"] = text + note
    dump(path, book)
    print("book", path)


for lang in ("zh_cn", "en_us"):
    # 1) JEI 晾晒架说明
    lp = os.path.join(LANG, lang + ".json")
    lang_data = load(lp)
    key = "jei.forgeborneodyssey.drying_rack_usage.desc"
    lang_data[key] = lang_data[key] + JEI_NOTE[lang]
    dump(lp, lang_data, sort_keys=True)
    print("lang", lp)

    # 2) 手册：第 2 页（范料雕母模）与第 5 页（焐模与浇注）
    bump_pages(os.path.join(DATA, lang, "entries", "casting.json"),
               [PAGE1_NOTE[lang], PAGE4_NOTE[lang]], [1, 4])

# 3) data -> assets 同步
for lang in ("zh_cn", "en_us"):
    shutil.copyfile(
        os.path.join(DATA, lang, "entries", "casting.json"),
        os.path.join(ASSETS, lang, "entries", "casting.json"),
    )
print("synced to assets")
