// 夏朝村民 P3 动画：变体步态 walk_elder / walk_child / walk_warrior，
// 变体待机 idle_elder / idle_woman / idle_potter / idle_warrior / idle_child。
// 在 Blockbench（geckolib_model 格式）内通过 MCP execute_script 运行；约定同 xia_anim_v2.js：
//   模型面朝 -Z，+X = 模型右侧；旋转 X 正 = 下垂肢体前摆 / 脊柱后仰，负 = 前倾 / 低头；
//   Y 正 = 向左转体；Z 正 = 对向上骨骼向左倾 / 右臂外展（左臂外展用负值）。
// 手臂姿态经 fk.mjs 反解（基准体型坐标，各变体几何等比例缩放后相对位置一致）：
//   老人交手腹前：u[30,60,10] l[50,0,20] → 手 (0.97,13.57,-4.61)
//   妇女抬手扶鬓（头侧）：u[90,40,0] l[120,0,0] h[-20,0,-10] → 手 (4.61,25.55,-1.61)；腰侧手 u[20,60,20] l[60,0,20] h[20,0,0] → (2.32,14.4,-4.2)
//   陶匠搓手：u[20,40,0] l[60~70,0,0] h[20,0,-20] → 手 (1.29,15.3~16.25,-5.14)
//   武士叉腰：u[10,40,20] l[40,0,-60] h[0,0,-20] → 手 (2.37,13.46,-1.01)（左手镜像）

const F = n => Number((n / 24).toFixed(4));
const Z9 = [0, 0, 0, 0, 0, 0, 0, 0, 0];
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
function kf(times, xs, ys, zs) { return times.map((t, i) => [t, xs[i], ys[i], zs[i]]); }

// ---------- 变体步态生成器 ----------
const WT = [0, F(3), F(6), F(9), F(12), F(15), F(18), F(21), F(24)];
function buildWalk(o) {
	const upR = kf(WT, o.armUpX, o.armUpY || Z9, o.armUpZ);
	const lowR = kf(WT, o.armLowX, Z9, Z9);
	const handR = kf(WT, o.handX, Z9, Z9);
	let upL, lowL, handL;
	if (o.leftArm) {
		upL = kf(WT, o.leftArm.upX, o.leftArm.upY || Z9, o.leftArm.upZ);
		lowL = kf(WT, o.leftArm.lowX, Z9, Z9);
		handL = kf(WT, o.leftArm.handX, Z9, Z9);
	} else {
		upL = closeLoop(mirror(shiftC(upR, 0.5, 1)), 1);
		lowL = closeLoop(shiftC(lowR, 0.5, 1), 1);
		handL = closeLoop(shiftC(handR, 0.5, 1), 1);
	}
	const legUp = kf(WT, o.legUp, Z9, Z9);
	const legLow = kf(WT, o.legLow, Z9, Z9);
	const foot = kf(WT, o.foot, Z9, Z9);
	const bones = {
		hips: {
			rot: kf(WT, Z9, o.hipsY, o.hipsZ || Z9),
			pos: kf(WT, o.hipX, o.hipY, Z9),
		},
		spine: { rot: kf(WT, o.spineX, o.spineY, o.spineZ) },
		chest: { rot: kf(WT, o.chestX, o.chestY, o.chestZ) },
		head: { rot: kf(WT, o.headX, o.headY, o.headZ) },
		leg_upper_right: { rot: legUp },
		leg_lower_right: { rot: legLow },
		foot_right: { rot: foot },
		leg_upper_left: { rot: closeLoop(shiftC(legUp, 0.5, 1), 1) },
		leg_lower_left: { rot: closeLoop(shiftC(legLow, 0.5, 1), 1) },
		foot_left: { rot: closeLoop(shiftC(foot, 0.5, 1), 1) },
		arm_upper_right: { rot: upR },
		arm_lower_right: { rot: lowR },
		hand_right: { rot: handR },
		arm_upper_left: { rot: upL },
		arm_lower_left: { rot: lowL },
		hand_left: { rot: handL },
		hair_bun: { rot: kf(WT, o.bunX, Z9, o.bunZ) },
		bag_r: { rot: kf(WT, o.bagX, Z9, o.bagZ) },
	};
	if (o.neckX) {
		bones.neck = { rot: kf(WT, o.neckX, Z9, Z9) };
	}
	return { length: 1, loop: 'loop', bones: bones };
}

