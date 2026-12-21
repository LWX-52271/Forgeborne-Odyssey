#!/usr/bin/env node
/**
 * 生成熔炼炉「建造动画」的关键帧参数（给 blockbench 桥的 add_keyframes 用）。
 * 六层泥条（mud_0..mud_5）依次鼓起、砸实，最后整炉自下而上过一道沉降波。
 *
 * 用法：node tools/dev/gen_furnace_build_keys.mjs   # 打印 + 写 tools/dev/_tmp/bb_keys.json
 */
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(import.meta.dirname, '../..');
const TMP = path.join(ROOT, 'tools/dev/_tmp');
const NAME = 'animation.smelting_furnace.build';

const COURSE_START = 0.12;   // 第一层开始鼓起来
const COURSE_STEP = 0.34;    // 层间间隔
const GROW = 0.10;           // 从看不见到砸实（0.001 → 过冲）
const REBOUND = 0.18;        // 回弹
const REST = 0.28;           // 坐稳

const keys = [];
const add = (bone, channel, time, value, interpolation = 'catmullrom') =>
    keys.push({ bone, channel, time: Number(time.toFixed(3)), value, interpolation });

for (let i = 0; i < 6; i++) {
    const t0 = COURSE_START + i * COURSE_STEP;
    const bone = `mud_${i}`;
    // 一层泥条：先摊成一张薄片落地，再回弹、坐稳
    add(bone, 'scale', t0, [0.001, 0.001, 0.001], 'linear');
    add(bone, 'scale', t0 + GROW, [1.06, 0.86, 1.06]);
    add(bone, 'scale', t0 + REBOUND, [0.98, 1.04, 0.98]);
    add(bone, 'scale', t0 + REST, [1, 1, 1]);

    add(bone, 'position', t0, [0, 0.55, 0], 'linear');
    add(bone, 'position', t0 + GROW, [0, 0, 0]);
    add(bone, 'position', t0 + REBOUND, [0, 0.03, 0]);
    add(bone, 'position', t0 + REST, [0, 0, 0]);
}

// 砌完之后，整炉从下往上过一道沉降：每层往下压一点再弹回
const RIPPLE = COURSE_START + 5 * COURSE_STEP + REST; // 最后一层坐稳的时刻
for (let i = 0; i < 6; i++) {
    const t = RIPPLE + i * 0.045;
    add(`mud_${i}`, 'position', t, [0, 0, 0], 'linear');
    add(`mud_${i}`, 'position', t + 0.06, [0, -0.06, 0]);
    add(`mud_${i}`, 'position', t + 0.14, [0, 0, 0]);
}

const length = Number((RIPPLE + 5 * 0.045 + 0.14 + 0.10).toFixed(3));
console.log('keyframes', keys.length, 'length', length);

fs.mkdirSync(TMP, { recursive: true });
fs.writeFileSync(path.join(TMP, 'bb_keys.json'), JSON.stringify({ animation: NAME, keyframes: keys, length }));
console.log('wrote', path.join(TMP, 'bb_keys.json'), '(animation name in file is used by add_keyframes? no — pass --anim)');
fs.writeFileSync(path.join(TMP, 'bb_anim_meta.json'), JSON.stringify({ name: NAME, loop: 'once', length }));
