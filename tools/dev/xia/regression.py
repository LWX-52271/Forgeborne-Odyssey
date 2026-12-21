"""Permanent Court 1, Court 2, Gate 1 and Rear 1 regression checks."""
import numpy as np

def run(bp,palace=False,tall=False):
    x0, y0, z0 = bp.min_x, bp.min_y, bp.min_z
    keys, grid = bp.palette, bp.grid
    def expect(x,y,z,key):
        actual=keys[grid[x-x0,z-z0,y-y0]].split(':')[-1].split('[')[0]
        assert actual==key,(x,y,z,actual,key)
    for x in range(-69,-66):
        for z in range(-45,58):
            for y in range(1,4):
                expect(x,y,z,'wooden_double_door' if z in (43,50) and y<3 else 'palace_door_top' if tall and z in (43,50) else 'air')
    for z in range(17,20):
        for x in range(-36,-20):
            for y in range(1,4):
                expect(x,y,z,'wooden_double_door' if x==-24 and y<3 else 'palace_door_top' if tall and x==-24 else 'air')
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

    def state(x,y,z):
        return keys[grid[x-x0,z-z0,y-y0]]
    def block(x,y,z):
        return state(x,y,z).split(':')[-1].split('[')[0]
    def at(x,y,z,key):
        expect(x-68,y,z-168,key)
    dirs={'east':(1,0),'west':(-1,0),'north':(0,-1),'south':(0,1)}
    mats={'head':set(),'foot':set()}
    torches=0
    for x in range(-110,-25):
        for z in range(-184,-135):
            for y in range(1,9):
                k=state(x,y,z)
                if ':straw_mat[' in k:
                    parts=dict(v.split('=') for v in k.split('[')[1][:-1].split(','))
                    end=parts['part']
                    mats[end].add((x,y,z))
                    assert block(x,y-1,z) in ('spruce_planks','hall_beam'),(x,y,z)
                    expect(x,y+1,z,'air')
                    dx,dz=dirs[parts['facing']]
                    if end=='foot':
                        assert state(x+dx,y,z+dz)==k.replace('part=foot','part=head')
                if ':grease_torch[' in k:
                    torches+=1
                    direction=k.split('facing=')[1].split(']')[0].split(',')[0]
                    if direction=='up': expect(x,y-1,z,'hall_capital')
                    else:
                        dx,dz=dirs[direction]
                        expect(x-dx,y,z-dz,'hall_beam')
    assert torches==14,torches
    assert len(mats['head'])==len(mats['foot'])==26
    for x in range(-24,25):
        for z in range(-12,13):
            r=12-abs(z)
            h=9+r//2
            at(x,h,z,'thatch_block' if r else 'hall_eave')
            if r%2: at(x,h+1,z,'hall_thatch')
            if z==0: at(x,h+1,z,'thatch_ridge_cap')
            if abs(x)==18 and abs(z)<=8:
                for y in range(8,h): assert block(x-68,y,z-168) in ('hall_beam','pale_daub_wall','hall_light')
    for x in [-18,-12,-6,-2,2,6,12,18]:
        for y,t in enumerate(['foot','post','post','post','capital','beam'],3): at(x,y,10,'hall_'+t)
    for z in range(1,33):
        floor=2 if z<=13 else 1 if z==14 else 0
        for x in [-1,0,1]:
            if z in (13,14): at(x,floor,z,'rammed_earth_stairs')
            for y in [floor+1,floor+2]:
                at(x,y,z,'wooden_double_door' if z in (8,28 if palace else 32) else 'air')
    for side in (-1,1):
        for dx in range(1,34):
            for z in (21,22):
                for y in (1,2): at(side*dx,y,z,'wooden_double_door' if dx==28 else 'air')
        for z in range(-6,2):
            for y in (3,4): at(4*side,y,z,'air')
        for z in range(0,7):
            for y in (3,4): at(5*side,y,z,'air')
        for dx in range(5,15):
            for y in (3,4): at(dx*side,y,3,'air')
        for z in (2,3,4):
            for dx in (23,24): at(dx*side,25-dx,z,'rammed_earth_stairs')
        at(side,4,-6,'palace_headrest')
        at(3*side,3,-6,'palace_coffer')
    at(12,4,24,'court_well_axle')
    for y in (-2,-1,0): at(12,y,24,'well_casing')
    for y in (1,2,3): at(12,y,24,'air')
    expect(-80,-1,-170,'settlement_core')
    print('PASS: 26 complete sleeping mats, 14 torch supports, roof, gables, porch, central and lateral routes, well and core')

    if palace:
        for x in range(-69,-66):
            for z in range(-139,-126):
                for y in (1,2): expect(x,y,z,"air")
            for y in range(1,6):
                z=y-127
                expect(x,y,z,'rammed_earth_stairs')
                assert "facing=south" in state(x,y,z)
                for h in [1,2]: expect(x,y+h,z,'air')
        for x in range(-98,-37):
            for z in range(-120,-117):
                for y in (6,7): expect(x,y,z,'air')
        for cx in (-97,-39):
            for x in range(cx-1,cx+2):
                for z in range(-117,-68):
                    for y in (6,7): expect(x,y,z,'air')
        print('PASS: rear postern, five stairs, crosswalk and twin side routes')

    def coverage(data,palette):
        feet={i for i,k in enumerate(palette) if ':straw_mat[' in k and 'part=foot' in k}
        local=data[-104-x0:-55-x0,-194-z0:-145-z0,-7-y0:6-y0]
        pending={(i,j) for i,j,k in np.argwhere(np.isin(local,list(feet)))}
        assert len(pending)==23,len(pending)
        groups=[]
        while pending:
            group=[pending.pop()]
            for i,j in group:
                close={(u,v) for u,v in pending if (i-u)**2+(j-v)**2<=16}
                group.extend(close)
                pending-=close
            groups.append(len(group))
        return sorted(groups)
    assert coverage(grid,keys)==[2,3,9,9]
    print('PASS: 23 visible beds in four groups')
