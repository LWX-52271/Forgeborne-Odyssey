// usage: node tools/dev/bb_do.mjs <action> [paramsFile.json]
import fs from 'node:fs';
const action = process.argv[2];
let params = {};
if (process.argv[3]) {
  const a = process.argv[3];
  params = fs.existsSync(a) ? JSON.parse(fs.readFileSync(a, 'utf8')) : JSON.parse(a);
}
const body = JSON.stringify({ id: 'req-1', action, params });
const res = await fetch('http://127.0.0.1:8787/command', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body });
const data = await res.json();
if (!data.ok) { console.error('BB ERROR:', data.error); process.exit(1); }
let r = data.result;
console.log(typeof r === 'string' ? r : JSON.stringify(r, null, 2));
