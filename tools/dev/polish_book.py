# -*- coding: utf-8 -*-
"""按用户要求整理教程书（2026-10-31）：
① 章节顺序按玩家实际推进重排；② 清除 §0 等颜色格式错误、统一 $(4)… 宏；
③ 文中物品名一律改成 lang 里的本地化名字；④ 顺手改掉过时说法。
运行：py tools/dev/polish_book.py
"""
import io
import json
import os
import re
import shutil

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BASE = os.path.join(ROOT, "src", "main", "resources", "data", "forgeborneodyssey",
                    "patchouli_books", "tutorial_guide")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey",
                      "patchouli_books", "tutorial_guide")

# ---------------------------------------------------------------- 章节顺序
# processing 提前（石器时代就能做），采矿放到陶窑之后（要坩埚/炭才能炼）
CATEGORY_SORT = {
    "basics": 0,
    "cold_forging": 1,
    "processing": 2,
    "kilns": 3,
    "fire_crack_mining": 4,
    "smelting": 5,
}
CATEGORY_TEXT = {
    "zh_cn": {
        "cold_forging": ("找金属与冷锻", "挖泥土找自然金属，在石砧上把金属敲成器。"),
    },
    "en_us": {
        "cold_forging": ("Prospecting & Cold Forging",
                         "Find native metal in the soil, then hammer it out on an anvil."),
    },
}

# ---------------------------------------------------------------- 物品名对照
# 按长度从长到短替换，避免“磨光石斧”把“磨光石斧头”抢先换掉
NAMES_ZH = [
    ("磨光石斧头", "磨制斧头"),
    ("磨光石斧", "磨制石斧"),
    ("燧石镰头", "燧石镰刀头"),
    ("燧石镰", "石镰刀"),
    ("火钻", "弓钻"),
    ("圆石锤", "带柄石锤"),
    ("石锤", "带柄石锤"),
    ("桦树焦油", "桦木焦油"),
    ("草纤维", "草茎纤维"),
    ("面粉", "谷物粉"),
    ("精锡砂", "锡石精矿"),
    ("锡石原矿碎块", "锡石颗粒"),
    ("锡渣", "氧化锡浮渣"),
    ("烧结块", "烧结矿块"),
    ("木炭环", "炭火环"),
    ("熟料", "掺和料"),
]
NAMES_EN = [
    ("Cobblestone Hammer", "Handle Stone Hammer"),
    ("cobblestone hammer", "handle stone hammer"),
    ("stone hammer", "handle stone hammer"),
    ("Flour", "Grain Flour"),
    ("Polished Stone Axe Head", "Polished Axe Head"),
    ("tin dross", "Tin Oxide Scoria"),
]

