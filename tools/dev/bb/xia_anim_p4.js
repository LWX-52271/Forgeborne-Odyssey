// 夏朝村民 P4 动画：hurt（受击后仰 0.5s 单次）/ greet（打招呼点头挥手 1.0s 单次）/
// sleep（6s 循环重做：深呼吸 + 枕手 + 抬腿翻身 + 缓慢转头）。
// 在 Blockbench（geckolib_model 格式）内通过 MCP execute_script 运行；坐标约定同 xia_anim_v2.js：
//   模型面朝 -Z，+X = 模型右侧；旋转 X 正 = 下垂肢体前摆 / 脊柱后仰，负 = 前倾 / 低头；
//   Y 正 = 向左转体；Z 正 = 对向上骨骼向左倾 / 右臂外展（左臂外展用负值）；位移 z 正 = 向后。

const F = n => Number((n / 24).toFixed(4));
const Z5 = [0, 0, 0, 0, 0];
const Z7 = [0, 0, 0, 0, 0, 0, 0];
const Z9 = [0, 0, 0, 0, 0, 0, 0, 0, 0];
const mirror = keys => keys.map(([t, x, y, z]) => [t, x, -y, -z]);
function closeLoop(keys, len) {
	if (keys.some(k => Math.abs(k[0]) < 1e-4) && !keys.some(k => Math.abs(k[0] - len) < 1e-4)) {
		const k0 = keys.find(k => Math.abs(k[0]) < 1e-4);
		keys = keys.concat([[len, k0[1], k0[2], k0[3]]]);
	}
	return keys.sort((a, b) => a[0] - b[0]);
}
function kf(times, xs, ys, zs) { return times.map((t, i) => [t, xs[i], ys[i], zs[i]]); }

// ---------- 1) hurt：0.5s 单次（12 帧），被打瞬间后仰踉跄、膝盖一软再站稳 ----------
const ht = [0, F(2), F(5), F(8), F(12)];
const hurt = {
	length: 0.5, loop: 'once', bones: {
		hips: {
			rot: kf(ht, Z5, Z5, [0.6, 2, 1, 0.3, 0.6]),
			// z 正 = 向后被打退半步；y 负 = 膝盖一软
			pos: kf(ht, [0.03, 0.03, 0.03, 0.03, 0.03], [-0.02, 0.06, -0.35, -0.15, -0.02], [0, 0.9, 1.0, 0.4, 0]),
		},
		spine: { rot: kf(ht, [-0.8, 12, 9, -3, -0.8], Z5, [-0.3, 1, 0.5, -0.5, -0.3]) },
		chest: { rot: kf(ht, [0.6, 7, 5, -2, 0.6], Z5, [0.2, 0, 0, 0, 0.2]) },
		head: { rot: kf(ht, [0, 14, 6, -5, 0], Z5, [0, 2, 1, -1, 0]) },
		arm_upper_right: { rot: kf(ht, [1, 22, 26, 10, 1], [0, 5, 4, 2, 0], [3, 12, 14, 6, 3]) },
		arm_lower_right: { rot: kf(ht, [8, 22, 30, 15, 8], Z5, [0, 4, 3, 1, 0]) },
		hand_right: { rot: kf(ht, [2, 6, 8, 4, 2], Z5, [0, 2, 2, 1, 0]) },
		arm_upper_left: { rot: kf(ht, [-0.5, 20, 22, 8, -0.5], [0, -5, -4, -2, 0], [-3, -12, -14, -6, -3]) },
		arm_lower_left: { rot: kf(ht, [10, 24, 28, 14, 10], Z5, Z5) },
		hand_left: { rot: kf(ht, [2, 5, 7, 3, 2], Z5, Z5) },
		leg_upper_right: { rot: kf(ht, [0, 2, 10, 5, 0], Z5, Z5) },
		leg_lower_right: { rot: kf(ht, [0, -4, -20, -10, 0], Z5, Z5) },
		foot_right: { rot: kf(ht, [0, 2, 10, 5, 0], Z5, Z5) },
		leg_upper_left: { rot: kf(ht, [0, 3, 11, 6, 0], Z5, Z5) },
		leg_lower_left: { rot: kf(ht, [0, -6, -22, -12, 0], Z5, Z5) },
		foot_left: { rot: kf(ht, [0, 3, 11, 6, 0], Z5, Z5) },
		hair_bun: { rot: kf(ht, [0, 10, 6, -4, 0], Z5, [0, 2, 1, -1, 0]) },
		bag_r: { rot: kf(ht, [0, 12, 6, -4, 0], Z5, Z5) },
	}
};

