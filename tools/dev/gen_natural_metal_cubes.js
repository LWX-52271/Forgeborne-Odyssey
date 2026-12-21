// 生成自然金属块的土壳马赛克 + 金属疙瘩参数（输出 p_cubes10.json 给 bb.mjs add_cubes）
// 思路：4x4 网格里取圆内格子，每格一块 3~3.6 单位的小方块、高度随离圆心距离衰减（穹顶），
// 避免出现大片平面；金属用 2~3 层阶梯块叠出圆润感。
const fs = require("fs");

let seed = 20261126;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const round = (v) => Math.round(v * 10) / 10;

const cubes = [];
const CELL = 4;
const CX = 8, CY = 8, R = 6.6;

for (let gy = 0; gy < 4; gy++) {
  for (let gx = 0; gx < 4; gx++) {
    const cx = gx * CELL + CELL / 2;
    const cy = gy * CELL + CELL / 2;
    const dist = Math.hypot(cx - CX, cy - CY);
    if (dist > R) continue;

    const inset = -0.7 - rnd() * 0.5;
    const jitterX = (rnd() - 0.5) * 0.9;
    const jitterZ = (rnd() - 0.5) * 0.9;
    const from = [round(gx * CELL + inset + jitterX), 0, round(gy * CELL + inset + jitterZ)];
    const toX = round((gx + 1) * CELL - inset + jitterX);
    const toZ = round((gy + 1) * CELL - inset + jitterZ);

    const dome = (R - dist) * 0.16;
    const height = round(Math.max(1.0, Math.min(3.0, 1.2 + dome + rnd() * 0.7)));

    cubes.push({ name: "rind_" + gx + "_" + gy, from, to: [toX, height, toZ] });
  }
}

// 金属疙瘩：主瘤（三层）+ 侧瘤（两层）+ 散落小粒
cubes.push({ name: "ore_a", from: [6.8, 3.0, 6.6], to: [10.2, 4.3, 9.6] });
cubes.push({ name: "ore_a_mid", from: [7.4, 4.3, 7.2], to: [9.6, 5.0, 9.0] });
cubes.push({ name: "ore_a_top", from: [8.0, 5.0, 7.8], to: [9.0, 5.5, 8.6] });
cubes.push({ name: "ore_b", from: [10.4, 2.2, 5.4], to: [12.2, 3.1, 7.0] });
cubes.push({ name: "ore_b_top", from: [10.9, 3.1, 5.9], to: [11.7, 3.6, 6.5] });
cubes.push({ name: "ore_c", from: [3.4, 1.6, 10.4], to: [4.9, 2.4, 11.8] });
cubes.push({ name: "ore_c_top", from: [3.9, 2.4, 10.9], to: [4.5, 2.8, 11.4] });

fs.writeFileSync(process.argv[2] || "tools/dev/tmp/p_cubes10.json", JSON.stringify({ cubes }, null, 2));
console.log("cubes:", cubes.length);