# ---------------------------------------------------------------- 整段改写
PAGE_FIX_ZH = {
    "overview": {
        1: ("$(li)§4入门§r：生存基础、石器工具与模组概述$(br)"
            "$(li)§4找金属与冷锻§r：挖泥土找自然金属，在石砧上锻打成器$(br)"
            "$(li)§4加工与研磨§r：石磨盘、谷物粉与骨粉$(br)"
            "$(li)§4陶窑与火工§r：陶器制作、木炭窑、焦油窑$(br)"
            "$(li)§4采矿§r：用火与水的热应力崩开矿脉$(br)"
            "$(li)§4冶炼与熔炼§r：焙烧硫化矿，在熔炼炉里出铜、锡、铅，再配成青铜"),
    },
    "survival_basics": {
        1: ("以下是生存必备工具，按优先级排列：$(br2)"
            "$(li)§3燧石刀§r：双手敲击地表圆石获得，右键割草$(br)"
            "$(li)§3带柄石锤§r：木棍 + 锤头，核心锻打工具$(br)"
            "$(li)§3燧石铲§r：右键沙子取黏土，右键泥土挖窑坑$(br)"
            "$(li)§3石凿§r：木棍 + 地表圆石块，雕刻金属$(br)"
            "$(li)§3木钳§r：木棍 + 纤维绳，§c取高温物品必备！§r$(br)"
            "$(li)§3刮皮刀§r：燧石碎片 + 纤维绳，鞣制皮革$(br)"
            "$(li)§3弓钻§r：木棍 + 纤维绳 + 原木，用于点火"),
        3: "§3弓钻——文明的起点§r$(br2)合成：§4木棍 + 纤维绳 + 原木§r$(br2)"
           "手持弓钻右键§4火塘§r（8 个地表圆石块围成环形）即可点火。$(br2)"
           "火塘用于加热铜坯料，是锻造的第一步。",
        11: ("总结一下早期生存的推荐路线：$(br2)"
             "$(li)§4第一天§r：撸树 → 捡石头 → 敲击石头获取旧石器工具 → 割草 → 搓绳 → 做带柄石锤$(br)"
             "$(li)§4第二天§r：做石砧 → 做火塘和弓钻 → 挖泥土掏自然金属块$(br)"
             "$(li)§4第三天§r：做草编护甲 → 剥桦树皮 → 做焦油窑 → 取桦木焦油 → 做燧石铲$(br)"
             "$(li)§4第四天§r：用燧石铲挖原生黏土团 → 做混合泥坯 → 塑生坯 → 合成竖穴升焰窑 → 烧陶器$(br)"
             "$(li)§4第五天§r：收集草木灰 → 狩猎动物 → 晾晒生皮 → 鞣制皮革 → 做兽皮护甲$(br)"
             "$(li)§4第六天§r：把矿石碎块送上焙烧堆 → 砌熔炼炉 → 炼出第一炉铜$(br2)"
             "当然，这只是建议，你可以自由探索！"),
    },
    "natural_metals": {
        3: ("挖开深层矿脉会得到§6矿石碎块§r（如孔雀石碎块、黄铜矿碎块）。$(br2)"
            "§6硫化矿§r的碎块要先在§3焙烧堆§r上烧掉硫，变成§4铜焙砂§r；"
            "孔雀石这类氧化物碎块不用烧，直接就能进§3熔炼炉§r。$(br2)"
            "在当前版本里：$(br)$(li)要金属 → 挖泥土找自然金属块，或者烧矿、炼矿$(br)"
            "$(li)要宝石、矿物 → 火裂采矿开矿脉$(br2)"
            "冶炼的具体流程见《冶炼与熔炼》分类。"),
    },
    "fire_crack_mining": {
        5: ("矿石碎块是火裂采矿拿到的原料。$(br2)"
            "把它放到§4石砧§r上，用§4带柄石锤§r左键反复敲击，就能砸成§3矿物颗粒§r"
            "（孔雀石碎块 → 孔雀石颗粒，以此类推）。$(br2)"
            "§4注意：§r硫化矿的碎块和颗粒在进熔炼炉之前，要先在§3焙烧堆§r上烧掉硫——"
            "详见《冶炼与熔炼》。$(br2)"
            "石砧的锻打用法见《找金属与冷锻》分类下的《冷锻工艺》。"),
    },
    "pit_kiln": {
        10: ("§3§l灰陶坩埚§r$(br2)还原气氛、900℃ 以上烧成的耐火容器。$(br2)"
             "它是§4熔炼炉§r的必备容器：把铜焙砂、木炭和熔剂盛在里面，炉火才能把铜还原出来。"),
        11: ("§4§l红陶范§r$(br2)氧化气氛、850℃ 以上烧成，用于铸造金属锭与器物。$(br2)"
             "眼下还没有铸造这一步，先收着——将来铸锭铸器都要靠它。"),
    },
    "quern_ore_processing": {
        0: ("§4石磨盘§r是最基础的研磨工具，用来把材料磨成粉末。$(br2)"
            "可研磨的材料只有这四种：$(br)"
            "$(li)§3小麦§r → §4谷物粉§r ×2$(br)"
            "$(li)§3骨头§r → §4骨粉§r ×4$(br)"
            "$(li)§3骨块§r → §4骨粉§r ×9$(br)"
            "$(li)§3燧石 / 燧石卵石§r → §4磨制斧头§r ×1$(br2)"
            "§4注意：§r石磨盘§c不能§r研磨矿石碎块。矿石碎块要在石砧上用带柄石锤砸碎，那是另一套流程。"),
    },
    "cold_forging": {
        2: ("$(li)用 §61 个大砾石 + 1 个地表圆石块§r 竖排合成石砧"
            "（石英岩、石英砂岩、粗砂岩、玄武岩大砾石都可以）$(br)"
            "$(li)§6自然金属块 + 水桶或陶水罐§r → 1 个金属坯料$(br)"
            "$(li)每个坯料有随机的重量（部分配方要求坯料 ≥50g）$(br2)"
            "§4提示：§r坯料重量不够就多做几个，重量低的坯料也能用来练手。"),
    },
}

