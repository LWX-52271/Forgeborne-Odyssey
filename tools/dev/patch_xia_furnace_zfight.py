"""修竖炉模型顶部贴图闪烁：同一圈里相邻楔块顶面共面重叠导致 z-fighting。

模型的一圈（比如炉口外沿 167..182）是同一个 box 绕 Y 轴复制 16 份拼出来的，
相邻两份在拼缝上互相重叠，于是**顶面完全共面且互相覆盖** —— 从上方看就是一片闪。
这批楔块的下半截被上一圈盖着，只有最顶上一圈的两层顶面（y=50.6 与 y=51.2）露在外，
所以只在炉口看得见。

做法：把每组同底同尺寸的楔块**隔一个压低 0.05 模型单位**（≈0.003 格，肉眼不可见），
相邻两块顶面不再共面，闪烁就没了。脚本可重复跑：已经压低过的组会跳过。

用法：python tools/dev/patch_xia_furnace_zfight.py
注意：这是对仓库里的 geo 打补丁。改 Blockbench 源文件时最好直接按同样思路错开高度，
否则下次从 `D:\\大肥鱼` 同步会把这处补丁覆盖掉。
"""
import json
import re
from collections import defaultdict

GEO = r"D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey\geo\xia_furnace.geo.json"
STEP = 0.05
MIN_RING = 8
# 只有露在天上的一圈顶面会闪：下半截的共面顶面都被上一圈盖着，不用动
MIN_TOP_HEIGHT = 50.0


def is_y_only(rotation):
    if not rotation:
        return True
    return not rotation[0] and not rotation[2]


def main():
    with open(GEO, encoding="utf-8") as fh:
        geo = json.load(fh)
    body = next(b for b in geo["minecraft:geometry"][0]["bones"] if b["name"] == "furnace_body")
    cubes = body["cubes"]

    rings = defaultdict(list)
    for index, cube in enumerate(cubes):
        if not is_y_only(cube.get("rotation")):
            continue
        key = (tuple(cube["origin"]), tuple(cube["size"]))
        rings[key].append(index)

    touched = 0
    for key, indices in rings.items():
        if len(indices) < MIN_RING:
            continue
        top = max(cubes[i]["origin"][1] + cubes[i]["size"][1] for i in indices)
        if top < MIN_TOP_HEIGHT:
            continue
        heights = {round(cubes[i]["size"][1], 3) for i in indices}
        if len(heights) > 1:
            continue  # 已经错开过
        for order, index in enumerate(indices):
            if order % 2 == 0:
                continue
            cube = cubes[index]
            cube["size"][1] = round(cube["size"][1] - STEP, 5)
            touched += 1
        print("ring origin=%s size=%s cubes=%d 压低 %d 个" % (key[0], key[1], len(indices), len(indices) // 2))

    if not touched:
        print("没有需要处理的楔块组（可能已经打过补丁）")
        return
    with open(GEO, "w", encoding="utf-8") as fh:
        # 保持 Blockbench 导出那种 tab 缩进、纯数字数组写在一行的排版，diff 才不会整篇翻新
        text = json.dumps(geo, ensure_ascii=False, indent="\t")
        text = re.sub(r"\[\s*([-\d.,\s]+?)\s*\]", lambda m: "[" + ", ".join(p.strip() for p in m.group(1).split(",")) + "]", text)
        fh.write(text + "\n")
    print("共压低 %d 个楔块顶面" % touched)


if __name__ == "__main__":
    main()
