// 夏朝村民动画 v2 —— 在 Blockbench（geckolib_model 格式）内通过 MCP execute_script 运行。
// 重做 7 条动画：idle / idle2 / walk / work / strike / sleep / duck。
// 坐标约定（Blockbench 模型空间，模型面朝 -Z）：+X = 模型右侧，+Y = 上，-Z = 正前方。
//   旋转 X 正：下垂手臂/腿向前摆（-Z）；对脊柱/头（向上骨骼）为向后仰/抬头，负值为前倾/低头。
//   旋转 Y 正：整体向左转体（左肩向后、右肩向前）；负值向右转体。
//   旋转 Z 正：对向上骨骼向左倾；对右臂（下垂）向外展，左臂向外用负值。
//   位移 Y 负 = 身体下沉；位移 Z 负 = 向前。
// 导出到 GeckoLib 时由格式插件自动换算坐标系，不要在这里手动镜像。

const F = n => Number((n / 24).toFixed(4)); // 24fps 帧 -> 秒

// ---------- 通用工具 ----------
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
function series(times, vals) {
	return times.map((t, i) => [t, vals[i]]);
}
// 深蹲式贴地：大腿前摆 theta、小腿相对 -2*theta、脚掌补 theta，脚掌保持水平贴地；
// 用 hips 的 y/z 位移抵消腿部缩短，保证脚底始终在地面。
function squatSet(thetaKeys) {
	const rad = d => d * Math.PI / 180;
	const out = {
		leg: thetaKeys.map(([t, th]) => [t, th, 0, 0]),
		knee: thetaKeys.map(([t, th]) => [t, -2 * th, 0, 0]),
		foot: thetaKeys.map(([t, th]) => [t, th, 0, 0]),
		pos: thetaKeys.map(([t, th]) => {
			const r = rad(th);
			return [t, -10.2 * (1 - Math.cos(r)), -0.6 * Math.sin(r)];
		}),
	};
	return {
		leg_upper_right: out.leg, leg_lower_right: out.knee, foot_right: out.foot,
		leg_upper_left: out.leg, leg_lower_left: out.knee, foot_left: out.foot,
		_hipsPos: out.pos,
	};
}

// ---------- 1) idle：2.5s 循环，站姿呼吸 + 左右张望 ----------
const idle = {
	length: 2.5, loop: 'loop', bones: {
		hips: {
			rot: [[0, 0, 0, 0.6], [0.625, 0, -1, -0.3], [1.25, 0, 0, 0], [1.875, 0, 1, 0.3], [2.5, 0, 0, 0.6]],
			pos: [[0, 0.03, -0.02, 0], [0.625, 0.08, 0.02, 0], [1.25, 0, 0, 0], [1.875, -0.08, 0.02, 0], [2.5, 0.03, -0.02, 0]],
		},
		spine: { rot: [[0, -0.8, 0, -0.3], [0.625, -1.8, 0, -0.6], [1.25, -0.2, 0, 0], [1.875, -1.6, 0, 0.6], [2.5, -0.8, 0, -0.3]] },
		chest: { rot: [[0, 0.6, 0, 0.2], [0.625, 2.0, 0, 0.4], [1.25, 0, 0, 0], [1.875, 1.8, 0, -0.4], [2.5, 0.6, 0, 0.2]] },
		head: { rot: [[0, 0, 0, 0], [0.625, -0.5, -9, 1.2], [1.25, 0.8, 0, -0.4], [1.875, -0.5, 9, 1.2], [2.5, 0, 0, 0]] },
		arm_upper_right: { rot: [[0, 1, 0, 3], [0.625, -1.5, 0, 3.4], [1.25, 1.5, 0, 3], [1.875, -1, 0, 3.4], [2.5, 1, 0, 3]] },
		arm_lower_right: { rot: [[0, 8, 0, 0], [0.625, 12, 0, 0], [1.25, 7, 0, 0], [1.875, 11, 0, 0], [2.5, 8, 0, 0]] },
		hand_right: { rot: [[0, 2, 0, 0], [0.625, 5, 0, 0], [1.25, 1, 0, 0], [1.875, 4, 0, 0], [2.5, 2, 0, 0]] },
		arm_upper_left: { rot: [[0, -0.5, 0, -3], [0.625, -2, 0, -3.4], [1.25, 1.2, 0, -3], [1.875, -1.5, 0, -3.4], [2.5, -0.5, 0, -3]] },
		arm_lower_left: { rot: [[0, 10, 0, 0], [0.625, 13, 0, 0], [1.25, 9, 0, 0], [1.875, 12, 0, 0], [2.5, 10, 0, 0]] },
		hand_left: { rot: [[0, 2, 0, 0], [0.625, 4, 0, 0], [1.25, 1, 0, 0], [1.875, 4, 0, 0], [2.5, 2, 0, 0]] },
		hair_bun: { rot: [[0, 0, 0, 0], [0.625, 4, 0, 1.2], [1.25, -1.5, 0, -0.5], [1.875, 3, 0, -1.2], [2.5, 0, 0, 0]] },
		bag_r: { rot: [[0, 0, 0, 0], [0.625, 3, 0, 1.5], [1.25, -2, 0, -0.8], [1.875, 2, 0, -1.5], [2.5, 0, 0, 0]] },
	}
};

