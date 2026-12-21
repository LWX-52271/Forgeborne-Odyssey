# -*- coding: utf-8 -*-
"""把 casting 第 5 页改成「合成台合范（两片陶范 + 草拌泥 + 绑扎料）、装芯，再挂炉口」。"""
import io
import json

ZH = (
    "现在的器物都小，一副范就是 $(li)§6两块外范§r 加 $(li)§6一根陶芯§r（只有斧要芯）。$(br2)"
    "组装在合成台里做：两片同一副的陶范摆上去，再抹一团 $(li)§6草拌泥§r（黏土掺草茎纤维）、扎一道 "
    "$(li)§6草茎纤维§r（或 §6纤维绳§r）绑扎，合出一件 $(li)§6合范§r。$(br2)"
    "接缝就靠这层泥和这道筋咬住——少了泥，两半合不严；少了筋，一浇就崩。$(br2)"
    "有銎的器再把陶芯和合范一起放进去，芯就摁进型腔了。$(br2)"
    "组装好的一副挂到炉口就是一个整体，炉口不再让你一片一片往上摆。$(br2)"
    "§8合范之前先看两件事§r：两片得是同一副（型式一样、块号不同），榫卯也得修过。$(br2)"
    "炉子先把范焐到 §6700 ℃§r 才好浇；冷范一浇，铜水碰壁就凝壳——冷隔。$(br2)"
    "手持 §6木钳§r 对准炉口浇，等 §630 秒§r，再敲开取 §6青铜毛坯§r。$(br2)"
    "§4外范浇一次就崩§r，两片连同芯一起报废；陶模不消耗，可以反复翻范。"
)

EN = (
    "Everything made now is small: a mold set is $(li)§6two outer halves§r plus $(li)§6one clay core§r "
    "(only axes need a core).$(br2)Assemble them at a crafting table: both halves of one set, one lump of "
    "$(li)§6daub§r, and one $(li)§6grass fibre§r (or §6fibre rope§r) to bind them, and out "
    "comes a $(li)§6joined mold§r.$(br2)The seam holds because of that clay and that cord - no clay and the "
    "halves will not close, no cord and it blows apart on the first pour.$(br2)Socketed pieces also take a "
    "core - add the clay core to the joined mold in the same grid.$(br2)The assembled set hangs on the "
    "furnace mouth as one piece - no more laying halves up one by one.$(br2)§8Before closing check two "
    "things§r: the halves must belong to the same set (same form, different numbers) and their joints must "
    "be chiselled.$(br2)Warm the mold to §6700 C§r first; pour into a cold mold and the bronze skins over - "
    "a cold shut.$(br2)Pour with a §6wooden clamp§r, wait §630 seconds§r, then strike it open for the "
    "§6bronze blank§r.$(br2)§4A fired mold cracks after one pour§r - both halves and the core are lost. "
    "The model survives and can be used again."
)

for lang, text in (('zh_cn', ZH), ('en_us', EN)):
    path = 'src/main/resources/data/forgeborneodyssey/patchouli_books/tutorial_guide/%s/entries/casting.json' % lang
    data = json.load(io.open(path, encoding='utf-8'))
    data['pages'][4]['text'] = text
    io.open(path, 'w', encoding='utf-8', newline='').write(
        json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    print('patched', path)