PAGE_FIX_EN = {
    "overview": {
        1: ("$(li)§4Getting Started§r: survival basics and stone tools$(br)"
            "$(li)§4Prospecting & Cold Forging§r: dig dirt for native metal, hammer it into tools$(br)"
            "$(li)§4Processing§r: the quern, grain flour and bonemeal$(br)"
            "$(li)§4Kilns & Fire§r: pottery, charcoal kiln and tar kiln$(br)"
            "$(li)§4Mining§r: break ore veins open with fire and water$(br)"
            "$(li)§4Smelting§r: roast sulphides, smelt copper, tin and lead, then alloy them"),
    },
    "natural_metals": {
        3: ("Breaking a deep ore vein yields §6ore chunks§r (malachite chunks, chalcopyrite chunks and so on).$(br2)"
            "§6Sulphide§r chunks must first be roasted on a §3roasting pile§r to burn off their sulphur and become "
            "§4copper concentrate§r; oxide ores such as malachite need no roasting and go straight into the "
            "§3smelting furnace§r.$(br2)In the current version:$(br)"
            "$(li)Need metal? Dig dirt for native metal, or roast and smelt ore.$(br)"
            "$(li)Need gems and minerals? Crack veins with fire and water.$(br2)"
            "See the Smelting chapter for the full process."),
    },
    "fire_crack_mining": {
        0: ("Ore hides in §4deep veins§r wrapped in hard rock. Fire-crack mining uses thermal stress: heat the rock "
            "with fire, then quench it with water, and the sudden difference cracks the rock open to expose the ore."
            "$(br2)It is far faster than digging block by block, and it is the main way to get §4ore chunks§r."
            "$(br2)An exposed vein can also be mined straight out with a pickaxe.$(br2)"
            "Here is the full guide, from preparation to advanced tricks."),
        5: ("Ore chunks are the raw material you get from fire-crack mining.$(br2)"
            "Put a chunk on a §4stone anvil§r and hit it with a §4handle stone hammer§r to break it into "
            "§3ore grains§r (malachite chunk → malachite grain, and so on).$(br2)"
            "§4Note:§r sulphide chunks and grains have to be roasted on a §3roasting pile§r before they go into the "
            "furnace — see Smelting.$(br2)"
            "For the anvil, read §3Cold Forging§r in the §3Prospecting & Cold Forging§r chapter."),
    },
    "pit_kiln": {
        10: ("§3§lGray Crucible§r$(br2)Fired above 900℃ in a reducing atmosphere.$(br2)"
             "It is the vessel the §4smelting furnace§r needs: load copper concentrate, charcoal and flux into it "
             "and the fire can pull the copper out of the ore."),
        11: ("§4§lRed Mold§r$(br2)Fired above 850℃ in an oxidizing atmosphere, for casting ingots and tools.$(br2)"
             "There is no casting step yet — keep it. Ingots and cast tools will need it."),
    },
    "quern_ore_processing": {
        0: ("The §4Quern§r is the basic grinding tool: it turns materials into powder.$(br2)"
            "Only four inputs work:$(br)"
            "$(li)§3Wheat§r -> §4Grain Flour§r x2$(br)"
            "$(li)§3Bone§r -> §4Bone Meal§r x4$(br)"
            "$(li)§3Bone Block§r -> §4Bone Meal§r x9$(br)"
            "$(li)§3Flint / Flint Pebble§r -> §4Polished Axe Head§r x1$(br2)"
            "§4Note:§r the quern does §cnot§r grind ore chunks. Ore chunks are crushed on a stone anvil with a "
            "handle stone hammer - that is a separate process."),
    },
    "survival_basics": {
        11: ("Here is a recommended early game progression:$(br2)"
             "$(li)§4Day 1§r: Punch trees → collect stones → knap stones → cut grass → make rope → craft a flint "
             "knife and a handle stone hammer$(br)"
             "$(li)§4Day 2§r: Make an anvil → make a fire pit and a fire drill → dig dirt for native metal$(br)"
             "$(li)§4Day 3§r: Craft grass armor → strip birch bark → build a tar kiln → draw birch tar → craft a "
             "flint shovel$(br)"
             "$(li)§4Day 4§r: Dig raw clay with the flint shovel → make mixed clay → shape greenware → craft a shaft "
             "updraft kiln → fire pottery$(br)"
             "$(li)§4Day 5§r: Collect plant ash → hunt animals → dry rawhide → tan leather → craft hide armor$(br)"
             "$(li)§4Day 6§r: Send ore chunks to the roasting pile → build a smelting furnace → smelt your first "
             "copper$(br2)This is just a suggestion — feel free to explore your own path!"),
    },
}

