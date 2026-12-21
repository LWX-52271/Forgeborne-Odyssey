const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j=JSON.parse(fs.readFileSync(P,'utf8'));
const b=j.animations['animation.xia_villager.strike'].bones;
for(const n of ['arm_upper_right','arm_upper_left','arm_lower_right','arm_lower_left','hand_right','hand_left','spine','pelvis','leg_right','leg_left','head']){
  if(!b[n]) { console.log(n,'-- MISSING'); continue; }
  const o=b[n].rotation||{};
  const parts=Object.keys(o).sort((a,c)=>parseFloat(a)-parseFloat(c)).map(k=>k+':'+JSON.stringify(o[k].post.vector)+(o[k].lerp_mode?'/'+o[k].lerp_mode:''));
  console.log(n.padEnd(16), parts.join(' '));
  if(b[n].position) console.log('   pos', JSON.stringify(b[n].position));
}
console.log('clip keys:', Object.keys(j.animations['animation.xia_villager.strike'].bones[Object.keys(b)[0]].rotation).join(','));
console.log('length', j.animations['animation.xia_villager.strike'].animation_length);
