#!/usr/bin/env python3
"""按岩性抓候选岩石照片（百度图片，Bing 在本机返回串味结果不可用）。

用法：
    python fetch_rock_sources.py list
    python fetch_rock_sources.py fetch sandstone limestone
    python fetch_rock_sources.py fetch all
    python fetch_rock_sources.py sheet sandstone

产物：
    tools/dev/rock_src/<rock>/candidates/NN.jpg
    tools/dev/rock_src/<rock>/candidates/sheet.png   带编号/域名/尺寸的对照图

挑好后把选中的那张复制成 tools/dev/rock_src/<rock>/source.jpg，
再跑 gen_rock_tex_from_photo.py 出贴图。

许可：抓到的图仍属原作者。首选 CC0/公有领域站；其它站选中的记进
tools/dev/rock_src/README.md 的来源表，发布前替换或补署名。
带水印的图鉴（海洛、昵图、千库…）直接跳过，不进候选。
"""
import argparse
import json
import os
import re
import sys
import urllib.parse
import urllib.request

from PIL import Image, ImageDraw, ImageFile

ImageFile.LOAD_TRUNCATED_IMAGES = True

HERE = os.path.dirname(os.path.abspath(__file__))
SRC_ROOT = os.path.join(HERE, 'rock_src')

UA = ('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 '
      '(KHTML, like Gecko) Chrome/120.0 Safari/537.36')

# 岩性 -> 搜索词（多组，按顺序取，凑够候选为止）
QUERIES = {
    'amphibolite': ['amphibolite rock specimen', '角闪岩 岩石'],
    'boulder_conglomerate': ['conglomerate rock close up pebbles', '砾岩 岩石 特写'],
    'cataclasite': ['cataclasite rock', '碎裂岩 岩石'],
    'chalk': ['chalk rock close up texture', '白垩 岩石 纹理'],
    'chert': ['chert rock texture', '燧石 岩石'],
    'claystone': ['claystone rock texture', '泥岩 岩层 特写'],
    'conglomerate': ['conglomerate rock texture', '砾岩 岩石 纹理'],
    'dolomite': ['dolomite rock texture', '白云岩 岩石 纹理'],
    'fault_breccia': ['fault breccia rock', '断层角砾岩'],
    'gabbro': ['gabbro rock texture', '辉长岩 岩石'],
    'gneiss': ['gneiss rock texture', '片麻岩 岩石'],
    'granulite': ['granulite rock specimen', '麻粒岩 岩石'],
    'hornfels': ['hornfels rock specimen', '角岩 岩石'],
    'limestone': ['limestone rock texture', '石灰岩 岩石 纹理'],
    'marble': ['marble rock texture', '大理岩 岩石 纹理'],
    'mudstone': ['mudstone rock texture', '泥岩 岩石 纹理'],
    'mylonite': ['mylonite rock', '糜棱岩'],
    'peridotite': ['peridotite rock specimen', '橄榄岩 岩石'],
    'phyllite': ['phyllite rock specimen', '千枚岩 岩石'],
    'quartzite': ['quartzite rock texture', '石英岩 岩石'],
    'rhyolite': ['rhyolite rock texture', '流纹岩 岩石'],
    'sandstone': ['sandstone rock texture close up', '砂岩 岩石 纹理 特写'],
    'schist': ['schist rock specimen', '片岩 岩石'],
    'shale': ['shale rock texture', '页岩 岩石 纹理'],
    'siltstone': ['siltstone rock specimen', '粉砂岩 岩石'],
    'slate': ['slate rock texture', '板岩 岩石 纹理'],
    'spotted_slate': ['spotted slate rock contact metamorphism', '斑点板岩'],
}

# 水印图鉴 / 付费墙站
BLOCKED = (
    'hellorf', 'nipic', '588ku', '699pic', 'zcool', 'veer', 'tooopen', 'redocn',
    'photophoto', '58pic', 'tukuppt', 'pikbest', 'lovepik', 'pngtree', 'bigstock',
    'dreamstime', 'alamy', 'shutterstock', '123rf', 'istockphoto', 'gettyimages',
    'depositphotos', 'stock.adobe', 'agefotostock', 'sciencephoto', 'pinterest',
    'facebook', 'instagram', 'ytimg', 'paixin', '1tu', 'tuchong', 'huitu',
)


def http_get(url, timeout=20, referer='https://image.baidu.com/'):
    req = urllib.request.Request(url, headers={
        'User-Agent': UA,
        'Accept': 'image/avif,image/webp,image/*,*/*;q=0.8',
        'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8',
        'Referer': referer,
    })
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()