// 1) walk_elder：背驼、小碎步、摆臂很小、手收在腹前轻晃、身体左右微晃
const walk_elder = buildWalk({
	legUp: [14, 10, 0, -8, -12, -4, 7, 16, 14],
	legLow: [-8, -16, -12, -16, -24, -34, -30, -16, -8],
	foot: [8, 2, 0, -4, -10, -6, 0, 6, 8],
	armUpX: [-4, -1, 2, 5, 8, 6, 2, -2, -4],
	armUpZ: [5, 5, 5, 5, 5, 5, 5, 5, 5],
	armLowX: [16, 18, 21, 24, 26, 23, 20, 17, 16],
	handX: [4, 4, 5, 6, 6, 5, 5, 4, 4],
	hipsY: [2.5, 1.8, 0, -1.8, -2.5, -1.8, 0, 1.8, 2.5],
	hipsZ: [0, 1.2, 1.6, 1.2, 0, -1.2, -1.6, -1.2, 0],
	hipX: [0, 0.04, 0.07, 0.04, 0, -0.04, -0.07, -0.04, 0],
	hipY: [-0.35, -0.1, 0.02, -0.1, -0.35, -0.1, 0.02, -0.1, -0.35],
	spineX: [-10, -9.6, -9.2, -9.6, -10, -9.6, -9.2, -9.6, -10],
	spineY: [-1.5, -1, 0, 1, 1.5, 1, 0, -1, -1.5],
	spineZ: [0, -0.6, -1.0, -0.6, 0, 0.6, 1.0, 0.6, 0],
	chestX: [-8, -7.6, -7.2, -7.6, -8, -7.6, -7.2, -7.6, -8],
	chestY: [-3, -2, 0, 2, 3, 2, 0, -2, -3],
	chestZ: [0, 0.6, 0.8, 0.6, 0, -0.6, -0.8, -0.6, 0],
	headX: [12, 11.6, 11.2, 11.6, 12, 11.6, 11.2, 11.6, 12],
	headY: [2, 1.2, 0, -1.2, -2, -1.2, 0, 1.2, 2],
	headZ: [0, -0.4, -0.6, -0.4, 0, 0.4, 0.6, 0.4, 0],
	neckX: [-4, -4, -4, -4, -4, -4, -4, -4, -4],
	bunX: [2, -1.5, 0, -1.5, 2, -1.5, 0, -1.5, 2],
	bunZ: [0, 1, 1.2, 1, 0, -1, -1.2, -1, 0],
	bagX: [2.5, -2, 0, -2, 2.5, -2, 0, -2, 2.5],
	bagZ: [0, 0.6, 1, 0.6, 0, -0.6, -1, -0.6, 0],
});

