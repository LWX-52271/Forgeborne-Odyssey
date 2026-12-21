"""把 DEM 烘成 Minecraft 世界用的高度图：重采样 → 崖壁锐化 → 16bit PNG。

用法（Windows 用 DSH 自带 python）:
  py -X utf8 tools/dev/bake_daigu.py --lon 118.10 --lat 36.00 --size 512 --meters-per-block 2

输出:
  src/main/resources/data/forgeborneodyssey/heightmaps/<name>.png
  src/main/resources/data/forgeborneodyssey/heightmaps/<name>.json  (元数据)

高度图里的像素值 = 方块高度 Y（已经含海平面 63），Java 侧双线性采样后直接用。
"""
import argparse
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fetch_dem import fetch_tile, lonlat_to_tile  # noqa: E402

SEA_LEVEL = 63
Y_MAX = 690
Y_MIN = -64


def bilinear(src, out_size):
    h, w = src.shape
    ys = np.clip((np.arange(out_size) + 0.5) * (h / out_size) - 0.5, 0, h - 1)
    xs = np.clip((np.arange(out_size) + 0.5) * (w / out_size) - 0.5, 0, w - 1)
    y0 = np.floor(ys).astype(int)
    x0 = np.floor(xs).astype(int)
    y1 = np.minimum(y0 + 1, h - 1)
    x1 = np.minimum(x0 + 1, w - 1)
    wy = (ys - y0)[:, None]
    wx = (xs - x0)[None, :]
    top = src[np.ix_(y0, x0)] * (1 - wx) + src[np.ix_(y0, x1)] * wx
    bot = src[np.ix_(y1, x0)] * (1 - wx) + src[np.ix_(y1, x1)] * wx
    return top * (1 - wy) + bot * wy


def load_region(lon, lat, size, meters_per_block, zoom=14):
    """返回以 (lon,lat) 为中心、边长 size*meters_per_block 米的高程矩阵（米）。"""
    size_m = size * meters_per_block
    dlat = size_m / 2.0 / 110574.0
    dlon = size_m / 2.0 / (111320.0 * math.cos(math.radians(lat)))
    px0, py0 = lonlat_to_tile(lon - dlon, lat + dlat, zoom)
    px1, py1 = lonlat_to_tile(lon + dlon, lat - dlat, zoom)
    tx0, ty0 = int(math.floor(px0)), int(math.floor(py0))
    tx1, ty1 = int(math.floor(px1)), int(math.floor(py1))
    rows = []
    for ty in range(ty0, ty1 + 1):
        rows.append(np.concatenate([fetch_tile(zoom, tx, ty) for tx in range(tx0, tx1 + 1)], axis=1))
    mosaic = np.concatenate(rows, axis=0)
    ix0, iy0 = int(round((px0 - tx0) * 256)), int(round((py0 - ty0) * 256))
    ix1, iy1 = int(round((px1 - tx0) * 256)), int(round((py1 - ty0) * 256))
    crop = mosaic[iy0:iy1, ix0:ix1]
    return bilinear(crop, size)


def smooth_noise(shape, cells, seed):
    """低一频平滑噪声，值域约 [-1,1]；cells 越小波长越长（cells=shape/40 → 波长 40 方块）。"""
    rng = np.random.default_rng(seed)
    small = rng.uniform(-1.0, 1.0, (max(2, int(cells)), max(2, int(cells)))).astype(np.float32)
    img = Image.fromarray(((small + 1) * 127.5).astype(np.uint8))
    big = np.asarray(img.resize((shape[1], shape[0]), Image.BICUBIC), dtype=np.float32)
    return big / 127.5 - 1.0


