package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;

/**
 * Shared lazily-built blueprint for the Xia capital. The same pure-Java layout is used by the
 * structure piece at world generation and by the offline preview dumper, so what is rendered in
 * tools/dev and what appears in game cannot drift apart.
 *
 * <p>Horizontal coordinate range: x,z in [-285, 285]. Vertical range: y in [-8, 48], where y=0 is
 * the surface block column (the old "G" level).
 */
public final class XiaCapitalPlanner {
    private XiaCapitalPlanner() {}

    public static final int RADIUS = 285;
    public static final int MIN_Y = -8;
    public static final int MAX_Y = 48;
    public static final int SIZE_XZ = RADIUS * 2 + 1;
    public static final int SIZE_Y = MAX_Y - MIN_Y + 1;

    // Builders share the roof audit list. Serialize builds and bound retained grids (~35 MiB each).
    private static final java.util.Map<Long, XiaBlueprint> CACHE =
            new java.util.LinkedHashMap<>(4, 0.75f, true);
    private static volatile XiaBlueprintQA.Report lastQaReport;

    public static XiaBlueprint blueprint() {
        return blueprint(XiaCapitalLayout.SEED);
    }

    public static synchronized XiaBlueprint blueprint(long seed) {
        XiaBlueprint bp = CACHE.get(seed);
        if (bp == null) {
            bp = buildBlueprint(seed);
            if (CACHE.size() >= 2) CACHE.remove(CACHE.keySet().iterator().next());
            CACHE.put(seed, bp);
        }
        return bp;
    }

    public static XiaBlueprint buildBlueprint() {
        return buildBlueprint(XiaCapitalLayout.SEED);
    }

    public static synchronized XiaBlueprint buildBlueprint(long seed) {
        XiaBlueprintQA.reset();
        XiaBlueprint bp = new XiaBlueprint(-RADIUS, MIN_Y, -RADIUS, SIZE_XZ, SIZE_Y, SIZE_XZ);
        XiaTerrain.build(bp);
        PalaceBuilder.build(bp);
        OuterCityBuilder.build(bp, seed);
        StoneCourt.trimLane(bp);
        HomeRow.build(bp);
        HomeCourt.build(bp);
        HomeWest.build(bp);
        FarmCourt.build(bp);
        NorthRites.build(bp);
        CityLanes.build(bp);
        OuterRenewal.build(bp);
        CityPlan.build(bp);
        XiaTerrain.westPath(bp);
        CapitalFinishes.build(bp);
        CityDetails.joints(bp);
        HouseLighting.install(bp);
        CapitalFinishes.lighting(bp);
        CityDetails.pairMats(bp);
        GateLayout.install(bp);
        CapitalRepairs.apply(bp);
        lastQaReport = XiaBlueprintQA.run(bp);
        // 不可见的功能方块放在 QA 之后：它们不参与建筑立面/屋面检验，但随同一份蓝图进存档。
        XiaCapitalPopulation.placeCores(bp);
        return bp;
    }

    public static XiaBlueprintQA.Report lastQaReport() {
        return lastQaReport;
    }
}