def baidu_search(word, pn=0, rn=30):
    u = ('https://image.baidu.com/search/acjson?tn=resultjson_com&ipn=rj&ct=201326592'
         '&is=&fp=result&fr=&word=' + urllib.parse.quote(word) +
         '&cl=2&lm=-1&ie=utf-8&oe=utf-8&st=-1&pn=%d&rn=%d' % (pn, rn))
    req = urllib.request.Request(u, headers={
        'User-Agent': UA,
        'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8',
        'Referer': 'https://image.baidu.com/',
    })
    raw = urllib.request.urlopen(req, timeout=25).read().decode('utf-8', 'replace')
    d = json.loads(raw)
    out = []
    for x in d.get('data', []):
        if not isinstance(x, dict):
            continue
        url = x.get('middleURL') or x.get('thumbURL')
        if not url:
            continue
        out.append({
            'url': url,
            'host': x.get('fromURLHost') or '',
            'w': x.get('width') or 0,
            'h': x.get('height') or 0,
            'title': (x.get('fromPageTitleEnc') or '')[:40],
        })
    return out


def ok_host(host):
    h = (host or '').lower()
    return bool(h) and not any(b in h for b in BLOCKED)


def fetch_rock(rock, limit=12, min_side=450, verbose=True):
    if rock not in QUERIES:
        print('未知岩性: %s' % rock)
        return []
    out_dir = os.path.join(SRC_ROOT, rock, 'candidates')
    os.makedirs(out_dir, exist_ok=True)
    for f in os.listdir(out_dir):
        if f.endswith(('.jpg', '.png')):
            os.remove(os.path.join(out_dir, f))
    seen, got = set(), []
    for q in QUERIES[rock]:
        if len(got) >= limit:
            break
        for pn in (0, 30):
            if len(got) >= limit:
                break
            try:
                items = baidu_search(q, pn=pn)
            except Exception as e:
                if verbose:
                    print('  [%s] 搜索失败 %s: %s' % (rock, q, e))
                continue
            for it in items:
                if len(got) >= limit:
                    break
                if not ok_host(it['host']):
                    continue
                key = it['url'].split('?')[0]
                if key in seen:
                    continue
                seen.add(key)
                try:
                    data = http_get(it['url'])
                    if len(data) < 20000:
                        continue
                    idx = len(got) + 1
                    path = os.path.join(out_dir, '%02d.jpg' % idx)
                    with open(path, 'wb') as f:
                        f.write(data)
                    im = Image.open(path)
                    w, h = im.size
                    if min(w, h) < min_side:
                        im.close()
                        os.remove(path)
                        continue
                    im.convert('RGB').save(path, quality=92)
                    im.close()
                    got.append((path, it['url'], w, h, it['host']))
                    if verbose:
                        print('  [%s] %02d %dx%d %s' % (rock, idx, w, h, it['host']))
                except Exception:
                    continue
    make_sheet(rock)
    return got


def make_sheet(rock, cols=4, cell=320):
    out_dir = os.path.join(SRC_ROOT, rock, 'candidates')
    if not os.path.isdir(out_dir):
        print('  [%s] 没有候选目录' % rock)
        return
    files = sorted(f for f in os.listdir(out_dir) if f.endswith('.jpg'))
    if not files:
        print('  [%s] 没抓到图' % rock)
        return
    rows = (len(files) + cols - 1) // cols
    sheet = Image.new('RGB', (cols * cell, rows * (cell + 16)), (18, 18, 20))
    d = ImageDraw.Draw(sheet)
    for i, f in enumerate(files):
        try:
            im = Image.open(os.path.join(out_dir, f)).convert('RGB')
        except Exception:
            continue
        w, h = im.size
        im.thumbnail((cell - 8, cell - 8))
        x, y = (i % cols) * cell, (i // cols) * (cell + 16)
        sheet.paste(im, (x + 4, y + 4))
        d.text((x + 4, y + cell + 1), '%s %dx%d' % (f[:-4], w, h), fill=(235, 235, 235))
    p = os.path.join(out_dir, 'sheet.png')
    sheet.save(p)
    print('  [%s] 对照图 %s (%d 张)' % (rock, p, len(files)))


def main(argv=None):
    p = argparse.ArgumentParser(description='按岩性抓候选岩石照片')
    p.add_argument('cmd', choices=['list', 'fetch', 'sheet'])
    p.add_argument('rocks', nargs='*')
    p.add_argument('--limit', type=int, default=12, help='每岩性最多保留几张')
    a = p.parse_args(argv)

    if a.cmd == 'list':
        for k, v in QUERIES.items():
            print('%-22s %s' % (k, ' | '.join(v)))
        return

    rocks = a.rocks
    if not rocks or rocks == ['all']:
        rocks = [k for k in QUERIES if k != 'granodiorite']
    for r in rocks:
        if a.cmd == 'fetch':
            print('== %s ==' % r)
            fetch_rock(r, limit=a.limit)
        else:
            make_sheet(r)


if __name__ == '__main__':
    sys.exit(main())
