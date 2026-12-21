// 合成夏朝村民的变体人声（ambient x2 / hurt / death）与各岗位干活声，经 ffmpeg 编码为 ogg。
// 运行：node tools/dev/synth_villager_sounds.mjs
// 输出：src/main/resources/assets/forgeborneodyssey/sounds/villager/*.ogg
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const SR = 44100;
const root = process.cwd();
const outDir = path.join(root, 'src/main/resources/assets/forgeborneodyssey/sounds/villager');
const tmpDir = path.join(root, 'tools/dev/tmp/villager_sounds');
fs.mkdirSync(outDir, { recursive: true });
fs.mkdirSync(tmpDir, { recursive: true });

const FFMPEG = 'D:/MP3/Mp3Converter 1.38/optional_tools/ffmpeg.exe';

// 元音共振峰（成年男性基线，Hz）：[F1, F2, F3]
const VOWELS = {
  schwa: [500, 1500, 2500],
  open: [730, 1090, 2440],
  e: [530, 1840, 2480],
  o: [570, 840, 2410],
  u: [300, 870, 2240],
  i: [270, 2290, 3010],
  a: [640, 1190, 2390],
};

function rng(seed) {
  let s = (seed >>> 0) || 1;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 4294967296;
  };
}

function lerp(a, b, t) {
  return a + (b - a) * t;
}

function sampleCurve(points, t) {
  // points: [[t, value], ...] 升序
  if (t <= points[0][0]) return points[0][1];
  for (let i = 1; i < points.length; i++) {
    if (t <= points[i][0]) {
      const [t0, v0] = points[i - 1];
      const [t1, v1] = points[i];
      const k = (t - t0) / Math.max(1e-6, t1 - t0);
      const sm = k * k * (3 - 2 * k);
      return lerp(v0, v1, sm);
    }
  }
  return points[points.length - 1][1];
}

function formantAt(vowelPairs, p) {
  // vowelPairs: [{ t, vowel }] 或 [v1, v2] 两点
  const pts = Array.isArray(vowelPairs) && typeof vowelPairs[0] === 'string'
    ? [{ t: 0, vowel: vowelPairs[0] }, { t: 1, vowel: vowelPairs[1] }]
    : vowelPairs;
  if (p <= pts[0].t) return VOWELS[pts[0].vowel];
  for (let i = 1; i < pts.length; i++) {
    if (p <= pts[i].t) {
      const a = VOWELS[pts[i - 1].vowel];
      const b = VOWELS[pts[i].vowel];
      const k = (p - pts[i - 1].t) / Math.max(1e-6, pts[i].t - pts[i - 1].t);
      return [lerp(a[0], b[0], k), lerp(a[1], b[1], k), lerp(a[2], b[2], k)];
    }
  }
  return VOWELS[pts[pts.length - 1].vowel];
}

function wavBuffer(samples, gain = 1) {
  let peak = 1e-9;
  for (const x of samples) peak = Math.max(peak, Math.abs(x));
  const scale = (0.86 * gain) / peak;
  const n = samples.length;
  const buf = Buffer.alloc(44 + n * 2);
  buf.write('RIFF', 0);
  buf.writeUInt32LE(36 + n * 2, 4);
  buf.write('WAVE', 8);
  buf.write('fmt ', 12);
  buf.writeUInt32LE(16, 16);
  buf.writeUInt16LE(1, 20);
  buf.writeUInt16LE(1, 22);
  buf.writeUInt32LE(SR, 24);
  buf.writeUInt32LE(SR * 2, 28);
  buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34);
  buf.write('data', 36);
  buf.writeUInt32LE(n * 2, 40);
  for (let i = 0; i < n; i++) {
    const v = Math.max(-1, Math.min(1, samples[i] * scale));
    buf.writeInt16LE(Math.round(v * 32767), 44 + i * 2);
  }
  return buf;
}

/**
 * 共振峰人声合成：声门脉冲源 + 气声 + 3 个时变共振峰 + 包络。
 */
