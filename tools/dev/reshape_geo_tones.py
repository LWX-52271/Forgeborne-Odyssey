"""把已生成的 16x16 岩石贴图重排成"原版那种色调分布"。

背景：照片管线出来的是"每一格都是不同深浅"的均匀噪声，直方图几乎是平的
（最大色只占 12–18%），所以看着像静电/碎石，不像原版的石头。
原版石类贴图的共同点是——**一个主色吃掉 25–46% 的像素，前三级占 70–93%**，
剩余的是稀疏的暗/亮点（2–3px 的团）。本脚本就是补这一步：

    低频层（blur r）决定"大片主色"，高频层只保留最强的 frac 部分当麻点。

只作用于已安装的 PNG，不重跑照片管线（秒级完成）。
"""
from __future__ import annotations

import argparse
import json
import os
import shutil
import sys

import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets",
                      "forgeborneodyssey", "textures", "block", "geology")
OUT = os.path.join(ROOT, "_geo_preview", "photo_v3")

# 每种岩性 (blur 半径, 保留高频的比例, 调色板合并步长)。
# 合并步长把"亮度差不到 step 的相邻色"并成一级：原版石类只有 4–10 级、
# 且相邻级差 0.08–0.15，我们的照片调色板往往有 6–10 级挤在 0.3 亮度里，
# 所以看着发灰发糊——并成 3–5 级后对比才立起来。
PARAMS: dict[str, tuple[float, float, float]] = {
    "chalk": (0.5, 0.26, 0.04),
    "marble": (0.5, 0.28, 0.04),
    "limestone": (0.5, 0.30, 0.04),
    "quartzite": (0.5, 0.30, 0.04),
    "dolomite": (0.5, 0.30, 0.04),
    "granodiorite": (0.5, 0.30, 0.04),
    "granite": (0.5, 0.30, 0.04),
    "granulite": (0.5, 0.30, 0.04),
    "gneiss": (0.5, 0.30, 0.04),
    "sandstone": (0.5, 0.30, 0.04),
    "siltstone": (0.5, 0.28, 0.04),
    "claystone": (0.5, 0.28, 0.04),
    "chert": (0.5, 0.28, 0.04),
    "hornfels": (0.5, 0.30, 0.04),
    "mudstone": (0.5, 0.28, 0.04),
    "shale": (0.5, 0.28, 0.04),
    "slate": (0.5, 0.28, 0.04),
    "phyllite": (0.5, 0.28, 0.04),
    "schist": (0.5, 0.30, 0.04),
    "amphibolite": (0.5, 0.28, 0.04),
    "gabbro": (0.5, 0.28, 0.04),
    "peridotite": (0.5, 0.30, 0.04),
    "mylonite": (0.5, 0.28, 0.04),
    "cataclasite": (0.5, 0.28, 0.04),
    "fault_breccia": (0.5, 0.28, 0.04),
    "boulder_conglomerate": (0.5, 0.28, 0.04),
    "conglomerate": (0.5, 0.28, 0.04),
    "rhyolite": (0.5, 0.28, 0.04),
    "spotted_slate": (0.5, 0.28, 0.04),
}
DEFAULT = (0.5, 0.30, 0.04)

# 目标对比度：原版石类 std 多在 0.04–0.10（stone .042 / andesite .062 / calcite .075 /
# tuff .080 / granite .083 / deepslate .083，diorite .136 是异类）。照片管线出来的
# std 在 0.11–0.14，所以视觉上"比原版吵"——按岩性压到下面这些值。
STD_DEFAULT = 0.085
STD_TARGET: dict[str, float] = {
    "granite": 0.100,
    "granodiorite": 0.100,
    "gabbro": 0.090,
    "amphibolite": 0.090,
    "peridotite": 0.095,
    "hornfels": 0.090,
    "chalk": 0.070,
    "marble": 0.075,
    "limestone": 0.075,
    "quartzite": 0.080,
    "dolomite": 0.080,
    "sandstone": 0.095,
    "siltstone": 0.090,
    "rhyolite": 0.095,
    "gneiss": 0.090,
    "schist": 0.090,
    "slate": 0.085,
    "phyllite": 0.080,
    "spotted_slate": 0.085,
    "shale": 0.080,
    "mudstone": 0.080,
    "claystone": 0.080,
    "chert": 0.080,
    "mylonite": 0.080,
    "cataclasite": 0.085,
    "fault_breccia": 0.095,
    "boulder_conglomerate": 0.095,
    "conglomerate": 0.095,
    "granulite": 0.095,
}