// ---------- 2) idle2：6s 循环，站姿 -> 抬右手挠脸 4 下 -> 放下 ----------
const idle2 = {
	length: 6, loop: 'loop', bones: {
		hips: {
			rot: [[0, 0, 0, 0.5], [1.25, 0, -0.6, -0.3], [2.5, 0, -2, 0.8], [3.5, 0, -2, 0.8], [4.5, 0, 0.4, 0.6], [6, 0, 0, 0.5]],
			pos: [[0, 0.02, -0.01, 0], [1.25, -0.03, -0.03, 0], [2.5, 0.05, 0, 0], [3.5, 0.05, 0, 0], [4.5, 0.02, -0.02, 0], [6, 0.02, -0.01, 0]],
		},
		spine: { rot: [[0, -0.8, 0, 0], [1.25, -1.6, 0, 0.3], [2.0, -2.5, -3, -0.4], [2.5, -2.2, -4, -1.0], [3.5, -2.2, -4, -1.0], [4.5, -1.2, -1, -0.2], [6, -0.8, 0, 0]] },
		chest: { rot: [[0, 0.4, 0, 0], [1.25, 1, 0, 0.2], [2.0, 1.8, -3, 0], [2.5, 1.6, -4, -1.2], [3.5, 1.6, -4, -1.2], [4.5, 0.8, -1, 0], [6, 0.4, 0, 0]] },
		head: { rot: [[0, 0, 0, 0], [0.5, -0.5, 7, 0.8], [1.25, 0.5, 3, 0], [1.75, -1.5, 0, -1.5], [2.0, -4, -7, -4], [2.5, -5, -8, -5], [3.0, -4, -8, -5.5], [3.5, -5, -7, -5], [4.0, -2, -3, -2], [4.5, 0.5, 1, -0.5], [5.25, -0.5, -5, 0.5], [6, 0, 0, 0]] },
		// 抬右手挠右脸颊（FK 反解：手落在 (1.9, 23.9, -3.0) 贴脸高度），2.25s 到位后小幅来回 4 下
		arm_upper_right: { rot: [[0, 1, 0, 3], [0.5, 1, 0, 3], [1.0, 0, 2, 3.2], [1.25, 4, 8, 3], [1.5, 20, 16, 2], [1.75, 48, 28, 0], [2.0, 68, 36, 6], [2.25, 75, 40, 10], [2.5, 74, 40, 9.5], [2.75, 76, 40, 10.5], [3.0, 74, 40, 9.5], [3.25, 76, 40, 10.5], [3.5, 75, 40, 10], [3.75, 60, 32, 6], [4.0, 38, 20, 2], [4.25, 16, 8, 3], [4.5, 4, 0, 3], [5.0, 1, 0, 3], [6, 1, 0, 3]] },
		arm_lower_right: { rot: [[0, 8, 0, 0], [1.0, 8, 0, 0], [1.25, 16, 0, 2], [1.5, 45, 0, 14], [1.75, 85, 0, 36], [2.0, 100, 0, 46], [2.25, 105, 0, 50], [2.5, 101, 0, 47], [2.75, 106, 0, 51], [3.0, 101, 0, 47], [3.25, 106, 0, 51], [3.5, 103, 0, 49], [3.75, 80, 0, 32], [4.0, 48, 0, 16], [4.25, 18, 0, 4], [4.5, 10, 0, 0], [5.0, 8, 0, 0], [6, 8, 0, 0]] },
		hand_right: { rot: [[0, 0, 0, 0], [1.5, 6, 0, -4], [1.75, 2, 0, -8], [2.0, 0, 0, -12], [2.25, 0, 0, -15], [2.5, -6, 0, -12], [2.75, 4, 0, -18], [3.0, -6, 0, -12], [3.25, 4, 0, -18], [3.5, -2, 0, -15], [3.75, 4, 0, -8], [4.0, 2, 0, -2], [4.5, 0, 0, 0], [6, 0, 0, 0]] },
		arm_upper_left: { rot: [[0, -0.5, 0, -3], [1.5, -2, 0, -3.4], [3.0, 0.5, 0, -3.2], [4.5, -1.5, 0, -3.2], [6, -0.5, 0, -3]] },
		arm_lower_left: { rot: [[0, 10, 0, 0], [1.5, 12.5, 0, 0], [3.0, 11, 0, 0], [4.5, 13, 0, 0], [6, 10, 0, 0]] },
		hand_left: { rot: [[0, 2, 0, 0], [1.5, 5, 0, 0], [3.0, 1, 0, 0], [4.5, 4, 0, 0], [6, 2, 0, 0]] },
		hair_bun: { rot: [[0, 0, 0, 0], [1.25, 3, 0, 0.8], [2.0, -5, 0, -3], [2.5, -2, 0, -1.5], [3.5, -3, 0, -2], [4.3, 3, 0, 0.5], [5.2, -1, 0, 0], [6, 0, 0, 0]] },
		bag_r: { rot: [[0, 0, 0, 0], [1.5, 2, 0, 1], [3.0, 1, 0, -1.5], [4.5, 2, 0, 0.8], [6, 0, 0, 0]] },
	}
};

