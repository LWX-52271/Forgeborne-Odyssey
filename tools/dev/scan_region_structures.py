"""One-off diagnostic: count structure ids inside .mca region chunks.

Structure starts are stored in chunk NBT under structures/starts keyed by the
structure id, so a plain substring search over the decompressed chunk bytes is
enough to tell whether a structure ever generated in that world.
"""
import gzip
import sys
import zlib
from pathlib import Path

IDS = [
    b"forgeborneodyssey:open_pit_mine_ruin",
    b"forgeborneodyssey:shaft_mine_ruin",
    b"forgeborneodyssey:stone_workshop_remains",
]


def chunks(data: bytes):
    for i in range(1024):
        off = int.from_bytes(data[i * 4:i * 4 + 3], "big")
        if off == 0:
            continue
        start = off * 4096
        length = int.from_bytes(data[start:start + 4], "big")
        if length <= 1:
            continue
        kind = data[start + 4]
        payload = data[start + 5:start + 4 + length]
        try:
            if kind == 1:
                yield gzip.decompress(payload)
            elif kind == 2:
                yield zlib.decompress(payload)
            elif kind == 3:
                yield payload
        except Exception:
            continue


def main(paths):
    for world in paths:
        world = Path(world)
        regions = sorted((world / "region").glob("*.mca"))
        counts = {sid: 0 for sid in IDS}
        for region in regions:
            data = region.read_bytes()
            for chunk in chunks(data):
                for sid in IDS:
                    if sid in chunk:
                        counts[sid] += 1
        print(f"{world.name}: " + ", ".join(f"{k.decode().split(':')[1]}={v}" for k, v in counts.items()))


if __name__ == "__main__":
    main(sys.argv[1:])
