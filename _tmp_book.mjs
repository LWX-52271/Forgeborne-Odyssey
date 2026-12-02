import fs from 'node:fs';

const ZH_P4 = '手持§4弓钻§r对着炉子蓄力点火。$(br2)火生起来只是文火，离化铜还差得远。光靠嘴吹只够化锡：拿§4陶吹管§r对着风口吹，火色最多爬到橙黄就顶住了。$(br2)要化铜，得把风口改成§4陶风管 + 皮囊§r：先潜行拿陶吹管右键风口，把管子插进去；再拿§4接了木管的皮囊§r右键，把它接到管口。之后空手右键炉子就是压一下囊——一口气顶十秒的风，比嘴吹厚得多。$(br2)点火时炉子会报一句：几份料、几块炭、这一炉大概要熬多久。';
const EN_P4 = 'Hold a §4fire drill§r and charge it at the furnace to light it.$(br2)A lit furnace is only a small fire, nowhere near hot enough. Mouth-blowing a §4ceramic blowpipe§r tops out at tin heat: the colour stops climbing at bright orange.$(br2)To melt copper, fit the vent with a §4clay tuyere and a bellows§r: sneak with the blowpipe and right-click the vent to set the tube, then right-click with the §4bellows on its wooden tube§r to lash it on. From then on, right-click the furnace empty-handed to press the bag - one press drives ten seconds of blast, far more than a breath.$(br2)Lighting it reports back: how many charges, how much charcoal, and roughly how long the soak will take.';

const ZH_NEW = '鼓风不是张嘴吹气，是往里灌风。$(br2)§4陶风管§r：一截陶管，插在侧面的鼓风口里，隔开炉气、护住皮囊。$(br2)§4皮囊§r：整张鞣皮缝的囊，一头接着木管，木管插进陶风管。$(br2)用法：潜行拿陶吹管右键风口＝插管；拿接了木管的皮囊右键＝接管；空手右键炉子＝压囊。$(br2)压一下顶十秒的风，想快就多压几下；手一停，火色就往下掉。装上去的两件拆炉时都会还给你。';
const EN_NEW = 'Blast means driving air in, not breathing at it.$(br2)A §4clay tuyere§r is a short clay tube set into the vent on the side: it keeps the furnace gas in and the bellows out of the fire.$(br2)A §4bellows§r is a sewn hide bag with a wooden tube that pushes into the tuyere.$(br2)To fit: sneak with a ceramic blowpipe and right-click the vent to set the tube; right-click with the tubed bellows to lash it on; right-click the furnace empty-handed to press the bag.$(br2)One press drives ten seconds of blast - press again for more, and the colour starts falling the moment you stop. Both fittings are returned when the furnace is broken.';

const ZH_P9 = '熔剂不是能不能出铜的门槛，只决定这一炉能捞回几成：不放熔剂，矿里的脉石自己也能造一点渣，一半的铜能聚成锭，另一半黏在渣里只能扫成铜粒、再回锅重化。$(br2)四份料一份熔剂是正好的量——放够了铜全进锭；放不到这个数，回收率就按比例往下掉。$(br2)放太多（超过四份料两份），渣多得离谱，白白拖慢这一炉。';
const EN_P9 = 'Flux is not a gate on whether copper comes out at all - it sets how much of it you keep. With no flux the ore still makes a little slag of its own: half the copper pools into ingots and the other half stays in the slag as prills you have to sweep out and melt again.$(br2)One portion per four of ore is the right amount - that recovers all of it; less than that and the recovery falls off in step.$(br2)Overdo it (more than two portions per four of ore) and the slag piles up absurdly, slowing the whole charge for nothing.';

const ZH_P15 = '看下去多少料：铜、锡、铅都算数，锡和铅不会再白送。$(br2)熔剂决定铜的回收率：放足了（四份料一份）铜全进锭，不放只有一半能聚成锭，剩下的裹在渣里成铜粒，捞出来还能回锅。$(br2)一口埚最多化出十二锭，多下的料化不开，全留在渣里。$(br2)炼好的锡锭、铅锭也能回炉：一块粗锡锭抵两单位锡料，一块粗铅锭抵一份铅焙砂——炼错了不至于砸手里。$(br2)青铜器单独回炉，成色不变，只是每十块要烧掉三块（氧化、裹渣、粘埚壁）；跟新料一起下锅时只折成碎铜料算，锡铅砷全进渣。回炉照样要装埚——没埚化不开，件原样还你；火没烧到火候就灭了，件也原样还你，只有真化开的那一炉才计损耗。$(br2)火候还跟着料量走：料越多，熬的时间越长，别拿一炉八份的时间去套一炉一份。';
const EN_P15 = 'The output follows what you loaded: copper, tin and lead all count, and tin and lead are no longer given away free.$(br2)Flux sets the copper recovery: with enough (one portion per four of ore) all of it becomes ingots; with none, only half pools up and the rest is trapped in the slag as prills you can sweep out and melt again.$(br2)One crucible yields at most twelve ingots per heat; anything beyond that stays in the slag.$(br2)Finished tin and lead ingots can go back in as well: one crude tin ingot counts as two units of tin feed, one crude lead ingot as one portion of roasted lead.$(br2)Melt bronze scrap on its own and the alloy is unchanged, only three pieces in ten burn away (oxidation, slag, and what sticks to the crucible wall). Thrown in with a fresh charge it counts only as broken copper, and the tin, lead and arsenic go to the slag.$(br2)Scrap still needs a crucible: without one it cannot melt, and the pieces are handed back as they were. Let the fire die before the soak is done and the pieces come back too - the three-in-ten loss only applies to a heat that actually melted.$(br2)The heat also follows the load: more charge needs a longer soak, so do not time an eight-part heat like a single-part one.';

function patch(lang, p4, np, p9, p15) {
  const p = `src/main/resources/data/forgeborneodyssey/patchouli_books/tutorial_guide/${lang}/entries/smelting_furnace.json`;
  const d = JSON.parse(fs.readFileSync(p, 'utf8'));
  d.pages[4].text = p4;
  d.pages.splice(5, 0, np);
  d.pages[10].text = p9;   // 原 9 后移一位
  d.pages[16].text = p15;  // 原 15 后移一位
  fs.writeFileSync(p, JSON.stringify(d, null, 2) + '\n');
  console.log(lang, 'pages', d.pages.length);
}

patch('zh_cn', ZH_P4, { type: 'patchouli:text', title: '陶风管与皮囊', text: ZH_NEW }, ZH_P9, ZH_P15);
patch('en_us', EN_P4, { type: 'patchouli:text', title: 'Clay Tuyere and Bellows', text: EN_NEW }, EN_P9, EN_P15);
