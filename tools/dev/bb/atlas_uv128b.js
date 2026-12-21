// Deterministic UV atlas: 2 px per model unit, one padded rect per cube face.
// Replaces the shelf-packed box UV that collapsed thin rims to zero pixels.
const S = 2;          // texture px per model unit
const TEX = 128;
const PAD = 1;
const faces = [];
Cube.all.forEach((c) => {
  const w = Math.abs(c.to[0] - c.from[0]), h = Math.abs(c.to[1] - c.from[1]), d = Math.abs(c.to[2] - c.from[2]);
  const dims = {
    north: [w, h], south: [w, h], east: [d, h], west: [d, h], up: [w, d], down: [w, d],
  };
  for (const dir in dims) {
    if (!c.faces[dir]) continue;
    faces.push({
      cube: c.name, dir, from: c.from.slice(), to: c.to.slice(),
      rw: Math.max(1, Math.round(dims[dir][0] * S)),
      rh: Math.max(1, Math.round(dims[dir][1] * S)),
    });
  }
});
// shelf pack: tallest first
faces.sort((a, b) => b.rh - a.rh || b.rw - a.rw);
let x = 0, y = 0, rowH = 0, maxY = 0;
for (const f of faces) {
  if (x + f.rw + PAD > TEX) { x = 0; y += rowH + PAD; rowH = 0; }
  f.x = x; f.y = y;
  x += f.rw + PAD;
  rowH = Math.max(rowH, f.rh);
  maxY = Math.max(maxY, y + f.rh);
}
const overflow = maxY > TEX;
if (!overflow) {
  Undo.initEdit({ elements: Cube.all.slice() });
  Project.texture_width = TEX;
  Project.texture_height = TEX;
  Cube.all.forEach((c) => { c.box_uv = false; });
  faces.forEach((f) => {
    const c = Cube.all.find((k) => k.name === f.cube);
    c.faces[f.dir].uv = [f.x, f.y, f.x + f.rw, f.y + f.rh];
  });
  Undo.finishEdit('MCP: atlas uvs');
  Canvas.updateAll();
} else {
  Undo.finishEdit && null;
}
return { overflow, usedH: maxY, faces: overflow ? [] : faces };
