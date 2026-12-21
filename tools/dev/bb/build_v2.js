const spec = spec_data;
Cube.all.slice().forEach(c => c.remove());
Group.all.slice().forEach(g => g.remove());
Project.model_identifier = spec.name;
const byName = {};
for (const b of spec.bones) { const g = new Group(b.name).init(); g.origin = b.pivot.slice(); g.rotation = b.rotation.slice(); byName[b.name] = g; }
for (const b of spec.bones) {
  const g = byName[b.name];
  if (b.parent && byName[b.parent]) { g.parent = byName[b.parent]; }
}
for (const c of spec.cubes) {
  const cube = new Cube({ name: c.name, from: c.frm.slice(), to: c.to.slice() }).init();
  cube.box_uv = false;
  cube.origin = [(c.frm[0] + c.to[0]) / 2, (c.frm[1] + c.to[1]) / 2, (c.frm[2] + c.to[2]) / 2];
  for (const d of ["north", "south", "east", "west", "up", "down"]) { const r = c.uv[d]; cube.faces[d].uv = r ? r.slice() : [0, 0, 1, 1]; }
  cube.parent = byName[c.group] || byName["root"];
}
// rebuild the tree deterministically
Group.all.forEach(g => { g.children = []; });
for (const b of spec.bones) { const g = byName[b.name]; if (b.parent && byName[b.parent]) byName[b.parent].children.push(g); }
for (const c of Cube.all) { const p = c.parent; if (p && p.children) p.children.push(c); }
const rootGroup = byName["root"];
rootGroup.parent = "root";
Outliner.root = [rootGroup];
if (typeof Outliner.updateElement === "function") Outliner.updateElement(Outliner.root);
Canvas.updateAll();
let visited = 0, vcubes = 0;
const walk = n => { visited++; if (n.type === "cube") vcubes++; (n.children || []).forEach(walk); };
walk(rootGroup);
return { name: Project.name, id: Project.model_identifier, groups: Group.all.length, cubes: Cube.all.length, treeBones: visited - vcubes, treeCubes: vcubes };
