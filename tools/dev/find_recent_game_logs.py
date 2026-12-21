"""One-off diagnostic: find recently modified Minecraft/FML logs on this machine."""
from __future__ import annotations
import os
import time

ROOTS = [r"D:\\", os.path.expanduser(r"~\\AppData\\Roaming"), os.path.expanduser(r"~\\AppData\\Local")]
SKIP = {"node_modules", ".git", ".gradle", "cache", "Cache", "Code Cache", "GPUCache", "CachedData",
        "System Volume Information", "$RecycleBin.Recycle.Bin", "Windows", "WinSxS", "Temp",
        "dsh-runtimes", "attachments", "sessions", "storages", "telemetry", "whale-bubble-imgs"}
cutoff = time.time() - 3 * 3600
hits = []
start = time.time()
for root in ROOTS:
    for dirpath, dirnames, filenames in os.walk(root):
        if time.time() - start > 100:
            print("TIMEOUT after", len(hits), "hits")
            break
        dirnames[:] = [d for d in dirnames if d not in SKIP and not d.startswith("$")]
        for fn in filenames:
            low = fn.lower()
            if low in ("latest.log", "debug.log", "fml-client-latest.log") or (low.endswith(".log") and "minecraft" in dirpath.lower()) or low.endswith(".log.gz"):
                p = os.path.join(dirpath, fn)
                try:
                    mt = os.path.getmtime(p)
                    if mt > cutoff:
                        hits.append((mt, os.path.getsize(p), p))
                except OSError:
                    pass
for mt, sz, p in sorted(hits, reverse=True):
    print(time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(mt)), sz, p)
print("total", len(hits), "elapsed", round(time.time() - start, 1))
