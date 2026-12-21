// 夏朝村民 P5 动画：warm（围火烤手，坐姿，3s 循环）/ fan（树下乘凉扇风，坐姿，3s 循环）。
// 在 Blockbench（geckolib_model 格式）内通过 execute_script 运行；坐标约定同 xia_anim_v2.js：
//   模型面朝 -Z，+X = 模型右侧；旋转 X 正 = 下垂肢体前摆 / 脊柱后仰；Y 正 = 向左转体；Z 正 = 向右臂外展。
// 坐姿同 sit：hips 下沉 -7.6；大腿前抬 90°、小腿相对 -29°、脚掌回正 -61°。
// 烤火手位经 FK 反解：upperR [65,30,0] / lowerR [55,0,10] / handR [20,0,0] → 手落在 (2.16,12.86,-8.71)（坐姿胸前 1 格多）；
// 扇风手位：upperR [70,25,15] / lowerR [105,0,20] / handR 0 → 手落在 (2.6,15.45,-5.54)（坐姿脸侧偏前）。

const F = n => Number((n / 24).toFixed(4));

const mirror = keys => keys.map(([t, x, y, z]) => [t, x, -y, -z]);
function shiftC(keys, dt, len) {
	const map = new Map();
	for (const [t, x, y, z] of keys) {
		let nt = t + dt;
		while (nt >= len - 1e-6) nt -= len;
		const k = Number(nt.toFixed(4));
		if (!map.has(k)) map.set(k, [k, x, y, z]);
	}
	return [...map.values()].sort((a, b) => a[0] - b[0]);
}
function closeLoop(keys, len) {
	if (keys.some(k => Math.abs(k[0]) < 1e-4) && !keys.some(k => Math.abs(k[0] - len) < 1e-4)) {
		const k0 = keys.find(k => Math.abs(k[0]) < 1e-4);
		keys = keys.concat([[len, k0[1], k0[2], k0[3]]]);
	}
	return keys.sort((a, b) => a[0] - b[0]);
}
function kf(times, xs, ys, zs) {
	return times.map((t, i) => [t, xs[i], ys[i], zs[i]]);
}

const SIT_LEGS = (times) => ({
	leg_upper_right: { rot: kf(times, times.map(() => 90), times.map(() => -6), times.map(() => 0)) },
	leg_lower_right: { rot: kf(times, times.map(() => -29), times.map(() => 0), times.map(() => 0)) },
	foot_right: { rot: kf(times, times.map(() => -61), times.map(() => 0), times.map(() => 0)) },
	leg_upper_left: { rot: kf(times, times.map(() => 90), times.map(() => 6), times.map(() => 0)) },
	leg_lower_left: { rot: kf(times, times.map(() => -29), times.map(() => 0), times.map(() => 0)) },
	foot_left: { rot: kf(times, times.map(() => -61), times.map(() => 0), times.map(() => 0)) },
});

// ---------- 1) warm：3s 循环，围火烤手：双手伸向火堆，掌心朝前，前臂一送一收地烘 ----------
const warmT = [0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0];
const wUpX = [65, 62, 66, 65, 62, 66, 65];
const wUpY = [30, 34, 28, 30, 34, 28, 30];
const wUpZ = [0, 4, -4, 0, 4, -4, 0];
const wLowX = [55, 58, 52, 55, 58, 52, 55];
const wLowZ = [10, 13, 7, 10, 13, 7, 10];
const wHandX = [20, 16, 24, 20, 16, 24, 20];
const wHandZ = [0, 4, -4, 0, 4, -4, 0];
const wUpR = kf(warmT, wUpX, wUpY, wUpZ);
const wLowR = kf(warmT, wLowX, warmT.map(() => 0), wLowZ);
const wHandR = kf(warmT, wHandX, warmT.map(() => 0), wHandZ);
const wUpL = mirror(shiftC(wUpR, 0.5, 3.0));
const wLowL = mirror(shiftC(wLowR, 0.5, 3.0));
const wHandL = mirror(shiftC(wHandR, 0.5, 3.0));
const warm = {
	length: 3.0, loop: 'loop', bones: {
		hips: {
			rot: kf(warmT, warmT.map(() => 0), warmT.map(() => 0), warmT.map(() => 0)),
			pos: kf(warmT, warmT.map(() => 0), [-7.6, -7.56, -7.6, -7.56, -7.6, -7.56, -7.6], warmT.map(() => 0)),
		},
		...SIT_LEGS(warmT),
		spine: { rot: kf(warmT, [-9, -8, -9, -8, -9, -8, -9], [0, 1.5, 0, -1.5, 0, 1.5, 0], [0, 0.8, 0, -0.8, 0, 0.8, 0]) },
		chest: { rot: kf(warmT, [-5, -4, -5, -4, -5, -4, -5], [0, -1, 0, 1, 0, -1, 0], [0, -0.5, 0, 0.5, 0, -0.5, 0]) },
		head: { rot: kf(warmT, [10, 11, 12, 11, 10, 11, 10], [0, 2, 0, -2, 0, 2, 0], [0, 0.5, 0, -0.5, 0, 0.5, 0]) },
		arm_upper_right: { rot: wUpR },
		arm_lower_right: { rot: wLowR },
		hand_right: { rot: wHandR },
		arm_upper_left: { rot: wUpL },
		arm_lower_left: { rot: wLowL },
		hand_left: { rot: wHandL },
		hair_bun: { rot: kf(warmT, [0, 1, 0, -1, 0, 1, 0], [0, 0.5, 0, -0.5, 0, 0.5, 0], [0, 0.5, 0, -0.5, 0, 0.5, 0]) },
		bag_r: { rot: kf(warmT, [2, 3, 2, 3, 2, 3, 2], [0, 0.5, 0, -0.5, 0, 0.5, 0], [0, 0.5, 0, -0.5, 0, 0.5, 0]) },
	}
};