// ---------- 3) walk：1s 循环，24 帧步态 ----------
const walkT = [0, F(3), F(6), F(9), F(12), F(15), F(18), F(21), F(24)];
const wLegUp = [[25], [12], [0], [-12], [-22], [-8], [14], [30], [25]].map((v, i) => [walkT[i], v[0], 0, 0]);
const wLegLow = [[-4], [-14], [-8], [-14], [-36], [-58], [-48], [-20], [-4]].map((v, i) => [walkT[i], v[0], 0, 0]);
const wFoot = [[12], [0], [0], [-6], [-20], [-8], [2], [10], [12]].map((v, i) => [walkT[i], v[0], 0, 0]);
const wArmUpR = [[-20], [-13], [-2], [10], [20], [12], [0], [-12], [-20]].map((v, i) => [walkT[i], v[0], 0, 3]);
const wArmLowR = [[6], [10], [16], [25], [30], [24], [16], [9], [6]].map((v, i) => [walkT[i], v[0], 0, 0]);
const wHandR = [[2], [2], [4], [5], [6], [5], [4], [2], [2]].map((v, i) => [walkT[i], v[0], 0, 0]);
const walk = {
	length: 1, loop: 'loop', bones: {
		hips: {
			rot: [[0, 0, 4, 0], [F(3), 0, 2.8, 0], [F(6), 0, 0, 0], [F(9), 0, -2.8, 0], [F(12), 0, -4, 0], [F(15), 0, -2.8, 0], [F(18), 0, 0, 0], [F(21), 0, 2.8, 0], [1, 0, 4, 0]],
			pos: [[0, 0, -0.30, 0], [F(3), 0.06, 0.06, 0], [F(6), 0.10, 0.18, 0], [F(9), 0.06, 0.06, 0], [F(12), 0, -0.30, 0], [F(15), -0.06, 0.06, 0], [F(18), -0.10, 0.18, 0], [F(21), -0.06, 0.06, 0], [1, 0, -0.30, 0]],
		},
		spine: { rot: [[0, -3, -2, 0], [F(3), -2.7, -1.4, -0.8], [F(6), -2.5, 0, -1.4], [F(9), -2.7, 1.4, -0.8], [F(12), -3, 2, 0], [F(15), -2.7, 1.4, 0.8], [F(18), -2.5, 0, 1.4], [F(21), -2.7, -1.4, 0.8], [1, -3, -2, 0]] },
		chest: { rot: [[0, -1.5, -4.5, 0], [F(3), -1.2, -3, 0.8], [F(6), -1, 0, 0.8], [F(9), -1.2, 3, 0.8], [F(12), -1.5, 4.5, 0], [F(15), -1.2, 3, -0.8], [F(18), -1, 0, -0.8], [F(21), -1.2, -3, -0.8], [1, -1.5, -4.5, 0]] },
		head: { rot: [[0, 2, 2.5, 0], [F(3), 1.8, 1.3, -0.3], [F(6), 1.5, 0, -0.7], [F(9), 1.8, -1.3, -0.3], [F(12), 2, -2.5, 0], [F(15), 1.8, -1.3, 0.3], [F(18), 1.5, 0, 0.7], [F(21), 1.8, 1.3, 0.3], [1, 2, 2.5, 0]] },
		leg_upper_right: { rot: wLegUp },
		leg_lower_right: { rot: wLegLow },
		foot_right: { rot: wFoot },
		leg_upper_left: { rot: shiftC(wLegUp, 0.5, 1) },
		leg_lower_left: { rot: shiftC(wLegLow, 0.5, 1) },
		foot_left: { rot: shiftC(wFoot, 0.5, 1) },
		arm_upper_right: { rot: wArmUpR },
		arm_lower_right: { rot: wArmLowR },
		hand_right: { rot: wHandR },
		arm_upper_left: { rot: mirror(shiftC(wArmUpR, 0.5, 1)) },
		arm_lower_left: { rot: shiftC(wArmLowR, 0.5, 1) },
		hand_left: { rot: shiftC(wHandR, 0.5, 1) },
		hair_bun: { rot: [[0, 3, 0, -2], [F(6), -2, 0, 0], [F(12), 3, 0, 2], [F(18), -2, 0, 0], [1, 3, 0, -2]] },
		bag_r: { rot: [[0, 4, 0, 0], [F(3), -3, 0, 0.8], [F(6), 1, 0, 1.4], [F(9), -3, 0, 0.8], [F(12), 4, 0, 0], [F(15), -3, 0, -0.8], [F(18), 1, 0, -1.4], [F(21), -3, 0, -0.8], [1, 4, 0, 0]] },
	}
};

