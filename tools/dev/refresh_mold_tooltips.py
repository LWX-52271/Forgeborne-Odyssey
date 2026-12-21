"""母模时代的说明文字：把还写着"范/压型"的几条改成"母模/刻型腔"。

用法：py tools/dev/refresh_mold_tooltips.py
"""
import io
import json

PATH = "src/main/resources/assets/forgeborneodyssey/lang/"

ZH = {
    "item.forgeborneodyssey.mold.form": "§6母模上刻的是：%s",
    "item.forgeborneodyssey.mold.blank": "§8一块没刻过的板——先拿凿子刻出型腔",
    "message.forgeborneodyssey.anvil.core_pressed": "§6芯上压出了 %s 的内腔，得配同一型式的母模。",
    "message.forgeborneodyssey.anvil.blank_form_fixed": "§7型式是浇铸时从母模上带下来的，石砧只把它敲实。",
}

EN = {
    "item.forgeborneodyssey.mold.form": "§6Cut for: %s",
    "item.forgeborneodyssey.mold.blank": "§8A plate with no cavity yet - cut one with a chisel",
    "message.forgeborneodyssey.anvil.core_pressed": "§6A %s socket is pressed into the core - it only fits a master cut for the same form.",
    "message.forgeborneodyssey.anvil.blank_form_fixed": "§7The form came from the master during the pour - the bench only trues it up.",
}


def apply(lang, table):
    path = PATH + lang + ".json"
    with io.open(path, encoding="utf-8") as fp:
        data = json.load(fp)
    changed = 0
    for key, value in table.items():
        if key in data:
            data[key] = value
            changed += 1
    with io.open(path, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(data, fp, ensure_ascii=False, indent=2)
        fp.write("\n")
    print(lang, "updated", changed)


apply("zh_cn", ZH)
apply("en_us", EN)