// 2) walk_child：轻快小跑、抬腿高、摆臂大、带弹跳（控制器里 1.45 倍速）
const walk_child = buildWalk({
	legUp: [30, 14, 0, -14, -27, -10, 16, 34, 30],
	legLow: [-6, -22, -12, -20, -50, -74, -60, -25, -6],
	foot: [14, 0, 0, -8, -26, -10, 2, 12, 14],
	armUpX: [-34, -22, -4, 15, 32, 20, 0, -22, -34],
	armUpZ: [7, 7, 7, 7, 7, 7, 7, 7, 7],
	armLowX: [10, 18, 28, 40, 50, 40, 26, 14, 10],
	handX: [4, 5, 6, 8, 10, 8, 6, 5, 4],
	hipsY: [6, 4.2, 0, -4.2, -6, -4.2, 0, 4.2, 6],
	hipsZ: [0, 2.2, 2.8, 2.2, 0, -2.2, -2.8, -2.2, 0],
	hipX: [0, 0.09, 0.14, 0.09, 0, -0.09, -0.14, -0.09, 0],
	hipY: [-0.12, 0.18, 0.36, 0.18, -0.12, 0.18, 0.36, 0.18, -0.12],
	spineX: [-4, -3.4, -2.6, -3.4, -4, -3.4, -2.6, -3.4, -4],
	spineY: [-3, -2, 0, 2, 3, 2, 0, -2, -3],
	spineZ: [0, -1.2, -2, -1.2, 0, 1.2, 2, 1.2, 0],
	chestX: [-2, -1.4, -0.6, -1.4, -2, -1.4, -0.6, -1.4, -2],
	chestY: [-6, -4, 0, 4, 6, 4, 0, -4, -6],
	chestZ: [0, 1.2, 1.8, 1.2, 0, -1.2, -1.8, -1.2, 0],
	headX: [0, 1.5, 2.5, 1.5, 0, 1.5, 2.5, 1.5, 0],
	headY: [3, 1.8, 0, -1.8, -3, -1.8, 0, 1.8, 3],
	headZ: [0, -0.6, -1, -0.6, 0, 0.6, 1, 0.6, 0],
	bunX: [6, -4, 0, -4, 6, -4, 0, -4, 6],
	bunZ: [0, 2, 3, 2, 0, -2, -3, -2, 0],
	bagX: [6, -5, 0, -5, 6, -5, 0, -5, 6],
	bagZ: [0, 1.5, 2.5, 1.5, 0, -1.5, -2.5, -1.5, 0],
});

// 3) walk_warrior：挺胸大步、右手稳握武器不摆、左臂有力摆动（控制器供武士/族长用）
const walk_warrior = buildWalk({
	legUp: [30, 14, 0, -15, -28, -10, 16, 35, 30],
	legLow: [-2, -12, -6, -12, -38, -62, -50, -18, -2],
	foot: [14, 0, 0, -6, -22, -8, 2, 12, 14],
	armUpX: [0, 1, 2, 1, 0, -1, -2, -1, 0],
	armUpZ: [5, 5.3, 5.6, 5.3, 5, 4.7, 4.4, 4.7, 5],
	armLowX: [16, 17, 18, 17, 16, 15, 14, 15, 16],
	handX: [4, 4.5, 5, 4.5, 4, 3.5, 3, 3.5, 4],
	leftArm: {
		upX: [26, 15, 2, -13, -26, -17, -2, 14, 26],
		upZ: [-5, -5.3, -5.6, -5.3, -5, -4.7, -4.4, -4.7, -5],
		lowX: [14, 18, 24, 32, 40, 34, 26, 18, 14],
		handX: [2, 3, 4, 6, 8, 6, 4, 3, 2],
	},
	hipsY: [4.5, 3.2, 0, -3.2, -4.5, -3.2, 0, 3.2, 4.5],
	hipX: [0, 0.07, 0.11, 0.07, 0, -0.07, -0.11, -0.07, 0],
	hipY: [-0.28, 0.08, 0.20, 0.08, -0.28, 0.08, 0.20, 0.08, -0.28],
	spineX: [1, 0.8, 0.6, 0.8, 1, 0.8, 0.6, 0.8, 1],
	spineY: [-2.5, -1.8, 0, 1.8, 2.5, 1.8, 0, -1.8, -2.5],
	spineZ: [0, -0.8, -1.2, -0.8, 0, 0.8, 1.2, 0.8, 0],
	chestX: [3, 2.8, 2.6, 2.8, 3, 2.8, 2.6, 2.8, 3],
	chestY: [-5.5, -4, 0, 4, 5.5, 4, 0, -4, -5.5],
	chestZ: [0, 0.8, 1.2, 0.8, 0, -0.8, -1.2, -0.8, 0],
	headX: [1, 0.8, 0.6, 0.8, 1, 0.8, 0.6, 0.8, 1],
	headY: [3, 2, 0, -2, -3, -2, 0, 2, 3],
	headZ: [0, -0.4, -0.6, -0.4, 0, 0.4, 0.6, 0.4, 0],
	bunX: [2, -1.5, 0, -1.5, 2, -1.5, 0, -1.5, 2],
	bunZ: [0, 0.6, 0.9, 0.6, 0, -0.6, -0.9, -0.6, 0],
	bagX: [3, -2.5, 0, -2.5, 3, -2.5, 0, -2.5, 3],
	bagZ: [0, 1, 1.4, 1, 0, -1, -1.4, -1, 0],
});

