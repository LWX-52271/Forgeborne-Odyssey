package com.lwx.forgeborneodyssey.geology;

import java.util.List;

import static com.lwx.forgeborneodyssey.geology.RockClass.*;

public final class StratigraphicColumns {
    private StratigraphicColumns() {}

    // ============================================================
    // 说明：标称厚度按"世界可见深度"标定。
    // 主世界地表到基岩只有 surfaceY - (-64) ≈ 134 格，而原设计的灰岩 400 格、
    // 页岩 300 格，玩家一辈子只能看到最上面 1–2 层，整片整片地同一颜色，
    // 深部的石英岩/片麻岩/大理岩永不出露。现在每根柱的**非基底部分**合计约
    // 110 格，基底填满其余深度：整根层序都在可见范围内，矿体也能按层位赋存。
    // ============================================================

    // ============================================================
    // A组：地台型序列（克拉通/PLATFORM）—— 稳定沉积环境
    // ============================================================

    public static final List<StratigraphicUnit> PLATFORM_NORTH_CHINA = List.of(
        new StratigraphicUnit("quaternary_loess", SANDSTONE, SILTSTONE, 0.2f, 2, 0.3f, DepositionalEnvironment.AEOLIAN, "第四纪黄土覆盖"),
        new StratigraphicUnit("permian_sandstone", SANDSTONE, SHALE, 0.3f, 11, 0.3f, DepositionalEnvironment.FLUVIAL, "二叠纪河流相：砂岩夹页岩"),
        new StratigraphicUnit("carboniferous_coal", SHALE, SANDSTONE, 0.2f, 15, 0.3f, DepositionalEnvironment.DELTAIC, "石炭纪三角洲：页岩夹煤层"),
        new StratigraphicUnit("ordovician_lst", LIMESTONE, DOLOMITE, 0.1f, 38, 0.4f, DepositionalEnvironment.SHALLOW_MARINE, "奥陶纪浅海灰岩"),
        new StratigraphicUnit("cambrian_shale", SHALE, LIMESTONE, 0.1f, 28, 0.3f, DepositionalEnvironment.DEEP_MARINE, "寒武纪深海页岩"),
        new StratigraphicUnit("sinian_quartzite", QUARTZITE, SANDSTONE, 0.1f, 19, 0.2f, DepositionalEnvironment.COASTAL, "震旦纪滨岸石英砂岩"),
        new StratigraphicUnit("basement_gneiss", GNEISS, null, 0f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "太古宙基底：片麻岩", true, UnconformityType.NONCONFORMITY)
    );

    public static final List<StratigraphicUnit> PLATFORM_SOUTH_CHINA = List.of(
        new StratigraphicUnit("quaternary_cover", SANDSTONE, null, 0f, 1, 0.2f, DepositionalEnvironment.FLUVIAL, "第四纪河流砂砾"),
        new StratigraphicUnit("triassic_lst", LIMESTONE, DOLOMITE, 0.1f, 49, 0.5f, DepositionalEnvironment.REEF, "三叠纪礁灰岩（厚层，岩溶地貌）"),
        new StratigraphicUnit("permian_coal_lst", SHALE, LIMESTONE, 0.2f, 16, 0.3f, DepositionalEnvironment.DELTAIC, "二叠纪含煤页岩与灰岩互层"),
        new StratigraphicUnit("devonian_lst", LIMESTONE, SHALE, 0.1f, 29, 0.3f, DepositionalEnvironment.SHALLOW_MARINE, "泥盆纪浅海灰岩"),
        new StratigraphicUnit("silurian_shale", SHALE, SILTSTONE, 0.2f, 16, 0.3f, DepositionalEnvironment.DEEP_MARINE, "志留纪深海页岩"),
        new StratigraphicUnit("cambrian_basement", SLATE, PHYLLITE, 0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "寒武纪浅变质基底", true, UnconformityType.NONCONFORMITY)
    );

    // ============================================================
    // B组：造山带型序列（OROGENIC_BELT）
    // ============================================================

    public static final List<StratigraphicUnit> OROGENIC_A = List.of(
        new StratigraphicUnit("colluvium", CONGLOMERATE, null, 0f, 1, 0.5f, DepositionalEnvironment.ALLUVIAL_FAN, "崩积物"),
        new StratigraphicUnit("slate_phyllite_zone", SLATE, PHYLLITE, 0.3f, 29, 0.3f, DepositionalEnvironment.BASEMENT, "低级变质带：板岩-千枚岩"),
        new StratigraphicUnit("schist_zone", SCHIST, QUARTZITE, 0.1f, 37, 0.3f, DepositionalEnvironment.BASEMENT, "中级变质带：片岩"),
        new StratigraphicUnit("gneiss_zone", GNEISS, AMPHIBOLITE, 0.1f, 44, 0.2f, DepositionalEnvironment.BASEMENT, "高级变质带：片麻岩", true, UnconformityType.ANGULAR),
        new StratigraphicUnit("granulite_basement", GRANULITE, null, 0f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "麻粒岩基底")
    );

