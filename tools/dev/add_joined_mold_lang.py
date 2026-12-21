# -*- coding: utf-8 -*-
"""合范：lang 键插入（不动其它行、不整篇重排）。"""
import io
import json

ZH = 'src/main/resources/assets/forgeborneodyssey/lang/zh_cn.json'
EN = 'src/main/resources/assets/forgeborneodyssey/lang/en_us.json'

ZH_NEW = [
    ('item.forgeborneodyssey.joined_mold', '合范'),
    ('item.forgeborneodyssey.joined_mold.named', '%s合范'),
    ('item.forgeborneodyssey.joined_mold.tooltip',
     '§8两片陶范合起来的一副，挂到炉口浇\n§8有銎的器还得往里插一根芯，浇完连范带芯一起砸开'),
    ('item.forgeborneodyssey.joined_mold.solid', '§8实心件，不用芯——直接挂炉口'),
    ('item.forgeborneodyssey.joined_mold.core_set', '§2芯已插在型腔里'),
    ('item.forgeborneodyssey.joined_mold.core_missing', '§c有銎，还差一根芯'),
    ('message.forgeborneodyssey.joined_mold.core_in', '§6把 %s 的芯插进了型腔，这副范可以上炉口了。'),
    ('message.forgeborneodyssey.joined_mold.core_already', '§c这副范里已经插着芯了。'),
    ('message.forgeborneodyssey.joined_mold.core_mismatch', '§c这根芯对不上——这副范是 %s 的。'),
    ('message.forgeborneodyssey.joined_mold.no_hollow', '§c%s 是实心浇的，用不上芯。'),
    ('message.forgeborneodyssey.joined_mold.core_missing_hint',
     '§c这型有銎：先在手上把芯插进合范（主手合范、副手陶芯），不然銎口会被铜水灌死。'),
    ('message.forgeborneodyssey.fired_mold.joined', '§6两片 %s 的陶范合上了——有銎的话再插芯。'),
    ('message.forgeborneodyssey.fired_mold.join_mismatch', '§c两片对不上：得是同一副、而且不是同一个块号。'),
    ('message.forgeborneodyssey.fired_mold.join_unfitted', '§c榫卯还没修——先在石砧上用凿子修边，再合。'),
    ('message.forgeborneodyssey.smelting.mold_need_join', '§c单片陶范挂不住：先在手上把两片合成一副合范。'),
    ('message.forgeborneodyssey.smelting.mold_mounted', '§6一副 %s 的合范挂上了，焐热就能浇。'),
]

EN_NEW = [
    ('item.forgeborneodyssey.joined_mold', 'Joined Mold'),
    ('item.forgeborneodyssey.joined_mold.named', '%s Joined Mold'),
    ('item.forgeborneodyssey.joined_mold.tooltip',
     '§8Two halves closed into one mold, ready for the furnace mouth\n§8Socketed pieces also need a core inside; mold and core both shatter after the pour'),
    ('item.forgeborneodyssey.joined_mold.solid', '§8Cast solid - no core needed, hang it as is'),
    ('item.forgeborneodyssey.joined_mold.core_set', '§2Core seated in the cavity'),
    ('item.forgeborneodyssey.joined_mold.core_missing', '§cSocketed - still needs a core'),
    ('message.forgeborneodyssey.joined_mold.core_in', '§6Seated the %s core. This mold can go on the furnace.'),
    ('message.forgeborneodyssey.joined_mold.core_already', '§cThis mold already holds a core.'),
    ('message.forgeborneodyssey.joined_mold.core_mismatch', '§cThat core does not fit - this mold is for %s.'),
    ('message.forgeborneodyssey.joined_mold.no_hollow', '§cA %s is cast solid - no core needed.'),
    ('message.forgeborneodyssey.joined_mold.core_missing_hint',
     '§cSocketed piece: seat the core in the joined mold first (mold in main hand, core in off hand), or the bronze will plug the socket.'),
    ('message.forgeborneodyssey.fired_mold.joined', '§6Closed the two %s halves into one mold. Add a core if it is socketed.'),
    ('message.forgeborneodyssey.fired_mold.join_mismatch',
     '§cThese two do not match: they must belong to the same set and be different halves.'),
    ('message.forgeborneodyssey.fired_mold.join_unfitted',
     '§cThe joint is not cut yet - chisel the edges on a stone anvil first.'),
    ('message.forgeborneodyssey.smelting.mold_need_join',
     '§cA single half will not hang: close both halves into one mold in your hands first.'),
    ('message.forgeborneodyssey.smelting.mold_mounted', '§6A %s mold is on the furnace mouth - warm it up and pour.'),
]


def patch(path, entries, anchor_key):
    text = io.open(path, encoding='utf-8').read()
    data = json.loads(text)
    missing = [k for k, _ in entries if k in data]
    if missing:
        raise SystemExit('already present: %s' % missing)
    lines = text.split('\n')
    idx = None
    for i, line in enumerate(lines):
        if '"%s"' % anchor_key in line:
            idx = i
            break
    if idx is None:
        raise SystemExit('anchor not found: %s' % anchor_key)
    block = ['  "%s": %s,' % (k, json.dumps(v, ensure_ascii=False)) for k, v in entries]
    lines[idx + 1:idx + 1] = block
    out = '\n'.join(lines)
    json.loads(out)          # 立刻验一遍语法
    io.open(path, 'w', encoding='utf-8', newline='').write(out)
    print('patched', path, len(entries))


patch(ZH, ZH_NEW, 'item.forgeborneodyssey.fired_mold.tooltip')
patch(EN, EN_NEW, 'item.forgeborneodyssey.fired_mold.tooltip')