// ---------- 2) greet：1.0s 单次（24 帧），右手抬到头侧挥两下 + 点头两下 ----------
const gt = [0, F(4), F(8), F(12), F(16), F(20), F(24)];
const greet = {
	length: 1.0, loop: 'once', bones: {
		hips: {
			rot: kf(gt, Z7, Z7, [0.6, 0.8, 0.6, 0.8, 0.6, 0.7, 0.6]),
			pos: kf(gt, [0.03, 0.03, 0.03, 0.03, 0.03, 0.03, 0.03],
				[-0.02, -0.02, -0.05, -0.02, -0.05, -0.02, -0.02], Z7),
		},
		spine: { rot: kf(gt, [-0.8, -1.5, -3, -1.5, -3, -1.2, -0.8], Z7, Z7) },
		chest: { rot: kf(gt, [0.6, 0.2, -1, 0.2, -1, 0.3, 0.6], Z7, Z7) },
		head: { rot: kf(gt, [0, -3, -9, -3, -8, -2, 0], Z7, [0, -1, -2, -1, -2, -1, 0]) },
		// 右手：抬到肩侧/头侧挥手（上臂前抬 ~68°、外展 18°，Y 负把前臂甩到体侧外方不挡脸），前臂左右摆
		arm_upper_right: { rot: kf(gt, [1, 55, 68, 68, 68, 30, 1], [0, -12, -16, -16, -16, -8, 0], [3, 12, 18, 18, 18, 10, 3]) },
		arm_lower_right: { rot: kf(gt, [8, 85, 95, 95, 95, 50, 8], Z7, [0, -10, -18, 0, -18, -6, 0]) },
		hand_right: { rot: kf(gt, [2, 0, -4, -4, -4, 0, 2], Z7, [0, 4, 10, 4, 10, 3, 0]) },
		arm_upper_left: { rot: kf(gt, [-0.5, 2, 3, 3, 3, 1, -0.5], Z7, [-3, -3, -3, -3, -3, -3, -3]) },
		arm_lower_left: { rot: kf(gt, [10, 12, 12, 12, 12, 11, 10], Z7, Z7) },
		hand_left: { rot: kf(gt, [2, 2, 2, 2, 2, 2, 2], Z7, Z7) },
		hair_bun: { rot: kf(gt, [0, 1, 3, 1, 3, 1, 0], Z7, [0, 0.5, 1, 0.5, 1, 0.5, 0]) },
		bag_r: { rot: kf(gt, [0, 1, 2, 1, 2, 1, 0], Z7, Z7) },
	}
};

// ---------- 3) sleep：6s 循环，仰卧。深呼吸（1.5s/次）；2.25~3.75s 右手抬到胸腹；3.75~5.25s 左膝屈起翻身；头缓慢左右转 ----------
const st = [0, 0.75, 1.5, 2.25, 3, 3.75, 4.5, 5.25, 6];
const sleep = {
	length: 6, loop: 'loop', bones: {
		hips: {
			rot: [[0, 90, 0, 0], [6, 90, 0, 0]],
			pos: kf(st, Z9, [-10.3, -10.12, -10.3, -10.12, -10.3, -10.12, -10.3, -10.12, -10.3], Z9),
		},
		spine: { rot: kf(st, [-4, -6.5, -4, -6.5, -4, -6.5, -4, -6.5, -4], Z9, [0, 0.5, 0, 0.5, 0, 0.5, 0, 0.5, 0]) },
		chest: { rot: kf(st, [-2, -5, -2, -5, -2, -5, -2, -5, -2], Z9, Z9) },
		head: { rot: kf(st, [-6, -5, -6, -5.5, -6, -5, -6, -5, -6], [5, 7, 4, -2, -7, -8, -4, 2, 5], [4, 4.5, 4, 3.5, 4, 3.8, 3.5, 3.8, 4]) },
		// 右臂 2.25s 起手移到胸腹（上臂 24°、前臂 52°），3.75s 后放回
		arm_upper_right: { rot: kf(st, [6, 7, 6, 18, 24, 20, 13, 7, 6], Z9, [10, 10.5, 10, 9, 8, 8.5, 9, 10, 10]) },
		arm_lower_right: { rot: kf(st, [10, 11.5, 10, 30, 52, 44, 24, 11.5, 10], Z9, Z9) },
		hand_right: { rot: kf(st, [3, 4, 3, 6, 9, 8, 5, 4, 3], Z9, Z9) },
		// 左臂 4.5s 附近跟着动一下
		arm_upper_left: { rot: kf(st, [9, 10, 9, 9, 9, 13, 17, 11, 9], Z9, [-9, -9.5, -9, -9, -9, -8.5, -8, -9, -9]) },
		arm_lower_left: { rot: kf(st, [16, 17.5, 16, 16, 16, 24, 32, 20, 16], Z9, Z9) },
		hand_left: { rot: kf(st, [4, 5, 4, 4, 4, 6, 8, 5, 4], Z9, Z9) },
		leg_upper_right: { rot: kf(st, [2, 2, 2, 2, 2, 2, 4, 3, 2], Z9, [5, 5, 5, 5, 5, 5, 5, 5, 5]) },
		leg_lower_right: { rot: kf(st, [4, 4, 4, 4, 4, 4, 8, 6, 4], Z9, Z9) },
		foot_right: { rot: kf(st, [-6, -6, -6, -6, -6, -6, -8, -7, -6], Z9, Z9) },
		// 左腿 3.75~4.5s 屈膝抬起（翻身动作）
		leg_upper_left: { rot: kf(st, [4, 4, 4, 4, 4, 9, 13, 6, 4], Z9, Z9) },
		leg_lower_left: { rot: kf(st, [12, 12, 12, 12, 12, 20, 26, 16, 12], Z9, Z9) },
		foot_left: { rot: kf(st, [-10, -10, -10, -10, -10, -14, -18, -12, -10], Z9, Z9) },
		hair_bun: { rot: kf(st, [0, -1, 0, -1, 0, -2, -3, -1, 0], [0, 1, 0, -1, -2, -2, 0, 1, 0], [0, 1, 0, 1, 0, 1, 1, 1, 0]) },
		bag_r: { rot: kf(st, [2, 1.5, 2, 1.5, 2, 1, 0, 1.5, 2], Z9, [0, 1, 0, 0, 0, 1, 1, 1, 0]) },
	}
};

const ANIMS = { hurt, greet, sleep };

// ---------- 应用到 Blockbench 工程（没有就新建） ----------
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
