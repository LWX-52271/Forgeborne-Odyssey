const fs=require('fs');
const name=process.argv[2]||'xia_villager_chief.geo.json';
const j=JSON.parse(fs.readFileSync(name,'utf8'));
const geo=j['minecraft:geometry'][0];
for(const b of geo.bones){
  if(['hand_right','arm_lower_right','arm_upper_right','hand_right_grip','staff','staff_head','spear','spear_tip'].includes(b.name)){
    console.log('BONE', b.name, 'parent', b.parent, 'pivot', JSON.stringify(b.pivot), 'rotation', JSON.stringify(b.rotation||[0,0,0]));
    for(const c of (b.cubes||[])) console.log('   cube', c.name||'', 'origin', JSON.stringify(c.origin), 'size', JSON.stringify(c.size), 'cubeRot', JSON.stringify(c.rotation||null), 'pivot', JSON.stringify(c.pivot||null));
  }
}