function synthVoice(profile, opts, seed) {
  const rand = rng(seed);
  const { f0, fs, breath, oq, rough, vib, vibRate } = profile;
  const { dur, vowels, pitch, attack = 0.035, release = 0.12, envHold = 0.7, breathScale = 1 } = opts;
  const n = Math.floor(SR * dur);
  const out = new Float64Array(n);

  // 共振峰滤波器状态
  const ys = [[0, 0], [0, 0], [0, 0]];
  const amps = [1.0, 0.55, 0.22];
  const bws = [75 * fs, 105 * fs, 150 * fs];
  let a1 = [0, 0, 0];
  let a2 = [0, 0, 0];

  let phase = 0;
  let prevFlow = 0;
  let noiseLp = 0;
  const scratch = new Float64Array(n); // 共振峰输入

  // 1) 声门源 + 气声
  for (let i = 0; i < n; i++) {
    const t = i / n;
    const time = i / SR;
    // 包络：attack / sustain / release
    let env;
    const atk = Math.max(1, attack * SR);
    const rel = Math.max(1, release * SR);
    if (i < atk) env = Math.pow(i / atk, 1.5);
    else if (i > n - rel) env = Math.pow((n - i) / rel, 1.6);
    else env = 1;
    // 轻微的中间衰减，让声音不僵
    env *= lerp(1.0, envHold, Math.pow(t, 1.2));

    const pMul = sampleCurve(pitch, t);
    let fNow = f0 * pMul;
    // 颤音 + 抖动
    fNow *= 1 + vib * Math.sin(2 * Math.PI * vibRate * time + seed * 0.37);
    fNow *= 1 + rough * 0.35 * Math.sin(2 * Math.PI * 27.5 * time + 0.7);
    fNow *= 1 + (rand() - 0.5) * 0.008;

    phase += fNow / SR;
    let flow = 0;
    if (phase >= 1) {
      phase -= Math.floor(phase);
      // 每个周期给一点抖动
      phase += (rand() - 0.5) * 0.004;
    }
    const p = phase;
    if (p < oq) {
      flow = Math.pow(Math.sin(Math.PI * p / oq), 2.0);
    }
    // 类似声门波的微分（高通），加一点粗糙度
    let src = (flow - prevFlow) * 8.0;
    prevFlow = flow;
    if (rough > 0) {
      src += (rand() - 0.5) * rough * 0.06 * env;
    }

    // 气声：白噪声低通
    const wn = rand() * 2 - 1;
    noiseLp += 0.35 * (wn - noiseLp);
    const asp = noiseLp * breath * breathScale * (0.6 + 0.8 * (1 - p)) * 1.4;

    scratch[i] = (src + asp) * env;
  }

  // 2) 时变共振峰滤波（每 64 样本更新一次系数）
  for (let i = 0; i < n; i++) {
    if (i % 64 === 0) {
      const p = i / Math.max(1, n - 1);
      const F = formantAt(vowels, p);
      for (let k = 0; k < 3; k++) {
        const f = Math.max(120, Math.min(SR * 0.45, F[k] * fs));
        const bw = bws[k];
        const r = Math.exp(-Math.PI * bw / SR);
        const c = 2 * Math.PI * f / SR;
        a1[k] = 2 * r * Math.cos(c);
        a2[k] = -r * r;
      }
      // 气声的形态随元音走：张口的音更亮
      const glottal = formantAt(vowels, p);
      const bright = glottal[0] / 730;
      amps[0] = 1.0;
      amps[1] = 0.5 + 0.15 * bright;
      amps[2] = 0.18 + 0.12 * bright;
    }
    const x = scratch[i];
    let y = 0;
    for (let k = 0; k < 3; k++) {
      const s = ys[k];
      const nv = x * (1 - Math.exp(-Math.PI * bws[k] / SR)) * 2.2 + a1[k] * s[0] + a2[k] * s[1];
      s[1] = s[0];
      s[0] = nv;
      y += nv * amps[k];
    }
    out[i] = y;
  }

  // 3) 首尾 5ms 去咔哒
  const fade = Math.floor(SR * 0.005);
  for (let i = 0; i < fade && i < n; i++) {
    const g = i / fade;
    out[i] *= g;
    out[n - 1 - i] *= g;
  }
  return out;
}

