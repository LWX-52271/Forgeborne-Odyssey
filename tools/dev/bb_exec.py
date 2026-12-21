"""Call the Blockbench bridge with an execute_script code file.

Usage:
  python tools/dev/bb_exec.py <code.js> [params.json]

The JS file body is wrapped like the bridge does it:
  new Function('params','Blockbench','"use strict";' + code)
so the script must `return` its result explicitly.
"""
import base64
import json
import os
import sys
import urllib.request

BASE = "http://127.0.0.1:8787"
_seq = [0]


def call(action, params=None, timeout=180):
    _seq[0] += 1
    body = json.dumps({"id": "x%d" % _seq[0], "action": action, "params": params or {}}).encode()
    req = urllib.request.Request(BASE + "/command", data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = json.loads(r.read().decode("utf-8"))
    if not data.get("ok"):
        raise SystemExit("failed: %s" % data.get("error"))
    return data.get("result")


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    code_path = sys.argv[1]
    code = open(code_path, encoding="utf-8").read()
    params = {}
    if len(sys.argv) > 2:
        params = json.load(open(sys.argv[2], encoding="utf-8"))
    res = call("execute_script", {"code": code, "params": params})
    out = json.dumps(res, ensure_ascii=False)
    # Print in full; caller decides.
    sys.stdout.write(out)
    sys.stdout.write("\n")


if __name__ == "__main__":
    main()
