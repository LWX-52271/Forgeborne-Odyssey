"""把熔炼炉口的提示语从"两片范"改成"一块母模"。

用法：py tools/dev/refresh_furnace_msgs.py
"""
import io
import json

PATH = "src/main/resources/assets/forgeborneodyssey/lang/"
PREFIX = "message.forgeborneodyssey.smelting."

ZH = {
    "mold_hung": "§a挂上一块 %s 的母模，可以装芯、浇注了。",
    "mold_full": "§7炉口已经挂着一块母模了——要换，先潜行空手取下来。",
    "mold_no_form": "§c这块母模还没刻型腔——拿范料重新刻一件。",
    "mold_taken_back": "§7把炉口挂着的 %s 块母模取了回来。",
    "mold_poured": "§a铜水灌进型腔，接下来只看火候——冷透了再敲开，早敲一件器就拉歪了。",
    "mold_short_pour": "§c铜水凉了半路，型腔没灌满——白灌了一炉。",
    "mold_cold": "§c母模才 %s ℃，得焐到 %s ℃ 才浇得动——铜水碰冷壁立刻凝壳，后面灌进去的接不上。",
    "cast_taken": "§a敲开母模，取出一块带浇口的毛坯。母模碎了，得重刻一块。",
    "cast_failed": "§c敲开母模，倒出来的是一块废料——回炉还能出七成。",
    "cast_cold_shut": "§c铜水在模口凝了壳，没流到底——冷隔，出来的是废料。",
    "cast_cooling": "§8母模还烫手，再等 %s 秒。",
    "core_no_pair": "§c炉口还没挂母模，芯没处插。",
    "core_mismatch": "§c插不进去：手里是 %s 的芯，母模上开的是 %s。",
}

EN = {
    "mold_hung": "§aA %s master mold is hung. Put a core in if it needs one, then pour.",
    "mold_full": "§7A master mold is already hung - sneak with an empty hand to take it back.",
    "mold_no_form": "§cThis master has no cavity - cut a fresh one from mold loam.",
    "mold_taken_back": "§7Took back the %s master mold from the furnace mouth.",
    "mold_poured": "§aThe bronze runs into the cavity. Let it cool before you break the master open.",
    "mold_short_pour": "§cThe bronze chilled on the way and the cavity never filled - a wasted heat.",
    "mold_cold": "§cThe master is only %s C. Warm it to %s C first: bronze skins over on a cold wall and never joins.",
    "cast_taken": "§aThe master breaks open: a sprue-capped blank. The master is spent - cut another.",
    "cast_failed": "§cThe master breaks open on scrap - it still yields seven parts in ten at the furnace.",
    "cast_cold_shut": "§cThe bronze froze at the mouth and never reached the cavity - a cold shut, and only scrap.",
    "cast_cooling": "§8The master is still too hot to touch - %s s more.",
    "core_no_pair": "§cNo master is hung yet - there is nowhere to seat a core.",
    "core_mismatch": "§cIt will not fit: your core is for a %s, the master is cut for a %s.",
}


def apply(lang, table):
    path = PATH + lang + ".json"
    with io.open(path, encoding="utf-8") as fp:
        data = json.load(fp)
    changed = 0
    for key, value in table.items():
        full = PREFIX + key
        if full in data:
            data[full] = value
            changed += 1
    with io.open(path, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(data, fp, ensure_ascii=False, indent=2)
        fp.write("\n")
    print(lang, "updated", changed)


apply("zh_cn", ZH)
apply("en_us", EN)
