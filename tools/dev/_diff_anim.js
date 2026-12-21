const fs=require('fs');const a=JSON.parse(fs.readFileSync('D:/tmp/xia_villager.animation.old.json'));const b=JSON.parse(fs.readFileSync('D:/tmp/xia_villager.animation.new.json'));
function flat(clip){ // returns {bone|chan|time: [x,y,z]}
  const out={}; const bones=clip.bones||{};
  for(const [bn,bv] of Object.entries(bones)) for(const [ch,cv] of Object.entries(bv)) {
    if(typeof cv==='string'||typeof cv==='number'||Array.isArray(cv)) { out[`${bn}|${ch}|0`]=val(cv); continue; }
    if(cv.post||cv.vector||cv.pre) { out[`${bn}|${ch}|0`]=val(cv); continue; }
    for(const [t,f] of Object.entries(cv)) out[`${bn}|${ch}|${parseFloat(t)}`]=val(f);
  }
  return out;
}
function val(f){ if(f==null) return null; if(Array.isArray(f)) return f.map(Number); if(typeof f==='number') return [f,f,f]; if(f.vector) return f.vector.map(Number); if(f.post) return f.post.vector.map(Number); return null; }
for(const name of Object.keys(a.animations)){
  const fa=flat(a.animations[name]), fb=flat(b.animations[name]);
  const keys=new Set([...Object.keys(fa),...Object.keys(fb)]);
  const diffs=[];
  for(const k of keys){ const va=JSON.stringify(fa[k]), vb=JSON.stringify(fb[k]); if(va!==vb) diffs.push(k+' old='+va+' new='+vb); }
  console.log(name, 'keys', Object.keys(fa).length, '->', Object.keys(fb).length, 'diffs', diffs.length);
  if(diffs.length && name.indexOf('strike')<0) console.log(diffs.slice(0,6).join('\n'));
}