// ---------- 4) work：1.5s 循环，左右手交替捶打（右 0.4167s 落、左 1.1667s 落） ----------
// 手臂姿态经 FK 反解：手落在身前工作台中心 (x≈±2, y 抬到 21 / 落到 14.5, z≈-5.5)；
// 抬起 R：上臂 [15,40,-40] 小臂 [100,0,30]；落下 H：上臂 [0,30,-10] 小臂 [85,0,30]；基准 B：上臂 [10,34,-25] 小臂 [92,0,28]。
const workT = [0, F(3), F(6), F(8), F(10), F(12), F(14), F(16), F(18), F(21), F(24), F(26), F(28), F(30), F(32), F(34), F(36)];
const workTheta = [8.5, 7, 5, 9.5, 14, 12, 10, 9, 8.5, 7, 5, 9.5, 14, 12, 10, 9, 8.5].map((v, i) => [workT[i], v]);
const wsquat = squatSet(workTheta);
const wUp = [[10, 34, -25], [10.9, 34.9, -29.05], [12, 36, -34], [11.3, 35.3, -30.85], [0, 30, -10], [1.5, 30.6, -12.3], [4, 31.6, -16], [7.5, 33, -21.2], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25], [10, 34, -25]];
const wLow = [[92, 0, 28], [93.35, 0, 28.9], [95, 0, 30], [93.95, 0, 29.3], [85, 0, 30], [86, 0, 29.7], [87.8, 0, 29.2], [90.2, 0, 28.5], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28], [92, 0, 28]];
const wHand = [8, 1.7, -6, -1.1, 18, 16.5, 14, 10.5, 8, 8, 8, 8, 8, 8, 8, 8, 8];
const wkUpR = workT.map((t, i) => [t, wUp[i][0], wUp[i][1], wUp[i][2]]);
const wkLowR = workT.map((t, i) => [t, wLow[i][0], wLow[i][1], wLow[i][2]]);
const wkHandR = workT.map((t, i) => [t, wHand[i], 0, 0]);
const work = {
	length: 1.5, loop: 'loop', bones: {
		hips: {
			rot: [0, 1, 2, 0.5, -2, -2, -1.5, -0.5, 0, -1, -2, -0.5, 2, 2, 1.5, 0.5, 0].map((y, i) => [workT[i], 0, y, 0]),
			pos: wsquat._hipsPos,
		},
		spine: { rot: [[-5, 0, 0], [-6.5, -2, -0.5], [-8, -4, -1], [-10.5, -1, 0.5], [-14, 5, -2], [-13, 4, -1.5], [-10, 3, -1], [-7, 1, -0.5], [-5, 0, 0], [-6.5, 2, 0.5], [-8, 4, 1], [-10.5, 1, -0.5], [-14, -5, 2], [-13, -4, 1.5], [-10, -3, 1], [-7, -1, 0.5], [-5, 0, 0]].map((v, i) => [workT[i], ...v]) },
		chest: { rot: [[-2.5, 0, 0], [-2.8, -1.5, 0], [-3, -3, 0], [-4.2, -0.5, 0], [-6, 4, 0], [-5.5, 3, 0], [-4.5, 2, 0], [-3.2, 1, 0], [-2.5, 0, 0], [-2.8, 1.5, 0], [-3, 3, 0], [-4.2, 0.5, 0], [-6, -4, 0], [-5.5, -3, 0], [-4.5, -2, 0], [-3.2, -1, 0], [-2.5, 0, 0]].map((v, i) => [workT[i], ...v]) },
		head: { rot: [[-4, 0, 0], [-4.2, 1, 0.5], [-5, 2, 0.8], [-8, 1, 0.3], [-11, -3, -0.8], [-10, -3, -0.5], [-9, -2, 0], [-6, -1, 0], [-4, 0, 0], [-4.2, -1, -0.5], [-5, -2, -0.8], [-8, -1, -0.3], [-11, 3, 0.8], [-10, 3, 0.5], [-9, 2, 0], [-6, 1, 0], [-4, 0, 0]].map((v, i) => [workT[i], ...v]) },
		arm_upper_right: { rot: wkUpR },
		arm_lower_right: { rot: wkLowR },
		hand_right: { rot: wkHandR },
		arm_upper_left: { rot: mirror(shiftC(wkUpR, 0.75, 1.5)) },
		arm_lower_left: { rot: shiftC(wkLowR, 0.75, 1.5) },
		hand_left: { rot: shiftC(wkHandR, 0.75, 1.5) },
		leg_upper_right: { rot: wsquat.leg_upper_right },
		leg_lower_right: { rot: wsquat.leg_lower_right },
		foot_right: { rot: wsquat.foot_right },
		leg_upper_left: { rot: wsquat.leg_upper_left },
		leg_lower_left: { rot: wsquat.leg_lower_left },
		foot_left: { rot: wsquat.foot_left },
		hair_bun: { rot: [[0, 0, 0], [-2, 0, 0], [-4, 0, 0.5], [1, 0, 0], [6, 0, -0.8], [3, 0, -0.3], [1, 0, 0], [0, 0, 0], [0, 0, 0], [-2, 0, 0], [-4, 0, -0.5], [1, 0, 0], [6, 0, 0.8], [3, 0, 0.3], [1, 0, 0], [0, 0, 0], [0, 0, 0]].map((v, i) => [workT[i], ...v]) },
		bag_r: { rot: [[0, 0, 0], [0, 0, 0], [-2, 0, 0.5], [-4, 0, 0], [5, 0, -0.5], [2, 0, 0], [0, 0, 0], [0, 0, 0], [0, 0, 0], [0, 0, 0], [-2, 0, -0.5], [-4, 0, 0], [5, 0, 0.5], [2, 0, 0], [0, 0, 0], [0, 0, 0], [0, 0, 0]].map((v, i) => [workT[i], ...v]) },
	}
};

