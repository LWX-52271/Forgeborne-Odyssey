const fs = require('fs');
const P = 'src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json';
const j = JSON.parse(fs.readFileSync(P, 'utf8'));
const A = j.animations;
const key = (v) => ({ post: { vector: v }, lerp_mode: 'catmullrom' });
const setChan = (clip, bone, chan, frames) => {
  const b = A['animation.xia_villager.' + clip].bones[bone] || (A['animation.xia_villager.' + clip].bones[bone] = {});
  b[chan] = {};
  for (const [t, v] of frames) b[chan][t] = key(v);
};

// ---------- WALK: pelvis sway + counter-rotation + stabilized head ----------
setChan('walk', 'hips', 'position', [
  ['0.0', [0, -0.3, 0]], ['0.125', [-0.06, 0.12, 0]], ['0.25', [-0.09, 0.25, 0]],
  ['0.375', [-0.04, 0.1, 0]], ['0.5', [0, -0.3, 0]], ['0.625', [0.06, 0.12, 0]],
  ['0.75', [0.09, 0.25, 0]], ['0.875', [0.04, 0.1, 0]], ['1.0', [0, -0.3, 0]],
]);
setChan('walk', 'hips', 'rotation', [
  ['0.0', [0, 3, 0]], ['0.25', [0, 0, -1.2]], ['0.5', [0, -3, 0]], ['0.75', [0, 0, 1.2]], ['1.0', [0, 3, 0]],
]);
setChan('walk', 'spine', 'rotation', [
  ['0.0', [-3, -1, 0]], ['0.25', [-3.4, 0, 0]], ['0.5', [-3, 1, 0]], ['0.75', [-3.4, 0, 0]], ['1.0', [-3, -1, 0]],
]);
setChan('walk', 'chest', 'rotation', [
  ['0.0', [-2.5, -2, 2]], ['0.25', [-3, 0, 0]], ['0.5', [-2.5, 2, -2]], ['0.75', [-3, 0, 0]], ['1.0', [-2.5, -2, 2]],
]);
setChan('walk', 'head', 'rotation', [
  ['0.0', [0, 1.2, -1.5]], ['0.25', [0.8, 0, 0]], ['0.5', [0, -1.2, 1.5]], ['0.75', [0.8, 0, 0]], ['1.0', [0, 1.2, -1.5]],
]);
setChan('walk', 'arm_upper_right', 'rotation', [
  ['0.0', [18, 0, -4]], ['0.25', [0, 0, -5]], ['0.5', [-18, 0, -2.5]], ['0.75', [0, 0, -5]], ['1.0', [18, 0, -4]],
]);
setChan('walk', 'arm_upper_left', 'rotation', [
  ['0.0', [-18, 0, 4]], ['0.25', [0, 0, 5]], ['0.5', [18, 0, 2.5]], ['0.75', [0, 0, 5]], ['1.0', [-18, 0, 4]],
]);
setChan('walk', 'arm_lower_right', 'rotation', [
  ['0.0', [-6, 0, 0]], ['0.25', [-8, 0, 0]], ['0.5', [-28, 0, 0]], ['0.75', [-8, 0, 0]], ['1.0', [-6, 0, 0]],
]);
setChan('walk', 'arm_lower_left', 'rotation', [
  ['0.0', [-28, 0, 0]], ['0.25', [-8, 0, 0]], ['0.5', [-6, 0, 0]], ['0.75', [-8, 0, 0]], ['1.0', [-28, 0, 0]],
]);

// ---------- IDLE: weight shift + pelvis roll (breathing already in spine/chest) ----------
setChan('idle', 'hips', 'position', [
  ['0.0', [0, 0, 0]], ['0.625', [-0.1, 0.04, 0]], ['1.25', [0, 0.02, 0]],
  ['1.875', [0.1, 0.04, 0]], ['2.5', [0, 0, 0]],
]);
setChan('idle', 'hips', 'rotation', [
  ['0.0', [0, 0, 0]], ['0.625', [0, 1.2, -0.6]], ['1.25', [0, 0, 0]],
  ['1.875', [0, -1.2, 0.6]], ['2.5', [0, 0, 0]],
]);

// ---------- WORK: pelvis turns into each strike ----------
setChan('work', 'hips', 'rotation', [
  ['0.0', [0, 0, 0]], ['0.625', [0, -2, 0]], ['0.75', [0, 0, 0]], ['1.375', [0, 2, 0]], ['1.5', [0, 0, 0]],
]);

// ---------- STRIKE: step in with the pelvis, chest counter-twists ----------
setChan('strike', 'hips', 'position', [
  ['0.0', [0, 0, 0]], ['0.0833', [0, 0, 0.15]], ['0.2083', [0, 0, -0.25]], ['0.5', [0, 0, 0]],
]);
setChan('strike', 'hips', 'rotation', [
  ['0.0', [0, 0, 0]], ['0.0833', [0, -4, 0]], ['0.2083', [0, 6, 0]], ['0.3333', [0, 2, 0]], ['0.5', [0, 0, 0]],
]);
setChan('strike', 'chest', 'rotation', [
  ['0.0', [0, 0, 0]], ['0.0833', [0, -5, 0]], ['0.2083', [0, 8, 0]], ['0.3333', [0, 2, 0]], ['0.5', [0, 0, 0]],
]);

fs.writeFileSync(P, JSON.stringify(j, null, 2));
console.log('written', fs.statSync(P).size);