// ---------- 变体待机 ----------
// 4) idle_elder：6s 循环，背驼、双手交握腹前、呼吸 + 缓慢左右张望
const ieT = [0, 1.5, 3.0, 4.5, 6.0];
const idle_elder = {
	length: 6, loop: 'loop', bones: {
		hips: {
			rot: kf(ieT, [0, 0, 0, 0, 0], [0, 1.5, 0, -1.5, 0], [0, 1.2, 0, -1.2, 0]),
			pos: kf(ieT, [0, 0.04, 0, -0.04, 0], [0, -0.04, 0, -0.04, 0], [0, 0, 0, 0, 0]),
		},
		spine: { rot: kf(ieT, [-10, -11.2, -10, -11.2, -10], [0, -1.5, 0, 1.5, 0], [0, -1.0, 0, 1.0, 0]) },
		chest: { rot: kf(ieT, [-8, -9.2, -8, -9.2, -8], [0, -1, 0, 1, 0], [0, -0.6, 0, 0.6, 0]) },
		neck: { rot: kf(ieT, [-4, -4.2, -4, -4.2, -4], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]) },
		head: { rot: kf(ieT, [12, 11, 13, 11, 12], [0, -8, 0, 8, 0], [0, 2, 0, -2, 0]) },
		arm_upper_right: { rot: kf(ieT, [30, 30.6, 30, 30.6, 30], [60, 60.4, 60, 60.4, 60], [10, 10.6, 10, 10.6, 10]) },
		arm_lower_right: { rot: kf(ieT, [50, 50.5, 50, 50.5, 50], [0, 0, 0, 0, 0], [20, 20.6, 20, 20.6, 20]) },
		hand_right: { rot: kf(ieT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]) },
		arm_upper_left: { rot: kf(ieT, [30, 30.6, 30, 30.6, 30], [-60, -60.4, -60, -60.4, -60], [-10, -10.6, -10, -10.6, -10]) },
		arm_lower_left: { rot: kf(ieT, [50, 50.5, 50, 50.5, 50], [0, 0, 0, 0, 0], [-20, -20.6, -20, -20.6, -20]) },
		hand_left: { rot: kf(ieT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]) },
		hair_bun: { rot: kf(ieT, [0, 1.5, 0, -1, 0], [0, 0, 0, 0, 0], [0, 1, 0, -1, 0]) },
		bag_r: { rot: kf(ieT, [0, 1.5, 0, -1, 0], [0, 0, 0, 0, 0], [0, 0.8, 0, -0.8, 0]) },
	}
};

