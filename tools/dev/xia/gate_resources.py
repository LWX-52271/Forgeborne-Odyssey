"""Generate the actual Geo cubes and split their rest pose for offline block preview."""
from pathlib import Path
import json, random
from PIL import Image
root=Path("src/main/resources/assets/forgeborneodyssey")
def output(path,data):
    (root/path).write_text(json.dumps(data,separators=(',',':'))+'\n','utf8')
tex=Image.new('RGB',(128,128))
rng=random.Random(42)
for x in range(128):
    grain=rng.randrange(-8,9)
    for y in range(128):
        tone=[(108,58,33),(138,81,47),(73,40,25),(186,138,78)][x//32]
        if y%rng.randrange(5,16)==0: grain=rng.randrange(-9,9)
        v=grain+rng.randrange(-4,5) if x<96 else ((x+y*2)%5-2)*9
        tex.putpixel((x,y),tuple(c+v for c in tone))
tex.save(root/'textures/block/xia_gate.png')
output('animations/xia_gate.animation.json',{'format_version':'1.8.0','animations':{}})
sides=('north','south','east','west','up','down')
variants={}
texture='forgeborneodyssey:block/xia_gate'
for name,base,r,h in [('xia_gate',0,1,3),('xia_house_gate',3,1,2),('xia_store_gate',6,2,2)]:
    half=16*r+8
    height=16*h
    bones=[]
    cubes=[]
    for sign,label in [(-1,'left_leaf'),(1,'right_leaf')]:
        pivot=half-3
        leaf=[]
        def add(x,y,z,w,b,d,t):
            xx=x if sign==1 else -x-w
            u,v=32*t+rng.randint(0,5),rng.randint(0,30)
            faces={s:{'uv':[u,v],'uv_size':[min(26,w if s not in ('east','west') else d),b if s not in ('up','down') else d]} for s in sides}
            leaf.append({'origin':[round(-xx-w,4),y,z],'size':[w,b,d],'uv':faces})
            cubes.append(([xx,y,z],[xx+w,y+b,z+d],faces))
        count=4 if r==1 else 7
        width=(half-4.8)/count
        for i in range(count):
            add(.2+i*width,.45,-1.25,width-.09,height-.9,2.5,0 if base==0 else 1)
        add(half-4.6,.12,-1.6,3.2,height-.24,3.2,2)
        for y in ([5,23,40] if h==3 else [4,25]):
            add(.45,y,1.25,half-5.4,3,1.6,2)
            add(1.3,y+.6,-2.02,half-6.3,1.8,.77,2)
            for k in (1.7,half-7.3):
                add(k,y+.92,-2.42,1.05,1.1,.4,3)
            for dy in (0,1,2):
                add(half-4.89,y+dy,-1.86,3.78,.83,3.72,3)
        add(.12,.5,-1.54,1.15,height-1,.29,2)
        for z in (-2.16,1.25):
            for dy in (0,5):add(2.3,12+dy,z,1.8,1.25,.91,3)
            add(2.65,12,-2.94 if z<0 else 2.16,1.1,6.25,.78,2)
        bones.append({'name':label,'pivot':[-sign*pivot,0,0],'cubes':leaf})
    output('geo/'+name+'.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.'+name,'texture_width':128,'texture_height':128,'visible_bounds_width':7,'visible_bounds_height':5,'visible_bounds_offset':[0,1.5,0]},'bones':bones}]})
    def elements(x0,y0,x1,y1,scale,ox,oy):
        result=[]
        for (x,y,z),(X,Y,Z),faces in cubes:
            if X<=x0 or x>=x1 or Y<=y0 or y>=y1:continue
            f={}
            for d,uv in faces.items():
                if (d=='up' and Y>y1 or d=='down' and y<y0 or d=='west' and x<x0 or d=='east' and X>x1):continue
                u,v=uv['uv']; w,h1=uv['uv_size']
                if d in ('north','south'):
                    u+=(max(x,x0)-x)/(X-x)*w; w*=(min(X,x1)-max(x,x0))/(X-x)
                if d not in ('up','down'):
                    v+=(Y-min(Y,y1))/(Y-y)*h1; h1*=(min(Y,y1)-max(y,y0))/(Y-y)
                f[d]={'uv':[round(i/8,4) for i in (u,v,u+w,v+h1)],'texture':'#wood'}
            result.append({'from':[round(max(x,x0)*scale+ox,4),max(y,y0)*scale+oy,z*scale+8],
                           'to':[round(min(X,x1)*scale+ox,4),min(Y,y1)*scale+oy,Z*scale+8],'faces':f})
        return result
    common={'textures':{'particle':texture,'wood':texture}}
    scale=15/(2*half)
    output('models/item/'+name+'.json',dict(common,parent='minecraft:block/block',elements=elements(-half,0,half,height,scale,8,8-scale*height/2)))
    for i in range(-r,r+1):
        for y in range(h):
            slot=11+i+r if y==2 else base+i+r
            halfkey='lower' if y==0 else 'upper'
            model='xia_gate_'+str(slot)+'_'+halfkey
            output('models/block/'+model+'.json',dict(common,elements=elements(i*16-8,y*16,i*16+8,y*16+16,1,8-i*16,-16*y)))
            for turn,face in enumerate(['north','east','south','west']):
                for row in (['lower','upper'] if y==2 else [halfkey]):
                    variants[f'facing={face},half={row},slot={slot}']={'model':'forgeborneodyssey:block/'+model,'y':90*turn}
for part in ('xia_gate','xia_gate_part'):
    output('blockstates/'+part+'.json',{'variants':variants})
output('blockstates/xia_gate_wing.json',{'variants':{'':{'model':'forgeborneodyssey:block/xia_gate_1_lower'}}})

