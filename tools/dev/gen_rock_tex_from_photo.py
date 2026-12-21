#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""gen_rock_tex_from_photo.py — 把真实岩石照片处理成 16x16 方块贴图。

和 gen_geo_textures_*.py（纯程序化噪声）不同，这里是"照片 -> 像素贴图"：
照片提供真实的矿物颗粒/层理结构，脚本负责把光照压平、挑一个接缝最小的取样窗口、
把色调统计量拉回 Minecraft 贴图的区间，最后面积平均到 16x16。

处理链（每一步都可以关）：
  1. 压平光照   out = A / blur(A, sigma≈0.4×crop) —— 只去掉大尺度明暗，矿物颗粒保留
  2. 去平面梯度  对亮度拟合 a+bx+cy 并减掉
  3. 调色       亮度拉到 --mean/--std，色度按 --sat 缩放，可用 --tint 偏色
  4. 降采样     面积平均（BOX）到 --size，默认 16（16 的整数倍窗口 = 天然无缝）
  5. 影调曲线   --gamma 提亮基质、--contrast 拉 S 曲线分开矿物与基质
  6. 减色       --colors N，让画面更像像素画而不是糊照片
  7. 接缝挑选   --seek：在照片上滑窗搜索"左右/上下边缘最接得上"的窗口（比羽化好，
                羽化会把颗粒糊掉）。默认粗搜 40px 步长，再在候选附近细搜 8px。

用法示例
--------
    DPY='C:/Users/86134/.dsh/dsh-runtimes/dsh-primary-runtime/dependencies/python/python.exe'
    # 自动搜窗口，出 1 张成品 + 预览
    "$DPY" gen_rock_tex_from_photo.py --src rock_src/granite/source.jpg \
        --crop 240 --seek --out ../../_geo_preview/photo_trial/granodiorite.png
    # 一次看多个颗粒尺度，出一张对比图
    "$DPY" gen_rock_tex_from_photo.py --src rock_src/granite/source.jpg --variants