// 5) idle_woman：6s 循环，手扶腰前 → 抬右手整理鬓发 3 下 → 放下 → 轻摆
const iwT = [0, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.2, 4.8, 6.0];
const idle_woman = {
	length: 6, loop: 'loop', bones: {
		hips: {
			rot: kf(iwT, [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, -1, -1, -1, -1, 0, 0, 0], [0, 0, 0, -0.8, -0.8, -0.8, -0.8, 0, 0, 0]),
			pos: kf(iwT, [0, 0, 0, 0.04, 0.04, 0.04, 0.04, 0, 0, 0], [0, 0.02, 0.02, 0.03, 0.03, 0.03, 0.02, 0.02, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]),
		},
		spine: { rot: kf(iwT, [-1, -1, -1.4, -1.8, -1.8, -1.8, -1.6, -1.2, -1, -1], [0, 0, 0, -1, -1, -1, -1, 0, 0, 0], [0, 0, 0, -0.6, -0.6, -0.6, -0.6, -0.3, 0, 0]) },
		chest: { rot: kf(iwT, [0, 0, -0.4, -0.8, -0.8, -0.8, -0.6, -0.3, 0, 0], [0, 0, 0, -1, -1, -1, -1, 0, 0, 0], [0, 0, 0, -0.5, -0.5, -0.5, -0.5, -0.2, 0, 0]) },
		head: { rot: kf(iwT, [0, -1, -4, -6, -6, -6, -4, -1, 0, 0], [0, -1, -3, -5, -5, -5, -3, -1, 0, 0], [0, -1, -4, -6, -6, -6, -4, -1, 0, 0]) },
		arm_upper_right: { rot: kf(iwT, [20, 35, 65, 90, 90, 90, 65, 35, 20, 20], [60, 55, 48, 40, 40, 40, 48, 55, 60, 60], [20, 18, 10, 0, 0, 0, 10, 18, 20, 20]) },
		arm_lower_right: { rot: kf(iwT, [60, 70, 95, 120, 123, 120, 95, 70, 60, 60], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [20, 15, 8, 0, 0, 0, 8, 15, 20, 20]) },
		hand_right: { rot: kf(iwT, [20, 18, 5, -20, -15, -20, 5, 18, 20, 20], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 2, -4, -10, 5, -10, -4, 2, 0, 0]) },
		arm_upper_left: { rot: kf(iwT, [20, 20.5, 20, 20.4, 20, 20.4, 20, 20.5, 20, 20], [-60, -60, -60, -60, -60, -60, -60, -60, -60, -60], [-20, -20, -20, -20, -20, -20, -20, -20, -20, -20]) },
		arm_lower_left: { rot: kf(iwT, [60, 60.5, 60, 60.4, 60, 60.4, 60, 60.5, 60, 60], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [-20, -20, -20, -20, -20, -20, -20, -20, -20, -20]) },
		hand_left: { rot: kf(iwT, [20, 20, 20, 20, 20, 20, 20, 20, 20, 20], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		hair_bun: { rot: kf(iwT, [0, 0.5, 1, 2, -2, 2, -1, 0.5, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, -1, 1, -1, 0, 0, 0, 0]) },
		bag_r: { rot: kf(iwT, [0, 0.5, 1, 1.5, 1.5, 1.5, 1, 0.5, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0.5, 0.5, 0.5, 0.5, 0, 0, 0]) },
	}
};

// 6) idle_potter：5s 循环，低头在腹前搓手（右手 60-70°、左手反相 72-62°，0.25s 一个来回）
const ipT = Array.from({ length: 21 }, (_, i) => Number((i * 0.25).toFixed(2)));
const ipAlt = (a, b) => ipT.map((_, i) => (i % 2 === 0 ? a : b));
const ipWave = arr => ipT.map((_, i) => arr[i % arr.length]);
const idle_potter = {
	length: 5, loop: 'loop', bones: {
		hips: {
			rot: kf(ipT, ipAlt(0, 0.5), ipAlt(0.4, -0.4), ipAlt(0.3, -0.3)),
			pos: kf(ipT, ipAlt(0, 0.02), ipAlt(0, -0.03), ipAlt(0, 0)),
		},
		spine: { rot: kf(ipT, ipAlt(-4, -4.5), ipAlt(-0.5, 0.5), ipAlt(0, 0)) },
		chest: { rot: kf(ipT, ipAlt(-3, -3.4), ipAlt(0.4, -0.4), ipAlt(0, 0)) },
		head: { rot: kf(ipT, ipAlt(-12, -11), ipWave([0, 1, 0, -1]), ipAlt(0, 0.5)) },
		arm_upper_right: { rot: kf(ipT, ipAlt(20, 21), ipWave([40, 40.5]), ipAlt(0, 1)) },
		arm_lower_right: { rot: kf(ipT, ipAlt(60, 70), ipAlt(0, 0), ipAlt(0, 0)) },
		hand_right: { rot: kf(ipT, ipAlt(20, 28), ipAlt(0, 0), ipAlt(-20, -16)) },
		arm_upper_left: { rot: kf(ipT, ipAlt(20, 21), ipWave([-40, -40.5]), ipAlt(0, -1)) },
		arm_lower_left: { rot: kf(ipT, ipAlt(72, 62), ipAlt(0, 0), ipAlt(0, 0)) },
		hand_left: { rot: kf(ipT, ipAlt(28, 20), ipAlt(0, 0), ipAlt(16, 20)) },
		hair_bun: { rot: kf(ipT, ipAlt(0, 1.5), ipAlt(0, 0), ipAlt(0, 0.6)) },
		bag_r: { rot: kf(ipT, ipAlt(1, 2.5), ipAlt(0, 0), ipAlt(0, 0.5)) },
	}
};

// 7) idle_warrior：4s 循环，握武器挺胸站岗、左手叉腰、缓慢左右扫视
const iwaT = [0, 1.0, 2.0, 3.0, 4.0];
const idle_warrior = {
	length: 4, loop: 'loop', bones: {
		hips: {
			rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 1.5, 0, -1.5, 0], [0, 0, 0, 0, 0]),
			pos: kf(iwaT, [0, 0.03, 0, -0.03, 0], [0, 0.03, 0, 0.03, 0], [0, 0, 0, 0, 0]),
		},
		spine: { rot: kf(iwaT, [1, 1.4, 1, 1.4, 1], [0, -1.5, 0, 1.5, 0], [0, -0.5, 0, 0.5, 0]) },
		chest: { rot: kf(iwaT, [2, 2.6, 2, 2.6, 2], [0, -1, 0, 1, 0], [0, 0, 0, 0, 0]) },
		head: { rot: kf(iwaT, [0, 0.5, 0, 0.5, 0], [0, 16, 0, -16, 0], [0, -1, 0, 1, 0]) },
		arm_upper_right: { rot: kf(iwaT, [3, 3.6, 3, 3.6, 3], [0, 0, 0, 0, 0], [5, 5.6, 5, 5.6, 5]) },
		arm_lower_right: { rot: kf(iwaT, [16, 16.8, 16, 16.8, 16], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]) },
		hand_right: { rot: kf(iwaT, [5, 5, 5, 5, 5], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]) },
		arm_upper_left: { rot: kf(iwaT, [10, 10.5, 10, 10.5, 10], [-40, -40, -40, -40, -40], [-20, -20, -20, -20, -20]) },
		arm_lower_left: { rot: kf(iwaT, [40, 40.5, 40, 40.5, 40], [0, 0, 0, 0, 0], [60, 60, 60, 60, 60]) },
		hand_left: { rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [20, 20, 20, 20, 20]) },
		leg_upper_right: { rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [4, 4, 4, 4, 4]) },
		leg_upper_left: { rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [-4, -4, -4, -4, -4]) },
		foot_right: { rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [-4, -4, -4, -4, -4]) },
		foot_left: { rot: kf(iwaT, [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [4, 4, 4, 4, 4]) },
		hair_bun: { rot: kf(iwaT, [0, 1.0, 0, -1.0, 0], [0, 0, 0, 0, 0], [0, 0.4, 0, -0.4, 0]) },
		bag_r: { rot: kf(iwaT, [0, 1.2, 0, -1.2, 0], [0, 0, 0, 0, 0], [0, 0.5, 0, -0.5, 0]) },
	}
};