def sharpen_cliffs(h, meters_per_block, strength=1.0, step_m=12.0, seed=7,
                   threshold=0.25, span=0.5, warp=0.18, rough=1.6):
    """坡度门控的崖壁锐化：只在陡坡处把地形栅格化成台阶（平顶+垂直崖），缓坡不动。

    threshold/span 的单位是「米 / 方块」（即坡度正切）：0.25 ≈ 14°，0.75 ≈ 37°。
    warp  ：用低频噪声抖动阈值，让崖线的水平位置弯曲（否则切面是一条直棱）。
    rough ：在锐化区域叠 ±rough 米的高频粗糙度，避免顶面和崖壁像玻璃一样平。
    """
    gy, gx = np.gradient(h)
    slope = np.hypot(gx, gy)  # 米 / 方块（已重采样到每方块一个样本）
    thr = threshold + smooth_noise(h.shape, h.shape[0] / 40.0, seed + 11) * warp
    mask = np.clip((slope - thr) / span, 0.0, 1.0) * strength
    rng = np.random.default_rng(seed)
    jitter = rng.uniform(-step_m * 0.35, step_m * 0.35, h.shape)
    terraced = np.round((h + jitter) / step_m) * step_m
    grain = smooth_noise(h.shape, h.shape[0] / 3.0, seed + 23) * rough
    grain += rng.uniform(-0.5, 0.5, h.shape) * rough * 0.5
    return h * (1 - mask) + terraced * mask + grain * mask, float(mask.mean())


def _label4(mask):
    """4-连通的连通域标记（不依赖 scipy）。"""
    from collections import deque
    h, w = mask.shape
    labels = np.zeros((h, w), np.int32)
    sizes = [0]
    cur = 0
    for y0 in range(h):
        row = mask[y0]
        for x0 in range(w):
            if not row[x0] or labels[y0, x0]:
                continue
            cur += 1
            q = deque([(y0, x0)])
            labels[y0, x0] = cur
            n = 0
            while q:
                cy, cx = q.popleft()
                n += 1
                if cy > 0 and mask[cy - 1, cx] and not labels[cy - 1, cx]:
                    labels[cy - 1, cx] = cur; q.append((cy - 1, cx))
                if cy + 1 < h and mask[cy + 1, cx] and not labels[cy + 1, cx]:
                    labels[cy + 1, cx] = cur; q.append((cy + 1, cx))
                if cx > 0 and mask[cy, cx - 1] and not labels[cy, cx - 1]:
                    labels[cy, cx - 1] = cur; q.append((cy, cx - 1))
                if cx + 1 < w and mask[cy, cx + 1] and not labels[cy, cx + 1]:
                    labels[cy, cx + 1] = cur; q.append((cy, cx + 1))
            sizes.append(n)
    return labels, sizes


def _band(mask, maxd):
    """到 mask 的近似距离（4 邻域逐波及，单位像素），返回 (d, 累计波次)。"""
    d = np.full(mask.shape, np.float32(maxd + 1))
    d[mask] = 0.0
    cur = mask.copy()
    for i in range(1, maxd + 1):
        nxt = cur.copy()
        nxt[1:, :] |= cur[:-1, :]
        nxt[:-1, :] |= cur[1:, :]
        nxt[:, 1:] |= cur[:, :-1]
        nxt[:, :-1] |= cur[:, 1:]
        d[nxt & ~cur] = float(i)
        cur = nxt
    return d