// ---------- 5) strike：0.75s 一次，右手持械向前突刺（蓄力 -> 送肩前刺 -> 收势） ----------
// 手臂/躯干姿态经 FK 反解：蓄力(6帧)右手举到右肩后上方 (4.5,25.7,0.7)；
// 突刺(12帧)躯干前倾 17° 并左转送肩，右手伸到 (3.4,17.9,-11.3)。
const strikeT = [0, F(3), F(6), F(8), F(10), F(12), F(14), F(16), F(18)];
const sTheta = [0, 2, 6, 8, 12, 15, 13, 8, 0];
const sSpineX = [-1, 1, 2, -6, -10, -12, -10, -6, -1];
const sSpineY = [0, -8, -18, -6, 10, 14, 11, 5, 0];
const sSpineZ = [0, 0, 0, 0, -1, -2, -1.5, -0.5, 0];
const sChestX = [0.5, 1, 2, -2, -4, -5, -4, -2.5, 0.5];
const sChestY = [0, -5, -12, -4, 7, 10, 7, 3, 0];
const sHipsY = [0, -2, -4, 0, 3, 6, 4, 2, 0];
// 右臂（上臂 [X,Y,Z] / 小臂 [X,0,Z]）
const sUpR = [[2, 0, 3], [45, 15, 5], [90, 30, 10], [60, 40, -10], [55, -5, 0], [45, -10, 0], [46, -6, 0], [40, 5, 5], [2, 0, 3]];
const sLowR = [[8, 0, 0], [70, 0, 0], [110, 0, -10], [110, 0, 20], [75, 0, 0], [80, 0, 0], [82, 0, 0], [100, 0, 5], [8, 0, 0]];
// 左臂（上臂 [X,Y,Z] / 小臂 [X,0,Z]）：蓄力时前抬手护住身体，突刺时同时前送
const sUpL = [[-0.5, 0, -3], [20, -15, 0], [40, -30, 0], [54, -38, 0], [68, -45, 0], [75, -50, 0], [70, -45, 0], [45, -25, 0], [-0.5, 0, -3]];
const sLowL = [[10, 0, 0], [55, 0, 0], [110, 0, 0], [76, 0, 0], [45, 0, 0], [25, 0, 0], [40, 0, 0], [70, 0, 0], [10, 0, 0]];
// 武器（长杖/矛）的倾角 phi：0=竖直向上，负值=上端向前倒（-90 为水平指向前方）；
// 手腕 X 由 phi 反推，使武器朝向不受脊柱/大臂/小臂旋转干扰。
const sPhi = [11.5, 10, 30, -25, -75, -88, -80, -25, 11.5];
const sHandRX = sPhi.map((phi, i) => phi - (sSpineX[i] + sChestX[i] + sUpR[i][0] + sLowR[i][0]));
const sHandLX = [2, 0, 5, 3, 5, 10, 8, 4, 2];
const sHeadX = [0, 1, 4, -2, 2, 4, 2, 0, 0];
const sHeadY = [0, 6, 14, 6, -6, -14, -12, -5, 0];
const sHeadZ = [0, 1, 2, 0, -1.5, -2, -1.5, -1, 0];
const ssquat = squatSet(strikeT.map((t, i) => [t, sTheta[i]]));
const strike = {
	length: 0.75, loop: 'once', bones: {
		hips: {
			rot: strikeT.map((t, i) => [t, 0, sHipsY[i], 0]),
			pos: ssquat._hipsPos,
		},
		spine: { rot: strikeT.map((t, i) => [t, sSpineX[i], sSpineY[i], sSpineZ[i]]) },
		chest: { rot: strikeT.map((t, i) => [t, sChestX[i], sChestY[i], 0]) },
		head: { rot: strikeT.map((t, i) => [t, sHeadX[i], sHeadY[i], sHeadZ[i]]) },
		arm_upper_right: { rot: strikeT.map((t, i) => [t, ...sUpR[i]]) },
		arm_lower_right: { rot: strikeT.map((t, i) => [t, ...sLowR[i]]) },
		hand_right: { rot: strikeT.map((t, i) => [t, sHandRX[i], 0, 0]) },
		arm_upper_left: { rot: strikeT.map((t, i) => [t, ...sUpL[i]]) },
		arm_lower_left: { rot: strikeT.map((t, i) => [t, ...sLowL[i]]) },
		hand_left: { rot: strikeT.map((t, i) => [t, sHandLX[i], 0, 0]) },
		leg_upper_right: { rot: ssquat.leg_upper_right },
		leg_lower_right: { rot: ssquat.leg_lower_right },
		foot_right: { rot: ssquat.foot_right },
		leg_upper_left: { rot: ssquat.leg_upper_left },
		leg_lower_left: { rot: ssquat.leg_lower_left },
		foot_left: { rot: ssquat.foot_left },
		hair_bun: { rot: strikeT.map((t, i) => [t, [0, 5, 8, 2, -6, -10, -4, 4, 0][i], 0, [0, -2, -3, -1, 2, 3, 1, -1, 0][i]]) },
		bag_r: { rot: strikeT.map((t, i) => [t, [0, 2, -3, -6, 5, 8, 2, -4, 0][i], 0, [0, 0, 1, 0, 0, -1, 0, 0, 0][i]]) },
	}
};