const VOICES = {
  villager: { f0: 110, fs: 1.0, breath: 0.05, oq: 0.62, rough: 0.0, vib: 0.008, vibRate: 4.6 },
  woman: { f0: 208, fs: 1.14, breath: 0.04, oq: 0.58, rough: 0.0, vib: 0.007, vibRate: 5.2 },
  elder: { f0: 96, fs: 0.96, breath: 0.13, oq: 0.66, rough: 0.22, vib: 0.012, vibRate: 4.2 },
  potter: { f0: 150, fs: 1.05, breath: 0.07, oq: 0.6, rough: 0.03, vib: 0.006, vibRate: 4.9 },
  warrior: { f0: 122, fs: 0.97, breath: 0.08, oq: 0.6, rough: 0.1, vib: 0.006, vibRate: 4.5 },
  chief: { f0: 102, fs: 0.98, breath: 0.05, oq: 0.6, rough: 0.02, vib: 0.006, vibRate: 4.2 },
  child: { f0: 295, fs: 1.28, breath: 0.04, oq: 0.57, rough: 0.0, vib: 0.006, vibRate: 5.8 },
};

const AMBIENT_VOWELS = {
  villager: [['schwa', 'a'], ['o', 'schwa']],
  woman: [['e', 'open'], ['open', 'e']],
  elder: [['o', 'a'], ['schwa', 'o']],
  potter: [['a', 'e'], ['e', 'a']],
  warrior: [['schwa', 'a'], ['o', 'a']],
  chief: [['o', 'open'], ['schwa', 'o']],
  child: [['open', 'e'], ['e', 'i']],
};
const AMBIENT_DUR = {
  villager: [0.36, 0.3],
  woman: [0.32, 0.28],
  elder: [0.48, 0.42],
  potter: [0.3, 0.26],
  warrior: [0.26, 0.24],
  chief: [0.44, 0.38],
  child: [0.24, 0.21],
};
const AMBIENT_PITCH = {
  villager: [[0, 1.03], [0.3, 0.99], [1, 0.86]],
  woman: [[0, 1.06], [0.35, 1.0], [1, 0.88]],
  elder: [[0, 0.98], [0.4, 0.93], [1, 0.8]],
  potter: [[0, 1.04], [0.4, 1.0], [1, 0.9]],
  warrior: [[0, 1.06], [0.2, 1.0], [1, 0.84]],
  chief: [[0, 1.0], [0.4, 0.97], [1, 0.86]],
  child: [[0, 0.96], [0.35, 1.16], [1, 1.0]],
};

const sounds = [];

let seed = 1000;
for (const [key, profile] of Object.entries(VOICES)) {
  for (let v = 0; v < 2; v++) {
    const samples = synthVoice(
      profile,
      {
        dur: AMBIENT_DUR[key][v],
        vowels: AMBIENT_VOWELS[key][v],
        pitch: AMBIENT_PITCH[key],
        attack: 0.045,
        release: 0.14,
        envHold: 0.72,
        breathScale: 1.0,
      },
      seed++
    );
    sounds.push({ name: `${key}_ambient_${v + 1}`, samples });
  }
  // hurt：急促张口，音高先冲高再落
  sounds.push({
    name: `${key}_hurt`,
    samples: synthVoice(
      profile,
      {
        dur: key === 'elder' ? 0.44 : 0.34,
        vowels: [{ t: 0, vowel: 'e' }, { t: 0.3, vowel: 'open' }, { t: 1, vowel: 'schwa' }],
        pitch: [[0, 1.32], [0.14, 1.12], [0.5, 0.98], [1, 0.8]],
        attack: 0.014,
        release: 0.16,
        envHold: 0.68,
        breathScale: 1.6,
      },
      seed++
    ),
  });
  // death：漏气的长音，往下掉
  sounds.push({
    name: `${key}_death`,
    samples: synthVoice(
      profile,
      {
        dur: key === 'elder' ? 0.95 : key === 'child' ? 0.62 : 0.8,
        vowels: [{ t: 0, vowel: 'o' }, { t: 0.55, vowel: 'open' }, { t: 1, vowel: 'u' }],
        pitch: [[0, 1.06], [0.28, 0.94], [1, 0.5]],
        attack: 0.02,
        release: 0.34,
        envHold: 0.6,
        breathScale: 1.9,
      },
      seed++
    ),
  });
}

