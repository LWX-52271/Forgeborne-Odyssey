const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j=JSON.parse(fs.readFileSync(P,'utf8'));
const fmt=t=>{ const s=String(Number(t)); return s.includes('.')?s:s+'.0'; };
let converted=0, kept=0;
for(const clip of Object.keys(j.animations)){
  const bones=j.animations[clip].bones||{};
  for(const bone of Object.keys(bones)){
    for(const ch of Object.keys(bones[bone])){
      const val=bones[bone][ch];
      if(val&&Array.isArray(val.keyframes)){
        const out={};
        for(const kf of val.keyframes){
          const t=fmt(kf.time);
          if(kf.post){ const e={post:{vector:kf.post.vector}}; if(kf.lerp_mode) e.lerp_mode=kf.lerp_mode; if(kf.easing) e.easing=kf.easing; out[t]=e; }
          else { const e={}; if(kf.vector) e.vector=kf.vector; if(kf.lerp_mode) e.lerp_mode=kf.lerp_mode; out[t]=e; }
        }
        bones[bone][ch]=out; converted++;
      } else kept++;
    }
  }
}
fs.writeFileSync(P, JSON.stringify(j,null,2));
console.log('converted channels:',converted,'kept:',kept,'size',fs.statSync(P).size);
