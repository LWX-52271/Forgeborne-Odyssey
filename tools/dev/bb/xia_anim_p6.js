// 夏朝村民 P6 动画：儿童游戏专属
//   play_squat  蹲地画画/玩土（深蹲，右手在地上画圈，左手撑膝），2.5s 循环
//   play_dance  拍手跳舞（拍手↔张开，膝盖弹跳+扭胯），2.0s 循环
// 在 Blockbench（geckolib_model 格式）内通过 execute_script 运行；坐标约定同 xia_anim_v2.js：
//   模型面朝 -Z，+X = 模型右侧；旋转 X 正 = 下垂肢体前摆 / 脊柱后仰；Y 正 = 向左转体；Z 正 = 右臂外展。
// 蹲姿（儿童几何缩放 0.68）：大腿前摆 a、小腿绝对角 b，腿长 0.68*4.8=3.264 / 0.68*5.4=3.672，
//   脚掌贴地时 hips.y = -(6.936 - (3.264 cos a + 3.672 cos b))，hips.z = 3.264 sin a + 3.672 sin b；
//   腿部旋转：upper = a, lower = b - a, foot = -b。
const F = n => Number((n / 24).toFixed(4));
const D2R = Math.PI / 180;

const mirror = keys => keys.map(([t, x, y, z]) => [t, x, -y, -z]);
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
const r2 = v => Number(v.toFixed(2));