def mesaify(h, meters_per_block, min_prominence=25.0, min_area_px=150, max_area_px=60000,
            wall_deg=75.0, top_noise=0.8, amplify=1.0, max_elev=740.0, seed=5, summit_tol=4.0):
    """方案 A：只把真正的「平顶」削成崮——顶面拍平、四周切出陡崖，其余保留真实坡度。

    min_prominence 是平顶相对周围谷底的相对高差（米）；低于它的不碰。
    wall_deg 决定崖壁水平宽度：W = 相对高差 / tan(wall_deg)，即 78° 时 60 米高差 ≈ 13 米宽的崖面。
    """
    bpb = max(meters_per_block, 0.25)
    gy, gx = np.gradient(h, bpb)
    slope = np.hypot(gx, gy)
    flat = slope < 0.20
    labels, sizes = _label4(flat)
    rng = np.random.default_rng(seed)
    out = h.copy()
    made = []
    for i in range(1, len(sizes)):
        if sizes[i] < min_area_px or sizes[i] > max_area_px:
            continue
        m = labels == i
        ys, xs = np.where(m)
        T = float(np.median(h[m]))
        y0, y1 = max(0, ys.min() - 200), min(h.shape[0], ys.max() + 201)
        x0, x1 = max(0, xs.min() - 200), min(h.shape[1], xs.max() + 201)
        sub = h[y0:y1, x0:x1]
        subm = m[y0:y1, x0:x1]
        maxd = int(round(200 / bpb))
        dloc = _band(subm, maxd)
        dmin = int(round(60 / bpb))
        ring = (dloc >= dmin) & (dloc <= maxd)
        if ring.sum() < 50:
            continue
        base = float(np.percentile(sub[ring], 20))
        prom = T - base
        if prom < min_prominence:
            continue
        # 关键：崮必须是「局部最高」——否则会把山坡中段的缓坡台肩拍平，
        # 从山脚看上去只是山坡上多了一块平台，和周围融为一体。
        local_max = float(np.percentile(sub, 98))
        if T < local_max - summit_tol:
            continue
        # 相对高差放大：30 米 DEM 会把崮体抹平到 25–50 米，真实崮常有 100 米以上
        if amplify != 1.0:
            T = min(max_elev, base + prom * amplify)
            prom = T - base
        W = int(np.clip(round(prom / math.tan(math.radians(wall_deg)) / bpb), 2, 60))
        # 顶面拍平（允许很小的凹凸）
        out[y0:y1, x0:x1][subm] = T + rng.uniform(-top_noise, top_noise, size=int(subm.sum()))
        # 外圈切崖：崖脚取「沿各自向外方向 W 格外的真实地面」，避免固定谷底把坡地切成凹坑
        band = (dloc > 0) & (dloc <= W)
        if band.any():
            dfrac = np.clip(dloc / float(W), 0.0, 1.0)
            gy_d, gx_d = np.gradient(dloc.astype(np.float32))
            nrm = np.hypot(gx_d, gy_d) + 1e-6
            hh, ww = sub.shape
            yy = np.arange(hh)[:, None]
            xx = np.arange(ww)[None, :]
            iy = np.clip(np.round(yy + gy_d / nrm * W).astype(int), 0, hh - 1)
            ix = np.clip(np.round(xx + gx_d / nrm * W).astype(int), 0, ww - 1)
            foot = np.minimum(sub[iy, ix], sub)
            target = T - (T - foot) * np.sqrt(dfrac)
            cut = np.maximum(np.minimum(sub, target), foot)
            sub2 = out[y0:y1, x0:x1]
            sub2[band] = cut[band]
        made.append((int(x0 + (x1 - x0) / 2), int(y0 + (y1 - y0) / 2), T, prom, W))
    return out, made


