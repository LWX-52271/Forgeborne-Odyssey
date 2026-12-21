# -*- coding: utf-8 -*-
"""统计已生成存档的地表高度分布（读 region 里的 MOTION_BLOCKING 高度图，只读不写存档）。

用途：给"原版地形够不够高/够不够陡"提供量化依据，而不是凭感觉。
输出：高度分位、海陆比、相邻列高差分布、崖（高差>=N 格）占比。

用法：
    py tools/dev/terrain_height_stats.py                     # 默认扫 run/saves 下所有存档
    py tools/dev/terrain_height_stats.py run/saves/新的世界
    py tools/dev/terrain_height_stats.py run/saves/新的世界 --csv tools/dev/_height.csv
"""
import os
import struct
import sys
import zlib
from collections import Counter

MIN_Y = -64  # 1.18+ 主世界最低层；高度图数值相对 MIN_Y 存储


class Nbt:
    def __init__(self, buf):
        self.b = buf
        self.i = 0

    def u1(self):
        v = self.b[self.i]
        self.i += 1
        return v

    def i2(self):
        v = struct.unpack_from('>h', self.b, self.i)[0]
        self.i += 2
        return v

    def u2(self):
        v = struct.unpack_from('>H', self.b, self.i)[0]
        self.i += 2
        return v

    def i4(self):
        v = struct.unpack_from('>i', self.b, self.i)[0]
        self.i += 4
        return v

    def i8(self):
        v = struct.unpack_from('>q', self.b, self.i)[0]
        self.i += 8
        return v

    def f4(self):
        v = struct.unpack_from('>f', self.b, self.i)[0]
        self.i += 4
        return v

    def f8(self):
        v = struct.unpack_from('>d', self.b, self.i)[0]
        self.i += 8
        return v

    def string(self):
        n = self.u2()
        s = self.b[self.i:self.i + n].decode('utf-8', 'replace')
        self.i += n
        return s

    def payload(self, t):
        if t == 1:
            return self.u1()
        if t == 2:
            return self.i2()
        if t == 3:
            return self.i4()
        if t == 4:
            return self.i8()
        if t == 5:
            return self.f4()
        if t == 6:
            return self.f8()
        if t == 7:
            n = self.i4()
            self.i += n
            return None
        if t == 8:
            return self.string()
        if t == 9:
            et = self.u1()
            n = self.i4()
            return [self.payload(et) for _ in range(n)]
        if t == 10:
            out = {}
            while True:
                ct = self.u1()
                if ct == 0:
                    return out
                name = self.string()
                out[name] = self.payload(ct)
        if t == 11:
            n = self.i4()
            return [self.i4() for _ in range(n)]
        if t == 12:
            n = self.i4()
            return [self.i8() for _ in range(n)]
        raise ValueError('bad tag %d' % t)


def decode_heightmap(longs, bits=9, count=256):
    per = 64 // bits
    mask = (1 << bits) - 1
    out = []
    for idx in range(count):
        j = idx // per
        off = (idx % per) * bits
        out.append((longs[j] >> off) & mask)
    return out


def read_chunk_heights(path, idx):
    with open(path, 'rb') as f:
        header = f.read(4096)
        off = struct.unpack_from('>I', header, idx * 4)[0]
        if off == 0:
            return None
        f.seek(off * 4096)
        length = struct.unpack('>i', f.read(4))[0]
        comp = f.read(1)[0]
        raw = f.read(length - 1)
    if comp == 1:
        data = zlib.decompress(raw)
    elif comp == 2:
        data = zlib.decompress(raw)
    else:
        return None
    # 根：TAG_Compound(name) + 载荷
    r = Nbt(data)
    if r.u1() != 10:
        return None
    r.string()
    root = r.payload(10)
    hm = root.get('Heightmaps') or {}
    longs = hm.get('MOTION_BLOCKING') or hm.get('WORLD_SURFACE')
    if not longs:
        return None
    return [v + MIN_Y for v in decode_heightmap(longs)]


