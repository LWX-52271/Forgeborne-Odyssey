"""Compare the completed capital with Hall 2 and inspect the court approaches."""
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

dims,keys,grid=read(out/'court.bin')
old_dims,old_keys,old=read(out/'hall3.bin')
assert dims==old_dims
x0,y0,z0,w,h,d=dims
view=grid[-117-x0:-16-x0,-56-z0:65-z0,:]
with (out/'courtcrop.bin').open('wb') as f:
    f.write(b'XIABP1\0\0'+struct.pack('<7i',-117,y0,-56,*[view.shape[0],h,view.shape[1]],len(keys)))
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
        wall=(42<=a<=44 and -130<=z<=46 or a<=44 and (z in (-130,-129,45,46))) and 1<=y<=5
        gallery=32<=a<=42 and -50<=z<=32 and 0<=y<=12
        gate=a<=11 and 34<=z<=50 and 1<=y<=10
        east=-28<=x<=-20 and 10<=z<=26 and 1<=y<=12
        assert wall or gallery or gate or east,(x,y,z)
print(count,'changes inside court bounds')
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
for a,b,c,d,base in [(-79,-57,34,42,7),(-110,-100,-50,32,6),(-36,-26,-50,32,6),(-25,-21,13,23,6)]:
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