    public static final List<StratigraphicUnit> OROGENIC_B = List.of(
        new StratigraphicUnit("molasse_conglom", CONGLOMERATE, SANDSTONE, 0.2f, 15, 0.4f, DepositionalEnvironment.ALLUVIAL_FAN, "磨拉石砾岩"),
        new StratigraphicUnit("molasse_sandstone", SANDSTONE, SHALE, 0.2f, 23, 0.3f, DepositionalEnvironment.FLUVIAL, "磨拉石砂岩"),
        new StratigraphicUnit("flysch_shale", SHALE, SILTSTONE, 0.3f, 45, 0.3f, DepositionalEnvironment.DEEP_MARINE, "复理石页岩"),
        new StratigraphicUnit("meta_carbonate", MARBLE, SCHIST, 0.1f, 30, 0.3f, DepositionalEnvironment.BASEMENT, "变质碳酸盐（大理岩+片岩）"),
        new StratigraphicUnit("basement_gneiss", GNEISS, GRANITE, 0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "结晶基底", true, UnconformityType.NONCONFORMITY)
    );

    // ============================================================
    // C组：大陆裂谷型序列（CONTINENTAL_RIFT）
    // ============================================================

    public static final List<StratigraphicUnit> RIFT_CONTINENTAL = List.of(
        new StratigraphicUnit("lacustrine_silt", SILTSTONE, SHALE, 0.3f, 20, 0.3f, DepositionalEnvironment.LACUSTRINE, "湖相粉砂岩"),
        new StratigraphicUnit("rift_basalt_upper", BASALT, TUFF, 0.1f, 25, 0.4f, DepositionalEnvironment.VOLCANIC, "裂谷玄武岩（上）"),
        new StratigraphicUnit("rift_conglomerate", CONGLOMERATE, SANDSTONE, 0.2f, 30, 0.3f, DepositionalEnvironment.ALLUVIAL_FAN, "裂谷边缘冲积扇砾岩"),
        new StratigraphicUnit("rift_basalt_lower", BASALT, null, 0f, 37, 0.3f, DepositionalEnvironment.VOLCANIC, "裂谷玄武岩（下）"),
        new StratigraphicUnit("pre_rift_basement", GRANITE, GNEISS, 0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "前裂谷基底", true, UnconformityType.ANGULAR)
    );

    // ============================================================
    // D组：被动大陆边缘型序列（PASSIVE_MARGIN）
    // ============================================================

    public static final List<StratigraphicUnit> PASSIVE_MARGIN_CARBONATE = List.of(
        new StratigraphicUnit("shelf_sand", SANDSTONE, null, 0f, 5, 0.3f, DepositionalEnvironment.COASTAL, "陆棚砂"),
        new StratigraphicUnit("platform_lst", LIMESTONE, DOLOMITE, 0.1f, 82, 0.5f, DepositionalEnvironment.REEF, "台地灰岩（厚层）"),
        new StratigraphicUnit("basal_sandstone", SANDSTONE, CONGLOMERATE, 0.1f, 25, 0.3f, DepositionalEnvironment.COASTAL, "基底砂岩（裂后热沉降）"),
        new StratigraphicUnit("rift_basement", GNEISS, GRANITE, 0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "裂谷期基底", true, UnconformityType.ANGULAR)
    );

    // ============================================================
    // E组：太古宙克拉通序列（SHIELD）—— 绿岩带 + 条带状燧石（BIF 赋矿层）
    // ============================================================

    public static final List<StratigraphicUnit> SHIELD_ARCHEAN = List.of(
        new StratigraphicUnit("shield_regolith", SANDSTONE, SILTSTONE, 0.2f, 2, 0.3f, DepositionalEnvironment.AEOLIAN, "克拉通风化壳"),
        new StratigraphicUnit("greenstone_basalt", BASALT, AMPHIBOLITE, 0.2f, 18, 0.3f, DepositionalEnvironment.VOLCANIC, "绿岩带玄武岩"),
        new StratigraphicUnit("banded_chert", CHERT, QUARTZITE, 0.2f, 25, 0.3f, DepositionalEnvironment.BASEMENT, "条带状燧石（BIF 赋矿层）"),
        new StratigraphicUnit("tonalite_gneiss", GNEISS, GRANITE, 0.2f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "英云闪长质片麻岩")
    );

    // ============================================================
    // F组：洋壳序列（OCEANIC_BASIN）—— 洋中脊 / 深海平原
    // ============================================================

    public static final List<StratigraphicUnit> OCEANIC_CRUST = List.of(
        new StratigraphicUnit("pillow_basalt", BASALT, null, 0f, 21, 0.2f, DepositionalEnvironment.VOLCANIC, "洋壳层2A：枕状玄武岩"),
        new StratigraphicUnit("sheeted_dike_gabbro", GABBRO, BASALT, 0.25f, 42, 0.2f, DepositionalEnvironment.BASEMENT, "席状岩墙杂岩与辉长岩（层3）"),
        new StratigraphicUnit("mantle_peridotite", PERIDOTITE, null, 0f, 999, 0.0f, DepositionalEnvironment.BASEMENT, "地幔橄榄岩")
    );

    public static List<List<StratigraphicUnit>> optionsFor(TectonicDomain domain) {
        return switch (domain) {
            case PLATFORM -> List.of(PLATFORM_NORTH_CHINA, PLATFORM_SOUTH_CHINA);
            case SHIELD -> List.of(SHIELD_ARCHEAN);
            case OROGENIC_BELT -> List.of(OROGENIC_A, OROGENIC_B);
            case CONTINENTAL_RIFT -> List.of(RIFT_CONTINENTAL);
            case PASSIVE_MARGIN -> List.of(PASSIVE_MARGIN_CARBONATE);
            case VOLCANIC_ARC -> List.of(OROGENIC_A);
            case OCEANIC_BASIN -> List.of(OCEANIC_CRUST);
        };
    }
}
