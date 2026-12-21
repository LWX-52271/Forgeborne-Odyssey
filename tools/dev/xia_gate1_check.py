"""Compare the completed capital with Court 2 and inspect the court approaches."""
from pathlib import Path
import struct
import numpy as np

out = Path(__file__).parent/'out/xia_capital'
def read(path):
    with path.open('rb') as f:
        assert f.read(8)==b'XIABP1\0\0'
        x,y,z,w,h,d,n=struct.unpack('<7i', f.read(28))
        keys=[f.read(int.from_bytes(f.read(4),'little')).decode() for _ in range(n)]
        return (x,y,z,w,h,d),keys,np.fromfile(f,'<u2').reshape(w,d,h)

dims,keys,grid=read(out/'gate1.bin')
old_dims,old_keys,old=read(out/'court2.bin')
assert dims==old_dims
x0,y0,z0,w,h,d=dims
view=grid[-150-x0:84-x0,-203-z0:93-z0,:]
with (out/'gate1crop.bin').open('wb') as f:
    f.write(b'XIABP1\0\0'+struct.pack('<7i',-150,y0,-203,*[view.shape[0],h,view.shape[1]],len(keys)))
    for key in keys:
        data=key.encode()
        f.write(struct.pack('<i',len(data))+data)
    view.tofile(f)
lookup=np.array([keys.index(k) if k in keys else -1 for k in old_keys],dtype=np.int32)
count=0
for i in range(w):
    x=x0+i
    zs,ys=np.where(lookup[old[i]]!=grid[i])
    count+=len(zs)
    for z,y in zip(zs+z0,ys+y0):
        a=abs(x+68)
        gate=a<=25 and 42<=z<=62 and 0<=y<=17
        tower=min(abs(x+124),abs(x-64))<=7 and min(abs(z-48),abs(z+188))<=7 and 1<=y<=17
        wall=(-127<=x<=67 and (-191<=z<=-188 or 48<=z<=51) or -191<=z<=51 and (-127<=x<=-124 or 64<=x<=67)) and 1<=y<=7
        postern=(-131<=x<=-119 or 59<=x<=71) and abs(z)<=8 and 4<=y<=12
        assert gate or tower or wall or postern,(x,y,z,keys[grid[i,z-z0,y-y0]],old_keys[old[i,z-z0,y-y0]])
        if z==42 and a<=11 and y<=8: assert False,('inner porch',x,y,z)
        if -69<=x<=-67 and z in (43,50) and 1<=y<=3: assert False,('doors',x,y,z)
print(count,'changes inside perimeter bounds')
def expect(x,y,z,key):
    actual=keys[grid[x-x0,z-z0,y-y0]].split(':')[-1].split('[')[0]
    assert actual==key,(x,y,z,actual,key)
for x in range(-69,-66):
    for z in range(-45,58):
        for y in range(1,4):
            expect(x,y,z,'wooden_double_door' if z in (43,50) and y<3 else 'air')
for z in range(17,20):
    for x in range(-36,-20):
        for y in range(1,4):
            expect(x,y,z,'wooden_double_door' if x==-24 and y<3 else 'air')
for side in [-1,1]:
    for z in range(-48,31):
        for y in range(1,4):
            expect(-68+side*35,y,z,'air')
        if (z%6==0 and not (side==1 and z==18)) or (side==1 and z in (15,21)):
            for y,p in enumerate(['foot','post','post','capital','beam'],1):
                expect(-68+side*34,y,z,'hall_'+p)
print('PASS: gate, postern, both walking lanes and gallery supports')
for z in (16,20):
    for y in range(1,5):
        expect(-27,y,z,'hall_beam')
for z in range(17,20):
    expect(-27,4,z,'hall_lintel')
for x in (-77,-71,-65,-59):
    for z in (36,41):
        for y,p in enumerate(['foot','post','post','post','capital','beam'],1):
            expect(x,y,z,'hall_'+p)
