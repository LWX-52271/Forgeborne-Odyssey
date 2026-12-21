"""Report coplanar face overlaps between elements of a block model.

Two faces are "risky" when they lie on the same plane, overlap in area, and point the
same way (same normal) - that is the case that z-fights. Opposite-facing faces that
touch (back to back) are hidden inside the solid and are fine.

Usage:
  python tools/dev/model_coplanar_check.py <model.json>
"""
import json
import sys

AXES = {"north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1)}


def rect(el, axis, sign):
    f, t = el["from"], el["to"]
    plane = t[axis] if sign > 0 else f[axis]
    axes = [i for i in range(3) if i != axis]
    return plane, f[axes[0]], f[axes[1]], t[axes[0]], t[axes[1]]


def overlap(a, b):
    _, a0, a1, a2, a3 = a
    _, b0, b1, b2, b3 = b
    dx = min(a2, b2) - max(a0, b0)
    dy = min(a3, b3) - max(a1, b1)
    return dx > 1e-6 and dy > 1e-6


def main():
    model = json.load(open(sys.argv[1], encoding="utf-8"))
    els = model.get("elements", [])
    risks = []
    for i in range(len(els)):
        for j in range(i + 1, len(els)):
            for face, (axis, sign) in AXES.items():
                a = rect(els[i], axis, sign)
                b = rect(els[j], axis, sign)
                if abs(a[0] - b[0]) < 1e-6 and overlap(a, b):
                    risks.append((i, j, face, a[0]))
    print("elements=%d risky_coplanar_pairs=%d" % (len(els), len(risks)))
    for r in risks[:20]:
        print("  element %d vs %d share %s at %.3f" % r)
    return 0 if not risks else 1


if __name__ == "__main__":
    sys.exit(main())
