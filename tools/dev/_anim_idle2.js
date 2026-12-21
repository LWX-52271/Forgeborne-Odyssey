const fs = require('fs');
const P = 'src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j = JSON.parse(fs.readFileSync(P, 'utf8'));
const A = j.animations;
const base = JSON.parse(JSON.stringify(A['animation.xia_villager.idle']));
const key = (v) => ({ post: { vector: v }, lerp_mode: 'catmullrom' });
const chan = (frames) => { const o = {}; for (const [t, v] of frames) o[t] = key(v); return o; };
base.animation_length = 6;
base.bones = {
  hips: {
    position: chan([['0.0', [0.09, 0.02, 0]], ['1.5', [0.1, 0.03, 0]], ['3', [-0.08, 0.01, 0]], ['4.5', [-0.06, 0.03, 0]], ['6', [0.09, 0.02, 0]]]),
    rotation: chan([['0.0', [0, 0, -1.4]], ['1.5', [0, 0, -1.6]], ['3', [0, 0, 1.4]], ['4.5', [0, 0, 1.2]], ['6', [0, 0, -1.4]]]),
  },
  spine: { rotation: chan([['0.0', [1.5, 0, 1.2]], ['3', [1, 0, -1.2]], ['6', [1.5, 0, 1.2]]]) },
  chest: { rotation: chan([['0.0', [0.5, 0, 0.6]], ['3', [0, 0, -0.6]], ['6', [0.5, 0, 0.6]]]) },
  head: { rotation: chan([['0.0', [1, 0, 0]], ['1.2', [-1, 16, 1.5]], ['2.4', [0, 20, 1]], ['3.6', [-1, -8, -1]], ['4.6', [1, -18, -1.5]], ['6', [1, 0, 0]]]) },
  arm_upper_right: { rotation: chan([['0.0', [-4, 0, -4]], ['2', [-8, 0, -6]], ['2.6', [-46, 0, -9]], ['3.4', [-52, 0, -9]], ['4', [-44, 0, -8]], ['4.8', [-4, 0, -4]], ['6', [-4, 0, -4]]]) },
  arm_lower_right: { rotation: chan([['0.0', [-8, 0, 0]], ['2', [-12, 0, 0]], ['2.6', [-76, 0, 0]], ['3.4', [-88, 0, 0]], ['4', [-74, 0, 0]], ['4.8', [-8, 0, 0]], ['6', [-8, 0, 0]]]) },
  hand_right: { rotation: chan([['0.0', [0, 0, 0]], ['3.4', [-14, 0, 0]], ['4.8', [0, 0, 0]]]) },
  arm_upper_left: { rotation: chan([['0.0', [-2, 0, 3]], ['1.5', [-1, 0, 3]], ['3', [-4, 0, 3]], ['6', [-2, 0, 3]]]) },
  arm_lower_left: { rotation: chan([['0.0', [-10, 0, 0]], ['1.5', [-12, 0, 0]], ['3', [-9, 0, 0]], ['6', [-10, 0, 0]]]) },
  hair_bun: { rotation: chan([['0.0', [0, 0, 0]], ['1.5', [-3, 0, 2]], ['3', [-4, 0, -2]], ['4.5', [2, 0, 1]], ['6', [0, 0, 0]]]) },
  bag_r: { rotation: chan([['0.0', [0, 0, 0]], ['2', [-3, 0, 2]], ['4', [2, 0, -2]], ['6', [0, 0, 0]]]) },
};
A['animation.xia_villager.idle2'] = base;
fs.writeFileSync(P, JSON.stringify(j, null, 2));
console.log('clips:', Object.keys(A).filter(k => k.startsWith('animation.xia_villager')).join(', '), 'size', fs.statSync(P).size);
