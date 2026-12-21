#!/usr/bin/env python3
"""从 rock_src/<rock>/source.jpg 批量生成 16x16 岩石贴图（原版风格）。

流程与 gen_rock_tex_from_photo.py 相同，只是把每种岩性的参数写成表，
并把三项风格指标（低频/高频/邻域相关）和原版区间一起打印出来自检。

用法：
    python build_geo_photo_textures.py --list
    python build_geo_photo_textures.py sandstone limestone
    python build_geo_photo_textures.py all --install
    python build_geo_photo_textures.py all --sheet _geo_preview/photo_v2/sheet.png
"""
import argparse
import colorsys
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_rock_tex_from_photo as g  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SRC_ROOT = os.path.join(HERE, 'rock_src')
OUT_DIR = os.path.join(HERE, '..', '..', '_geo_preview', 'photo_v2')
ASSETS = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets',
                      'forgeborneodyssey', 'textures', 'block', 'geology')
VANILLA = 'D:/游戏/制作游戏/1.20.1/textures/block/'

# 每种岩性：crop（取样窗口，越大颗粒越粗）、pal_n（色阶数）、mean/std（目标亮度统计量）、
# sat（饱和度倍率）、tint（偏色）、sharp（锐化半径/强度）。
# mean 参考改造前那版贴图的明度，保证 28 种之间的明暗关系不变（白垩最亮、辉长最暗）。
P = {
    'amphibolite':        dict(crop=260, pal_n=7,  mean=0.32, std=0.10, sat=0.9, tint=(0.98, 1.0, 1.02), sharp=1.0, amt=1.5),
    'boulder_conglomerate': dict(crop=380, pal_n=9, mean=0.40, std=0.12, sat=0.9, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'cataclasite':        dict(crop=300, pal_n=7,  mean=0.45, std=0.11, sat=0.7, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.5),
    'chalk':              dict(crop=220, pal_n=5,  mean=0.86, std=0.07, sat=0.6, tint=(1.02, 1.01, 0.99), sharp=1.0, amt=1.4),
    'chert':              dict(crop=220, pal_n=6,  mean=0.48, std=0.07, sat=0.7, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.5),
    'claystone':          dict(crop=260, pal_n=6,  mean=0.62, std=0.09, sat=0.7, tint=(1.02, 1.0, 0.98), sharp=1.0, amt=1.4),
    'conglomerate':       dict(crop=400, pal_n=9,  mean=0.50, std=0.13, sat=0.9, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'dolomite':           dict(crop=260, pal_n=7,  mean=0.70, std=0.11, sat=0.7, tint=(1.01, 1.0, 0.99), sharp=1.0, amt=1.5),
    'fault_breccia':      dict(crop=360, pal_n=9,  mean=0.50, std=0.13, sat=0.9, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'gabbro':             dict(crop=260, pal_n=9,  mean=0.30, std=0.10, sat=0.8, tint=(0.98, 1.0, 1.02), sharp=1.0, amt=1.6),
    'gneiss':             dict(crop=320, pal_n=7,  mean=0.66, std=0.11, sat=0.7, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'granite':            dict(crop=260, pal_n=9,  mean=0.62, std=0.13, sat=1.0, tint=(1.03, 1.0, 0.97), sharp=1.0, amt=1.6),
    'granulite':          dict(crop=280, pal_n=8,  mean=0.62, std=0.11, sat=0.8, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.5),
    'hornfels':           dict(crop=240, pal_n=6,  mean=0.33, std=0.08, sat=0.8, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.5),
    'limestone':          dict(crop=240, pal_n=6,  mean=0.74, std=0.08, sat=0.7, tint=(1.01, 1.0, 0.98), sharp=1.0, amt=1.5),
    'marble':             dict(crop=260, pal_n=6,  mean=0.85, std=0.08, sat=0.6, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.4),
    'mudstone':           dict(crop=240, pal_n=6,  mean=0.50, std=0.09, sat=0.7, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.4),
    'mylonite':           dict(crop=280, pal_n=6,  mean=0.54, std=0.09, sat=0.7, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.4),
    'peridotite':         dict(crop=260, pal_n=8,  mean=0.30, std=0.10, sat=1.0, tint=(0.99, 1.01, 0.99), sharp=1.0, amt=1.5),
    'phyllite':           dict(crop=280, pal_n=6,  mean=0.54, std=0.09, sat=0.8, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'quartzite':          dict(crop=240, pal_n=6,  mean=0.80, std=0.09, sat=0.6, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.5),
    'rhyolite':           dict(crop=260, pal_n=7,  mean=0.70, std=0.11, sat=0.8, tint=(1.01, 1.0, 0.99), sharp=1.0, amt=1.5),
    'sandstone':          dict(crop=260, pal_n=7,  mean=0.74, std=0.10, sat=0.9, tint=(1.02, 1.0, 0.97), sharp=1.0, amt=1.5),
    'schist':             dict(crop=300, pal_n=7,  mean=0.62, std=0.10, sat=0.8, tint=(1.0, 1.0, 1.0), sharp=0.9, amt=1.3),
    'shale':              dict(crop=240, pal_n=6,  mean=0.38, std=0.08, sat=0.6, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.4),
    'siltstone':          dict(crop=240, pal_n=7,  mean=0.64, std=0.11, sat=0.9, tint=(1.02, 1.0, 0.98), sharp=1.0, amt=1.5),
    'slate':              dict(crop=260, pal_n=6,  mean=0.40, std=0.07, sat=0.7, tint=(0.99, 1.0, 1.02), sharp=0.9, amt=1.3),
    'spotted_slate':      dict(crop=260, pal_n=7,  mean=0.38, std=0.09, sat=0.8, tint=(1.0, 1.0, 1.0), sharp=1.0, amt=1.4),
}

# 原版石类贴图的风格区间（由 vanilla stone/diorite/granite/andesite/tuff 统计）
BAND = dict(lp=(0.010, 0.050), adj=(0.055, 0.170), corr=(-0.05, 0.65))


def metrics(im):
    a = np.asarray(im.convert('RGB'), dtype=np.float32) / 255
    l = a.mean(2)
    lp = float(l.reshape(4, 4, 4, 4).mean(axis=(1, 3)).std())
    adj = float((np.abs(np.diff(l, axis=1)).mean() + np.abs(np.diff(l, axis=0)).mean()) / 2)
    x = l[:, :-1].ravel() - l.mean()
    y = l[:, 1:].ravel() - l.mean()
    corr = float((x * y).mean() / (x.std() * y.std() + 1e-9))
    return lp, adj, corr, float(l.mean()), float(l.std())


def mean_sat(im):
    a = np.asarray(im.convert('RGB'), dtype=np.float32) / 255
    mx = a.max(2)
    mn = a.min(2)
    return float(np.where(mx > 0, (mx - mn) / np.maximum(mx, 1e-6), 0).mean())


def target_sat(rock):
    """沿用改造前那版贴图的饱和度（略降一点，别比原版更艳）。"""
    p = os.path.join(OUT_DIR, 'old', rock + '.png')
    if not os.path.exists(p):
        return None
    return mean_sat(Image.open(p)) * 0.9


def old_hue_sat(rock):
    """沿用改造前那版贴图的平均色相/饱和度，避免照片打光把色相带跑（碎屑岩会发绿）。"""
    p = os.path.join(OUT_DIR, 'old', rock + '.png')
    if not os.path.exists(p):
        return None, None, None
    a = np.asarray(Image.open(p).convert('RGB'), dtype=np.float32) / 255
    m = a.reshape(-1, 3).mean(0)
    h, s, v = colorsys.rgb_to_hsv(*[float(c) for c in m])
    return h, s, v


def palette_hue(h, s, v, n, lo, hi):
    tops = np.linspace(v * lo, min(0.99, v * hi), n)
    return [tuple(int(c * 255 + 0.5) for c in colorsys.hsv_to_rgb(h, min(1.0, s), t))
            for t in tops]


def band_gap(lp, adj, corr):
    """离原版区间多远（0 = 完全在区间内）。"""
    def d(v, rng):
        if v < rng[0]:
            return (rng[0] - v) / max(rng[1] - rng[0], 1e-6)
        if v > rng[1]:
            return (v - rng[1]) / max(rng[1] - rng[0], 1e-6)
        return 0.0
    return d(lp, BAND['lp']) + d(adj, BAND['adj']) + d(corr, BAND['corr'])


def render(rock, src, hp, p, seek=True, log=print):
    kw = dict(size=16, mean=p['mean'], std=p['std'], sat=p['sat'], tint=p['tint'],
              gamma=0.95, contrast=1.1, plane=True, palette='auto', pal_n=p['pal_n'],
              pal_sat=p['sat'], pal_lo=0.62, pal_hi=1.28, blur=0.0, rank_gamma=0.95,
              speckle=0, sharp=p['sharp'], sharp_amt=p['amt'])
    if seek:
        kw_seam = {k: v for k, v in kw.items() if k in ('size', 'mean', 'std', 'sat', 'tint')}
        kw_seam['plane'] = False
        try:
            cands = g.seek(hp, p['crop'], kw_seam, coarse=COARSE[0], fine=8, top=6,
                           min_detail=0.015, log=lambda *_: None)
            sc, x, y = cands[0][0], cands[0][1], cands[0][2]
        except SystemExit:
            h, w, _ = hp.shape
            x, y, sc = (w - p['crop']) // 2, (h - p['crop']) // 2, 0.0
    else:
        h, w, _ = hp.shape
        x, y, sc = (w - p['crop']) // 2, (h - p['crop']) // 2, 0.0

    im = g.tile_from(hp, x, y, p['crop'], **dict(kw, palette=None))
    # 调色板跨度按这张图自己的亮度分位数定，固定 0.62~1.28 在低对比岩性上会塌成一块灰
    lum = np.asarray(im, dtype=np.float32).mean(2) / 255
    mu = float(lum.mean())
    lo = max(0.35, min(float(np.percentile(lum, 4)) / max(mu, 1e-6) * 0.98, 0.9))
    hi = max(1.05, min(float(np.percentile(lum, 96)) / max(mu, 1e-6) * 1.02, 1.75))
    # 色相/饱和度沿用旧贴图：照片的打光很容易带偏色（碎屑岩发绿、辉长发蓝）
    oh, osat, _ov = old_hue_sat(rock)
    if oh is not None and osat is not None:
        kw['palette'] = palette_hue(oh, osat * 0.95, p['mean'], p['pal_n'], lo, hi)
    else:
        kw['pal_lo'], kw['pal_hi'] = lo, hi
    im = g.tile_from(hp, x, y, p['crop'], **kw)
    lp, adj, corr, m, s = metrics(im)
    return dict(im=im, x=x, y=y, seam=sc, lp=lp, adj=adj, corr=corr, mean=m, std=s,
                gap=band_gap(lp, adj, corr), p=dict(p))


COARSE = [40]  # seek 粗搜步长；调大能显著提速（80 约快 4 倍）


def build_one(rock, seek=True, log=print, tries=4):
    src = os.path.join(SRC_ROOT, rock, 'source.jpg')
    if not os.path.exists(src):
        log('  [%s] 缺 source.jpg，跳过' % rock)
        return None
    base = P[rock]
    hp_cache = {}

    def get_hp(crop):
        sig = max(2.0, 0.4 * crop)
        key = (crop, round(sig, 1))
        if key not in hp_cache:
            hp_cache[key] = g.prepare_hp(src, sig)
        return hp_cache[key]

    p = dict(base)
    best = None
    for i in range(tries):
        r = render(rock, src, get_hp(p['crop']), p, seek=seek, log=log)
        if best is None or r['gap'] < best['gap'] - 0.02:
            best = r
            best['p'] = dict(p)
        if r['gap'] <= 0.0:
            break
        # 低频太多 → 锐化加强 + 采样更细（crop 变小）；高频不足 → 同样处理
        p = dict(p)
        p['amt'] = min(3.2, p['amt'] * 1.25)
        p['sharp'] = min(1.6, p['sharp'] * 1.1)
        p['pal_n'] = min(12, p['pal_n'] + 1)
        p['crop'] = max(140, int(p['crop'] * 0.85))

    im = best['im']
    os.makedirs(OUT_DIR, exist_ok=True)
    out = os.path.join(OUT_DIR, rock + '.png')
    im.save(out)
    flag = '' if best['gap'] <= 0.0 else '  <-- 超区间'
    log('  %-20s win(%d,%d) seam %.3f | lp %.3f adj %.3f corr %+.2f | m %.2f s %.3f'
        '  crop %d n %d amt %.2f%s'
        % (rock, best['x'], best['y'], best['seam'], best['lp'], best['adj'], best['corr'],
           best['mean'], best['std'], best['p']['crop'], best['p']['pal_n'],
           best['p']['amt'], flag))
    return dict(rock=rock, **{k: best[k] for k in ('x', 'y', 'seam', 'lp', 'adj', 'corr',
                                                  'mean', 'std', 'gap')})


def install(rocks, log=print):
    for r in rocks:
        src = os.path.join(OUT_DIR, r + '.png')
        if not os.path.exists(src):
            continue
        dst = os.path.join(ASSETS, r + '.png')
        Image.open(src).convert('RGBA').save(dst)
        log('  安装 %s' % dst)


def make_compare_sheet(rocks, path, scale=7, cols=7):
    items = []
    for r in rocks:
        p = os.path.join(OUT_DIR, r + '.png')
        if os.path.exists(p):
            items.append((r, Image.open(p).convert('RGB')))
    if not items:
        return
    n = len(items)
    rows = (n + cols - 1) // cols
    cell = 16 * scale
    sheet = Image.new('RGB', (cols * (cell + 6), rows * (cell + 18)), (18, 18, 20))
    d = ImageDraw.Draw(sheet)
    for i, (nm, im) in enumerate(items):
        x, y = (i % cols) * (cell + 6) + 3, (i // cols) * (cell + 18) + 3
        sheet.paste(im.resize((cell, cell), Image.NEAREST), (x, y))
        d.text((x, y + cell + 2), nm, fill=(235, 235, 235))
    sheet.save(path)
    print('  对照表 %s' % path)


def main(argv=None):
    ap = argparse.ArgumentParser(description='批量生成原版风格岩石贴图')
    ap.add_argument('rocks', nargs='*')
    ap.add_argument('--list', action='store_true', help='列出参数表')
    ap.add_argument('--install', action='store_true', help='直接安装到 assets')
    ap.add_argument('--no-seek', action='store_true', help='不搜接缝，取中心窗口')
    ap.add_argument('--sheet', default=None, help='生成总览对照表到这个路径')
    ap.add_argument('--coarse', type=int, default=40, help='seek 粗搜步长（越大越快，默认 40）')
    a = ap.parse_args(argv)

    if a.list:
        for k, v in P.items():
            print('%-22s %s' % (k, v))
        return

    rocks = a.rocks
    if not rocks or rocks == ['all']:
        rocks = list(P)
    COARSE[0] = a.coarse
    done = []
    for r in rocks:
        res = build_one(r, seek=not a.no_seek)
        if res:
            done.append(r)
    if a.install:
        install(done)
    if a.sheet:
        make_compare_sheet(done, a.sheet)


if __name__ == '__main__':
    sys.exit(main())
