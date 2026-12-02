package com.lwx.forgeborneodyssey.geology;

/**
 * Phase 4 矿床成因类型。
 */
public enum DepositType {
    /** 斑岩型铜钼矿：花岗岩基顶部，筒状，低品位大储量 */
    PORPHYRY_COPPER,
    /** 矽卡岩型多金属矿：岩基外缘与碳酸盐岩接触带，小体积高品位 Fe-Cu-W */
    SKARN,
    /** 石英脉型金矿：断裂带控制，细长脉状 */
    QUARTZ_VEIN_GOLD,
    /** 条带状铁建造（BIF）：前寒武纪变质基底，薄层状 */
    BANDED_IRON,
    /** 沉积型（层控）铜矿：还原性页岩/粉砂岩层位，透镜状 */
    SEDIMENTARY_COPPER,
    /** VMS 海相火山成因块状硫化物：洋壳玄武岩中，近海底，透镜状 */
    VMS_SULFIDE,
    /** SEDEX 喷流-沉积型铅锌矿：裂谷/被动边缘深水页岩、灰岩层位，层状透镜 */
    SEDEX_PBZN,
    /** 砂矿（锡/金）：河床、滨海砂砾层中的近地表透镜 */
    PLACER,
    /** 煤系：滨海平原/前陆盆地沼泽相的薄层煤线，浅部成层 */
    COAL_SEAM,
    /** 蒸发岩：干旱气候下局限盆地中的岩盐/石膏层 */
    EVAPORITE,
    /** 油页岩：深水还原页岩层，含干酪根，层状 */
    OIL_SHALE,
    /** 骨料矿集：河道/滨岸砂砾层中的建筑用砂砾透镜（松散的，未成岩） */
    AGGREGATE
}
