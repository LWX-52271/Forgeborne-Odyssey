import json, sys

DIRS = ("north", "south", "east", "west", "up", "down")

def load(p):
    with open(p, "r", encoding="utf-8") as f:
        return json.load(f)

def emit(spec):
    tex = int(spec.get("tex", 128))
    bones = []
    for b in spec["bones"]:
        o = {"name": b["name"]}
        if b.get("parent"):
            o["parent"] = b["parent"]
        o["pivot"] = [-b["pivot"][0], b["pivot"][1], b["pivot"][2]]
        if b.get("rotation") and any(v != 0 for v in b["rotation"]):
            o["rotation"] = b["rotation"]
        bones.append(o)
    idx = {b["name"]: b for b in bones}
    for c in spec["cubes"]:
        g = c["group"]
        assert g in idx, "cube %s has unknown group %s" % (c["name"], g)
        uv = {}
        for d in DIRS:
            r = c["uv"][d]
            w, h = r[2] - r[0], r[3] - r[1]
            if d in ("up", "down"):
                uv[d] = {"uv": [r[2], r[3]], "uv_size": [-w, -h]}
            else:
                uv[d] = {"uv": [r[0], r[1]], "uv_size": [w, h]}
        frm, to = c["frm"], c["to"]
        cube = {
            "origin": [round(-to[0], 4), round(frm[1], 4), round(frm[2], 4)],
            "size": [round(to[0] - frm[0], 4), round(to[1] - frm[1], 4), round(to[2] - frm[2], 4)],
            "uv": uv,
        }
        if c.get("name"):
            cube["name"] = c["name"]
        idx[g].setdefault("cubes", []).append(cube)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {
            "identifier": "geometry." + spec["name"],
            "texture_width": tex,
            "texture_height": tex,
            "visible_bounds_width": 2,
            "visible_bounds_height": 3.5,
            "visible_bounds_offset": [0, 1.25, 0],
        },
        "bones": bones,
    }]}

def geo_to_spec(path):
    g = load(path)["minecraft:geometry"][0]
    d = g["description"]
    bones, cubes = [], []
    for b in g["bones"]:
        bones.append({"name": b["name"], "parent": b.get("parent"), "pivot": b["pivot"],
                      "rotation": b.get("rotation", [0, 0, 0])})
        for c in b.get("cubes", []):
            uv = {}
            for dn in DIRS:
                r = c["uv"][dn]
                u0, v0 = r["uv"]
                w, h = r["uv_size"]
                uv[dn] = [u0, v0, u0 + w, v0 + h]
            o = c["origin"]
            s = c["size"]
            cubes.append({"name": c.get("name"), "group": b["name"], "frm": list(o),
                          "to": [o[i] + s[i] for i in range(3)], "uv": uv})
    name = d["identifier"].split("geometry.", 1)[-1]
    return {"name": name, "tex": d["texture_width"], "bones": bones, "cubes": cubes}

def compare(a, b, path_a, path_b):
    pa = emit(a)["minecraft:geometry"][0]
    pb = b["minecraft:geometry"][0]
    diffs = []
    if pa["description"] != pb["description"]:
        diffs.append(("description", pa["description"], pb["description"]))
    if [x["name"] for x in pa["bones"]] != [x["name"] for x in pb["bones"]]:
        diffs.append(("bone-order", len(pa["bones"]), len(pb["bones"])))
    for i, (ba, bb) in enumerate(zip(pa["bones"], pb["bones"])):
        for k in ("name", "parent", "pivot", "rotation"):
            if ba.get(k) != bb.get(k):
                diffs.append((ba["name"] + "." + k, ba.get(k), bb.get(k)))
        ca, cb = ba.get("cubes", []), bb.get("cubes", [])
        if len(ca) != len(cb):
            diffs.append((ba["name"] + ".cube-count", len(ca), len(cb)))
            continue
        for x, y in zip(ca, cb):
            if x["origin"] != y["origin"] or x["size"] != y["size"]:
                diffs.append((ba["name"] + "." + (x.get("name") or "cube"), x["origin"], y["origin"]))
            for dn in DIRS:
                def rect(o):
                    u0, v0 = o["uv"]
                    w, h = o["uv_size"]
                    return [min(u0, u0 + w), min(v0, v0 + h), max(u0, u0 + w), max(v0, v0 + h)]
                rx, ry = rect(x["uv"][dn]), rect(y["uv"][dn])
                if rx != ry:
                    diffs.append((ba["name"] + "." + dn, rx, ry))
    neg = sum(1 for bb in pb["bones"] for c in bb.get("cubes", []) for dn in ("up", "down")
              if c["uv"][dn]["uv_size"][0] < 0 or c["uv"][dn]["uv_size"][1] < 0)
    print("bones", len(pa["bones"]), "vs", len(pb["bones"]),
          "cubes", sum(len(x.get("cubes", [])) for x in pa["bones"]),
          "vs", sum(len(x.get("cubes", [])) for x in pb["bones"]),
          "| bb negative-size up/down faces:", neg,
          "| diffs:", len(diffs))
    for d in diffs[:12]:
        print("   ", d)

if __name__ == "__main__":
    mode = sys.argv[1]
    if mode == "roundtrip":
        spec = geo_to_spec(sys.argv[2])
        compare(spec, load(sys.argv[2]), "spec", "geo")
    elif mode == "emit":
        spec = load(sys.argv[2])
        out = emit(spec)
        with open(sys.argv[3], "w", encoding="utf-8") as f:
            json.dump(out, f, indent="\t")
        print("wrote", sys.argv[3], "bones", len(out["minecraft:geometry"][0]["bones"]),
              "cubes", sum(len(b.get("cubes", [])) for b in out["minecraft:geometry"][0]["bones"]))
    elif mode == "cmp":
        spec = load(sys.argv[2])
        compare(spec, load(sys.argv[3]), sys.argv[2], sys.argv[3])
