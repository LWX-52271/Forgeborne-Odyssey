#!/usr/bin/env node
// 校验 assets 里的模型引用：blockstate -> model、model parent -> model、face texture -> png。
// 用法: node tools/dev/validate_model_refs.mjs [src/main/resources]
import fs from 'node:fs';
import path from 'node:path';

const root = process.argv[2] || 'src/main/resources';
const nsRoot = path.join(root, 'assets');
const missingModel = new Set();
const missingTexture = new Set();
const parseError = [];

/** 读 JSON 时容忍 UTF-8 BOM：Windows 下编辑器常带 BOM，Gson 能跳过，JSON.parse 不能。 */
const readJson = (file) => JSON.parse(fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, ''));

const splitId = (id) => {
  const clean = String(id).replace(/^#/, '');
  const [ns, rest] = clean.includes(':') ? clean.split(':') : ['minecraft', clean];
  const slash = rest.indexOf('/');
  if (slash < 0) return { ns, type: 'block', name: rest };
  return { ns, type: rest.slice(0, slash), name: rest.slice(slash + 1) };
};

const cache = new Map();
function loadModel(ns, type, name) {
  const key = `${ns}:${type}/${name}`;
  if (cache.has(key)) return cache.get(key);
  const file = path.join(nsRoot, ns, 'models', type, name + '.json');
  let res = null;
  if (fs.existsSync(file)) {
    try {
      res = readJson(file);
    } catch (e) {
      parseError.push(`${file}: ${e.message}`);
      res = null;
    }
  }
  cache.set(key, res);
  return res;
}

function texturesOf(ns, type, name, depth = 0) {
  const m = loadModel(ns, type, name);
  if (!m || depth > 8) return {};
  const parent = m.parent ? splitId(m.parent) : null;
  const inherited = parent ? texturesOf(parent.ns, parent.type, parent.name, depth + 1) : {};
  return { ...inherited, ...(m.textures || {}) };
}

function resolveTextures(ns, type, name) {
  const raw = texturesOf(ns, type, name);
  const out = {};
  for (const [k, v] of Object.entries(raw)) {
    let ref = v;
    for (let i = 0; i < 8 && typeof ref === 'string' && ref.startsWith('#'); i++) {
      ref = raw[ref.slice(1)];
    }
    out[k] = typeof ref === 'string' ? ref : null;
  }
  return out;
}

const MINECRAFT_NS = 'minecraft';

// ── 活模型判定：从 blockstate / Java 里出现名字的物品模型出发，沿 parent 链往下走，
//    走得到的是活模型，走不到的是孤儿（死文件），孤儿不参与校验，免得每次都是假红。
const liveRoots = new Set();
const javaText = (() => {
  const parts = [];
  const scan = (d) => {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) scan(p);
      else if (e.name.endsWith('.java')) parts.push(fs.readFileSync(p, 'utf8'));
    }
  };
  try { scan(path.join(root, '..', '..', 'java')); } catch {}
  return parts.join('\n');
})();

function checkTexture(id) {
  if (!id || typeof id !== 'string' || id.startsWith('#')) return;
  const { ns, type, name } = splitId(id);
  if (ns !== 'forgeborneodyssey') return; // 原版/第三方贴图不在本仓库
  const file = path.join(nsRoot, ns, 'textures', type, name + '.png');
  if (!fs.existsSync(file)) missingTexture.add(`${ns}:${type}/${name}`);
}

function walk(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(p, out);
    else if (entry.name.endsWith('.json')) out.push(p);
  }
  return out;
}

