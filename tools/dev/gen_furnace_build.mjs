#!/usr/bin/env node
/**
 * 熔炼炉建造动画：把 body 的 48 个立方体按高度拆成 6 层「泥条」，同时产出
 *   1) 改好的 geo（body 只留 pivot，立方体分到 mud_0..mud_5，都挂在 body 下）
 *   2) 给 blockbench 桥的 add_groups / add_cubes 参数文件
 * 两个产物从同一份数据生成，骨骼名和 pivot 不可能对不上。
 *
 * 用法：
 *   node tools/dev/gen_furnace_build.mjs            # 只打印分组结果
 *   node tools/dev/gen_furnace_build.mjs --write    # 写 geo + 参数文件
 */
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(import.meta.dirname, '../..');
const GEO = path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey/geo/smelting_furnace.geo.json');
const TMP = path.join(ROOT, 'tools/dev/_tmp');

// 炉身上下五道水平缝（geo 坐标，Y 向上）：垫层 / 下段壁 / 中段壁 / 上段壁 / 颈 / 口沿
const SEAMS = [1.9, 4.5, 7.3, 10.0, 12.3];
const PIVOT_Y = [0, ...SEAMS];

const geoDoc = JSON.parse(fs.readFileSync(GEO, 'utf8'));
const geo = geoDoc['minecraft:geometry'][0];
const body = geo.bones.find((b) => b.name === 'body');
if (!body) throw new Error('body bone not found');

const courseOf = (cube) => {
    const cy = cube.origin[1] + cube.size[1] / 2;
    let i = 0;
    while (i < SEAMS.length && cy >= SEAMS[i]) i++;
    return i;
};

const courses = Array.from({ length: 6 }, () => []);
for (const cube of body.cubes) courses[courseOf(cube)].push(cube);

console.log('course  pivotY  cubes');
courses.forEach((cs, i) => console.log(String(i).padEnd(6), String(PIVOT_Y[i]).padEnd(7), cs.length));
if (courses.some((cs) => cs.length === 0)) throw new Error('empty course — SEAMS 切错了');

// ---- 1) 新 geo：body 清空立方体，mud_* 挂到 body 下（pivot 在炉心，y 取层底）
const mudBones = courses.map((cs, i) => ({
    name: `mud_${i}`,
    parent: 'body',
    pivot: [0, PIVOT_Y[i], 0],
    cubes: cs,
}));
body.cubes = [];
const at = geo.bones.indexOf(body);
geo.bones = [...geo.bones.slice(0, at), body, ...mudBones, ...geo.bones.slice(at + 1)];

// ---- 2) Blockbench 参数：bb 坐标 = geo 坐标 x/z 各 +8，y 不变
const bx = (p) => [p[0] + 8, p[1], p[2] + 8];
const faceUv = (f) => [f.uv[0], f.uv[1], f.uv[0] + f.uvSize[0], f.uv[1] + f.uvSize[1]];

const groups = geo.bones.map((b) => ({
    name: b.name,
    origin: bx(b.pivot),
    ...(b.parent ? { parent: b.parent } : {}),
}));

const cubes = [];
for (const b of geo.bones) {
    for (const [i, c] of (b.cubes || []).entries()) {
        const from = bx(c.origin);
        const to = bx([c.origin[0] + c.size[0], c.origin[1] + c.size[1], c.origin[2] + c.size[2]]);
        const faces = {};
        for (const dir of Object.keys(c.uv)) {
            const uv = c.uv[dir];
            faces[dir] = { uv: faceUv(uv) };
        }
        cubes.push({ name: `${b.name}_${i}`, parent: b.name, from, to, box_uv: false, faces });
    }
}
console.log('bones', groups.length, 'cubes', cubes.length);

if (process.argv.includes('--write')) {
    fs.mkdirSync(TMP, { recursive: true });
    fs.writeFileSync(GEO, JSON.stringify(geoDoc, null, '\t') + '\n');
    fs.writeFileSync(path.join(TMP, 'bb_groups.json'), JSON.stringify({ groups }));
    fs.writeFileSync(path.join(TMP, 'bb_cubes.json'), JSON.stringify({ cubes }));
    console.log('wrote geo +', TMP);
}
