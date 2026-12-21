// usage: node tools/dev/bb_run.mjs <code.js> [params.json]
// 执行 Blockbench 里的 JS（execute_script）。params.json 可选，读成 params 对象。
import fs from 'node:fs';
const codeFile = process.argv[2];
const paramsFile = process.argv[3];
const code = fs.readFileSync(codeFile, 'utf8');
const params = paramsFile ? JSON.parse(fs.readFileSync(paramsFile, 'utf8')) : {};
const body = JSON.stringify({ id: 'req-1', action: 'execute_script', params: { code, params } });
const res = await fetch('http://127.0.0.1:8787/command', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body });
const data = await res.json();
if (!data.ok) { console.error('BB ERROR:', data.error); process.exit(1); }
let r = data.result;
if (r && typeof r === 'object' && 'value' in r && Object.keys(r).length === 1) r = r.value;
console.log(typeof r === 'string' ? r : JSON.stringify(r, null, 2));