for a,b,c,d,base in [(-130,-120,-7,7,9),(60,70,-7,7,9),(-92,-44,42,58,12),(-130,-118,42,54,13),(58,70,42,54,13),(-130,-118,-194,-182,13),(58,70,-194,-182,13),(-99,-89,-3,7,7),(-47,-37,-3,7,7),(-79,-57,34,42,7),(-110,-100,-50,32,6),(-36,-26,-50,32,6),(-25,-21,13,23,6)]:
    for x in range(a,b+1):
        for z in range(c,d+1):
            r=min(x-a,b-x,z-c,d-z)
            y=base+r//2
            expect(x,y,z,'hall_eave' if r==0 else 'thatch_block')
            if r==min(b-a,d-c)//2:
                expect(x,y+1,z,'thatch_ridge_cap')
            elif r%2:
                expect(x,y+1,z,'hall_thatch')
print('PASS: jambs, porch columns, eaves, slopes and ridges')
for side in (-1,1):
    cx=-68+26*side
    for x in (cx-3,cx+3):
        for z in (-1,5):
            for y,p in enumerate(['foot','post','post','capital','beam'],2):
                expect(x,y,z,'hall_'+p)
    for z in (1,2,3):
        expect(cx-5*side,1,z,'rammed_earth_stairs')
        for a in range(1,22):
            for y in (1,2,3):
                if a<21 or y>1: expect(-68+side*a,y,z,'air')
        for a in range(22,27):
            for y in (2,3,4): expect(-68+side*a,y,z,'air')
    expect(-68+10*side,4,-41,'bronze_ding')
    for a in range(22,31):
        for z in range(-2,7): expect(-68+side*a,0,z,'rammed_earth')
    for z in (-30,-14,12,32,40):
        x=-68+(10 if z==40 else 13)*side
        expect(x,3,z,'hall_capital')
        expect(x,4,z,'grease_torch')
    for z in (-38,30):
        for y in range(1,8): expect(-68+25*side,y,z,'oak_log')
expect(-75,4,28,'court_well_axle')
for y in (-2,-1,0): expect(-75,y,28,'well_casing')
for y in (1,2,3): expect(-75,y,28,'air')
print('PASS: two pavilions, approaches, trees, lamps, ding and well')
def lane(x,y,z,stair=None):
    key=keys[grid[x-x0,z-z0,y-y0]]
    assert key!='minecraft:air',(x,y,z,key)
    if stair:
        assert 'rammed_earth_stairs' in key and 'facing='+stair in key,(x,y,z,key)
    for h in (1,2): expect(x,y+h,z,'air')
for side in (-1,1):
    for x in range(-68+16*side-3,-68+16*side+4):
        for z in range(58,63): lane(x,63-z,z,'north')
    for x in range(-68+16*side-1,-68+16*side+2):
        for z in range(48,58): lane(x,5,z)
for x in range(-119,60):
    for z in (-189,-188,48,49):
        a=abs(x+68)
        if z>0 and a<=23:
            lane(x,6 if a==23 else 5,z,('west' if x<-68 else 'east') if a==23 else None)
        else: lane(x,6,z)
for x in (-125,-124,64,65):
    for z in range(-183,44):
        a=abs(z)
        lane(x,4 if a<=6 else 5 if a==7 else 6,z,('south' if z>0 else 'north') if a in (7,8) else None)
for x0t,s in [(-124,1),(64,-1)]:
    for z0t,t in [(-188,1),(48,-1)]:
        for d in (0,1):
            for i in range(5):
                lane(x0t+s*i,7,z0t-t*d,('west' if s>0 else 'east') if i==4 else None)
                lane(x0t-s*d,7,z0t+t*i,('north' if t>0 else 'south') if i==4 else None)
        for dx in (-3,3):
            for dz in (-3,3):
                for y,name in enumerate(('foot','post','post','capital','beam'),8):
                    expect(x0t+dx,y,z0t+dz,'hall_'+name)
for x in (-128,68):
    for z in (-1,0,1):
        for y in (1,2): expect(x,y,z,'wooden_double_door')
print('PASS: perimeter lanes, stairs, tower frames and postern doors')

