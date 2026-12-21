const tex = Texture.all[0];
const W = tex.width, H = tex.height;
let s = 20261126;
const rnd = () => { s = (s * 1664525 + 1013904223) % 4294967296; return s / 4294967296; };
const mul = (c, m) => c.map(v => Math.max(0, Math.min(255, Math.round(v * m))));
const hex = (c) => '#' + c.map(v => v.toString(16).padStart(2, '0')).join('');

const SOIL = [96, 76, 56], SOIL_D = [64, 50, 36], SOIL_L = [122, 100, 76];
const STONE = [98, 92, 82], STONE_D = [78, 72, 64];
const METAL = [140, 78, 42], METAL_D = [82, 42, 20], METAL_L = [206, 138, 86];
const PATINA = [64, 112, 92];
const faceMul = { up: 1.0, down: 0.72, north: 0.88, south: 0.95, east: 1.02, west: 0.8 };

tex.edit((canvas) => {
  const ctx = canvas.getContext('2d');
  ctx.imageSmoothingEnabled = false;
  ctx.clearRect(0, 0, W, H);
  Cube.all.forEach((cube) => {
    const isMetal = /^metal_/.test(cube.name);
    Object.entries(cube.faces).forEach(([dir, face]) => {
      if (!face || !face.uv) return;
      face.texture = tex.uuid;
      const u = face.uv;
      const x0 = Math.min(u[0], u[2]), x1 = Math.max(u[0], u[2]);
      const y0 = Math.min(u[1], u[3]), y1 = Math.max(u[1], u[3]);
      const w = Math.round(x1 - x0), h = Math.round(y1 - y0);
      if (w < 1 || h < 1) return;
      const m = faceMul[dir] || 1;
      const base = isMetal ? METAL : SOIL;
      ctx.fillStyle = hex(mul(base, m));
      ctx.fillRect(x0, y0, w, h);
      const blobs = Math.max(2, Math.floor((w * h) / 12));
      for (let i = 0; i < blobs; i++) {
        const px = x0 + Math.floor(rnd() * w), py = y0 + Math.floor(rnd() * h);
        const dark = rnd() < 0.55;
        const pal = isMetal ? (dark ? METAL_D : METAL_L) : (dark ? SOIL_D : SOIL_L);
        ctx.fillStyle = hex(mul(pal, m));
        ctx.fillRect(px, py, Math.min(2, x0 + w - px), Math.min(2, y0 + h - py));
      }
      if (isMetal) {
        // 顶边亮线 + 底线暗边，做出金属块的棱
        ctx.fillStyle = hex(mul(METAL_L, m * 1.04));
        ctx.fillRect(x0, y0, w, 1);
        ctx.fillStyle = hex(mul(METAL_D, m));
        ctx.fillRect(x0, y0 + h - 1, w, 1);
        // 一条斜向亮矿脉
        if (dir === 'up' && w >= 4 && h >= 3) {
          ctx.fillStyle = hex(mul(METAL_L, m * 1.08));
          const steps = Math.min(w, h) - 1;
          for (let i = 0; i < steps; i++) ctx.fillRect(x0 + i, y0 + h - 2 - i, 1, 1);
        }
        // 铜锈：侧面上的单像素绿点
        if (dir !== 'up' && dir !== 'down' && w * h >= 4 && rnd() < 0.6) {
          ctx.fillStyle = hex(mul(PATINA, m));
          const sx = x0 + Math.floor(rnd() * w);
          const sy = y0 + Math.min(h - 1, 1 + Math.floor(rnd() * Math.max(1, h - 2)));
          ctx.fillRect(sx, sy, 1, 1);
        }
      } else {
        const speck = Math.max(1, Math.floor((w * h) / 30));
        for (let i = 0; i < speck; i++) {
          if (rnd() < 0.35) {
            ctx.fillStyle = hex(mul(rnd() < 0.5 ? STONE : STONE_D, m));
            ctx.fillRect(x0 + Math.floor(rnd() * w), y0 + Math.floor(rnd() * h), 1, 1);
          }
        }
        // 顶面裂缝：2-4 个像素的短暗线，旁边一点亮边
        if (dir === 'up' && w >= 4 && h >= 4) {
          const cracks = 1 + Math.floor(rnd() * 2);
          for (let c = 0; c < cracks; c++) {
            let cx = x0 + 1 + Math.floor(rnd() * (w - 3));
            let cy = y0 + 1 + Math.floor(rnd() * (h - 3));
            const len = 2 + Math.floor(rnd() * 2);
            for (let i = 0; i < len; i++) {
              ctx.fillStyle = hex(mul(SOIL_D, m * 0.85));
              ctx.fillRect(cx, cy, 1, 1);
              ctx.fillStyle = hex(mul(SOIL_L, m));
              ctx.fillRect(cx, cy + 1, 1, 1);
              cx += rnd() < 0.5 ? 1 : 0;
              cy += 1;
            }
          }
        }
        ctx.fillStyle = hex(mul(SOIL_D, m * 0.9));
        ctx.fillRect(x0, y0 + h - 1, w, 1);
      }
    });
  });
}, { edit_name: 'MCP: natural metal paint' });

return { ok: true, cubes: Cube.all.length, texture: tex.name };
