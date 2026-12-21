const strike = AnimationItem.all.find(a => a.name === "animation.xia_villager.strike");
if (!strike) return "no strike anim";
const keys = [[0.0,0,-10,-10],[0.25,-150,-35,145],[0.3333,-110,-25,165],[0.375,-60,-20,195],[0.4167,-60,-20,195],[0.5417,-45,-20,205],[0.75,0,-10,-10]];
// json [x,y,z] -> Blockbench 空间 [ -x, -y, z ]（导出时会再取负回来）
const bb = v => ({ x: -v[0], y: -v[1], z: v[2] });
const plan = {
  arm_upper_right: keys.map(k => [k[0], [k[1], 0, -8]]),
  arm_upper_left:  keys.map(k => [k[0], [k[1], 0,  8]]),
  arm_lower_right: keys.map(k => [k[0], [k[2], 0, 0]]),
  arm_lower_left:  keys.map(k => [k[0], [k[2], 0, 0]]),
  hand_right:      keys.map(k => [k[0], [k[3], 0, 0]]),
  hand_left:       keys.map(k => [k[0], [k[3], 0, 0]]),
};
const report = {};
for (const [bone, frames] of Object.entries(plan)) {
  const g = Group.all.find(g => g.name.toLowerCase() === bone.toLowerCase());
  if (!g) { report[bone] = "NO GROUP"; continue; }
  const an = strike.animators[g.uuid];
  if (!an) { report[bone] = "NO ANIMATOR"; continue; }
  let removed = 0;
  for (const kf of (an.rotation || []).slice()) { try { kf.remove(); removed++; } catch (e) {} }
  for (const [t, v] of frames) {
    const d = bb(v);
    an.addKeyframe({ time: t, channel: "rotation", interpolation: "catmullrom", data_points: [{ x: d.x, y: d.y, z: d.z }] });
  }
  report[bone] = { removed, added: frames.length, readback: an.rotation.map(k => ({ t: k.time, p: k.data_points[0], i: k.interpolation })) };
}
strike.length = 0.75;
strike.loop = "once";
return { report };
