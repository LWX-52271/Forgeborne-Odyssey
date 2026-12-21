const fs = require('fs');
const P = 'D:/mod/1.20.1/forgeborneodyssey';
const j = fs.readFileSync(P + '/src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json', 'utf8');
fs.writeFileSync(P + '/tools/dev/_bbparams.json', JSON.stringify({ path: P + '/src/main/resources/assets/forgeborneodyssey/animations/xia_villager.animation.json', anim: j }));
console.log('params written', j.length);
