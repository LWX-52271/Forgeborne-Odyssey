const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j=JSON.parse(fs.readFileSync(P,'utf8'));
const A=j.animations;
const clip=A['animation.xia_villager.strike'];
clip.animation_length=0.75;
const K=(v)=>({post:{vector:v},lerp_mode:'catmullrom'});
const chan=(frames)=>{ const o={}; for(const [t,v] of frames) o[t]=K(v); return o; };
const T=[['0.0'],['0.25'],['0.3333'],['0.375'],['0.4167'],['0.5417'],['0.75']];
const frame=(f)=>T.map(([t],i)=>({t, v:f[i]}));
const build=(values)=>{ const o={}; for(const {t,v} of frame(values)) o[t]=K(v); return o; };
const rot=(arr)=>build(arr.map(v=>[v[0],v[1]||0,v[2]||0]));
clip.bones = {
  spine: { rotation: rot([[0,0,0],[6,-8,0],[-12,8,0],[-15,10,0],[-15,10,0],[-10,6,0],[0,0,0]]) },
  chest: { rotation: rot([[0,0,0],[4,-10,0],[-6,12,0],[-8,14,0],[-8,14,0],[-5,8,0],[0,0,0]]) },
  head: { rotation: rot([[0,0,0],[-6,6,0],[8,-6,0],[6,-8,0],[6,-8,0],[4,-4,0],[0,0,0]]) },
  arm_upper_right: { rotation: rot([[0,0,-5],[112,0,-12],[-70,0,-6],[-76,0,-6],[-76,0,-6],[-100,0,-6],[0,0,-5]]) },
  arm_upper_left: { rotation: rot([[0,0,5],[-112,0,12],[70,0,6],[76,0,6],[76,0,6],[100,0,6],[0,0,5]]) },
  arm_lower_right: { rotation: rot([[-10,0,0],[-74,0,0],[-18,0,0],[-14,0,0],[-14,0,0],[-32,0,0],[-10,0,0]]) },
  arm_lower_left: { rotation: rot([[-10,0,0],[-74,0,0],[-18,0,0],[-14,0,0],[-14,0,0],[-32,0,0],[-10,0,0]]) },
  hand_right: { rotation: rot([[0,0,0],[12,0,0],[-14,0,0],[-16,0,0],[-16,0,0],[-6,0,0],[0,0,0]]) },
  hand_left: { rotation: rot([[0,0,0],[12,0,0],[-14,0,0],[-16,0,0],[-16,0,0],[-6,0,0],[0,0,0]]) },
  hips: {
    position: build([[0,0,0],[0,-0.1,0.12],[0,-0.04,-0.16],[0,-0.02,-0.18],[0,-0.02,-0.18],[0,-0.02,-0.10],[0,0,0]]),
    rotation: rot([[0,0,0],[0,-12,0],[0,8,0],[0,12,0],[0,12,0],[0,6,0],[0,0,0]]),
  },
  leg_upper_right: { rotation: rot([[0],[14],[-18],[-20],[-20],[-14],[0]]) },
  leg_upper_left: { rotation: rot([[0],[-6],[12],[14],[14],[8],[0]]) },
  leg_lower_right: { rotation: rot([[0],[-24],[-18],[-16],[-16],[-12],[0]]) },
  leg_lower_left: { rotation: rot([[0],[-16],[-10],[-8],[-8],[-8],[0]]) },
  foot_right: { rotation: rot([[0],[12],[6],[6],[6],[4],[0]]) },
  foot_left: { rotation: rot([[0],[8],[4],[4],[4],[4],[0]]) },
  hair_bun: { rotation: rot([[0],[4],[-10],[6],[2],[-2],[0]]) },
  bag_r: { rotation: rot([[0],[-3],[6],[-4],[2],[2],[0]]) },
};
fs.writeFileSync(P, JSON.stringify(j,null,2));
console.log('strike rebuilt, len', clip.animation_length, 'bones', Object.keys(clip.bones).length, 'size', fs.statSync(P).size);
