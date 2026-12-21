#!/usr/bin/env node
/**
 * 从 geo 直接生成 Blockbench 桥的 add_groups / add_cubes 参数文件。
 * 坐标一律照抄 geo（不 +8、不 −16）——geo 里方的中心就在原点上，
 * Blockbench 里也就该画在原点，屏幕上正好落在红蓝轴的交点上。
 *
 * 用法：node tools/dev/gen_furnace_project.mjs
 * 产物：tools/dev/_tmp/bb_groups.json、tools/dev/_tmp/bb_cubes.json
 */
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(import.meta.dirname, '../..');
const GEO = path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey/geo/smelting_furnace.geo.json');
const TMP = path.join(ROOT, 'tools/dev/_tmp');

const geoDoc = JSON.parse(fs.readFileSync(GEO, 'utf8'));
const geo = geoDoc['minecraft:geometry'][0];
const bones = geo.bones;

const num = (v) => Number(v.toFixed(4));

const groups = bones.map((b) => ({
    name: b.name,
    origin: b.pivot.map(num),
    ...(b.parent ? { parent: b.parent } : {}),
}));

const faceUv = (f) => [f.uv[0], f.uv[1], f.uv[0] + f.uvSize[0], f.uv[1] + f.uvSize[1]];

const cubes = [];
for (const b of bones) {
    for (const [i, c] of (b.cubes || []).entries()) {
        const from = c.origin.map(num);
        const to = [c.origin[0] + c.size[0], c.origin[1] + c.size[1], c.origin[2] + c.size[2]].map(num);
        const faces = {};
        for (const dir of Object.keys(c.uv)) faces[dir] = { uv: faceUv(c.uv[dir]) };
        cubes.push({ name: `${b.name}_${i}`, parent: b.name, from, to, box_uv: false, faces });
    }
}

fs.mkdirSync(TMP, { recursive: true });
fs.writeFileSync(path.join(TMP, 'bb_groups.json'), JSON.stringify({ groups }));
fs.writeFileSync(path.join(TMP, 'bb_cubes.json'), JSON.stringify({ cubes }));
console.log('bones', groups.length, 'cubes', cubes.length);
console.log('x', Math.min(...cubes.map((c) => c.from[0])), '..', Math.max(...cubes.map((c) => c.to[0])));
console.log('z', Math.min(...cubes.map((c) => c.from[2])), '..', Math.max(...cubes.map((c) => c.to[2])));