// 8) idle_child：4s 循环，原地轻轻颠 4 下（腿蹲-起，脚掌贴地）+ 左右张望 + 手臂微张
// 儿童几何腿长：大腿 8.432-5.168=3.264，小腿 5.168-1.496=3.672；下蹲补偿按儿童腿长计算（x/y/z 顺序 [t,x,y,z]）。
const icT = [0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0];
const icTheta = [0, 14, 0, 14, 0, 14, 0, 14, 0];
const icRad = d => d * Math.PI / 180;
const icDrop = icTheta.map(th => Number((-6.936 * (1 - Math.cos(icRad(th)))).toFixed(3)));
const icShift = icTheta.map(th => Number((-0.408 * Math.sin(icRad(th))).toFixed(3)));
const icWave = arr => icT.map((_, i) => arr[i % arr.length]);
const idle_child = {
	length: 4, loop: 'loop', bones: {
		hips: {
			rot: kf(icT, [0, 0, 0, 0, 0, 0, 0, 0, 0], icWave([0, 3, 0, -3]), icWave([0, -1, 0, 1])),
			pos: kf(icT, icWave([0, 0.04, 0, -0.04]), icDrop, icShift),
		},
		spine: { rot: kf(icT, [ -2, -3, -2, -3, -2, -3, -2, -3, -2], icWave([0, 2, 0, -2]), icWave([0, -0.8, 0, 0.8])) },
		chest: { rot: kf(icT, [0, -1, 0, -1, 0, -1, 0, -1, 0], icWave([0, 3, 0, -3]), icWave([0, 0.6, 0, -0.6])) },
		head: { rot: kf(icT, [0, 2, 0, 2, 0, 2, 0, 2, 0], icWave([0, 16, 0, -16]), icWave([0, -1.5, 0, 1.5])) },
		arm_upper_right: { rot: kf(icT, [6, 10, 6, 10, 6, 10, 6, 10, 6], [0, 0, 0, 0, 0, 0, 0, 0, 0], [10, 14, 10, 14, 10, 14, 10, 14, 10]) },
		arm_lower_right: { rot: kf(icT, [14, 24, 14, 24, 14, 24, 14, 24, 14], [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		hand_right: { rot: kf(icT, [3, 5, 3, 5, 3, 5, 3, 5, 3], [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		arm_upper_left: { rot: kf(icT, [6, 10, 6, 10, 6, 10, 6, 10, 6], [0, 0, 0, 0, 0, 0, 0, 0, 0], [-10, -14, -10, -14, -10, -14, -10, -14, -10]) },
		arm_lower_left: { rot: kf(icT, [14, 24, 14, 24, 14, 24, 14, 24, 14], [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		hand_left: { rot: kf(icT, [3, 5, 3, 5, 3, 5, 3, 5, 3], [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		leg_upper_right: { rot: kf(icT, icTheta, [0, 0, 0, 0, 0, 0, 0, 0, 0], [3, 3, 3, 3, 3, 3, 3, 3, 3]) },
		leg_lower_right: { rot: kf(icT, icTheta.map(v => -2 * v), [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		foot_right: { rot: kf(icT, icTheta, [0, 0, 0, 0, 0, 0, 0, 0, 0], [-3, -3, -3, -3, -3, -3, -3, -3, -3]) },
		leg_upper_left: { rot: kf(icT, icTheta, [0, 0, 0, 0, 0, 0, 0, 0, 0], [-3, -3, -3, -3, -3, -3, -3, -3, -3]) },
		leg_lower_left: { rot: kf(icT, icTheta.map(v => -2 * v), [0, 0, 0, 0, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0, 0]) },
		foot_left: { rot: kf(icT, icTheta, [0, 0, 0, 0, 0, 0, 0, 0, 0], [3, 3, 3, 3, 3, 3, 3, 3, 3]) },
		hair_bun: { rot: kf(icT, icWave([0, 4, 0, 4]), [0, 0, 0, 0, 0, 0, 0, 0, 0], icWave([0, 1.5, 0, -1.5])) },
		bag_r: { rot: kf(icT, icWave([0, 3, 0, 3]), [0, 0, 0, 0, 0, 0, 0, 0, 0], icWave([0, 1, 0, -1])) },
	}
};

const ANIMS = {
	walk_elder: walk_elder, walk_child: walk_child, walk_warrior: walk_warrior,
	idle_elder: idle_elder, idle_woman: idle_woman, idle_potter: idle_potter,
	idle_warrior: idle_warrior, idle_child: idle_child,
};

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