# ---------------------------------------------------------------- 结构清理
MACRO_PATTERNS = [
    (re.compile(r"\$\(4\)\s*([^$()]*?)\s*\$\(\)"), r"§4\1§r"),
    (re.compile(r"\$\(4\s*([^$()]*?)\s*\$\(\)"), r"§4\1§r"),
    (re.compile(r"\$\(4\s*([^$()]*?)\s*\$r\)"), r"§4\1§r"),
    (re.compile(r"\$\(4\s*([^$()]*?)\s*\)"), r"§4\1§r"),
]
VALID_CODES = set("0123456789abcdefklmnor")


def clean_text(text):
    fixed = text
    for pat, repl in MACRO_PATTERNS:
        fixed = pat.sub(repl, fixed)
    # §0 是黑色，写在正文里等于把字涂没
    fixed = fixed.replace("§0", "")
    return fixed


def replace_names(text, pairs):
    out = text
    for old, new in pairs:
        out = out.replace(old, new)
    return out


def walk_entries():
    for lang in ("zh_cn", "en_us"):
        folder = os.path.join(BASE, lang, "entries")
        for fn in sorted(os.listdir(folder)):
            yield lang, fn, os.path.join(folder, fn)


def main():
    changed = []
    for lang, fn, path in walk_entries():
        entry = fn[:-5]
        data = json.load(io.open(path, encoding="utf-8"))
        pages = data.get("pages", [])
        fixes = (PAGE_FIX_ZH if lang == "zh_cn" else PAGE_FIX_EN).get(entry, {})
        names = NAMES_ZH if lang == "zh_cn" else NAMES_EN
        touched = False
        for idx, pg in enumerate(pages):
            if "text" not in pg:
                continue
            before = pg["text"]
            text = before
            if idx in fixes:
                text = fixes[idx]
            text = clean_text(text)
            text = replace_names(text, names)
            if text != before:
                pg["text"] = text
                touched = True
        if touched:
            io.open(path, "w", encoding="utf-8").write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
            changed.append("%s/%s" % (lang, fn))

    # 章节顺序与名称
    for lang in ("zh_cn", "en_us"):
        folder = os.path.join(BASE, lang, "categories")
        for fn in sorted(os.listdir(folder)):
            path = os.path.join(folder, fn)
            data = json.load(io.open(path, encoding="utf-8"))
            cat = fn[:-5]
            if cat in CATEGORY_SORT:
                data["sortnum"] = CATEGORY_SORT[cat]
            override = CATEGORY_TEXT.get(lang, {}).get(cat)
            if override:
                data["name"], data["description"] = override
            io.open(path, "w", encoding="utf-8").write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

    # data 树镜像到 assets 树
    for sub in ("categories", "entries"):
        for lang in ("zh_cn", "en_us"):
            src = os.path.join(BASE, lang, sub)
            dst = os.path.join(ASSETS, lang, sub)
            os.makedirs(dst, exist_ok=True)
            for fn in os.listdir(src):
                shutil.copyfile(os.path.join(src, fn), os.path.join(dst, fn))

    print("changed entries:", len(changed))
    for c in changed:
        print(" -", c)


if __name__ == "__main__":
    main()