def pct(sorted_vals, p):
    if not sorted_vals:
        return 0
    k = min(len(sorted_vals) - 1, max(0, int(round((len(sorted_vals) - 1) * p))))
    return sorted_vals[k]


def scan_save(save_dir, csv=None):
    region_dir = os.path.join(save_dir, 'region')
    if not os.path.isdir(region_dir):
        return None
    heights = []
    diffs = []
    chunks = 0
    files = sorted(f for f in os.listdir(region_dir) if f.endswith('.mca'))
    for fn in files:
        path = os.path.join(region_dir, fn)
        for idx in range(1024):
            try:
                h = read_chunk_heights(path, idx)
            except Exception:
                h = None
            if not h:
                continue
            chunks += 1
            heights.extend(h)
            grid = [[h[x * 16 + z] for z in range(16)] for x in range(16)]
            for x in range(16):
                for z in range(16):
                    if x + 1 < 16:
                        diffs.append(abs(grid[x][z] - grid[x + 1][z]))
                    if z + 1 < 16:
                        diffs.append(abs(grid[x][z] - grid[x][z + 1]))
    if not heights:
        return None
    heights.sort()
    diffs.sort()
    n = len(heights)
    land = sum(1 for v in heights if v > 63)
    res = {
        'save': os.path.basename(save_dir),
        'chunks': chunks,
        'cols': n,
        'min': heights[0],
        'p01': pct(heights, 0.01),
        'p05': pct(heights, 0.05),
        'p50': pct(heights, 0.50),
        'p95': pct(heights, 0.95),
        'p99': pct(heights, 0.99),
        'max': heights[-1],
        'land_pct': round(100.0 * land / n, 1),
        'd_med': pct(diffs, 0.50),
        'd_p90': pct(diffs, 0.90),
        'd_p99': pct(diffs, 0.99),
        'dmax': diffs[-1],
        'ge4': round(100.0 * sum(1 for d in diffs if d >= 4) / len(diffs), 2),
        'ge8': round(100.0 * sum(1 for d in diffs if d >= 8) / len(diffs), 2),
        'ge12': round(100.0 * sum(1 for d in diffs if d >= 12) / len(diffs), 2),
        'hist': Counter((v // 20) * 20 for v in heights),
    }
    if csv:
        with open(csv, 'w', encoding='utf-8') as f:
            f.write('y\n')
            for v in heights:
                f.write('%d\n' % v)
    return res


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    csv = None
    if '--csv' in sys.argv:
        csv = sys.argv[sys.argv.index('--csv') + 1]
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    if args:
        saves = args
    else:
        base = os.path.join(root, 'run', 'saves')
        saves = [os.path.join(base, d) for d in sorted(os.listdir(base))] if os.path.isdir(base) else []
    print('%-14s %6s %8s %5s %5s %5s %5s %5s %5s %5s %5s | %5s %5s %5s %5s %5s' % (
        'save', 'chunks', 'cols', 'min', 'p01', 'p05', 'p50', 'p95', 'p99', 'max', 'land%',
        'dmed', 'dp90', 'dp99', 'd>=4%', 'd>=8%'))
    for s in saves:
        r = scan_save(s, csv if len(saves) == 1 else None)
        if not r:
            print('%-14s (no region data)' % os.path.basename(s))
            continue
        print('%-14s %6d %8d %5d %5d %5d %5d %5d %5d %5d %5.1f | %5d %5d %5d %5.2f %5.2f' % (
            r['save'], r['chunks'], r['cols'], r['min'], r['p01'], r['p05'], r['p50'],
            r['p95'], r['p99'], r['max'], r['land_pct'], r['d_med'], r['d_p90'],
            r['d_p99'], r['ge4'], r['ge8']))
        print('   高度直方图(每20格):', dict(sorted(r['hist'].items())))


if __name__ == '__main__':
    main()
