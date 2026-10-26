"""Read-only verification of the Phase 1-2 geology assets."""
import json
import os
import re
import sys

ROOT = r'D:\mod\1.20.1\forgeborneodyssey'
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey')
DATA = os.path.join(ROOT, 'src/main/resources/data/forgeborneodyssey')
MODEL_DIR = os.path.join(ASSETS, 'models/block')
ITEM_MODEL_DIR = os.path.join(ASSETS, 'models/item')
BLOCKSTATE_DIR = os.path.join(ASSETS, 'blockstates')
TEX_DIR = os.path.join(ASSETS, 'textures')
DATA_LOOT = os.path.join(DATA, 'loot_tables/blocks')
ASSET_LOOT = os.path.join(ASSETS, 'loot_tables/blocks')

ROCKS = ['boulder_conglomerate', 'conglomerate', 'sandstone', 'siltstone', 'shale', 'mudstone',
         'claystone', 'limestone', 'dolomite', 'chert', 'chalk', 'granodiorite', 'gabbro',
         'peridotite', 'rhyolite', 'slate', 'phyllite', 'schist', 'marble', 'quartzite',
         'gneiss', 'amphibolite', 'granulite', 'fault_breccia', 'cataclasite', 'mylonite',
         'hornfels', 'spotted_slate']

errors = []


def check(cond, msg):
    if not cond:
        errors.append(msg)


def load(path):
    with open(path, encoding='utf-8-sig') as f:
        return json.load(f)


# 1. textures exist and are 16x16
try:
    from PIL import Image
    have_pil = True
except ImportError:
    have_pil = False

for rock in ROCKS:
    p = os.path.join(TEX_DIR, 'block/geology', rock + '.png')
    check(os.path.exists(p), f'missing texture {rock}.png')
    if have_pil and os.path.exists(p):
        im = Image.open(p)
        check(im.size == (16, 16), f'{rock}.png size {im.size}')

# 2. every model's textures resolve
tex_refs = {}
for fn in sorted(os.listdir(MODEL_DIR)):
    if not (fn.startswith('geo_') and fn.endswith('.json')):
        continue
    data = load(os.path.join(MODEL_DIR, fn))
    for value in data.get('textures', {}).values():
        if not isinstance(value, str):
            continue
        if not value.startswith('forgeborneodyssey:'):
            continue
        rel = value.split(':', 1)[1] + '.png'
        ref = os.path.join(TEX_DIR, rel)
        tex_refs.setdefault(value, fn)
        check(os.path.exists(ref), f'{fn} references missing texture {value}')

# 3. blockstates -> models
for rock in ROCKS:
    n = 'geo_' + rock
    for suffix in ['', '_stairs', '_slab', '_wall']:
        bs = os.path.join(BLOCKSTATE_DIR, n + suffix + '.json')
        check(os.path.exists(bs), f'missing blockstate {n}{suffix}')
        if not os.path.exists(bs):
            continue
        data = load(bs)
        refs = re.findall(r'"model"\s*:\s*"forgeborneodyssey:([a-z0-9_/]+)"', json.dumps(data))
        for ref in refs:
            rel = ref.split('/')[-1] + '.json'
            check(os.path.exists(os.path.join(MODEL_DIR, rel)),
                  f'{n}{suffix}.json references missing model {ref}')

# 4. item models (and their own texture refs, e.g. walls)
for rock in ROCKS:
    n = 'geo_' + rock
    for suffix in ['', '_stairs', '_slab', '_wall']:
        p = os.path.join(ITEM_MODEL_DIR, n + suffix + '.json')
        check(os.path.exists(p), f'missing item model {n}{suffix}')
        if not os.path.exists(p):
            continue
        data = load(p)
        for value in data.get('textures', {}).values():
            if isinstance(value, str) and value.startswith('forgeborneodyssey:'):
                rel = value.split(':', 1)[1] + '.png'
                check(os.path.exists(os.path.join(TEX_DIR, rel)),
                      f'{n}{suffix} item model references missing texture {value}')

# 5. loot tables in data (and none left in assets)
for rock in ROCKS:
    n = 'geo_' + rock
    for suffix in ['', '_stairs', '_slab', '_wall']:
        p = os.path.join(DATA_LOOT, n + suffix + '.json')
        check(os.path.exists(p), f'missing loot {n}{suffix}')
        if os.path.exists(p):
            load(p)  # JSON parse
    slab = load(os.path.join(DATA_LOOT, n + '_slab.json'))
    check('set_count' in json.dumps(slab), f'{n}_slab loot has no double-count logic')

if os.path.isdir(ASSET_LOOT):
    left = [f for f in os.listdir(ASSET_LOOT) if f.startswith('geo_')]
    check(not left, f'{len(left)} geo loot tables still under assets')

# 6. lang keys (zh + en) for blocks and items
for lang_name in ('zh_cn', 'en_us'):
    lang = load(os.path.join(ASSETS, 'lang', lang_name + '.json'))
    for rock in ROCKS:
        n = 'geo_' + rock
        for suffix in ['', '_stairs', '_slab', '_wall']:
            key = 'block.forgeborneodyssey.' + n + suffix
            check(key in lang, f'{lang_name} missing {key}')

# 7. tags
for tag in ['mineable/pickaxe', 'walls']:
    tags = set(load(os.path.join(ROOT, 'src/main/resources/data/minecraft/tags/blocks', tag + '.json'))['values'])
    for rock in ROCKS:
        n = 'geo_' + rock
        if tag == 'walls':
            check('forgeborneodyssey:' + n + '_wall' in tags, f'walls tag missing {n}_wall')
        else:
            for suffix in ['', '_stairs', '_slab']:
                check('forgeborneodyssey:' + n + suffix in tags, f'pickaxe tag missing {n}{suffix}')

print(f'rocks checked: {len(ROCKS)}')
print(f'distinct geo textures referenced: {len(tex_refs)}')
if errors:
    print(f'ERRORS ({len(errors)}):')
    for e in errors[:40]:
        print(' -', e)
    sys.exit(1)
print('ALL CHECKS PASSED')