"""
import argparse
import colorsys
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SRC_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'rock_src')


# --------------------------------------------------------------------------- #
# 基础工具
# --------------------------------------------------------------------------- #
def to_float(im):
    return np.asarray(im, dtype=np.float32) / 255.0


def to_image(a):
    return Image.fromarray(np.clip(a * 255.0 + 0.5, 0, 255).astype(np.uint8), 'RGB')


def luma(a):
    return a[..., 0] * 0.299 + a[..., 1] * 0.587 + a[..., 2] * 0.114


# --------------------------------------------------------------------------- #
# 1) 压平光照：整张照片只做一次（这样滑窗搜索不用重复模糊）
# --------------------------------------------------------------------------- #
def prepare_hp(path, sigma_px, floor=0.06):
    """返回反照率图：每个通道除以自身的大模糊，去掉阳光/弧面/阴影的大尺度明暗。"""
    full = to_float(Image.open(path).convert('RGB'))
    blur = np.stack([
        np.asarray(Image.fromarray((full[..., c] * 255).astype(np.uint8), 'L')
                   .filter(ImageFilter.GaussianBlur(sigma_px)), dtype=np.float32) / 255.0
        for c in range(3)
    ], axis=-1)
    blur = np.maximum(blur, floor)
    return np.clip(full / blur * float(luma(full).mean()), 0.0, 1.0)


def remove_plane(a):
    """去掉亮度上的线性梯度，修掉"半边亮半边暗"。"""
    s = a.shape[0]
    yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
    X = np.stack([np.ones(s * s), (xx / s - 0.5).ravel(), (yy / s - 0.5).ravel()], axis=1)
    lum = luma(a)
    coef, *_ = np.linalg.lstsq(X, lum.ravel(), rcond=None)
    plane = (X @ coef).reshape(s, s)
    return np.clip(a * (lum / np.maximum(plane, 1e-3))[..., None], 0.0, 1.0)


# --------------------------------------------------------------------------- #
# 2) 调色：亮度统计量 + 色度缩放
# --------------------------------------------------------------------------- #
def grade(a, mean, std, sat, tint=(1.0, 1.0, 1.0)):
    lum = luma(a)
    cur_mean, cur_std = float(lum.mean()), float(lum.std()) + 1e-6
    target = (lum - cur_mean) / cur_std * std + mean
    chroma = a - lum[..., None]
    chroma = chroma * sat
    tint = np.asarray(tint, dtype=np.float32)
    tint = tint / max(float(luma(tint[None, None, :])[0, 0]), 1e-6)
    out = (target[..., None] + chroma) * tint[None, None, :]
    return np.clip(out, 0.0, 1.0)


# --------------------------------------------------------------------------- #
# 3) 面积平均到 size x size
# --------------------------------------------------------------------------- #
def box_down(a, size):
    s = a.shape[0]
    k = s // size
    s2 = k * size
    a = a[:s2, :s2]
    return a.reshape(size, k, size, k, 3).mean(axis=(1, 3))


# --------------------------------------------------------------------------- #
# 4) 影调曲线：gamma 提亮基质，contrast 拉 S 曲线把矿物从基质里分出来
# --------------------------------------------------------------------------- #
def tone_curve(a, gamma=1.0, contrast=1.0):
    a = np.clip(a, 0.0, 1.0) ** gamma
    return np.clip(0.5 + (a - 0.5) * contrast, 0.0, 1.0)


# --------------------------------------------------------------------------- #
# 5) 减色（可选）
# --------------------------------------------------------------------------- #
def quantize(a, colors):
    if not colors:
        return a
    im = to_image(a).quantize(colors=int(colors), method=Image.MEDIANCUT,
                              dither=Image.NONE).convert('RGB')
    return to_float(im)


# --------------------------------------------------------------------------- #
# 6) 原版风格：小调色板 + 大色块
#
# 观察 D:\游戏\制作游戏\1.20.1\textures\block 的原版贴图：16x16 但**只有 4-10 个颜色**
# （stone 4 色、diorite 6 色、granite 10 色），没有抖动、没有渐变，靠"某几个色块连成
# 2-4 px 的团"来表现结构。照片直接降到 16 px 会留几百个颜色、1 px 抖动，所以看着像照片
# 不像像素画。这里的做法：亮度排序 → 模糊半像素把 1 px 噪声并成团 → 映射到一条
# 由照片自身色相生成的 N 级色棒上。
# --------------------------------------------------------------------------- #
def blur_tex(a, radius):
    if radius <= 0:
        return a
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGB')
    return to_float(im.filter(ImageFilter.GaussianBlur(radius)))


def rank01(a, gamma=1.0):
    """亮度换成 0..1 的分位数（等面积），gamma<1 偏亮、>1 偏暗。"""
    L = luma(a)
    order = L.ravel().argsort().argsort().astype(np.float32)
    return (((order + 0.5) / L.size) ** gamma).reshape(L.shape)


def palette_auto(a, n=8, sat=0.5, lo=0.45, hi=1.5, hue_shift=0.0):
    """从贴图自身的色相生成一条 N 级色棒（不是从照片里挑颜色，保证调色板干净）。"""
    m = a.reshape(-1, 3).mean(0)
    h, s, v = colorsys.rgb_to_hsv(*[float(c) for c in m])
    h = (h + hue_shift) % 1.0
    tops = np.linspace(v * lo, min(0.97, v * hi), n)
    return [tuple(int(c * 255 + 0.5) for c in colorsys.hsv_to_rgb(h, min(1.0, s * sat), t))
            for t in tops]


def palette_parse(spec, a, n=8):
    """--palette 支持 'auto' 或 'RRGGBB,RRGGBB,...'。"""
    if spec is None:
        return None
    spec = spec.strip()
    if spec.lower() in ('auto', 'auto:0.5'):
        return palette_auto(a, n)
    cols = []
    for tok in spec.split(','):
        tok = tok.strip().lstrip('#')
        if len(tok) != 6:
            raise SystemExit('调色板颜色要写成 RRGGBB：%r' % tok)
        cols.append(tuple(int(tok[i:i + 2], 16) for i in (0, 2, 4)))
    return cols


def despeckle(idx, rounds=1, thr=2):
    """把孤立的 1 px 噪点并进邻居（原版贴图里几乎没有孤立单像素）。"""
    out = idx.copy()
    for _ in range(rounds):
        nb = np.stack([np.roll(out, 1, 0), np.roll(out, -1, 0),
                       np.roll(out, 1, 1), np.roll(out, -1, 1)])
        med = np.median(nb, axis=0)
        iso = np.abs(nb - out).min(0) >= thr
        out = np.where(iso, med, out).astype(int)
    return out


def apply_palette(a, pal, gamma=0.9, speckle=1):
    n = len(pal)
    idx = np.clip((rank01(a, gamma) * (n - 1) + 0.5).astype(int), 0, n - 1)
    if speckle:
        idx = despeckle(idx, speckle)
    p = np.asarray(pal, dtype=np.float32) / 255.0
    return p[idx]


# --------------------------------------------------------------------------- #
# 7) 统计量回拉（避免减色/曲线把对比度吃掉）
# --------------------------------------------------------------------------- #
def feat_normalize(a, mean, std):
    lum = luma(a)
    m, s = float(lum.mean()), float(lum.std()) + 1e-6
    out = (a - lum[..., None]) + ((lum - m) / s * std + mean)[..., None]
    return np.clip(out, 0.0, 1.0)


# --------------------------------------------------------------------------- #
# 8) 一张 16x16：从反照率图的 (x, y) 取 crop 窗口
# --------------------------------------------------------------------------- #
def tile_from(hp, x, y, crop, size=16, mean=0.60, std=0.145, sat=1.0,
              tint=(1.0, 1.0, 1.0), gamma=1.0, contrast=1.0, colors=0,
              plane=True, palette=None, pal_n=8, blur=0.7, rank_gamma=0.9,
              speckle=1, hue_shift=0.0, pal_sat=0.5, pal_lo=0.45, pal_hi=1.5,
              sharp=0.0, sharp_amt=1.0):
    a = hp[y:y + crop, x:x + crop]
    if a.shape[0] != crop or a.shape[1] != crop:
        raise ValueError('窗口越界')
    if plane:
        a = remove_plane(a)
    a = grade(a, mean, std, sat, tint)
    a = box_down(a, size)
    a = tone_curve(a, gamma, contrast)
    if sharp:
        a = unsharp(a, sharp, sharp_amt)
    if palette:
        pal = palette if isinstance(palette, list) else \
            palette_auto(a, pal_n, pal_sat, lo=pal_lo, hi=pal_hi, hue_shift=hue_shift)
        a = blur_tex(a, blur)
        a = apply_palette(a, pal, rank_gamma, speckle)
    else:
        if blur:
            a = blur_tex(a, blur)
        a = quantize(a, colors)
        a = feat_normalize(a, mean, std)
    return Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGB')


def unsharp(a, radius=1.0, amount=1.0):
    """在 16x16 上做非锐化掩蔽，把 2-4 px 的团块打散成 1-2 px 的颗粒。

    原版石类贴图是**几乎不相关**的白噪声（diorite 邻域相关 +0.28），
    而照片降采样出来的是成片的矿物团（相关 +0.6 以上）——这就是"比原版模糊"的根源：
    低频（大团）多、高频（逐像素跳变）少。sharp 只拉高频，不动整体明暗。"""
    if not radius:
        return a
    tile = np.tile(a, (3, 3, 1))
    lo = np.asarray(Image.fromarray((tile * 255).astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(radius)), dtype=np.float32) / 255.0
    n = a.shape[0]
    lo = lo[n:2 * n, n:2 * n]
    return np.clip(a + (a - lo) * amount, 0.0, 1.0)


# --------------------------------------------------------------------------- #
# 8) 接缝搜索：滑窗找"左右/上下边缘最接得上"的窗口
# --------------------------------------------------------------------------- #
def seam_score(t):
    a = to_float(t)
    return float((np.abs(a[:, 0] - a[:, -1]).mean() + np.abs(a[0] - a[-1]).mean()) / 2)


def detail_score(hp, x, y, crop, size=16):
    """窗口本身的细节量（面积平均后的亮度标准差）。太低的窗口是一块死面，接缝当然好，
    但做出来就是一块糊；搜索时要把它筛掉。"""
    a = hp[y:y + crop, x:x + crop]
    a = box_down(a, size)
    return float(luma(a).std())


def seek(hp, crop, kw, coarse=40, fine=8, top=6, min_detail=0.06, log=print):
    """粗搜整张照片，筛掉"细节太少"的死面窗口，再在最优候选附近细搜。"""
    h, w, _ = hp.shape
    best = []
    for y in range(0, h - crop + 1, coarse):
        for x in range(0, w - crop + 1, coarse):
            det = detail_score(hp, x, y, crop)
            if det < min_detail:
                continue
            t = tile_from(hp, x, y, crop, **kw)
            best.append((seam_score(t), x, y, det))
    if not best:
        raise SystemExit('没有细节足够的取样窗口，把 --min-detail 调低一点')
    best.sort()
    log('  粗搜 %d 个窗口，最好 %.4f' % (len(best), best[0][0]))
    cand = []
    for s0, x0, y0, _d in best[:top]:
        for dy in range(-coarse, coarse + 1, fine):
            for dx in range(-coarse, coarse + 1, fine):
                x = min(max(x0 + dx, 0), w - crop)
                y = min(max(y0 + dy, 0), h - crop)
                det = detail_score(hp, x, y, crop)
                if det < min_detail:
                    continue
                cand.append((seam_score(tile_from(hp, x, y, crop, **kw)), x, y, det))
    cand.sort()
    log('  细搜后最好 %.4f @ (%d,%d)' % (cand[0][0], cand[0][1], cand[0][2]))
    out, seen = [], set()
    for s, x, y, d in cand:
        if (x, y) in seen:
            continue
        seen.add((x, y))
        out.append((s, x, y, d))
        if len(out) >= top:
            break
    return out


# --------------------------------------------------------------------------- #
# 预览
# --------------------------------------------------------------------------- #
def save_scaled(im, path, scale, tiles=1):
    n = im.size[0]
    big = Image.new('RGBA', (n * tiles, n * tiles))
    for x in range(tiles):
        for y in range(tiles):
            big.paste(im.convert('RGBA'), (x * n, y * n))
    ensure_dir(path)
    big.resize((big.size[0] * scale, big.size[1] * scale), Image.NEAREST).save(path)


def ensure_dir(path):
    d = os.path.dirname(os.path.abspath(path))
    if d and not os.path.isdir(d):
        os.makedirs(d, exist_ok=True)


def save_wall(im, path, px=32, n=6):
    """模拟一堵墙：每块 px 像素、n x n 块。"""
    wall = Image.new('RGB', (px * n, px * n))
    t = im.convert('RGB').resize((px, px), Image.NEAREST)
    for i in range(n):
        for j in range(n):
            wall.paste(t, (i * px, j * px))
    ensure_dir(path)
    wall.save(path)


def make_sheet(items, path, scale=6, cols=4):
    """items: [(label, Image)] -> 一张对比图（每格 3x3 平铺放大）。"""
    cell = 16 * scale * 3 + 16
    rows = (len(items) + cols - 1) // cols
    sheet = Image.new('RGB', (cols * cell, rows * (cell + 20)), (18, 18, 20))
    d = ImageDraw.Draw(sheet)
    for i, (label, im) in enumerate(items):
        x0 = (i % cols) * cell
        y0 = (i // cols) * (cell + 20)
        tile = Image.new('RGBA', (48, 48))
        for x in range(3):
            for y in range(3):
                tile.paste(im.convert('RGBA'), (x * 16, y * 16))
        tile = tile.convert('RGB').resize((48 * scale, 48 * scale), Image.NEAREST)
        sheet.paste(tile, (x0 + 8, y0 + 8))
        d.text((x0 + 8, y0 + cell + 4), label, fill=(230, 230, 230))
    ensure_dir(path)
    sheet.save(path)


# --------------------------------------------------------------------------- #
# CLI
# --------------------------------------------------------------------------- #
def main(argv=None):
    p = argparse.ArgumentParser(description='真实岩石照片 -> 16x16 方块贴图')
    p.add_argument('--src', required=True, help='源照片路径')
    p.add_argument('--out', help='输出 PNG（16x16 RGBA）')
    p.add_argument('--crop', type=int, default=240, help='取样窗口边长（px），决定颗粒粗细')
    p.add_argument('--crop-x', type=float, default=None,
                   help='窗口横向位置 0..1（不给则居中；--seek 时忽略）')
    p.add_argument('--crop-y', type=float, default=None, help='窗口纵向位置 0..1')
    p.add_argument('--crop-px', default=None,
                   help='直接给窗口左上角像素坐标 X,Y（配合 --seek 找到的结果复现）')
    p.add_argument('--size', type=int, default=16, help='交付分辨率，默认 16')
    p.add_argument('--sigma', type=float, default=0.4,
                   help='压平光照的模糊比例（相对 crop，默认 0.4），0=关')
    p.add_argument('--mean', type=float, default=0.60, help='目标平均亮度 0..1')
    p.add_argument('--std', type=float, default=0.145, help='目标亮度标准差')
    p.add_argument('--sat', type=float, default=1.0, help='色度缩放，1=保留原色')
    p.add_argument('--tint', default='1,0.97,0.94', help='偏色，如 0.96,1.0,1.06（偏冷）')
    p.add_argument('--gamma', type=float, default=0.9, help='gamma，<1 提亮基质')
    p.add_argument('--contrast', type=float, default=1.15, help='S 曲线强度，1=不变')
    p.add_argument('--colors', type=int, default=0, help='减色到 N 色，0=不减')
    p.add_argument('--palette', default='auto',
                   help="原版风格小调色板：'auto'（默认，按照片色相生成）、"
                        "'RRGGBB,RRGGBB,...' 自定义、'none' 关闭")
    p.add_argument('--pal-n', type=int, default=8, help='auto 调色板的色阶数，原版 4-10')
    p.add_argument('--pal-sat', type=float, default=0.5, help='auto 调色板的饱和度倍率')
    p.add_argument('--pal-lo', type=float, default=0.45,
                   help='auto 调色板最暗一级 = 平均亮度 x 该值')
    p.add_argument('--pal-hi', type=float, default=1.5,
                   help='auto 调色板最亮一级 = 平均亮度 x 该值（上限 0.97）')
    p.add_argument('--hue-shift', type=float, default=0.0, help='色相偏移 0..1（0.02≈暖一点）')
    p.add_argument('--blur', type=float, default=0.7,
                   help='量化前的高斯模糊半径（px@16），把 1 px 噪声并成团')
    p.add_argument('--rank-gamma', type=float, default=0.9,
                   help='亮度分位数 gamma，<1 偏亮（基质亮、暗点少）')
    p.add_argument('--speckle', type=int, default=1, help='去孤立单像素的轮数，0=关')
    p.add_argument('--sharp', type=float, default=0.0,
                   help='非锐化掩蔽半径（px@16），1.0 左右把矿物团打散成颗粒；0=关')
    p.add_argument('--sharp-amt', type=float, default=1.0, help='锐化强度')
    p.add_argument('--no-plane', action='store_true', help='关掉线性梯度去除')
    p.add_argument('--seek', action='store_true', help='滑窗搜索接缝最小的取样窗口')
    p.add_argument('--seek-step', type=int, default=40, help='粗搜步长 px')
    p.add_argument('--variants', action='store_true', help='一次出多个 crop 的对比图')
    p.add_argument('--tag', default='rock', help='对比图/预览文件名标签')
    args = p.parse_args(argv)

    if not os.path.exists(args.src):
        raise SystemExit('找不到源照片: %s' % args.src)
    tint = tuple(float(v) for v in args.tint.split(','))

    sigma_px = max(2.0, args.sigma * args.crop) if args.sigma > 0 else 0.0
    hp = prepare_hp(args.src, sigma_px) if sigma_px else \
        to_float(Image.open(args.src).convert('RGB'))
    h, w, _ = hp.shape

    kw = dict(size=args.size, mean=args.mean, std=args.std, sat=args.sat, tint=tint,
              gamma=args.gamma, contrast=args.contrast, colors=args.colors,
              plane=not args.no_plane, pal_n=args.pal_n, blur=args.blur,
              rank_gamma=args.rank_gamma, speckle=args.speckle,
              hue_shift=args.hue_shift, pal_sat=args.pal_sat,
              pal_lo=args.pal_lo, pal_hi=args.pal_hi,
              sharp=args.sharp, sharp_amt=args.sharp_amt)
    if args.palette and args.palette.lower() != 'none':
        kw['palette'] = args.palette if args.palette.lower() == 'auto' \
            else palette_parse(args.palette, None)
    # 评接缝时不用去梯度（反照率图已经压平了，lstsq 很慢）
    kw_seam = {k: v for k, v in kw.items() if k in ('size', 'mean', 'std', 'sat', 'tint')}
    kw_seam['plane'] = False

    if args.variants:
        items = []
        for crop in (160, 240, 320, 400):
            hpc = hp
            crop = min(crop, min(h, w))
            x = int(((w - crop) // 2) // 16 * 16)
            y = int(((h - crop) // 2) // 16 * 16)
            items.append(('crop %d' % crop, tile_from(hpc, x, y, crop, **kw)))
        out = args.out or ('%s_variants.png' % args.tag)
        make_sheet(items, out)
        print('wrote', out)
        return

    if args.crop_px:
        x, y = (int(v) for v in args.crop_px.split(','))
        x = min(max(x, 0), w - args.crop)
        y = min(max(y, 0), h - args.crop)
        print('  指定窗口 (x=%d, y=%d)' % (x, y))
    elif args.seek:
        print('搜索取样窗口...')
        cands = seek(hp, args.crop, kw_seam, coarse=args.seek_step, log=print)
        if args.out:
            items = [('%.4f @%d,%d d%.3f' % c[:4],
                      tile_from(hp, c[1], c[2], args.crop, **kw)) for c in cands[:6]]
            make_sheet(items, os.path.splitext(args.out)[0] + '_cands.png', cols=3)
        score, x, y, det = cands[0]
        print('  选用 (x=%d, y=%d) 接缝分 %.4f 细节 %.3f' % (x, y, score, det))
    else:
        cx = 0.5 if args.crop_x is None else args.crop_x
        cy = 0.5 if args.crop_y is None else args.crop_y
        x = int(round(cx * (w - args.crop))) // 16 * 16
        y = int(round(cy * (h - args.crop))) // 16 * 16

    im = tile_from(hp, x, y, args.crop, **kw)
    if args.out:
        os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
        im.save(args.out)
        arr = to_float(im)
        print('wrote %s  %dx%d  mean=%.3f std=%.3f 窗(%d,%d) crop=%d'
              % (args.out, im.size[0], im.size[1], arr.mean(), arr.std(),
                 x, y, args.crop))
        base = os.path.splitext(args.out)[0]
        save_scaled(im, base + '_preview.png', 12, tiles=3)
        save_wall(im, base + '_wall.png', 32, 6)


if __name__ == '__main__':
    sys.exit(main())