def blur_wrap(a: np.ndarray, r: float) -> np.ndarray:
    """环绕模糊：先平铺 3x3 再裁中间，避免边缘拖黑。"""
    big = np.tile(a, (3, 3, 1))
    img = Image.fromarray((np.clip(big, 0, 1) * 255).astype(np.uint8))
    lo = np.asarray(img.filter(ImageFilter.GaussianBlur(r)), dtype=np.float32) / 255.0
    return lo[16:32, 16:32]


def palette_of(a: np.ndarray) -> np.ndarray:
    """取该图自身的色表，按亮度排序（不动色相，只重排用法）。"""
    pal = np.unique((np.clip(a, 0, 1) * 255).astype(np.uint8).reshape(-1, 3), axis=0)
    pal = pal.astype(np.float32) / 255.0
    return pal[np.argsort(pal.mean(1))]


def nearest(x: np.ndarray, pal: np.ndarray) -> np.ndarray:
    d = ((x[:, :, None, :] - pal[None, None, :, :]) ** 2).sum(-1)
    return pal[d.argmin(-1)]


def merge_palette(pal: np.ndarray, step: float) -> np.ndarray:
    """把亮度差小于 step 的相邻色并成一级（按组内首个成员做判据，避免链式塌缩）。"""
    lum = pal.mean(1)
    groups = [[0]]
    for i in range(1, len(pal)):
        if lum[i] - lum[groups[-1][0]] < step:
            groups[-1].append(i)
        else:
            groups.append([i])
    return np.array([pal[g].mean(0) for g in groups], dtype=np.float32)


def reshape(a: np.ndarray, r: float, frac: float, step: float = 0.10,
            target_std: float = 0.09) -> np.ndarray:
    """低频决定主色块、高频只留 |detail| 最强的 frac 当麻点；再把色阶整体压到 target_std。

    压对比度必须压**调色板本身**（pal' = mid + (pal-mid)*k）：若改成"缩放后重新找最近色"，
    在粗色阶下会原样弹回原色，实测量不到任何变化。
    """
    pal = merge_palette(palette_of(a), step)
    lo = blur_wrap(a, r)
    hp = np.abs(a.mean(2) - lo.mean(2))
    thr = float(np.quantile(hp, 1.0 - frac))

    def near_idx(x: np.ndarray) -> np.ndarray:
        d = ((x[:, :, None, :] - pal[None, None, :, :]) ** 2).sum(-1)
        return d.argmin(-1)

    idx = near_idx(lo)
    mask = hp >= thr
    idx[mask] = near_idx(a)[mask]

    mid = pal.mean(0)
    out = pal[idx]
    cur = float(out.std())
    if cur > 1e-6 and target_std > 0:
        k = max(0.45, min(1.0, target_std / cur))
        out = np.clip(mid + (pal - mid) * k, 0, 1)[idx]
    return out


def profile(a: np.ndarray) -> tuple[int, float, float, float]:
    q = (np.clip(a, 0, 1) * 255).astype(np.uint8).reshape(-1, 3)
    _, cnt = np.unique(q, axis=0, return_counts=True)
    share = np.sort(cnt)[::-1] / len(q)
    l = a.mean(2)
    x = l[:, :-1].ravel() - l.mean()
    y = l[:, 1:].ravel() - l.mean()
    corr = float((x * y).mean() / (x.std() * y.std() + 1e-9))
    return len(cnt), float(share[0]), float(share[:3].sum()), corr


def load(path: str) -> np.ndarray:
    return np.asarray(Image.open(path).convert("RGB"), dtype=np.float32) / 255.0