// ---------------- 岗位干活声 ----------------
function noiseBurst(rand, n, lpCoef) {
  const out = new Float64Array(n);
  let s = 0;
  for (let i = 0; i < n; i++) {
    const w = rand() * 2 - 1;
    s += lpCoef * (w - s);
    out[i] = s;
  }
  return out;
}
function addEnv(out, start, len, fn) {
  for (let i = 0; i < len; i++) {
    const k = i / len;
    out[start + i] += fn(k, i);
  }
}
function synthWork(kind, seedNum) {
  const rand = rng(seedNum);
  const dur = kind === 'grindstone' ? 0.7 : 0.3;
  const n = Math.floor(SR * dur);
  const out = new Float64Array(n);
  const hitLen = Math.floor(SR * 0.16);

  const thump = (start, freq, decay, amp) => {
    addEnv(out, start, hitLen, (k, i) => {
      const t = i / SR;
      return Math.sin(2 * Math.PI * freq * t) * Math.exp(-t / decay) * amp;
    });
  };
  const knock = (start, f1, f2, noiseLp, amp) => {
    const nb = noiseBurst(rand, hitLen, noiseLp);
    addEnv(out, start, hitLen, (k, i) => {
      const t = i / SR;
      const body = Math.sin(2 * Math.PI * f1 * t) * Math.exp(-t / 0.035) * 0.6
        + Math.sin(2 * Math.PI * f2 * t) * Math.exp(-t / 0.018) * 0.35;
      return (body + nb[i] * Math.exp(-t / 0.012) * 1.4) * amp;
    });
  };

  if (kind === 'mortar') {
    // 石臼捣谷：闷的石头闷响 + 一点谷粒摩擦
    thump(0, 95, 0.05, 1.0);
    knock(0, 420, 780, 0.12, 0.6);
  } else if (kind === 'loom') {
    // 织机：木梭两下咔哒 + 织线轻响
    knock(0, 720, 1500, 0.25, 0.8);
    knock(Math.floor(SR * 0.085), 920, 1900, 0.3, 0.55);
  } else if (kind === 'grindstone') {
    // 磨石：有节奏的粗砺摩擦
    const nb = noiseBurst(rand, n, 0.22);
    for (let i = 0; i < n; i++) {
      const t = i / SR;
      const stroke = 0.55 + 0.45 * Math.sin(2 * Math.PI * 5.4 * t - 0.5);
      const env = Math.min(1, i / (SR * 0.04)) * Math.min(1, (n - i) / (SR * 0.12));
      out[i] += nb[i] * stroke * env * 1.2
        + Math.sin(2 * Math.PI * 92 * t) * 0.12 * stroke * env
        + Math.sin(2 * Math.PI * 1840 * t) * 0.03 * stroke * env * (rand() > 0.5 ? 1 : -1);
    }
  } else if (kind === 'pottery') {
    // 拍陶泥：低闷的拍击 + 湿泥的噗声
    thump(0, 120, 0.045, 0.9);
    const nb = noiseBurst(rand, hitLen, 0.08);
    addEnv(out, 0, hitLen, (k, i) => {
      const t = i / SR;
      return nb[i] * Math.exp(-t / 0.03) * 1.6;
    });
  } else if (kind === 'carpentry') {
    // 木工劈凿：尖锐的木质爆破
    knock(0, 310, 920, 0.55, 1.0);
    const nb = noiseBurst(rand, hitLen, 0.7);
    addEnv(out, 0, hitLen, (k, i) => {
      const t = i / SR;
      return nb[i] * Math.exp(-t / 0.009) * 0.9;
    });
  }

  const fade = Math.floor(SR * 0.004);
  for (let i = 0; i < fade && i < n; i++) {
    out[i] *= i / fade;
    out[n - 1 - i] *= i / fade;
  }
  return out;
}

for (const kind of ['mortar', 'loom', 'grindstone', 'pottery', 'carpentry']) {
  sounds.push({ name: `work_${kind}`, samples: synthWork(kind, 5000 + kind.length * 17) });
}

// 写 wav → ffmpeg 转 ogg
for (const s of sounds) {
  const wavPath = path.join(tmpDir, `${s.name}.wav`);
  const oggPath = path.join(outDir, `${s.name}.ogg`);
  fs.writeFileSync(wavPath, wavBuffer(s.samples));
  execFileSync(FFMPEG, ['-y', '-loglevel', 'error', '-i', wavPath, '-c:a', 'libvorbis', '-q:a', '4', '-ac', '1', '-ar', String(SR), oggPath]);
  console.log(`wrote ${path.relative(root, oggPath)} (${fs.statSync(oggPath).size} bytes)`);
}
