// 在 Blockbench 里给自然金属块画两张 16x16 单 tile：土壳 / 天然铜
// 用法：node -e 生成 p_paint_tiles.json 后由 bb.mjs execute_script 执行
// 设计：低对比 2px 团块 + 少量实心石子/铜瘤，避免逐像素噪点被放大成棋盘格
var seed = 20261126;
function rnd() { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; }
function clamp(v) { return Math.max(0, Math.min(255, Math.round(v))); }
function shift(c, d) { return [clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d)]; }
function hex(c) { return "#" + c.map(function (v) { return v.toString(16).padStart(2, "0"); }).join(""); }

var SOIL = [139, 106, 72];
var SOIL_L = [162, 127, 90];
var SOIL_D = [110, 82, 54];
var PEBBLE = [150, 132, 112];
var PEBBLE_D = [116, 101, 84];
var PIT = [82, 61, 42];

var METAL = [176, 104, 54];
var METAL_L = [214, 150, 96];
var METAL_D = [124, 64, 30];
var PATINA = [96, 140, 116];

Texture.all.filter(function (t) { return t.name === "texture"; }).forEach(function (t) { t.remove(); });
var soilTex = Texture.all.find(function (t) { return t.name === "natural_copper_soil"; });
var oreTex = Texture.all.find(function (t) { return t.name === "natural_copper_nugget"; });

function fillClumps(ctx, base, light, dark, clumpChance) {
  for (var y = 0; y < 16; y += 2) {
    for (var x = 0; x < 16; x += 2) {
      var r = rnd();
      var c = base;
      if (r < clumpChance) c = light;
      else if (r > 1 - clumpChance) c = dark;
      c = shift(c, (rnd() - 0.5) * 26);
      ctx.fillStyle = hex(c);
      ctx.fillRect(x, y, 2, 2);
    }
  }
}

soilTex.edit(function (canvas) {
  var ctx = canvas.getContext("2d");
  ctx.imageSmoothingEnabled = false;
  ctx.clearRect(0, 0, 16, 16);
  fillClumps(ctx, SOIL, SOIL_L, SOIL_D, 0.28);

  // 三粒小石子：亮面 + 下侧暗边
  var spots = [[2, 5], [9, 3], [11, 12], [5, 13]];
  for (var i = 0; i < spots.length; i++) {
    var sx = spots[i][0];
    var sy = spots[i][1];
    ctx.fillStyle = hex(PEBBLE);
    ctx.fillRect(sx, sy, 2, 1);
    ctx.fillStyle = hex(shift(PEBBLE, 12));
    ctx.fillRect(sx, sy, 1, 1);
    ctx.fillStyle = hex(PEBBLE_D);
    ctx.fillRect(sx, sy + 1, 2, 1);
  }

  // 两个小凹坑
  var pits = [[6, 9], [13, 6]];
  for (var p = 0; p < pits.length; p++) {
    ctx.fillStyle = hex(PIT);
    ctx.fillRect(pits[p][0], pits[p][1], 2, 1);
    ctx.fillStyle = hex(shift(PIT, 10));
    ctx.fillRect(pits[p][0], pits[p][1] + 1, 1, 1);
  }
  return canvas;
});

oreTex.edit(function (canvas) {
  var ctx = canvas.getContext("2d");
  ctx.imageSmoothingEnabled = false;
  ctx.clearRect(0, 0, 16, 16);
  fillClumps(ctx, METAL, METAL_L, METAL_D, 0.30);

  // 两处棱面高光：左上到右下的短亮线
  var veins = [[1, 3], [8, 9]];
  for (var v = 0; v < veins.length; v++) {
    var vx = veins[v][0];
    var vy = veins[v][1];
    for (var k = 0; k < 5; k++) {
      ctx.fillStyle = hex(shift(METAL_L, 16));
      ctx.fillRect(vx + k, vy + Math.floor(k / 2), 1, 1);
      ctx.fillStyle = hex(METAL_D);
      ctx.fillRect(vx + k, vy + Math.floor(k / 2) + 1, 1, 1);
    }
  }

  // 铜锈点
  var pats = [[12, 2], [4, 11], [14, 10]];
  for (var q = 0; q < pats.length; q++) {
    ctx.fillStyle = hex(PATINA);
    ctx.fillRect(pats[q][0], pats[q][1], 1, 1);
  }
  return canvas;
});

Canvas.updateAll();
return { textures: Texture.all.map(function (t) { return [t.name, t.width, t.height]; }) };
