"""把 zh_cn 里所有 *_slab 方块的显示名改成「…半砖」。

背景：石作的三种变体按物品名展示，而 geo_*_slab 原先被写成「…台阶」，与
geo_*_stairs（…楼梯）撞名，面板选「台阶」却得到叫「…楼梯」的东西。
统一口径：slab = 半砖，stairs = 楼梯，wall = 墙（与原版一致）。
只改 slab 键的显示值尾部「台阶」→「半砖」，不动其它任何键。
"""
import json
import re
import sys

PATH = r"src/main/resources/assets/forgeborneodyssey/lang/zh_cn.json"

with open(PATH, "r", encoding="utf-8", newline="") as f:
    text = f.read()

pattern = re.compile(r'("block\.forgeborneodyssey\.[a-z_]+_slab": "[^"]*?)台阶(")')
new_text, count = pattern.subn(r"\1半砖\2", text)

print("renamed slab entries:", count)
if count == 0:
    sys.exit("no slab entry matched")
if new_text == text:
    sys.exit("pattern matched but nothing changed")

json.loads(new_text)  # 结构必须仍然合法

with open(PATH, "w", encoding="utf-8", newline="") as f:
    f.write(new_text)

data = json.loads(new_text)
left = [k for k in data if k.endswith("_slab")]
bad = [(k, data[k]) for k in left if not data[k].endswith("半砖")]
print("total *_slab keys:", len(left), "not ending 半砖:", bad)
