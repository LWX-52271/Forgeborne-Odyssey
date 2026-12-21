const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j=JSON.parse(fs.readFileSync(P,'utf8'));
const b=j.animations['animation.xia_villager.strike'].bones;
const K=(v)=>({post:{vector:v},lerp_mode:'catmullrom'});
const set=(bone,chan,frames)=>{ const o={}; for(const [t,v] of frames) o[t]=K(v); b[bone][chan]=o; };
// 击中点略低于脸：上臂由 -70 降到 -58/-62，肘微屈让双手不锁死
set('arm_upper_right','rotation',[['0.0',[0,0,-5]],['0.25',[112,0,-12]],['0.3333',[-58,0,-6]],['0.375',[-64,0,-6]],['0.4167',[-64,0,-6]],['0.5417',[-90,0,-6]],['0.75',[0,0,-5]]]);
set('arm_upper_left','rotation',[['0.0',[0,0,5]],['0.25',[-112,0,12]],['0.3333',[58,0,6]],['0.375',[64,0,6]],['0.4167',[64,0,6]],['0.5417',[90,0,6]],['0.75',[0,0,5]]]);
set('arm_lower_right','rotation',[['0.0',[-10,0,0]],['0.25',[-74,0,0]],['0.3333',[-28,0,0]],['0.375',[-24,0,0]],['0.4167',[-24,0,0]],['0.5417',[-36,0,0]],['0.75',[-10,0,0]]]);
set('arm_lower_left','rotation',[['0.0',[-10,0,0]],['0.25',[-74,0,0]],['0.3333',[-28,0,0]],['0.375',[-24,0,0]],['0.4167',[-24,0,0]],['0.5417',[-36,0,0]],['0.75',[-10,0,0]]]);
fs.writeFileSync(P,JSON.stringify(j,null,2));
console.log('tuned, size', fs.statSync(P).size);
