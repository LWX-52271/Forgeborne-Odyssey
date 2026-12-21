# -*- coding: utf-8 -*-
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

ZH = "铜粒别拿着直接搓：那是从渣里扫出来的小铜珠，不是块料。$(br2)先把$(4坩埚$r)坐进炉口，把铜粒一颗颗丢进去（最多八颗），点火吹到渣的边缘发亮，它们才会自己化开、沉到底下聚成一块$(4粗铜$r)——四颗铜粒凑一块。$(br2)炉子不够热、或者坩埚裂了，铜粒就糊进炉瘤里，白费。"
EN = "Don't rub prills together in your hands - they are beads swept out of the slag, not a lump of metal.$(br2)Set a $(4crucible$r) in the mouth, drop the prills in one by one (eight at most), light the fire and blow until the slag starts to glisten: only then do they melt, sink and run together into one $(4crude copper$r) - four prills to a lump.$(br2)If the furnace is not hot enough, or the crucible cracks, the prills are lost in the furnace mass."

for rel, text in [
    ("data/forgeborneodyssey/patchouli_books/tutorial_guide/zh_cn/entries/smelting_furnace.json", ZH),
    ("data/forgeborneodyssey/patchouli_books/tutorial_guide/en_us/entries/smelting_furnace.json", EN),
    ("assets/forgeborneodyssey/patchouli_books/tutorial_guide/zh_cn/entries/smelting_furnace.json", ZH),
    ("assets/forgeborneodyssey/patchouli_books/tutorial_guide/en_us/entries/smelting_furnace.json", EN),
]:
    p = os.path.join(ROOT, "src/main/resources", rel)
    d = json.load(open(p, encoding="utf-8"))
    pages = d["pages"]
    if any("prills" in (pg.get("text") or "") or "铜粒别拿着" in (pg.get("text") or "") for pg in pages):
        print("skip (already has page):", rel)
        continue
    pages.append({"type": "patchouli:text", "text": text})
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(d, fh, ensure_ascii=False, indent=2)
        fh.write("\n")
    print("added page ->", rel, "pages:", len(pages))