for (const ns of fs.readdirSync(nsRoot)) {
  const bsDir = path.join(nsRoot, ns, 'blockstates');
  if (!fs.existsSync(bsDir)) continue;
  for (const file of walk(bsDir)) {
    let doc;
    try {
      doc = readJson(file);
    } catch (e) {
      parseError.push(`${file}: ${e.message}`);
      continue;
    }
    const models = [];
    if (doc.variants) {
      for (const v of Object.values(doc.variants)) {
        if (Array.isArray(v)) models.push(...v);
        else models.push(v);
      }
    }
    if (doc.multipart) {
      for (const part of doc.multipart) {
        const ap = part.apply;
        if (Array.isArray(ap)) models.push(...ap);
        else if (ap) models.push(ap);
      }
    }
    for (const entry of models) {
      if (!entry || !entry.model) continue;
      const { ns: mns, type, name } = splitId(entry.model);
      if (mns !== 'forgeborneodyssey') continue; // 原版/第三方模型不在本仓库
      liveRoots.add(`${mns}:${type}/${name}`);
      const m = loadModel(mns, type, name);
      if (!m) {
        missingModel.add(entry.model);
        continue;
      }
      const tex = resolveTextures(mns, type, name);
      for (const face of Object.values(m.elements || {}).flatMap((el) => Object.values(el.faces || {}))) {
        if (face && face.texture) checkTexture(tex[face.texture.replace(/^#/, '')] ?? face.texture);
      }
      if (tex.particle) checkTexture(tex.particle);
    }
  }
}

// 元素合法性：1.20.1 的 BlockModel 只接受 -45/-22.5/0/22.5/45 的旋转角，
// 其它值会抛 Invalid rotation 并让整个模型加载失败（表现为紫黑块）。
const ALLOWED_ROT = new Set([-45, -22.5, 0, 22.5, 45]);
const invalid = [];
function checkElement(file, el) {
  const r = el.rotation;
  if (r && !ALLOWED_ROT.has(Number(r.angle))) invalid.push(`${file}: element rotation ${r.angle}`);
  if (!Array.isArray(el.from) || el.from.length !== 3) invalid.push(`${file}: from ${JSON.stringify(el.from)}`);
  if (!Array.isArray(el.to) || el.to.length !== 3) invalid.push(`${file}: to ${JSON.stringify(el.to)}`);
  for (const [dir, face] of Object.entries(el.faces || {})) {
    // face 的 uv 旋转是 90 的整数倍（0/90/180/270），不是 element 的那五个角度。
    if (face && face.rotation != null && Number(face.rotation) % 90 !== 0) invalid.push(`${file}: face ${dir} rotation ${face.rotation}`);
    if (face && face.uv != null && (!Array.isArray(face.uv) || face.uv.length !== 4)) invalid.push(`${file}: face ${dir} uv ${JSON.stringify(face.uv)}`);
  }
}

// 先算活模型：blockstate 引用的 + Java 源码里出现模型名的 + 它们的 parent 祖先
const modelParent = new Map();
const modelsRootFbo = path.join(nsRoot, 'forgeborneodyssey', 'models');
const scanModelParents = (d) => {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    const p = path.join(d, e.name);
    if (e.isDirectory()) { scanModelParents(p); continue; }
    if (!e.name.endsWith('.json')) continue;
    const rel = path.relative(modelsRootFbo, p).replace(/\\/g, '/').replace(/\.json$/, '');
    try {
      const doc = readJson(p);
      modelParent.set(`forgeborneodyssey:${rel}`, doc.parent || null);
    } catch (err) {
      modelParent.set(`forgeborneodyssey:${rel}`, null);
    }
  }
};
if (fs.existsSync(modelsRootFbo)) scanModelParents(modelsRootFbo);

const live = new Set();
const queue = [];
for (const k of liveRoots) { live.add(k); queue.push(k); }
for (const k of modelParent.keys()) {
  const name = k.split('/').pop();
  if (name && name.length > 5 && javaText.includes(name)) { live.add(k); queue.push(k); }
}
while (queue.length) {
  const k = queue.pop();
  const p = modelParent.get(k);
  if (!p || typeof p !== 'string' || p.startsWith('#')) continue;
  const { ns: pns, type: pt, name: pn } = splitId(p);
  if (pns !== 'forgeborneodyssey') continue;
  const pk = `${pns}:${pt}/${pn}`;
  if (!live.has(pk)) { live.add(pk); queue.push(pk); }
}

// 校验活模型：只检查本模组命名空间；孤儿模型（没人引用）跳过。
for (const ns of fs.readdirSync(nsRoot)) {
  if (ns !== 'forgeborneodyssey') continue;
  const mDir = path.join(nsRoot, ns, 'models');
  if (!fs.existsSync(mDir)) continue;
  for (const file of walk(mDir)) {
    const rel = path.relative(mDir, file).replace(/\\/g, '/').replace(/\.json$/, '');
    if (!live.has(`${ns}:${rel}`)) continue; // 孤儿模型：没有 blockstate / parent / Java 引用
    let doc;
    try {
      doc = readJson(file);
    } catch (e) {
      parseError.push(`${file}: ${e.message}`);
      continue;
    }
    if (doc.parent) {
      const { ns: pns, type, name } = splitId(doc.parent);
      if (pns === 'forgeborneodyssey' && !loadModel(pns, type, name)) missingModel.add(doc.parent);
    }
    for (const el of doc.elements || []) {
      checkElement(file, el);
      for (const face of Object.values(el.faces || {})) {
        if (face && face.texture && face.texture.startsWith('#')) {
          const raw = texturesOf(ns, 'block', path.relative(path.join(mDir, 'block'), file).replace(/\.json$/, ''));
          let ref = face.texture.slice(1);
          for (let i = 0; i < 8 && typeof raw[ref] === 'string' && raw[ref].startsWith('#'); i++) ref = raw[ref].slice(1);
          checkTexture(raw[ref]);
        }
      }
    }
    for (const v of Object.values(doc.textures || {})) checkTexture(v);
  }
}

const report = [];
if (missingModel.size) report.push(`缺失模型(${missingModel.size}):\n  ` + [...missingModel].sort().join('\n  '));
if (missingTexture.size) report.push(`缺失贴图(${missingTexture.size}):\n  ` + [...missingTexture].sort().join('\n  '));
if (invalid.length) report.push(`非法元素(${invalid.length}):\n  ` + [...new Set(invalid)].sort().join('\n  '));
if (parseError.length) report.push(`JSON 解析失败(${parseError.length}):\n  ` + parseError.join('\n  '));
console.log(report.length ? report.join('\n\n') : 'OK: 所有 blockstate/模型/贴图引用均存在');
process.exit(report.length ? 1 : 0);
