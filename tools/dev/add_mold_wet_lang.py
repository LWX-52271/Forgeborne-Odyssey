# -*- coding: utf-8 -*-
"""给母模补「湿/干」两条说明，再给炉口补一条「还湿着」的提示。zh_cn 与 en_us 各改一遍。"""
import io
import os

LANG_DIR = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey", "lang")

NEW = {
    "zh_cn": [
        ("item.forgeborneodyssey.mold_master.tooltip",
         ('  "item.forgeborneodyssey.mold_master.wet": "\u00a78\u521a\u96d5\u51fa\u6765\uff0c\u6ce5\u8fd8\u8f6f\u2014\u2014\u5148\u6401\u667e\u6652\u67b6\u4e0a\u9634\u5e72\u3002",\n'
          '  "item.forgeborneodyssey.mold_master.dry": "\u00a78\u5df2\u5e72\u900f\uff0c\u53ef\u4ee5\u6302\u5230\u7089\u53e3\u4e0a\u4e86\u3002",\n')),
        ("message.forgeborneodyssey.smelting.mold_no_form",
         ('  "message.forgeborneodyssey.smelting.mold_wet": "\u00a7c\u8fd9\u5757\u6bcd\u6a21\u8fd8\u662f\u6e7f\u7684\u3002\u6e7f\u6ce5\u4e00\u8fdb\u7089\u5c31\u70b8\u5f00\u2014\u2014\u5148\u6401\u667e\u6652\u67b6\u4e0a\u9634\u5e72\u3002",\n')),
    ],
    "en_us": [
        ("item.forgeborneodyssey.mold_master.tooltip",
         ('  "item.forgeborneodyssey.mold_master.wet": "\u00a78Carved just now - the clay is still soft. Dry it on a drying rack first.",\n'
          '  "item.forgeborneodyssey.mold_master.dry": "\u00a78Dry and ready for the furnace.",\n')),
        ("message.forgeborneodyssey.smelting.mold_no_form",
         ('  "message.forgeborneodyssey.smelting.mold_wet": "\u00a7cThe mold is still wet. Wet clay bursts in the heat - dry it on a drying rack first.",\n')),
    ],
}


def patch(path, pairs):
    with io.open(path, encoding="utf-8") as f:
        lines = f.readlines()
    for anchor_key, new_lines in pairs:
        idx = next(i for i, l in enumerate(lines) if '"%s"' % anchor_key in l)
        # 插在这条之后再补一行（原行本身带逗号，插进去的行也带逗号）
        lines.insert(idx + 1, new_lines)
    with io.open(path, "w", encoding="utf-8", newline="\n") as f:
        f.writelines(lines)


for lang, pairs in NEW.items():
    p = os.path.join(LANG_DIR, lang + ".json")
    patch(p, pairs)
    print("patched", p)
