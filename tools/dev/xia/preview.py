"""Local HTML comparison and a compact contact sheet for first review."""
from html import escape
from PIL import Image, ImageDraw


def preview(work, names, labels, title, base, stage):
    page = ['''<!doctype html><html lang="zh-CN"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{background:#211e1a;color:#eee1ca;font:16px/1.6 sans-serif;margin:3vw}
section{display:grid;grid-template-columns:1fr 1fr;gap:16px}img{display:block;width:100%}
a{color:#e9bc83;margin-right:1em}@media(max-width:800px){section{grid-template-columns:1fr}}</style>''',
            f'<title>{escape(title)}</title><h1>{escape(title)}</h1><p>种子 42 · 同机位离线对照 · 点击查看原图</p>']
    page += [f'<a href="#{n}">{escape(label)}</a>' for n,label in zip(names,labels)]
    sheet=Image.new("RGB",(3*288,((len(names)+2)//3)*186),"#211e1a")
    draw=ImageDraw.Draw(sheet)
    for i,(n,label) in enumerate(zip(names,labels)):
        page.append(f'<h2 id="{n}">{escape(label)}</h2><section>')
        for folder,version in (("before",base),("after",stage)):
            path=f"{folder}/{n}.png"
            page.append(f'<div>{escape(version)}<a href="{path}"><img loading="lazy" src="{path}" alt="{n}"></a></div>')
            with Image.open(work/path) as im:
                im.load()
                if folder=="after":
                    x,y=i%3*288,i//3*186
                    im.thumbnail((284,160),Image.Resampling.LANCZOS)
                    sheet.paste(im,(x,y))
                    draw.text((x+6,y+162),n,fill="#efce9c")
        page.append("</section>")
    sheet.save(work/"overview.jpg",quality=87)
    (work/"compare.html").write_text("\n".join(page)+"</html>",encoding="utf8")
