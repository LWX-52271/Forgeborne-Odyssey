#!/usr/bin/env node
// 成就树 × 配方顺序 一致性检查
//
// 判据：把每个成就的 icon / criteria 物品取出来，查它由哪张配方产出，再看配方里
// 用到的原料「是不是本成就的祖先链上的」——不是就说明玩家可能在还没解锁原料对应
// 的成就时就能做出它，即成就树顺序与真实解锁顺序不符（倒挂）。
//
// 误报来源（脚本无法区分，故放白名单并注明理由）：
//   1) 同产物有多张配方（手搓 vs 纺轮提速、粗铜另一条成锭路径），脚本会取全部；
//   2) 单父树无法表达「同时需要 A 和 B」的节点，只能挂一个（如鱼竿要绳+骨钩）。
//
// 只看 criteria，不看 display.icon：criteria 才是「怎么解锁」，icon 常常是成品
// 而解锁靠的是半成品（如石之锋刃的 criteria 是打出来的燧石刃/镞/矛头，
// 在石砧上打片得到，不走合成表）。
//
// 用法：node tools/dev/adv_tech_order.js         检查
//       node tools/dev/adv_tech_order.js tree    顺带打印成就树
const fs = require('fs'), path = require('path');
const ROOT = path.resolve(__dirname, '../..');
const AD = path.join(ROOT, 'src/main/resources/data/forgeborneodyssey/advancements');
const RC = path.join(ROOT, 'src/main/resources/data/forgeborneodyssey/recipes');

// 已知且接受的「倒挂」：成就 -> [出现在它需要的原料来源里的成就 -> 理由]
const KNOWN = {
  fiber_rope: { spinning: 'fiber_rope_with_whorl 是纺轮的提速替代配方，手搓在石器时代' },
  purification: { first_melt: 'crude_copper→billet 是另一条成锭路径，与淘洗无关', stone_hammer: '同上，锻打路径' },
  simple_fishing_rod: { bone_fish_hook: '单父树只能挂一个：已挂绳，骨钩在石器时代单独成节点' },
};

const adv = {};
for (const f of fs.readdirSync(AD)) if (f.endsWith('.json')) adv[f.replace(/\.json$/, '')] = JSON.parse(fs.readFileSync(path.join(AD, f), 'utf8'));

const rec = {};
function addOut(outId, recipe) { if (!outId) return; const k = String(outId).split(':').pop(); (rec[k] = rec[k] || []).push(recipe); }
for (const f of fs.readdirSync(RC)) {
  if (!f.endsWith('.json')) continue;
  let j; try { j = JSON.parse(fs.readFileSync(path.join(RC, f), 'utf8')); } catch (e) { continue; }
  const out = j.result ? (typeof j.result === 'string' ? j.result : j.result.item) : null;
  const ins = [];
  (function collect(o) {
    if (!o) return;
    if (Array.isArray(o)) return o.forEach(collect);
    if (typeof o === 'string') { if (o.includes(':')) ins.push(o.split(':').pop()); return; }
    if (typeof o === 'object') {
      if (o.item) ins.push(String(o.item).split(':').pop());
      else if (o.tag) ins.push('#' + String(o.tag).split(':').pop());
      else if (o.ingredient) collect(o.ingredient);
      else Object.values(o).forEach(collect);
    }
  })(j.ingredients || j.key || (j.pattern ? Object.values(j.key || {}) : null));
  addOut(out, { file: f, ins });
}

const itemAdv = {};
function ids(j) {
  const out = [];
  (function push(o) {
    if (!o) return;
    if (typeof o === 'string') { if (o.includes(':')) out.push(o); return; }
    if (Array.isArray(o)) return o.forEach(push);
    if (typeof o === 'object') Object.values(o).forEach(push);
  })(j.criteria);
  return out;
}
for (const [a, j] of Object.entries(adv)) for (const id of ids(j)) { const k = id.split(':').pop(); (itemAdv[k] = itemAdv[k] || new Set()).add(a); }

function ancestors(a) { const s = new Set(); let cur = adv[a]; while (cur && cur.parent) { const p = cur.parent.split(':').pop(); s.add(p); cur = adv[p]; } return s; }

// 每个 criteria 是「或」关系：只要有一条触发路径的原料都在祖先链上，节点就不会倒挂。
// 所以按单条 criteria 判，取 unmet 最少的那条作为该节点的结论。
let fails = 0, knownHits = 0;
for (const [a, j] of Object.entries(adv)) {
  if (a === 'root') continue;
  const anc = ancestors(a);
  let best = null;
  for (const id of ids(j)) {
    const deps = new Set();
    for (const r of (rec[id.replace(/#/, '').split(':').pop()] || []))
      for (const ing of r.ins) { if (ing.startsWith('#')) continue; for (const p of (itemAdv[ing] || [])) if (p !== a) deps.add(p); }
    const unmet = [...deps].filter(d => !anc.has(d));
    if (!best || unmet.length < best.length) best = unmet;
    if (unmet.length === 0) break;
  }
  if (!best || best.length === 0) continue;
  for (const d of best) {
    if (KNOWN[a] && KNOWN[a][d]) { knownHits++; continue; }
    if (!fails++) console.log('成就树顺序存疑：');
    console.log('  ' + a + ' (parent ' + String(j.parent).split(':').pop() + ') 需要先有 ' + d);
  }
}
console.log(fails ? '\n共 ' + fails + ' 处需要人工确认（另有 ' + knownHits + ' 处已知误报被忽略）' : 'TECH ORDER CONSISTENT（另有 ' + knownHits + ' 处已知误报被忽略）');

if (process.argv[2] === 'tree') {
  const kids = {};
  for (const [a, j] of Object.entries(adv)) if (j.parent) (kids[j.parent.split(':').pop()] = kids[j.parent.split(':').pop()] || []).push(a);
  const title = {};
  const zh = JSON.parse(fs.readFileSync(path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey/lang/zh_cn.json'), 'utf8'));
  for (const [a, j] of Object.entries(adv)) if (j.display) title[a] = zh[j.display.title.translate] || a;
  function walk(a, d) {
    if (adv[a] && adv[a].display) console.log('  '.repeat(d) + (title[a] || a));
    for (const k of (kids[a] || []).sort()) walk(k, d + 1);
  }
  console.log('');
  walk('root', 0);
}
process.exit(fails ? 1 : 0);
