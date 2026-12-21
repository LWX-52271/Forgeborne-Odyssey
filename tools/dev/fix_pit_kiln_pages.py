"""重写坑窑手册第 6、12 页（生坯种类 / 陶芯 spotlight）。

只在一次性修复时用：先前用 shell 双引号传参，$(br2) 被 bash 当命令替换吞掉了。
"""
import io
import json

BASE = "src/main/resources/data/forgeborneodyssey/patchouli_books/tutorial_guide/"

P5_ZH = (
    "混合泥坯与范料能塑成八种生坯（坩埚、陶芯、耐火砖、冶炼陶吹管四种为有损塑形，配方里要额外加掺和料）：$(br2)"
    "$(li)§4坩埚生坯§r——烧成灰陶坩埚，耐火容器，需还原气氛、900℃$(br)"
    "$(li)§4陶芯生坯§r——用范料塑、在砧上压过型，烧成陶芯，浇有銎器时撑出内腔$(br)"
    "$(li)§4耐火砖生坯§r——烧成 2 块耐火红砖，需 1000℃ 并保持一段时间$(br)"
    "$(li)§4冶炼陶吹管生坯§r——烧成冶炼陶吹管，金属加工用，需强还原、950℃$(br)"
    "$(li)§4陶罐生坯§r——烧成陶罐，9 格容器$(br)"
    "$(li)§4陶水罐生坯§r——烧成陶水罐，随身的水容器$(br)"
    "$(li)§4纺锤轮生坯§r——烧成陶纺锤轮，配合草茎纤维做纤维绳$(br)"
    "$(li)§4陶弹丸生坯§r——烧成陶弹丸，投石索弹药$(br2)"
    "后四种只要 600℃ 就能烧成。$(br2)"
    "§8母模不用入窑：范料刻出来的它就是烧过的陶。"
)

P11_ZH = (
    "§4§l陶芯§r$(br2)氧化气氛、850℃ 以上烧成。"
    "浇有銎的器物（斧）时它撑出内腔，銎口才不会被铜水灌死。$(br2)"
    "没压过型的空芯、型式对不上的芯，装不进模里。"
)

P5_EN = (
    "Combined clay and loam shape eight kinds of greenware "
    "(crucible, core, brick and blowpipe are lossy - their recipes take extra temper):$(br2)"
    "$(li)§4Crucible Greenware§r - fires into a gray crucible, needs reducing, 900 C$(br)"
    "$(li)§4Core Greenware§r - shaped from loam, pressed with a form on the anvil, "
    "fires into a clay core that holds a socket open$(br)"
    "$(li)§4Brick Greenware§r - two fired bricks, needs 1000 C and time$(br)"
    "$(li)§4Blowpipe Greenware§r - fires into a ceramic blowpipe, needs strong reducing, 950 C$(br)"
    "$(li)§4Pot Greenware§r - a 9-slot pot$(br)"
    "$(li)§4Water Jug Greenware§r - a jug you can carry$(br)"
    "$(li)§4Spinning Whorl Greenware§r - a whorl for twisting cordage$(br)"
    "$(li)§4Sling Bullet Greenware§r - ammunition for a sling$(br2)"
    "The last four fire at just 600 C.$(br2)"
    "§8A master mold never goes in the kiln: cutting it out of loam already fires it."
)

P11_EN = (
    "§4§lClay Core§r$(br2)Fired above 850 C in an oxidizing atmosphere. "
    "It holds a socket open when you pour a socketed piece - an axe - "
    "so the bronze cannot fill it.$(br2)"
    "An uncut core, or one pressed from another pattern, will not seat in the mold."
)


def rewrite(lang_dir, page5, page11, item_id):
    path = BASE + lang_dir + "/entries/pit_kiln.json"
    with io.open(path, encoding="utf-8") as fp:
        data = json.load(fp)
    data["pages"][5]["text"] = page5
    data["pages"][11]["text"] = page11
    if "item" in data["pages"][11]:
        data["pages"][11]["item"] = item_id
    with io.open(path, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(data, fp, ensure_ascii=False, indent=2)
        fp.write("\n")
    print("rewrote", path)


rewrite("zh_cn", P5_ZH, P11_ZH, "forgeborneodyssey:mold_core")
rewrite("en_us", P5_EN, P11_EN, "forgeborneodyssey:mold_core")