// ---------- 6) sleep：6s 循环，仰卧呼吸 ----------
const sleep = {
	length: 6, loop: 'loop', bones: {
		hips: {
			rot: [[0, 90, 0, 0], [6, 90, 0, 0]],
			pos: [[0, 0, -10.3, 0], [1.5, 0, -10.16, 0], [3, 0, -10.3, 0], [4.5, 0, -10.16, 0], [6, 0, -10.3, 0]],
		},
		spine: { rot: [[0, -4, 0, 0], [1.5, -5.5, 0, 0.5], [3, -4, 0, 0], [4.5, -5.5, 0, -0.5], [6, -4, 0, 0]] },
		chest: { rot: [[0, -2, 0, 0], [1.5, -3.5, 0, 0], [3, -2, 0, 0], [4.5, -3.5, 0, 0], [6, -2, 0, 0]] },
		head: { rot: [[0, -6, 5, 4], [1.5, -5, 6, 4.5], [3, -6, 1, 4], [4.5, -5, -5, 3.5], [6, -6, 5, 4]] },
		arm_upper_right: { rot: [[0, 6, 0, 10], [1.5, 7, 0, 10.5], [3, 6, 0, 10], [4.5, 7, 0, 10.5], [6, 6, 0, 10]] },
		arm_lower_right: { rot: [[0, 10, 0, 0], [1.5, 11.5, 0, 0], [3, 10, 0, 0], [4.5, 11.5, 0, 0], [6, 10, 0, 0]] },
		hand_right: { rot: [[0, 3, 0, 0], [3, 5, 0, 0], [6, 3, 0, 0]] },
		arm_upper_left: { rot: [[0, 9, 0, -9], [1.5, 10, 0, -9.5], [3, 9, 0, -9], [4.5, 10, 0, -9.5], [6, 9, 0, -9]] },
		arm_lower_left: { rot: [[0, 16, 0, 0], [1.5, 17.5, 0, 0], [3, 16, 0, 0], [4.5, 17.5, 0, 0], [6, 16, 0, 0]] },
		hand_left: { rot: [[0, 4, 0, 0], [3, 6, 0, 0], [6, 4, 0, 0]] },
		leg_upper_right: { rot: [[0, 2, 0, 5], [6, 2, 0, 5]] },
		leg_lower_right: { rot: [[0, 4, 0, 0], [6, 4, 0, 0]] },
		foot_right: { rot: [[0, -6, 0, 0], [6, -6, 0, 0]] },
		leg_upper_left: { rot: [[0, 4, 0, -6], [6, 4, 0, -6]] },
		leg_lower_left: { rot: [[0, 12, 0, 0], [6, 12, 0, 0]] },
		foot_left: { rot: [[0, -10, 0, 0], [6, -10, 0, 0]] },
		hair_bun: { rot: [[0, 0, 0, 0], [3, -2, 0, 1], [6, 0, 0, 0]] },
		bag_r: { rot: [[0, 2, 0, 0], [3, 0, 0, 1], [6, 2, 0, 0]] },
	}
};

