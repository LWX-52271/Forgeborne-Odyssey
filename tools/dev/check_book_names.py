"""对照手册与 lang：①手册里被 §X…§r 强调却不在 lang 的名字 ②lang 里存在但手册从未提到的物品名。

用法（仓库根目录）：py tools/dev/check_book_names.py
"""
import io
import json
import os
import re
import sys

ROOT = os.getcwd()
BOOK = os.path.join(ROOT, "src/main/resources/data/forgeborneodyssey/patchouli_books/tutorial_guide")
LANG = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/lang")

CODE = re.compile(r"§[0-9a-fk-or]", re.IGNORECASE)
EMPH = re.compile(r"§[0-9a-fk-or]([^§]{1,24})§r", re.IGNORECASE)
PUNCT = set("，。：；！？、（）「」【】…—·")
VERBY = set("做放拿点敲浇烧挖砍盖装取收捡打搓割敲捏翻挂等捏阴干合范入出上下多少块片个次秒分钟天打开关闭")
SKIP_KEY = ("tooltip", "message.", "jei.", "advancement.", "guidebook.")


def load_lang(name):
    with io.open(os.path.join(LANG, name + ".json"), encoding="utf-8") as f:
        data = json.load(f)
    items, allnames = {}, set()
    for k, v in data.items():
        if not isinstance(v, str):
            continue
        plain = CODE.sub("", v)
        allnames.add(plain)
        if (k.startswith("item.") or k.startswith("block.")) and not any(s in k for s in SKIP_KEY):
            items[k] = plain
    return items, allnames


def walk_texts(obj, out):
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k in ("title", "text", "name") and isinstance(v, str):
                out.append(v)
            else:
                walk_texts(v, out)
    elif isinstance(obj, list):
        for v in obj:
            walk_texts(v, out)


def read_entries(lang):
    entry_dir = os.path.join(BOOK, lang, "entries")
    texts, per_file = [], {}
    for fn in sorted(os.listdir(entry_dir)):
        with io.open(os.path.join(entry_dir, fn), encoding="utf-8") as f:
            entry = json.load(f)
        local = []
        walk_texts(entry, local)
        per_file[fn] = " ".join(local)
        texts.extend(local)
    return texts, per_file


def is_name_like(frag, lang):
    if not frag or "%s" in frag or frag.startswith("$("):
        return False
    if any(ch in PUNCT for ch in frag) or any(ch.isdigit() for ch in frag):
        return False
    if lang == "zh_cn":
        return 2 <= len(frag) <= 6 and not any(ch in VERBY for ch in frag) and " " not in frag
    return 3 <= len(frag) <= 22 and len(frag.split()) <= 3


def known(frag, allnames):
    """手册里用简称（“焙砂”之于“铜焙砂”）也算对上，只要它是某个真名的子串。"""
    if frag in allnames:
        return True
    return any(frag in name for name in allnames)


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    for lang in ("zh_cn", "en_us"):
        items, allnames = load_lang(lang)
        texts, per_file = read_entries(lang)
        joined = " ".join(texts)

        print("== %s ==" % lang)
        # ① 手册强调但 lang 没有
        odd = {}
        for t in texts:
            for m in EMPH.finditer(t):
                frag = m.group(1).strip()
                if is_name_like(frag, lang) and not known(frag, allnames):
                    odd[frag] = odd.get(frag, 0) + 1
        print("  ①手册强调但 lang 里没有（%d）" % len(odd))
        for frag, n in sorted(odd.items(), key=lambda kv: -kv[1]):
            print("     %-24s x%d" % (frag, n))

        # ② lang 有、手册从没提
        missing = [(k, v) for k, v in items.items() if v and v not in joined]
        print("  ②lang 有但手册从未提到（%d / %d 项）" % (len(missing), len(items)))
        for k, v in sorted(missing):
            print("     %-52s %s" % (k, v))
        print()
    return 0


if __name__ == "__main__":
    sys.exit(main())