// ---------- 2) fan：3s 循环，树下乘凉：左手搭膝，右手举到脸侧一扇一扇（0.75s 一扇，共 4 扇） ----------
const fanT = [0, F(9), F(18), F(27), F(36), F(45), F(54), F(63), F(72)];
const fUpX = [70, 60, 70, 60, 70, 60, 70, 60, 70];
const fUpY = [25, -20, 25, -20, 25, -20, 25, -20, 25];
const fUpZ = [15, 10, 15, 10, 15, 10, 15, 10, 15];
const fLowX = [105, 100, 105, 100, 105, 100, 105, 100, 105];
const fLowZ = [20, 20, 20, 20, 20, 20, 20, 20, 20];
const fHandX = [0, -5, 0, -5, 0, -5, 0, -5, 0];
const fHandY = [0, 0, 0, 0, 0, 0, 0, 0, 0];
const fHandZ = [0, -10, 0, -10, 0, -10, 0, -10, 0];
const fan = {
	length: 3.0, loop: 'loop', bones: {
		hips: {
			rot: kf(fanT, fanT.map(() => 0), fanT.map(() => 0), fanT.map(() => 0)),
			pos: kf(fanT, fanT.map(() => 0), [-7.6, -7.58, -7.6, -7.58, -7.6, -7.58, -7.6, -7.58, -7.6], fanT.map(() => 0)),
		},
		...SIT_LEGS(fanT),
		spine: { rot: kf(fanT, [-7, -6.5, -7, -6.5, -7, -6.5, -7, -6.5, -7], [0, 1.5, 0, -1.5, 0, 1.5, 0, -1.5, 0], [0, 0.5, 0, -0.5, 0, 0.5, 0, -0.5, 0]) },
		chest: { rot: kf(fanT, [-4, -4.5, -4, -4.5, -4, -4.5, -4, -4.5, -4], [0, -1, 0, 1, 0, -1, 0, 1, 0], fanT.map(() => 0)) },
		head: { rot: kf(fanT, [7, 8, 7, 8, 7, 8, 7, 8, 7], [0, -2, 0, 2, 0, -2, 0, 2, 0], [0, 1.5, 0, -1.5, 0, 1.5, 0, -1.5, 0]) },
		arm_upper_right: { rot: kf(fanT, fUpX, fUpY, fUpZ) },
		arm_lower_right: { rot: kf(fanT, fLowX, fanT.map(() => 0), fLowZ) },
		hand_right: { rot: kf(fanT, fHandX, fHandY, fHandZ) },
		arm_upper_left: { rot: kf(fanT, fanT.map(() => 0), fanT.map(() => 40), fanT.map(() => 0)) },
		arm_lower_left: { rot: kf(fanT, fanT.map(() => 80), fanT.map(() => 0), fanT.map(() => 30)) },
		hand_left: { rot: kf(fanT, fanT.map(() => 0), fanT.map(() => 0), fanT.map(() => 0)) },
		hair_bun: { rot: kf(fanT, [0, 2, 0, -1, 0, 2, 0, -1, 0], [0, 1, 0, -1, 0, 1, 0, -1, 0], [0, 1, 0, -1, 0, 1, 0, -1, 0]) },
		bag_r: { rot: kf(fanT, [2, 3.5, 2, 3, 2, 3.5, 2, 3, 2], [0, 1, 0, -1, 0, 1, 0, -1, 0], [0, 1, 0, -1, 0, 1, 0, -1, 0]) },
	}
};

const ANIMS = { warm: warm, fan: fan };

const byName = {};
for (const a of Animation.all) byName[a.name.split('.').pop()] = a;
const report = {};
const CH = { rot: 'rotation', pos: 'position', scale: 'scale' };
for (const key in ANIMS) {
	const def = ANIMS[key];
	let a = byName[key];
	if (!a) {
		a = new Animation({ name: 'animation.xia_villager.' + key, loop: def.loop, length: def.length, snapping: 24 }).add(false);
	}
	a.loop = def.loop;
	a.snapping = 24;
	a.animators = {};
	let count = 0;
	for (const boneName in def.bones) {
		const group = Group.all.find(g => g.name === boneName);
		if (!group) throw new Error('缺少骨骼: ' + boneName + ' @ ' + key);
		const animator = a.getBoneAnimator(group);
		const ch = def.bones[boneName];
		for (const chKey in ch) {
			const channel = CH[chKey];
			if (!channel) throw new Error('未知通道: ' + chKey);
			let keys = ch[chKey];
			if (def.loop === 'loop') keys = closeLoop(keys.slice(), def.length);
			for (const [time, x, y, z] of keys) {
				animator.addKeyframe({
					channel,
					time,
					interpolation: 'catmullrom',
					data_points: [{ x, y, z }],
				});
				count++;
			}
		}
	}
	a.setLength(def.length);
	a.saved = false;
	report[key] = { length: a.length, loop: a.loop, keyframes: count, bones: Object.keys(def.bones).length };
}
return JSON.stringify(report);
