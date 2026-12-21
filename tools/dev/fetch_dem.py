"""从 AWS Terrain Tiles (Terrarium, 免 key) 下载真实高程，裁成一块地图高度图。

用法（Windows 用 py -X utf8）:
  py -X utf8 tools/dev/fetch_dem.py --lon 118.05 --lat 35.95 --size 512
  py -X utf8 tools/dev/fetch_dem.py --lon 118.05 --lat 35.95 --size 2000 --meters-per-block 1 --out tools/dev/dem/daigu_2km.png

输出:
  <out>.png   16bit 灰度，像素值 = 生成时的方块高度 Y（海平面 63 + 高程 / meters_per_block）
  <out>.json  元数据（bbox、zoom、分辨率、高程范围）

Terrarium 编码: elev = R*256 + G + B/256 - 32768（米）
"""
import argparse
import json
import math
import os
import subprocess
import sys

import numpy as np
from PIL import Image

TILE_URL = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"
CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "_dem_cache")

SEA_LEVEL = 63


def lonlat_to_tile(lon, lat, zoom):
    n = 2 ** zoom
    x = (lon + 180.0) / 360.0 * n
    sin_lat = math.sin(math.radians(lat))
    y = (0.5 - math.log((1 + sin_lat) / (1 - sin_lat)) / (4 * math.pi)) * n
    return x, y


def tile_to_lonlat(x, y, zoom):
    n = 2 ** zoom
    lon = x / n * 360.0 - 180.0
    lat = math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * y / n))))
    return lon, lat


def fetch_tile(z, x, y):
    os.makedirs(CACHE, exist_ok=True)
    path = os.path.join(CACHE, f"{z}_{x}_{y}.png")
    if not os.path.exists(path):
        url = TILE_URL.format(z=z, x=x, y=y)
        r = subprocess.run(["curl", "-sfL", "-o", path, url])
        if r.returncode != 0 or os.path.getsize(path) == 0:
            raise RuntimeError(f"下载失败: {url}")
    img = Image.open(path).convert("RGB")
    a = np.asarray(img, dtype=np.float32)
    elev = a[:, :, 0] * 256.0 + a[:, :, 1] + a[:, :, 2] / 256.0 - 32768.0
    return elev


def bilinear(src, out_size):
    h, w = src.shape
    ys = (np.arange(out_size) + 0.5) * (h / out_size) - 0.5
    xs = (np.arange(out_size) + 0.5) * (w / out_size) - 0.5
    ys = np.clip(ys, 0, h - 1)
    xs = np.clip(xs, 0, w - 1)
    y0 = np.floor(ys).astype(int)
    x0 = np.floor(xs).astype(int)
    y1 = np.minimum(y0 + 1, h - 1)
    x1 = np.minimum(x0 + 1, w - 1)
    wy = (ys - y0)[:, None]
    wx = (xs - x0)[None, :]
    top = src[np.ix_(y0, x0)] * (1 - wx) + src[np.ix_(y0, x1)] * wx
    bot = src[np.ix_(y1, x0)] * (1 - wx) + src[np.ix_(y1, x1)] * wx
    return top * (1 - wy) + bot * wy


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lon", type=float, required=True)
    ap.add_argument("--lat", type=float, required=True)
    ap.add_argument("--size", type=int, default=512, help="输出像素数（= 方块数）")
    ap.add_argument("--meters-per-block", type=float, default=1.0)
    ap.add_argument("--zoom", type=int, default=14)
    ap.add_argument("--out", default=None)
    args = ap.parse_args()

    size_m = args.size * args.meters_per_block
    m_per_deg_lat = 110574.0
    m_per_deg_lon = 111320.0 * math.cos(math.radians(args.lat))
    dlat = size_m / 2.0 / m_per_deg_lat
    dlon = size_m / 2.0 / m_per_deg_lon
    lon0, lon1 = args.lon - dlon, args.lon + dlon
    lat0, lat1 = args.lat - dlat, args.lat + dlat

    px0, py0 = lonlat_to_tile(lon0, lat1, args.zoom)  # 左上
    px1, py1 = lonlat_to_tile(lon1, lat0, args.zoom)  # 右下
    tx0, ty0 = int(math.floor(px0)), int(math.floor(py0))
    tx1, ty1 = int(math.floor(px1)), int(math.floor(py1))

    rows = []
    for ty in range(ty0, ty1 + 1):
        row = [fetch_tile(args.zoom, tx, ty) for tx in range(tx0, tx1 + 1)]
        rows.append(np.concatenate(row, axis=1))
    mosaic = np.concatenate(rows, axis=0)

    # 裁到 bbox
    fx0 = (px0 - tx0) * 256.0
    fy0 = (py0 - ty0) * 256.0
    fx1 = (px1 - tx0) * 256.0
    fy1 = (py1 - ty0) * 256.0
    ix0, iy0 = int(round(fx0)), int(round(fy0))
    ix1, iy1 = int(round(fx1)), int(round(fy1))
    crop = mosaic[iy0:iy1, ix0:ix1]
    if crop.size == 0:
        raise RuntimeError("bbox 裁出空图，检查经纬度/zoom")

    elev = bilinear(crop, args.size)

    y = SEA_LEVEL + elev / args.meters_per_block
    y = np.clip(np.round(y), -64, 690).astype(np.uint16)

    out = args.out or os.path.join("tools", "dev", "dem", f"dem_{args.lon:.3f}_{args.lat:.3f}_{args.size}.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    Image.fromarray(y, mode="I;16").save(out)

    meta = {
        "center": [args.lon, args.lat],
        "bbox": [lon0, lat0, lon1, lat1],
        "size_px": args.size,
        "meters_per_block": args.meters_per_block,
        "zoom": args.zoom,
        "dem_m_per_px": round(360.0 * 111320.0 * math.cos(math.radians(args.lat)) / (2 ** args.zoom) / 256.0, 2),
        "elev_min": round(float(elev.min()), 1),
        "elev_p50": round(float(np.percentile(elev, 50)), 1),
        "elev_p95": round(float(np.percentile(elev, 95)), 1),
        "elev_max": round(float(elev.max()), 1),
        "y_min": int(y.min()),
        "y_max": int(y.max()),
        "png": os.path.basename(out),
    }
    with open(os.path.splitext(out)[0] + ".json", "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=2)

    print(json.dumps(meta, ensure_ascii=False, indent=2))
    print(f"已写出 {out}")


if __name__ == "__main__":
    sys.exit(main())
