"""层内薄夹层算法的离线统计：复刻 CachedColumn.rockWithInterbeds 的桶哈希，看覆盖率与平均厚度。"""
import numpy as np

def mix(seed, bucket):
    h = (seed + bucket * 0x85EBCA6B) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 0xC2B2AE35) & 0xFFFFFFFF
    h ^= h >> 13
    return h

def stats(period, density, seeds=400, depth=160):
    cov = 0
    tot = 0
    beds = 0
    runs = []
    for s in range(seeds):
        run = 0
        for d in range(depth):
            b = d // period
            within = d - b * period
            h = mix(s * 7919 + 13, b)
            is_bed = (h & 0xFF) < density and within < (1 + ((h >> 9) & 1))
            tot += 1
            if is_bed:
                cov += 1
                beds += 1 if run == 0 else 0
                run += 1
            else:
                run = 0
    return 100 * cov / tot, beds / seeds, cov / max(1, beds)

for period in (3, 4, 5):
    for density in (60, 75, 90):
        pct, beds, thick = stats(period, density)
        print(f"period={period} density={density:3d}  覆盖率={pct:5.1f}%  每 160 格夹层段数={beds:5.1f}  平均厚度={thick:.2f} 格")
