# -*- coding: utf-8 -*-
"""母模烧成陶模：补名字、说明与炉口拦截提示。"""
import io
import json
import os

LANG_DIR = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey", "lang")

NEW = {
    "zh_cn": {
        "item.forgeborneodyssey.mold_master.named_fired": "%s\u9676\u6a21",
        "item.forgeborneodyssey.mold_master.fired": "\u00a78\u5df2\u5728\u7ad6\u7a74\u5347\u7130\u7a91\u91cc\u70e7\u6210\u9676\u6a21\uff0c\u53ef\u4ee5\u6302\u7089\u53e3\u4e86\u3002",
        "message.forgeborneodyssey.smelting.mold_unfired": "\u00a7c\u8fd9\u5757\u6bcd\u6a21\u8fd8\u662f\u6ce5\u7684\u3002\u6ca1\u8fdb\u7a91\u70e7\u8fc7\u7684\u6ce5\u6a21\u4e00\u4e0a\u7089\u53e3\u5c31\u5854\u2014\u2014\u5148\u667e\u5e72\u518d\u70e7\u6210\u9676\u6a21\u3002",
    },
    "en_us": {
        "item.forgeborneodyssey.mold_master.named_fired": "%s Clay Mold",
        "item.forgeborneodyssey.mold_master.fired": "\u00a78Fired in a shaft updraft kiln - ready for the furnace.",
        "message.forgeborneodyssey.smelting.mold_unfired": "\u00a7cThe mold is still raw clay. Unfired clay slumps on a hot furnace - dry it and fire it into a clay mold first.",
    },
}

for lang, pairs in NEW.items():
    path = os.path.join(LANG_DIR, lang + ".json")
    data = json.loads(io.open(path, encoding="utf-8").read())
    data.update(pairs)
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2, sort_keys=True)
        f.write("\n")
    print("patched", path, len(data))