// ---------- 7) duck：1.6s 循环，深蹲潜行（脚掌贴地，有呼吸和左右张望） ----------
const duckT = [0, 0.4, 0.8, 1.2, 1.6];
const dA = [85, 84, 86, 84.5, 85];    // 大腿前摆角（度）
const dB = [-45, -44, -46, -44.5, -45]; // 小腿绝对角（度）
const rad = d => d * Math.PI / 180;
const duckLegUp = duckT.map((t, i) => [t, dA[i], 0, 0]);
const duckLegLow = duckT.map((t, i) => [t, dB[i] - dA[i], 0, 0]);
const duckFoot = duckT.map((t, i) => [t, -dB[i], 0, 0]);
const duckHipsPos = duckT.map((t, i) => {
	const a = rad(dA[i]), b = rad(dB[i]);
	// 位置分量顺序是 [t, x, y, z]：x 横向、y 上下、z 前后。下蹲量必须放到 y，不能放到 x。
	return [t, 0, -(10.2 - (4.8 * Math.cos(a) + 5.4 * Math.cos(b))), 4.8 * Math.sin(a) + 5.4 * Math.sin(b)];
});
const duck = {
	length: 1.6, loop: 'loop', bones: {
		hips: { pos: duckHipsPos },
		spine: { rot: duckT.map((t, i) => [t, [-18, -17, -19, -17.5, -18][i], 0, [0, 0.6, 0, -0.6, 0][i]]) },
		chest: { rot: duckT.map((t, i) => [t, [-10, -11, -9, -10, -10][i], 0, [0, -0.5, 0, 0.5, 0][i]]) },
		head: { rot: duckT.map((t, i) => [t, [14, 12, 15, 13, 14][i], [-10, -2, 9, 1, -10][i], [0, 2, 1, -2, 0][i]]) },
		arm_upper_right: { rot: duckT.map((t, i) => [t, [24, 23, 25, 23.5, 24][i], 0, [8, 8.5, 8, 8.5, 8][i]]) },
		arm_lower_right: { rot: duckT.map((t, i) => [t, [36, 38, 35, 37, 36][i], 0, 0]) },
		hand_right: { rot: duckT.map((t, i) => [t, [6, 8, 5, 7, 6][i], 0, 0]) },
		arm_upper_left: { rot: duckT.map((t, i) => [t, [24, 23, 25, 23.5, 24][i], 0, -[8, 8.5, 8, 8.5, 8][i]]) },
		arm_lower_left: { rot: duckT.map((t, i) => [t, [36, 38, 35, 37, 36][i], 0, 0]) },
		hand_left: { rot: duckT.map((t, i) => [t, [6, 8, 5, 7, 6][i], 0, 0]) },
		leg_upper_right: { rot: duckLegUp },
		leg_lower_right: { rot: duckLegLow },
		foot_right: { rot: duckFoot },
		leg_upper_left: { rot: duckLegUp },
		leg_lower_left: { rot: duckLegLow },
		foot_left: { rot: duckFoot },
		hair_bun: { rot: duckT.map((t, i) => [t, [0, 2, 0, -2, 0][i], 0, [0, 1, 0, -1, 0][i]]) },
		bag_r: { rot: duckT.map((t, i) => [t, [4, 5.5, 3.5, 5, 4][i], 0, [0, 1, 0, -1, 0][i]]) },
	}
};

const ANIMS = { idle, idle2, walk, work, strike, sleep, duck };

// ---------- 应用到 Blockbench 工程 ----------
const byName = {};
for (const a of Animation.all) byName[a.name.split('.').pop()] = a;
const report = {};
const CH = { rot: 'rotation', pos: 'position', scale: 'scale' };
for (const key in ANIMS) {
	const def = ANIMS[key];
	const a = byName[key];
	if (!a) throw new Error('缺少动画: ' + key);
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