def save(a: np.ndarray, path: str, rgba: bool = False) -> None:
    img = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8))
    if rgba:
        img = img.convert("RGBA")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def make_sheet(items, path, scale=12, cols=7):
    cell = 16 * scale
    rows = (len(items) + cols - 1) // cols
    from PIL import ImageDraw
    sh = Image.new("RGB", (cols * (cell + 8), rows * (cell + 20)), (16, 16, 18))
    d = ImageDraw.Draw(sh)
    for i, (name, img) in enumerate(items):
        x = (i % cols) * (cell + 8) + 2
        y = (i // cols) * (cell + 20) + 2
        sh.paste(img.convert("RGB").resize((cell, cell), Image.NEAREST), (x, y))
        d.text((x, y + cell + 3), name, fill=(235, 235, 235))
    sh.save(path)


def main() -> int:
    ap = argparse.ArgumentParser(description="重排地质贴图的色调分布以贴近原版")
    ap.add_argument("rocks", nargs="*", help="岩性名（空=全部）")
    ap.add_argument("--install", action="store_true", help="覆盖 assets")
    ap.add_argument("--out", default=OUT, help="输出目录")
    ap.add_argument("--sheet", action="store_true", help="出总览图")
    ap.add_argument("--backup", action="store_true", help="安装前备份到 <out>/prev/")
    ap.add_argument("--from-dir", default=ASSETS,
                    help="输入目录（默认 assets 当前图；重跑应指向 _geo_preview/photo_v2 的原图，"
                         "否则会二次合并调色板、色阶越并越少）")
    args = ap.parse_args()

    names = args.rocks or sorted(os.path.basename(p)[:-4]
                                 for p in os.listdir(args.from_dir) if p.endswith(".png"))
    rows, items = [], []
    for r in names:
        src = os.path.join(args.from_dir, r + ".png")
        if not os.path.exists(src):
            print(f"  跳过（不存在）{r}")
            continue
        a = load(src)
        if a.shape[:2] != (16, 16):
            continue
        blur, frac, step = PARAMS.get(r, DEFAULT)
        target_std = STD_TARGET.get(r, STD_DEFAULT)
        b = reshape(a, blur, frac, step, target_std)
        c0, t1_0, t3_0, k0 = profile(a)
        c1, t1_1, t3_1, k1 = profile(b)
        rows.append(dict(rock=r, blur=blur, frac=frac, step=step, std_target=target_std,
                         std_before=round(float(a.std()), 3), std=round(float(b.std()), 3),
                         colors=c1,
                         top1=round(t1_1, 3), top3=round(t3_1, 3), corr=round(k1, 3),
                         top1_before=round(t1_0, 3), top3_before=round(t3_0, 3),
                         corr_before=round(k0, 3)))
        print(f"  {r:22s} {c0}→{c1}色 | top1 {t1_0:.2f}→{t1_1:.2f} "
              f"| top3 {t3_0:.2f}→{t3_1:.2f} | corr {k0:+.2f}→{k1:+.2f} "
              f"| std {a.std():.3f}→{b.std():.3f}")
        save(b, os.path.join(args.out, r + ".png"))
        if args.install:
            if args.backup:
                prev = os.path.join(args.out, "prev")
                os.makedirs(prev, exist_ok=True)
                now = os.path.join(ASSETS, r + ".png")
                if os.path.exists(now):
                    shutil.copy(now, os.path.join(prev, r + ".png"))
            save(b, os.path.join(ASSETS, r + ".png"), rgba=True)  # 一律写回 assets，别覆盖 --from-dir
        items.append((r, Image.open(os.path.join(args.out, r + ".png"))))

    os.makedirs(args.out, exist_ok=True)
    with open(os.path.join(args.out, "tones.json"), "w", encoding="utf-8") as f:
        json.dump(rows, f, ensure_ascii=False, indent=1)
    if args.sheet:
        make_sheet(items, os.path.join(args.out, "sheet_toned.png"))
    bad = [x["rock"] for x in rows if not (0.20 <= x["top1"] <= 0.50 and x["top3"] >= 0.58)]
    print(f"\n{len(rows)} 张完成；主色占比超界：{bad if bad else '无'}")
    print(f"输出 {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