// ---------- 1) play_squat：2.5s 循环，10 个 0.25s 段；腿随呼吸微动，右手在地上画椭圆，左手撑膝 ----------
const sqT = [];
for (let k = 0; k <= 10; k++) sqT.push(F(k * 6));
const sqA = [], sqB = [], sqPosY = [], sqPosZ = [];
const sqSpX = [], sqSpY = [], sqSpZ = [], sqChX = [], sqChY = [], sqChZ = [];
const sqHdX = [], sqHdY = [], sqHdZ = [];
const sqURX = [], sqURY = [], sqURZ = [], sqLRX = [], sqLRZ = [], sqHRX = [], sqHRZ = [];
const sqBunX = [], sqBunY = [], sqBunZ = [], sqBagX = [], sqBagY = [], sqBagZ = [];
for (let k = 0; k <= 10; k++) {
	const breath = 2 * Math.PI * k / 5; // 1.25s 一次呼吸
	const draw = 2 * Math.PI * k / 5;   // 1.25s 画一圈
	const a = 100 + 2.2 * Math.sin(breath);
	// 小腿绝对角 b 收到 -50°：膝盖不再翘高，屁股降到贴地（hips 底 5.168+hy≈0），脚掌同时保持平贴地面
	const b = -50 - 2.2 * Math.sin(breath);
	const legY = 3.264 * Math.cos(a * D2R) + 3.672 * Math.cos(b * D2R);
	const hy = -(6.936 - legY);
	const hz = 3.264 * Math.sin(a * D2R) + 3.672 * Math.sin(b * D2R);
	sqA.push(a); sqB.push(b); sqPosY.push(r2(hy)); sqPosZ.push(r2(hz));
	sqSpX.push(r2(-30 - 1.2 * Math.sin(breath)));
	sqSpY.push(r2(3 * Math.sin(draw)));
	sqSpZ.push(r2(1.2 * Math.cos(draw)));
	sqChX.push(r2(-18 + 1.0 * Math.sin(breath)));
	sqChY.push(r2(4 * Math.sin(draw + 0.5)));
	sqChZ.push(r2(0.8 * Math.cos(draw)));
	sqHdX.push(r2(27 + 1.5 * Math.sin(breath)));
	sqHdY.push(r2(-6 + 3 * Math.sin(draw)));
	sqHdZ.push(r2(1.5 * Math.sin(draw + 0.6)));
	sqURX.push(r2(62 + 7 * Math.cos(draw)));
	sqURY.push(r2(18 + 16 * Math.sin(draw)));
	sqURZ.push(r2(7 * Math.sin(draw - 0.9)));
	sqLRX.push(r2(2 + 2 * Math.cos(draw)));
	sqLRZ.push(r2(12 * Math.sin(draw + 0.1)));
	sqHRX.push(0);
	sqHRZ.push(r2(5 * Math.sin(draw - 0.5)));
	sqBunX.push(r2(1.5 * Math.sin(draw - 0.4)));
	sqBunY.push(r2(2 * Math.sin(draw - 0.6)));
	sqBunZ.push(r2(1.2 * Math.sin(draw - 0.8)));
	sqBagX.push(r2(2 + 1.2 * Math.sin(draw - 0.5)));
	sqBagY.push(r2(1.5 * Math.sin(draw - 0.7)));
	sqBagZ.push(r2(1.0 * Math.sin(draw - 0.9)));
}
const sqLegUpR = [], sqLegLowR = [], sqFootR = [];
for (let k = 0; k <= 10; k++) { sqLegUpR.push(r2(sqA[k])); sqLegLowR.push(r2(sqB[k] - sqA[k])); sqFootR.push(r2(-sqB[k])); }
const playSquat = {
	length: 2.5, loop: 'loop', bones: {
		hips: {
			rot: kf(sqT, sqT.map(() => 0), sqT.map(() => 0), sqT.map(() => 0)),
			pos: kf(sqT, sqT.map(() => 0), sqPosY, sqPosZ),
		},
		spine: { rot: kf(sqT, sqSpX, sqSpY, sqSpZ) },
		chest: { rot: kf(sqT, sqChX, sqChY, sqChZ) },
		head: { rot: kf(sqT, sqHdX, sqHdY, sqHdZ) },
		// 膝盖略微外分的蹲姿（儿童蹲着玩土更自然）：大腿 Z ±10 外展，脚掌 Z 回正
		leg_upper_right: { rot: kf(sqT, sqLegUpR, sqT.map(() => 0), sqT.map(() => 10)) },
		leg_lower_right: { rot: kf(sqT, sqLegLowR, sqT.map(() => 0), sqT.map(() => 0)) },
		foot_right: { rot: kf(sqT, sqFootR, sqT.map(() => 0), sqT.map(() => -10)) },
		leg_upper_left: { rot: kf(sqT, sqLegUpR, sqT.map(() => 0), sqT.map(() => -10)) },
		leg_lower_left: { rot: kf(sqT, sqLegLowR, sqT.map(() => 0), sqT.map(() => 0)) },
		foot_left: { rot: kf(sqT, sqFootR, sqT.map(() => 0), sqT.map(() => 10)) },
		arm_upper_right: { rot: kf(sqT, sqURX, sqURY, sqURZ) },
		arm_lower_right: { rot: kf(sqT, sqLRX, sqT.map(() => 0), sqLRZ) },
		hand_right: { rot: kf(sqT, sqHRX, sqT.map(() => 0), sqHRZ) },
		// 左手搭在左膝上（FK：手落在 (-2.5, 7.1, -2.7)，膝在 (-2.15, 6.9, -2.7) 附近）
		arm_upper_left: { rot: kf(sqT, sqT.map((_, i) => r2(-10 + 1.5 * Math.sin(2 * Math.PI * i / 5))), sqT.map(() => -30), sqT.map(() => 20)) },
		arm_lower_left: { rot: kf(sqT, sqT.map(() => 100), sqT.map(() => 0), sqT.map(() => 20)) },
		hand_left: { rot: kf(sqT, sqT.map(() => 0), sqT.map(() => 0), sqT.map(() => 0)) },
		hair_bun: { rot: kf(sqT, sqBunX, sqBunY, sqBunZ) },
		bag_r: { rot: kf(sqT, sqBagX, sqBagY, sqBagZ) },
	}
};

