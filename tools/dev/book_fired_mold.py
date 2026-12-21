# -*- coding: utf-8 -*-
"""手册：干的母模还要进窑烧成陶模（替换掉「干透就能挂炉口」那句）。"""
import io
import json
import os
import shutil

DATA = os.path.join("src", "main", "resources", "data", "forgeborneodyssey",
                    "patchouli_books", "tutorial_guide")
ASSETS = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                      "patchouli_books", "tutorial_guide")

REPLACE = {
    "zh_cn": (
        "\u00a78\u96d5\u51fa\u6765\u7684\u6bcd\u6a21\u8fd8\u662f\u6e7f\u7684\uff1a\u6ce5\u8f6f\uff0c"
        "\u4e00\u8fdb\u7089\u5c31\u70b8\u3002\u5148\u6401\u667e\u6652\u67b6\u4e0a\u9634\u5e72\uff0c"
        "\u5e72\u900f\u4e86\u624d\u80fd\u6302\u7089\u53e3\u3002",
        "\u00a78\u96d5\u51fa\u6765\u7684\u6bcd\u6a21\u8fd8\u662f\u6e7f\u7684\uff1a\u6ce5\u8f6f\uff0c"
        "\u4e00\u8fdb\u7089\u5c31\u70b8\u3002\u5148\u6401\u667e\u6652\u67b6\u4e0a\u9634\u5e72\uff0c"
        "\u5e72\u4e86\u518d\u653e\u8fdb\u7ad6\u7a74\u5347\u7130\u7a91\u70e7\u6210\u9676\u6a21"
        "\u2014\u2014\u6ce5\u6a21\u4e0d\u80fd\u76f4\u63a5\u4e0a\u7089\u53e3\uff0c"
        "\u53ea\u6709\u70e7\u786c\u7684\u9676\u6a21\u624d\u6302\u5f97\u4f4f\u3002",
    ),
    "en_us": (
        "A freshly carved mold is wet. Soft clay bursts in the heat, so set it on a "
        "drying rack until it is dry before it goes on the furnace.",
        "A freshly carved mold is wet. Soft clay bursts in the heat, so dry it on a "
        "drying rack and then fire it in a shaft updraft kiln - only a fired clay mold "
        "can sit on the furnace.",
    ),
}

for lang, (old, new) in REPLACE.items():
    path = os.path.join(DATA, lang, "entries", "casting.json")
    book = json.loads(io.open(path, encoding="utf-8").read())
    hit = 0
    for page in book["pages"]:
        text = page.get("text", "")
        if old in text:
            page["text"] = text.replace(old, new)
            hit += 1
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(book, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print(lang, "replaced", hit)
    shutil.copyfile(path, os.path.join(ASSETS, lang, "entries", "casting.json"))
print("synced")
