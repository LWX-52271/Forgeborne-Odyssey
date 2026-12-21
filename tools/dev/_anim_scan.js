const fs=require('fs');
const P='src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j=JSON.parse(fs.readFileSync(P,'utf8'));
const bad=[];
const walk=(o,path)=>{
  if(Array.isArray(o)){ if(o.length!==3) bad.push(path+' -> array len '+o.length+' '+JSON.stringify(o).slice(0,120)); return; }
  if(o&&typeof o==='object') for(const k of Object.keys(o)) walk(o[k],path+'.'+k);
};
for(const clip of Object.keys(j.animations)){
  const c=j.animations[clip];
  for(const bone of Object.keys(c.bones||{})){
    for(const ch of Object.keys(c.bones[bone])){
      const keys=c.bones[bone][ch];
      for(const t of Object.keys(keys)){
        const k=keys[t];
        if(k&&typeof k==='object'&&!Array.isArray(k)){
          if(k.post){ walk(k.post.vector, clip+'/'+bone+'/'+ch+'/'+t+'/post.vector'); }
          else if(k.vector){ walk(k.vector, clip+'/'+bone+'/'+ch+'/'+t+'/vector'); }
          else bad.push(clip+'/'+bone+'/'+ch+'/'+t+' -> no vector: '+JSON.stringify(k).slice(0,140));
        } else { bad.push(clip+'/'+bone+'/'+ch+'/'+t+' -> key shape: '+JSON.stringify(k).slice(0,140)); }
      }
    }
  }
}
console.log('clips:',Object.keys(j.animations).length,'bad:',bad.length);
bad.slice(0,40).forEach(b=>console.log(' ',b));
