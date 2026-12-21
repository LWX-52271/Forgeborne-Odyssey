"""Install Phase 3 asset set for hornfels / spotted_slate.

Clones the mylonite asset skeleton (blockstate/model/item/loot) and repoints
textures, then appends lang keys and block tags.
"""
import os
import shutil

ROOT = r'D:\mod\1.20.1\forgeborneodyssey'
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey')
DATA = os.path.join(ROOT, 'src/main/resources/data/forgeborneodyssey')
PREVIEW = os.path.join(ROOT, '_phase3_preview')

ROCKS = {
    'hornfels': ('角岩', 'Hornfels'),
    'spotted_slate': ('斑点板岩', 'Spotted Slate'),
}
SOURCE = 'mylonite'

BLOCKSTATES = ['', '_stairs', '_slab', '_wall']
BLOCK_MODELS = ['', '_stairs', '_stairs_inner', '_stairs_outer', '_slab', '_slab_top',
                '_wall_post', '_wall_side', '_wall_side_tall']
ITEM_MODELS = ['', '_stairs', '_slab', '_wall']


def clone_text(src, rock):
    return src.replace('geo_' + SOURCE, 'geo_' + rock).replace('geology/' + SOURCE, 'geology/' + rock)


def write_text(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)


def insert_entries(text, new_lines, closing):
    idx = text.rstrip().rfind(closing)
    tail = text[idx + 1:]
    head = text[:idx].rstrip()
    if head.endswith(','):
        head = head[:-1]
    body = ',\n'.join(new_lines)
    return head + ',\n' + body + '\n' + closing + tail


def main():
    # 1. textures
    tex_dir = os.path.join(ASSETS, 'textures/block/geology')
    for rock in ROCKS:
        src = os.path.join(PREVIEW, rock + '.png')
        if not os.path.exists(src):
            raise SystemExit('missing preview texture: ' + src)
        shutil.copyfile(src, os.path.join(tex_dir, rock + '.png'))

    # 2. clone blockstates / models / item models / loot
    folders = [
        (os.path.join(ASSETS, 'blockstates'), BLOCKSTATES),
        (os.path.join(ASSETS, 'models/block'), BLOCK_MODELS),
        (os.path.join(ASSETS, 'models/item'), ITEM_MODELS),
        (os.path.join(DATA, 'loot_tables/blocks'), BLOCKSTATES),
    ]
    written = 0
    for folder, suffixes in folders:
        for rock in ROCKS:
            for suffix in suffixes:
                src_name = 'geo_' + SOURCE + suffix + '.json'
                dst_name = 'geo_' + rock + suffix + '.json'
                src = os.path.join(folder, src_name)
                with open(src, encoding='utf-8-sig') as f:
                    text = f.read()
                write_text(os.path.join(folder, dst_name), clone_text(text, rock))
                written += 1

    # 3. lang
    for lang_name, lang_index in (('zh_cn', 0), ('en_us', 1)):
        path = os.path.join(ASSETS, 'lang', lang_name + '.json')
        with open(path, encoding='utf-8-sig') as f:
            text = f.read()
        lines = []
        for rock, names in ROCKS.items():
            label = names[lang_index]
            if lang_index == 0:
                suffixes = [('', ''), ('_stairs', '楼梯'), ('_slab', '台阶'), ('_wall', '墙')]
            else:
                suffixes = [('', ''), ('_stairs', ' Stairs'), ('_slab', ' Slab'), ('_wall', ' Wall')]
            for suffix, tail in suffixes:
                key = 'block.forgeborneodyssey.geo_' + rock + suffix
                lines.append(f'    "{key}": "{label}{tail}"')
        write_text(path, insert_entries(text, lines, '}'))

    # 4. tags
    pickaxe = os.path.join(ROOT, 'src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json')
    walls = os.path.join(ROOT, 'src/main/resources/data/minecraft/tags/blocks/walls.json')
    for path, tag_rocks, suffixes in (
            (pickaxe, ROCKS, ['', '_stairs', '_slab']),
            (walls, ROCKS, ['_wall'])):
        with open(path, encoding='utf-8-sig') as f:
            text = f.read()
        lines = []
        for rock in tag_rocks:
            for suffix in suffixes:
                lines.append(f'    "forgeborneodyssey:geo_{rock}{suffix}"')
        write_text(path, insert_entries(text, lines, ']'))

    print('assets written:', written)
    print('rocks:', ', '.join(ROCKS))


if __name__ == '__main__':
    main()
