from pathlib import Path
import json, sys, itertools, re
import numpy as np
from zipfile import ZipFile
from build import OUT, ROOT, DEV, digest, require
sys.path.insert(0,str(DEV))
from xia_render.blueprint import load_blueprint

def audit():
    previous='cityplan1'
    prefix='assets/forgeborneodyssey/'
    stages='blockfix1 timber1 doors1 roof1 street1 palace1 lighting1 cityfinal1'.split()
    for stage in stages:
        report=json.loads((OUT/stage/'report.json').read_text('utf8'))
        require(report['ok'] and report['mode'] in ('release','verify'),stage)
        jar=Path(report['jar'])
        require(report['baseline']==previous and digest(jar)==report['jar_sha256'],stage)
        require(digest(jar.with_name('forgeborneodyssey-0.1.19-'+previous+'.jar'))==report['baseline_sha256'],stage)
        previous=stage
    with ZipFile(jar) as pack, ZipFile(jar.with_name('forgeborneodyssey-0.1.19-cityplan1.jar')) as base:
        ids=pack.read('com/lwx/forgeborneodyssey/core/registration/ModItems.class')
        parts=[k for k in set(pack.namelist())-set(base.namelist()) if k.startswith(prefix+'models/item/') and k.endswith('.json')]
        require(len(parts)==28,len(parts))
        for k in parts:
            model=json.loads(pack.read(k))['parent'].split(':')[-1]
            require(Path(k).stem.encode() in ids and prefix+'models/'+model+'.json' in pack.NameToInfo,k)
        require('forgeborneodyssey:wooden_double_door' in json.loads(pack.read('data/minecraft/tags/blocks/wooden_doors.json'))['values'],'wooden doors')
        variants=json.loads(pack.read(prefix+'blockstates/wooden_double_door.json'))['variants']
        for values in itertools.product(['north','south','west','east'],['lower','upper'],['true','false'],['left','right'],['true','false']):
            state=dict(zip(['facing','half','open','hinge','powered'],values))
            require(sum(all(state[p]==q for p,q in (item.split('=') for item in k.split(','))) for k in variants)==1,state)
    print('PASS artifact chain, 28 new item models, 64 door states')
    for seed in ('42','2026'):
        b=load_blueprint(next((OUT/'_cache').glob(report['jar_sha256']+'*-'+seed+'/city.bin')))
        def coords(part):
            return np.argwhere(np.array([part in k for k in b.palette])[b.grid])[:,[0,2,1]]+[b.min_x,b.min_y,b.min_z]
        def key(x,y,z):
            return b.palette[b.grid[x-b.min_x,z-b.min_z,y-b.min_y]]
        fences=coords(':wooden_fence[')
        beams=coords(':dark_timber_beam[')
        for p in fences:
            for d,step in [('north',(0,0,-1)),('south',(0,0,1)),('west',(-1,0,0)),('east',(1,0,0))]:
                adj=key(*(p+step))
                link=':wooden_fence[' in adj or ':pen_gate[' in adj
                require((d+'='+str(link).lower()) in key(*p),p)
        for p in beams:
            for i,d in enumerate([('west','east'),('down','up'),('north','south')]):
                for sign,name in zip((-1,1),d):
                    q=p.copy()
                    q[i]+=sign
                    if ':dark_timber_beam[' in key(*q):
                        require('axis='+'xyz'[i] in key(*p) or name+'=true' in key(*p),p)
        require(not len(coords(':dark_oak_slab[type=top')),'ridge')
        require(not len(coords(':surface_cobblestone_block')),'cobble')
        beds=coords('part=foot')
        sources=np.vstack((coords('grease_torch[lit=true'),coords(':hanging_oil_lamp')))
        dist=[abs(sources-p).sum(axis=1).min() for p in beds]
        print(seed,len(fences),'fences',len(beams),'beams',len(sources),'lights',sum(d<=10 for d in dist),'beds in range')
if __name__=='__main__':
    audit()
