# -*- coding: utf-8 -*-
"""把教程书整理成一条线：入门 → 找矿与冷锻 → 火裂采矿 → 陶窑与火工 → 加工与研磨 → 冶炼与熔炼。
   只改章节名/顺序与条目排序、标题，不动正文。写完两棵树保持一致。"""
import io, json, os, shutil

BASE = os.path.join("src", "main", "resources")
BOOK = "patchouli_books/tutorial_guide"

CATS = {
    "basics": {
        "zh_cn": ("入门", "从捡石头到第一把工具。", "forgeborneodyssey:tutorial_guide_book", 0),
        "en_us": ("Getting Started", "From picking up stones to your first tool.",
                  "forgeborneodyssey:tutorial_guide_book", 0),
    },
    "cold_forging": {
        "zh_cn": ("找矿与冷锻", "挖泥土找自然金属，在石砧上把金属敲成器。", "forgeborneodyssey:quartzite_anvil", 1),
        "en_us": ("Prospecting & Cold Forging", "Find native metal in the soil, then hammer it out on an anvil.",
                  "forgeborneodyssey:quartzite_anvil", 1),
    },
    "fire_crack_mining": {
        "zh_cn": ("火裂采矿", "用火烧、用水激，把矿石从岩层里崩下来。", "forgeborneodyssey:fire_pit_block", 2),
        "en_us": ("Fire-Crack Mining", "Heat the rock, quench it, and break the ore out of the seam.",
                  "forgeborneodyssey:fire_pit_block", 2),
    },
    "kilns": {
        "zh_cn": ("陶窑与火工", "竖穴窑、木炭窑、焦油窑。", "forgeborneodyssey:pit_kiln", 3),
        "en_us": ("Kilns & Fire", "Pit kiln, charcoal kiln, tar kiln.", "forgeborneodyssey:pit_kiln", 3),
    },
    "processing": {
        "zh_cn": ("加工与研磨", "石磨盘和其它生活加工。", "forgeborneodyssey:quern", 4),
        "en_us": ("Processing", "The quern and the rest of the household work.", "forgeborneodyssey:quern", 4),
    },
    "smelting": {
        "zh_cn": ("冶炼与熔炼", "焙烧硫化矿，在熔炼炉里炼出铜、锡、铅，再配成合金。",
                  "forgeborneodyssey:crude_copper_ingot", 5),
        "en_us": ("Smelting", "Roast the sulphides, smelt copper, tin and lead, then alloy them.",
                  "forgeborneodyssey:crude_copper_ingot", 5),
    },
}

# entry -> (category, sortnum, zh title, en title)
ENTRIES = {
    "overview": ("basics", 0, "欢迎", "Welcome"),
    "survival_basics": ("basics", 1, "生存基础", "Survival Basics"),
    "stone_tools": ("basics", 2, "石器工具", "Stone Tools"),
    "natural_metals": ("cold_forging", 0, "自然金属", "Natural Metals"),
    "cold_forging": ("cold_forging", 1, "冷锻工艺", "Cold Forging"),
    "fire_crack_mining": ("fire_crack_mining", 0, "火裂采矿", "Fire-Crack Mining"),
    "pit_kiln": ("kilns", 0, "陶器制作", "Pottery Making"),
    "charcoal_kiln": ("kilns", 1, "木炭窑", "Charcoal Kiln"),
    "tar_kiln": ("kilns", 2, "焦油窑", "Tar Kiln"),
    "quern_ore_processing": ("processing", 0, "石磨与研磨", "Quern and Grinding"),
    "roasting_sulfide": ("smelting", 0, "焙烧硫化矿", "Roasting Sulphide Ore"),
    "smelting_furnace": ("smelting", 1, "熔炼炉", "Smelting Furnace"),
}


def load(p):
    return json.load(io.open(p, encoding="utf-8"))


def save(p, data):
    with io.open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


for lang in ("zh_cn", "en_us"):
    cdir = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang, "categories")
    for cid, spec in CATS.items():
        name, desc, icon, sortnum = spec[lang]
        p = os.path.join(cdir, cid + ".json")
        d = load(p)
        d["name"] = name
        d["description"] = desc
        d["icon"] = icon
        d["sortnum"] = sortnum
        save(p, d)

    edir = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang, "entries")
    for eid, (cat, sortnum, zh, en) in ENTRIES.items():
        p = os.path.join(edir, eid + ".json")
        d = load(p)
        d["category"] = "forgeborneodyssey:" + cat
        d["sortnum"] = sortnum
        if "name" in d:
            d["name"] = zh if lang == "zh_cn" else en
        save(p, d)

    # 两棵树同步
    src = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang)
    dst = os.path.join(BASE, "assets", "forgeborneodyssey", BOOK, lang)
    shutil.rmtree(dst)
    shutil.copytree(src, dst)
    print("tidied", lang)

# 校验：结构、两棵树一致、页数不变
for lang in ("zh_cn", "en_us"):
    d = os.path.join(BASE, "data", "forgeborneodyssey", BOOK, lang)
    a = os.path.join(BASE, "assets", "forgeborneodyssey", BOOK, lang)
    cats = sorted(os.listdir(os.path.join(d, "categories")))
    ents = sorted(os.listdir(os.path.join(d, "entries")))
    assert cats == sorted(os.listdir(os.path.join(a, "categories")))
    assert ents == sorted(os.listdir(os.path.join(a, "entries")))
    rows = []
    for f in ents:
        e = load(os.path.join(d, "entries", f))
        rows.append((e["category"].split(":")[-1], e["sortnum"], f[:-5], len(e["pages"])))
    print(lang, len(cats), "chapters,", len(rows), "entries")
    for r in sorted(rows):
        print("   %-18s %-3s %-24s pages=%s" % r)
