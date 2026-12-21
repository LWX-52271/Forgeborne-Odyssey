# -*- coding: utf-8 -*-
"""教程书结构校验：分类/条目引用、排序唯一、两棵树一致、宏括号配对。"""
import io, json, os, re, sys

BASE = os.path.join("src", "main", "resources")
BOOK = "patchouli_books/tutorial_guide"
problems = []


def load(p):
    return json.load(io.open(p, encoding="utf-8"))


cat_ids = set()
for lang in ("zh_cn", "en_us"):
    root = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang)
    cats = {}
    for f in os.listdir(os.path.join(root, "categories")):
        d = load(os.path.join(root, "categories", f))
        cats[f[:-5]] = d
    cat_ids |= set(cats)

for lang in ("zh_cn", "en_us"):
    root = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang)
    mirror = os.path.join(BASE, "assets", "forgeborneodyssey", BOOK, lang)
    for sub in ("categories", "entries"):
        for f in sorted(os.listdir(os.path.join(root, sub))):
            a = load(os.path.join(root, sub, f))
            b = load(os.path.join(mirror, sub, f))
            if a != b:
                problems.append("%s/%s/%s: data 与 assets 不一致" % (lang, sub, f))

    seen = {}
    for f in sorted(os.listdir(os.path.join(root, "entries"))):
        e = load(os.path.join(root, "entries", f))
        cid = e.get("category", "").split(":")[-1]
        if cid not in cat_ids:
            problems.append("%s/%s: 指向不存在的分类 %s" % (lang, f, cid))
        key = (cid, e.get("sortnum"))
        if key in seen:
            problems.append("%s/%s: 与 %s 排序号重复 %s" % (lang, f, seen[key], key))
        seen[key] = f
        for i, page in enumerate(e.get("pages", [])):
            text = page.get("text", "")
            if text.count("$(") != text.count("$(") or text.count("$(") > 0 and text.count("$(") != len(re.findall(r"\$\(", text)):
                pass
            opens = text.count("$(")
            if opens and text.count(")") < opens:
                problems.append("%s/%s p%d: 宏括号不配对（$( 出现 %d 次）" % (lang, f, i, opens))

# 分类名/描述非空、图标非空
for cid, c in cats.items():
    if not c.get("name") or not c.get("icon"):
        problems.append("分类 %s 缺 name/icon" % cid)

print("分类:", len(cat_ids))
for p in problems:
    print("!", p)
print("problems", len(problems))
sys.exit(1 if problems else 0)
