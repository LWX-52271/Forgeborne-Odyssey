const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json';
const g=JSON.parse(fs.readFileSync(P,'utf8'))['minecraft:geometry'][0];
for(const b of g.bones){
  if(['head','torso','body','shoulder_right','shoulder_left'].includes(b.name)){
    console.log(b.name,'pivot',JSON.stringify(b.pivot));
    for(const c of (b.cubes||[])) console.log('  ',c.name||'',JSON.stringify(c.origin),JSON.stringify(c.size));
  }
}
