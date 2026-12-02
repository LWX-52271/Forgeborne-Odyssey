package com.lwx.forgeborneodyssey.geology;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Phase 3 调试输出：`/forgeodyssey geo info` 显示当前位置的构造域、侵入体与变质级。
 * 仅用于开发/验收，不参与世界生成。
 */
public final class GeoDebug {

    private GeoDebug() {}

    public static String describe(ServerLevel level, BlockPos pos) {
        long seed = level.getServer().overworld().getSeed();
        int x = pos.getX();
        int z = pos.getZ();
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int oceanFloorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);

        CachedColumn cached = GeoStrataReplacer.buildColumn(x, z, surfaceY, oceanFloorY, seed);
        float depth = surfaceY - pos.getY();
        float grade = Metamorphism.grade(cached.metamorphicCore, depth);
        String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        String deposit = OreDeposits.describe(level.getChunk(x >> 4, z >> 4), seed);

        return "Geo: " + cached.domain
            + " | surfaceY=" + surfaceY
            + " floor=" + oceanFloorY
            + " depth=" + Math.round(depth)
            + " | " + describeIntrusion(cached.intrusion, x, z, surfaceY)
            + " | core=" + fmt(cached.metamorphicCore)
            + " grade=" + fmt(grade)
            + " | structure=" + describeStructure(x, pos.getY(), z, cached, seed)
            + " | block=" + block
            + " | deposit=" + deposit;
    }

    /** Phase 8-0：地层倾角 / 隆起量 / 断层（含断层面随深度的法向位移）。 */
    private static String describeStructure(int x, int y, int z, CachedColumn cached, long seed) {
        float fold = GeoStructure.computeFoldOffset(x, z, cached.style, seed, cached.domain);
        float dipOffset = GeoStructure.computeDipOffset(x, z, cached.style, seed, cached.domain);
        FaultResult fault = GeoStructure.computeFaultEffect(x, y, z, seed);
        String faultInfo = fault.inDamageZone()
            ? "faultZone(breccia=" + fault.brecciaRock() + ")"
            : (Math.abs(fault.verticalOffset()) < 0.5f
                ? "fault=none"
                : "fault(throw=" + Math.round(fault.verticalOffset()) + ")");
        return "dip=" + fmt(cached.style.dipDegrees()) + "°"
            + " az=" + Math.round(Math.toDegrees(cached.style.dipAzimuth())) + "°"
            + " fold=" + fmt(fold)
            + " dipOff=" + fmt(dipOffset)
            + " " + faultInfo;
    }

    private static String describeIntrusion(IntrusionProfile profile, int x, int z, int surfaceY) {
        if (profile == null) return "intrusion=none";
        return switch (profile.type) {
            case BATHOLITH -> {
                float dx = (x - profile.centerX) / profile.radiusX;
                float dz = (z - profile.centerZ) / profile.radiusZ;
                float hd = (float)Math.sqrt(dx * dx + dz * dz);
                yield "intrusion=BATHOLITH(hd=" + fmt(hd)
                    + ", roofY=" + Math.round(surfaceY - profile.roofDepth)
                    + ", body=" + profile.bodyRock + ")";
            }
            case DIKE -> "intrusion=DIKE(dist=" + fmt(profile.dikeDistance)
                + ", half=" + fmt(profile.dikeHalfWidth)
                + ", body=" + profile.bodyRock + ")";
            case SILL -> "intrusion=SILL(y=" + Math.round(profile.sillY)
                + ", half=" + fmt(profile.sillHalfThickness)
                + ", body=" + profile.bodyRock + ")";
        };
    }

    private static String fmt(float v) {
        return String.format("%.2f", v);
    }
}