// ---------- 2) play_dance：2.0s 循环，0.25s 一段；偶数段张开、奇数段拍手；膝盖弹跳 + 扭胯 ----------
const dnT = [];
for (let k = 0; k <= 8; k++) dnT.push(F(k * 6));
const dnTheta = [8, 2, 8, 2, 8, 2, 8, 2, 8];
const dnHy = dnTheta.map(t => r2(-6.936 * (1 - Math.cos(t * D2R))));
const dnHx = [0.4, 0, -0.4, 0, 0.4, 0, -0.4, 0, 0.4];
const dn = (arr) => dnT.map((t, i) => arr[i]);
const playDance = {
	length: 2.0, loop: 'loop', bones: {
		hips: {
			rot: kf(dnT, dnT.map(() => 0), dn([12, 0, -12, 0, 12, 0, -12, 0, 12]), dnT.map(() => 0)),
			pos: kf(dnT, dnHx, dnHy, dnT.map(() => 0)),
		},
		spine: { rot: kf(dnT, dn([-4, -2, -4, -2, -4, -2, -4, -2, -4]), dn([-6, 0, 6, 0, -6, 0, 6, 0, -6]), dn([3, 0, -3, 0, 3, 0, -3, 0, 3])) },
		chest: { rot: kf(dnT, dn([-2, -1, -2, -1, -2, -1, -2, -1, -2]), dn([-5, 0, 5, 0, -5, 0, 5, 0, -5]), dn([2, 0, -2, 0, 2, 0, -2, 0, 2])) },
		head: { rot: kf(dnT, dn([2, 0, 2, 0, 2, 0, 2, 0, 2]), dn([8, 0, -8, 0, 8, 0, -8, 0, 8]), dn([-4, 0, 4, 0, -4, 0, 4, 0, -4])) },
		leg_upper_right: { rot: kf(dnT, dn(dnTheta), dnT.map(() => 0), dnT.map(() => 0)) },
		leg_lower_right: { rot: kf(dnT, dn(dnTheta.map(t => -2 * t)), dnT.map(() => 0), dnT.map(() => 0)) },
		foot_right: { rot: kf(dnT, dn(dnTheta), dnT.map(() => 0), dnT.map(() => 0)) },
		leg_upper_left: { rot: kf(dnT, dn(dnTheta), dnT.map(() => 0), dnT.map(() => 0)) },
		leg_lower_left: { rot: kf(dnT, dn(dnTheta.map(t => -2 * t)), dnT.map(() => 0), dnT.map(() => 0)) },
		foot_left: { rot: kf(dnT, dn(dnTheta), dnT.map(() => 0), dnT.map(() => 0)) },
		// 张开（偶数段）：手臂上扬外展；拍手（奇数段）：FK 解 uR[40,50,0]/lR[55,0,20]/hR[0,0,10] 手在胸前中线合拢
		arm_upper_right: { rot: kf(dnT, dn([50, 40, 50, 40, 50, 40, 50, 40, 50]), dn([-20, 50, -20, 50, -20, 50, -20, 50, -20]), dn([-30, 0, -30, 0, -30, 0, -30, 0, -30])) },
		arm_lower_right: { rot: kf(dnT, dn([70, 55, 70, 55, 70, 55, 70, 55, 70]), dnT.map(() => 0), dn([0, 20, 0, 20, 0, 20, 0, 20, 0])) },
		hand_right: { rot: kf(dnT, dnT.map(() => 0), dnT.map(() => 0), dn([0, 10, 0, 10, 0, 10, 0, 10, 0])) },
		arm_upper_left: { rot: kf(dnT, dn([50, 40, 50, 40, 50, 40, 50, 40, 50]), dn([20, -50, 20, -50, 20, -50, 20, -50, 20]), dn([30, 0, 30, 0, 30, 0, 30, 0, 30])) },
		arm_lower_left: { rot: kf(dnT, dn([70, 55, 70, 55, 70, 55, 70, 55, 70]), dnT.map(() => 0), dn([0, -20, 0, -20, 0, -20, 0, -20, 0])) },
		hand_left: { rot: kf(dnT, dnT.map(() => 0), dnT.map(() => 0), dn([0, -10, 0, -10, 0, -10, 0, -10, 0])) },
		hair_bun: { rot: kf(dnT, dn([0, 2, 0, -2, 0, 2, 0, -2, 0]), dn([0, 1.5, 0, -1.5, 0, 1.5, 0, -1.5, 0]), dn([0, 1, 0, -1, 0, 1, 0, -1, 0])) },
		bag_r: { rot: kf(dnT, dn([2, 3.5, 2, 3, 2, 3.5, 2, 3, 2]), dn([0, 2, 0, -2, 0, 2, 0, -2, 0]), dn([0, 1.2, 0, -1.2, 0, 1.2, 0, -1.2, 0])) },
	}
};

const ANIMS = { play_squat: playSquat, play_dance: playDance };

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
				animator.addKeyframe({ channel, time, interpolation: 'catmullrom', data_points: [{ x, y, z }] });
				count++;
			}
		}
	}
	a.setLength(def.length);
	a.saved = false;
	report[key] = { length: a.length, loop: a.loop, keyframes: count, bones: Object.keys(def.bones).length };
}
return JSON.stringify(report);
