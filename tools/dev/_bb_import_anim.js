const json = JSON.parse(params.anim);
const path = params.path;
const codec = Codecs.bedrock.format.animation_codec;
// 清掉 bbmodel 里旧的 5 个动画
const before = AnimationItem.all.map(a => a.name);
for (const a of AnimationItem.all.slice()) { try { a.remove(false); } catch (e) { try { a.delete(); } catch (e2) {} } }
const ret = codec.loadFile({ path, json });
const names = AnimationItem.all.map(a => a.name);
const strike = AnimationItem.all.find(a => a.name === 'animation.xia_villager.strike');
let probe = null;
if (strike) {
  const uuids = Object.keys(strike.animators);
  const a0 = strike.animators[uuids[0]];
  probe = {
    keys: Object.keys(a0).slice(0, 40),
    proto: Object.getOwnPropertyNames(Object.getPrototypeOf(a0)).slice(0, 40),
    ch0: a0.rotation ? (Array.isArray(a0.rotation) ? a0.rotation.length : Object.keys(a0.rotation)) : null,
  };
}
return { beforeCount: before.length, ret, count: AnimationItem.all.length, names, probe };