def summitify(h, meters_per_block, min_prom=45.0, cap_radius_m=40.0, wall_deg=72.0,
              raise_m=15.0, max_elev=740.0, seed=5, max_count=120, min_spacing_m=90.0):
    """按真实山顶造崮：找局部最高点 → 削平山顶成盖 → 四周切崖。

    和 mesaify 的区别：mesaify 只认「已经是平顶」的地方，而 30 米 DEM 里崮顶
    早被抹圆了，于是只能平掉半山腰的缓坡台肩，看起来和山坡融为一体。
    summitify 直接认山顶，把山顶削成平盖再往下切 —— 这正是真实崮的成因。
    """
    from PIL import ImageFilter
    bpb = max(meters_per_block, 0.25)
    n = h.shape[0]
    s = h.astype(np.float32)
    for _ in range(max(1, int(round(10 / bpb)))):
        # 不用 np.roll（会在边界卷绕出假山顶），用边界复制做一次 5 点平滑
        p = np.pad(s, 1, mode="edge")
        s = (p[1:-1, 1:-1] * 4 + p[:-2, 1:-1] + p[2:, 1:-1] + p[1:-1, :-2] + p[1:-1, 2:]) / 8.0
    win = max(3, int(round(70 / bpb)) | 1)
    mx = np.asarray(Image.fromarray(s).filter(ImageFilter.MaxFilter(win)))
    margin = int(round(100 / bpb))
    cand = np.argwhere((s >= mx - 0.02) & (np.arange(n)[:, None] >= margin) & (np.arange(n)[:, None] < n - margin))
    rng = np.random.default_rng(seed)
    out = h.copy()
    made = []
    ring_i = int(round(min_spacing_m / bpb))
    for y, x in cand:
        if len(made) >= max_count:
            break
        if any(abs(y - m[1]) < ring_i and abs(x - m[0]) < ring_i for m in made):
            continue
        r_mid = int(round(300 / bpb))
        y0, y1 = max(0, y - r_mid), min(n, y + r_mid + 1)
        x0, x1 = max(0, x - r_mid), min(n, x + r_mid + 1)
        sub = h[y0:y1, x0:x1]
        yy, xx = np.mgrid[y0:y1, x0:x1]
        dist = np.hypot(yy - y, xx - x)
        ring = (dist > 200 / bpb) & (dist <= 420 / bpb)
        if ring.sum() < 100:
            continue
        foot = float(np.percentile(sub[ring], 20))
        top = float(h[y, x])
        prom = top - foot
        if prom < min_prom:
            continue
        T = min(max_elev, top + raise_m)
        W = int(np.clip(round((T - foot) / math.tan(math.radians(wall_deg)) / bpb), 3, 80))
        rc = int(np.clip(round(cap_radius_m / bpb), 2, 60))
        # 顶盖不能是正圆：用两三阶角向傅里叶把边缘拧成不规则形，否则进游戏就是一圈「圆盘子」
        ang = np.arctan2(yy - y, xx - x)
        ph = rng.uniform(0, 6.283, 3)
        wobble = 1.0 + 0.20 * np.sin(3 * ang + ph[0]) + 0.12 * np.sin(5 * ang + ph[1]) \
                 + 0.07 * np.sin(8 * ang + ph[2])
        rr = dist / wobble
        cap = rr <= rc
        band = (rr > rc) & (rr <= rc + W)
        if not cap.any() or not band.any():
            continue
        sub2 = out[y0:y1, x0:x1]
        sub2[cap] = T + rng.uniform(-0.7, 0.7, size=int(cap.sum()))
        if band.any():
            dfrac = np.clip((rr[band] - rc) / float(W), 0.0, 1.0)
            # 崖脚按方向取：沿这像素向外走到崖带外缘，取那里真实地表作脚。
            # 用统一 foot 会把整圈旋到比周围山坡还低 → 山顶外一圈环形大坑。
            by, bx = yy[band], xx[band]
            ux, uy = (bx - x), (by - y)
            nrm = np.maximum(np.hypot(ux, uy), 1e-6)
            r_out = rc + W + 3
            fy = np.clip(np.round(y + uy / nrm * r_out).astype(int), 0, n - 1)
            fx = np.clip(np.round(x + ux / nrm * r_out).astype(int), 0, n - 1)
            foot_dir = h[fy, fx].astype(np.float32)
            target = T - (T - foot_dir) * dfrac ** 0.6
            sub2[band] = np.minimum(sub2[band], target)
        made.append((int(x), int(y), T, prom, W))
    return out, made


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lon", type=float, default=118.10)
    ap.add_argument("--lat", type=float, default=36.00)
    ap.add_argument("--size", type=int, default=512)
    ap.add_argument("--meters-per-block", type=float, default=2.0)
    ap.add_argument("--vertical-scale", type=float, default=0.85)
    ap.add_argument("--name", default="daigu_512")
    ap.add_argument("--no-sharpen", action="store_true")
    ap.add_argument("--step", type=float, default=12.0, help="台阶高度（米）")
    ap.add_argument("--threshold", type=float, default=0.25, help="开始阶梯化的坡度（米/方块）")
    ap.add_argument("--mesa", action="store_true", help="方案 A：只削真正平顶的崮")
    ap.add_argument("--prominence", type=float, default=25.0, help="平顶的最小相对高差（米）")
    ap.add_argument("--amplify", type=float, default=1.0, help="崮体相对高差的放大倍数")
    ap.add_argument("--summit-tol", type=float, default=4.0,
                    help="平顶必须是局部最高点（允许低于局部最高这么多米）")
    ap.add_argument("--summit", action="store_true", help="按真实山顶造崮（推荐）")
    ap.add_argument("--cap-radius", type=float, default=40.0, help="崮顶平盖半径（米）")
    ap.add_argument("--raise-m", dest="raise_m", type=float, default=15.0, help="崮顶相对真实山顶抬高（米）")
    ap.add_argument("--max-elev", type=float, default=740.0, help="放大后的高程上限（米）")
    ap.add_argument("--detail", type=float, default=1.2, help="整体细节起伏幅度（米）")
    ap.add_argument("--edge-falloff", type=float, default=400.0,
                    help="外圈多少米内把高程跌回平原（0=不跌，用于顶接真实地形）")
    ap.add_argument("--edge-target", type=float, default=88.0, help="外圈跌落目标高程（米）")
    args = ap.parse_args()

    elev = load_region(args.lon, args.lat, args.size, args.meters_per_block)
    raw = elev.copy()
    sharpened = 0.0
    mesas = []
    if args.summit:
        elev, mesas = summitify(elev, args.meters_per_block, min_prom=args.prominence,
                                cap_radius_m=args.cap_radius, raise_m=args.raise_m,
                                max_elev=args.max_elev)
        sharpened = float((np.abs(elev - raw) > 0.05).mean())
        print(f"崮：{len(mesas)} 座，改动面积 {sharpened * 100:.1f}%")
        for cx, cy, t, prom, wd in mesas[:12]:
            print(f"  px({cx},{cy}) 顶 {t:.0f}m 高差 {prom:.0f}m 崖宽 {wd}px")
    elif args.mesa:
        elev, mesas = mesaify(elev, args.meters_per_block, min_prominence=args.prominence,
                              amplify=args.amplify, max_elev=args.max_elev)
        sharpened = float((np.abs(elev - raw) > 0.05).mean())
        print(f"崮：{len(mesas)} 座，改动面积 {sharpened * 100:.1f}%")
        for cx, cy, t, prom, wd in mesas[:12]:
            print(f"  px({cx},{cy}) 顶 {t:.0f}m 高差 {prom:.0f}m 崖宽 {wd}px")
    elif not args.no_sharpen:
        elev, sharpened = sharpen_cliffs(elev, args.meters_per_block,
                                         step_m=args.step, threshold=args.threshold)

    y = SEA_LEVEL + elev * args.vertical_scale
    if args.edge_falloff > 0:
        # 把样片外圈的落差在高度域里消化掉：贴边一圈从 DEM 高程平滑降到边缘目标高度，
        # 这样接进省份地形时两边高差只有一二十米，羽化带不会变成一圈垂直墙。
        n = args.size
        yy, xx = np.mgrid[0:n, 0:n]
        d_edge = np.minimum(np.minimum(xx, n - 1 - xx), np.minimum(yy, n - 1 - yy)) * args.meters_per_block
        t = np.clip(d_edge / args.edge_falloff, 0.0, 1.0)
        t = t * t * (3 - 2 * t)
        y = args.edge_target + (y - args.edge_target) * t
    if args.detail > 0:
        # DEM 重采样到 1 格后就变成一大块平滑面，补一层 20–40 米的细节起伏
        cells = args.size / max(1.0, 25.0 / args.meters_per_block)
        y += smooth_noise((args.size, args.size), cells, 99) * args.detail / args.vertical_scale
    y = np.clip(np.round(y), Y_MIN, Y_MAX).astype(np.uint16)

    out_dir = os.path.join("src", "main", "resources", "data", "forgeborneodyssey", "heightmaps")
    os.makedirs(out_dir, exist_ok=True)
    png = os.path.join(out_dir, args.name + ".png")
    Image.fromarray(y).save(png)

    d = np.abs(np.diff(y.astype(np.int32), axis=1))
    ang = np.degrees(np.arctan(d / max(args.meters_per_block, 0.01)))
    meta = {
        "center": [args.lon, args.lat],
        "size_px": args.size,
        "meters_per_block": args.meters_per_block,
        "vertical_scale": args.vertical_scale,
        "y_min": int(y.min()),
        "y_max": int(y.max()),
        "elev_min": round(float(elev.min()), 1),
        "elev_max": round(float(elev.max()), 1),
        "cliff_mask_mean": round(sharpened, 3),
        "mesa_count": len(mesas),
        "slope_gt45_pct": round(float((ang > 45).mean() * 100), 2),
        "slope_gt60_pct": round(float((ang > 60).mean() * 100), 2),
    }
    with open(os.path.join(out_dir, args.name + ".json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=2)
    print(json.dumps(meta, ensure_ascii=False, indent=2))
    print("写出", png)


if __name__ == "__main__":
    main()
