"""Offline top views of the actual GeckoLib rest meshes, pivot and keyed progress."""
from build import ASSETS,require
from PIL import Image,ImageDraw,ImageFont
import json,math

def poses(work):
    paper=Image.new("RGB",(1240,850),"#f4eddd")
    draw=ImageDraw.Draw(paper)
    font=ImageFont.truetype("C:/Windows/Fonts/msyh.ttc",20)
    title=ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc",30)
    draw.text((32,18),"夏都双扇木门   /   门轴与通行范围",fill="#372d26",font=title)
    for i,(name,label,r) in enumerate([("xia_gate","宫门  3 × 3",1),("xia_house_gate","院门  3 × 2",1),("xia_store_gate","仓门  5 × 2",2)]):
        bones=json.loads((ASSETS/f"geo/{name}.geo.json").read_text())["minecraft:geometry"][0]["bones"]
        for step in range(101):
            t=step/100
            a=t*t*(3-2*t)*math.pi/2
            plot=step in (0,50,100)
            scale=61
            ox,oy=220+400*(step//50),170+i*236
            if plot:
                draw.text((ox-155,oy-85),label+"   ·   "+str(round(math.degrees(a)))+"°",font=font,fill="#654630")
                for x in range(-r,r+1):
                    for z in range(r+1):
                        X,Y=ox+scale*(x-.5),oy+scale*(z-.5)
                        draw.rectangle((X,Y,X+scale,Y+scale),fill="#e2d5bc" if z==0 else "#f4eddd",outline="#c0b49f")
            for bone,sign in zip(bones,[-1,1]):
                px=-bone["pivot"][0]
                c,s=math.cos(a),math.sin(a)*sign
                for cube in bone["cubes"]:
                    x,y,z=cube["origin"];dx,dy,dz=cube["size"]
                    poly=[]
                    for u,v in [(x,z),(x+dx,z),(x+dx,z+dz),(x,z+dz)]:
                        xx=px+(-u-px)*c+v*s
                        zz=v*c-(-u-px)*s
                        require(xx*sign>=-.01 and abs(xx)<=16*r+8+.01 and -8<=zz<=16*r+8,(name,step,xx,zz))
                        require(abs(px+(-u-px)*c-v*s)<=16*r+8 and (px+(-u-px)*c-v*s)*sign>=0,(name,step,"reverse"))
                        poly.append((ox+xx*scale/16,oy+zz*scale/16))
                    if plot:
                        draw.polygon(poly,fill=["#79452e","#955937","#493125","#c49045"][int(cube["uv"]["north"]["uv"][0]//32)])
                if plot:
                    cx=ox+px*scale/16
                    draw.ellipse((cx-5,oy-5,cx+5,oy+5),fill="#267167",outline="white")
    draw.text((32,806),"俯视   ·   绿点为旋转轴，方格边长 1 格。根据模型计算，实际碰撞与动画需在游戏中复核。",font=font,fill="#514638")
    paper.save(work/"swing.png")

