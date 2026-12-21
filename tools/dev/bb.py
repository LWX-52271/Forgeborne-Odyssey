"""Blockbench 桥接小工具（走 blockbench-mcp 的桥插件，端口 8787）。

用法：
  python tools/dev/bb.py ping
  python tools/dev/bb.py act <action> '<json params>'
  python tools/dev/bb.py shot <out.png> [view] [width] [height]
  python tools/dev/bb.py load <path.bbmodel>
"""
import base64
import io
import json
import sys
import urllib.request

BASE = "http://127.0.0.1:8787"
_seq = [0]


def call(action, params=None, timeout=120):
    _seq[0] += 1
    body = json.dumps({"id": "c%d" % _seq[0], "action": action, "params": params or {}}).encode()
    req = urllib.request.Request(BASE + "/command", data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = json.load(io.TextIOWrapper(r, encoding="utf-8"))
    if not data.get("ok"):
        raise SystemExit("failed: %s" % data.get("error"))
    return data.get("result")


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    cmd = sys.argv[1]
    if cmd == "ping":
        with urllib.request.urlopen(BASE + "/ping", timeout=10) as r:
            print(r.read().decode())
    elif cmd == "act":
        action = sys.argv[2]
        params = json.loads(sys.argv[3]) if len(sys.argv) > 3 else {}
        print(json.dumps(call(action, params), ensure_ascii=False)[:1500])
    elif cmd == "load":
        import os
        path = os.path.abspath(sys.argv[2]).replace("\\", "/")
        print(json.dumps(call("load_project", {"path": path}), ensure_ascii=False)[:600])
    elif cmd == "shot":
        out = sys.argv[2]
        view = sys.argv[3] if len(sys.argv) > 3 else "isometric_right_front"
        w = int(sys.argv[4]) if len(sys.argv) > 4 else 720
        h = int(sys.argv[5]) if len(sys.argv) > 5 else 720
        res = call("screenshot", {"view": view, "width": w, "height": h})
        b64 = res.get("base64") or res.get("data_url", "").split(",")[-1]
        raw = base64.b64decode(b64)
        open(out, "wb").write(raw)
        print("wrote %s (%d bytes) view=%s" % (out, len(raw), res.get("view")))
    else:
        raise SystemExit(__doc__)


if __name__ == "__main__":
    main()
