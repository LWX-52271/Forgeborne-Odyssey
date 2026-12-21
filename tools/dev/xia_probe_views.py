"""Ad-hoc camera/column probe for the offline Xia capital dump (development helper)."""
import sys
sys.path.insert(0, 'tools/dev')
from xia_render.blueprint import load_blueprint

bp = load_blueprint('tools/dev/out/xia_capital/dump.bin')
air = bp.air_mask()

def state(x, y, z):
    i = int(bp.grid[x - bp.min_x, z - bp.min_z, y - bp.min_y])
    return 'AIR' if air[i] else bp.palette[i]

def col(x, z):
    out = []
    for y in range(1, 10):
        s = state(x, y, z)
        if s != 'AIR':
            name = s.split('[')[0].split(':')[-1]
            out.append('y{}:{}'.format(y, name))
    return out

cands = {
    '34eye': (-9, 103), '34target': (-15, 91),
    '35a': (-80, 112), '35b': (-96, 112), '35c': (-100, 110),
    '35d': (-80, 110), '35e': (-96, 108), '35f': (-80, 104),
    '36a': (-190, -106), '36b': (-190, -108), '36c': (-190, -112),
    '36d': (-190, -118), '36e': (-190, -100), '36f': (-180, -100),
    '36g': (-200, -100), '36granW': (-216, -152), '36granE': (-164, -152),
    '36gcz': (-190, -152), '36h': (-213, -158),
}
for k, (x, z) in cands.items():
    print(k, (x, z), col(x, z))
print('--- granary east granary / west granary columns')
for z in range(-156, -148):
    print(z, [(x, col(x, z)) for x in (-214, -212, -190, -164, -166)])
