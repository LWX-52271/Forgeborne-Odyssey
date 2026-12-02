package com.lwx.forgeborneodyssey.geology;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * 地质导览：为调试/拍摄提供「传送到最近的地质现象 + 一键切成剖面」的能力。
 * <p>
 * 全部数据由 (worldSeed, 坐标) 确定性推导，不读写任何存档数据；
 * {@link #reveal} 会真实挖掘方块（不可撤销），只应在取景用的创造世界使用。
 */
public final class GeoTour {

    /** 一次导览的结果：目标位置、建议朝向（度）、人类可读的标签。 */
    public record Site(BlockPos pos, float yaw, String label) {}

    private static final int FAULT_GRID = 256;
    private static final int FAULT_SEARCH_CELLS = 4;

    private GeoTour() {}

    // ------------------------------------------------------------------
    // 找目标
    // ------------------------------------------------------------------

    /** 最近的断层（在其中心点地表）。剖面朝向自动垂直于断层走向。 */
    public static Site nearestFault(ServerLevel level, BlockPos from) {
        long seed = level.getServer().overworld().getSeed();
        int gx = Math.floorDiv(from.getX(), FAULT_GRID);
        int gz = Math.floorDiv(from.getZ(), FAULT_GRID);

        Fault best = null;
        double bestDist = Double.MAX_VALUE;
        for (int ox = -FAULT_SEARCH_CELLS; ox <= FAULT_SEARCH_CELLS; ox++) {
            for (int oz = -FAULT_SEARCH_CELLS; oz <= FAULT_SEARCH_CELLS; oz++) {
                List<Fault> faults = FaultGrid.getFaultsAt(
                    (gx + ox) * FAULT_GRID + FAULT_GRID / 2,
                    (gz + oz) * FAULT_GRID + FAULT_GRID / 2, seed);
                for (Fault f : faults) {
                    double d = Math.hypot(f.centerX() - from.getX(), f.centerZ() - from.getZ());
                    if (d < bestDist) {
                        bestDist = d;
                        best = f;
                    }
                }
            }
        }
        if (best == null) return null;

        int x = Math.round(best.centerX());
        int z = Math.round(best.centerZ());
        int sy = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        // 走向 strike 即方位角：yaw 取 strike 时玩家视线正好垂直于断层面
        float yaw = (float) Math.toDegrees(best.strike());
        String label = "fault " + best.type()
            + " throw=" + Math.round(best.displacement())
            + " dip=" + Math.round(best.dipAngle()) + "°"
            + " zone=" + Math.round(best.zoneWidth());
        return new Site(new BlockPos(x, sy + 1, z), yaw, label);
    }

    /** 最近的岩基（其中心点地表）；roofY 给出顶板高度，方便直接判断能不能挖到。 */
    public static Site nearestBatholith(ServerLevel level, ServerPlayer player) {
        long seed = level.getServer().overworld().getSeed();
        BlockPos from = player.blockPosition();
        float viewYaw = player.getYRot();
        List<Intrusions.BatholithCell> cells = Intrusions.batholithCells(from.getX(), from.getZ(), seed, 2);

        Site best = null;
        double bestDist = Double.MAX_VALUE;
        for (Intrusions.BatholithCell c : cells) {
            int x = Math.round(c.cx());
            int z = Math.round(c.cz());
            TectonicDomain domain = GeoTectonics.computeDomain(x, z, seed);
            if (domain != TectonicDomain.OROGENIC_BELT && domain != TectonicDomain.VOLCANIC_ARC) continue;

            float roofDepth = c.roofDepth();
            if (domain == TectonicDomain.VOLCANIC_ARC) roofDepth *= 0.65f;
            int sy = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            int roofY = Math.round(sy - roofDepth);
            if (roofY < level.getMinBuildHeight() + 8) continue; // 顶板沉到基岩以下，挖不到接触带

            double d = Math.hypot(x - from.getX(), z - from.getZ());
            if (d < bestDist) {
                bestDist = d;
                String label = "batholith " + domain
                    + " roofY=" + roofY
                    + " r=" + Math.round(c.rx()) + "x" + Math.round(c.rz());
                best = new Site(new BlockPos(x, sy + 1, z), viewYaw, label);
            }
        }
        return best;
    }

    /** 最近的岩脉（dike）或岩床（sill）；返回其所在列的地表。 */
    public static Site nearestIntrusion(ServerLevel level, ServerPlayer player, boolean dike) {
        long seed = level.getServer().overworld().getSeed();
        BlockPos from = player.blockPosition();
        Site best = null;
        double bestDist = Double.MAX_VALUE;
        for (int ring = 8; ring <= 384; ring += 8) {
            for (int a = 0; a < 24; a++) {
                double ang = a * Math.PI * 2 / 24;
                int x = from.getX() + (int) Math.round(Math.cos(ang) * ring);
                int z = from.getZ() + (int) Math.round(Math.sin(ang) * ring);
                int sy = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                TectonicDomain domain = GeoTectonics.computeDomain(x, z, seed);
                IntrusionProfile p = Intrusions.compute(x, z, sy, domain, seed);
                if (p == null) continue;
                boolean isDike = p.type == IntrusionProfile.Type.DIKE;
                if (isDike != dike) continue;

                double d = Math.hypot(x - from.getX(), z - from.getZ());
                if (d < bestDist) {
                    bestDist = d;
                    String label = dike
                        ? "dike half=" + String.format("%.1f", p.dikeHalfWidth) + " body=" + p.bodyRock
                        : "sill y=" + Math.round(p.sillY) + " half=" + String.format("%.1f", p.sillHalfThickness);
                    // 岩脉剖面必须垂直于其走向才看得到那根「线」
                    float yaw = dike
                        ? (float) Math.toDegrees(
                            GeoNoise.perlinNoise(x * 0.0015, z * 0.0015, seed + 0xD1CFL) * Math.PI)
                        : player.getYRot();
                    best = new Site(new BlockPos(x, sy + 1, z), yaw, label);
                }
            }
            if (best != null) break;
        }
        return best;
    }

    // ------------------------------------------------------------------
    // 切剖面
    // ------------------------------------------------------------------

    /**
     * 以玩家位置为锚点，沿玩家朝向切出一面竖直剖面。
     *
     * @param width  剖面宽度（格）
     * @param depth  挖除厚度（格），取 3–6 便于站人和打光
     * @param height 向下深度；<= 0 表示一直挖到基岩
     * @return 被移除的方块数
     */
    public static int reveal(ServerLevel level, ServerPlayer player, int width, int depth, int height) {
        BlockPos base = player.blockPosition();
        float yaw = player.getYRot();
        double rad = Math.toRadians(yaw);
        double vx = -Math.sin(rad);
        double vz = Math.cos(rad);

        int fx;
        int fz;
        if (Math.abs(vx) >= Math.abs(vz)) {
            fx = vx >= 0 ? 1 : -1;
            fz = 0;
        } else {
            fx = 0;
            fz = vz >= 0 ? 1 : -1;
        }
        int rx = -fz;
        int rz = fx;

        int half = Math.max(1, width / 2);
        int top = base.getY() + 2;
        int bottom = height > 0
            ? Math.max(level.getMinBuildHeight() + 1, base.getY() - height)
            : level.getMinBuildHeight() + 1;

        int removed = 0;
        for (int i = 1; i <= depth; i++) {
            for (int j = -half; j <= half; j++) {
                int x = base.getX() + fx * i + rx * j;
                int z = base.getZ() + fz * i + rz * j;
                for (int y = top; y >= bottom; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        removed++;
                    }
                }
            }
        }

        moveToView(level, player, base, fx, fz, width);
        return removed;
    }

    /** 把玩家挪到剖面正前方的观察位，俯视整面岩壁。 */
    public static void moveToView(ServerLevel level, ServerPlayer player, BlockPos base,
                                  int fx, int fz, int width) {
        double dist = Math.max(10.0, width * 0.42);
        double oy = base.getY() + Math.max(6.0, width * 0.22);
        double ox = base.getX() - fx * dist;
        double oz = base.getZ() - fz * dist;

        BlockPos stand = new BlockPos((int) Math.floor(ox), (int) Math.floor(oy) - 1, (int) Math.floor(oz));
        if (level.getBlockState(stand).isAir()) {
            level.setBlock(stand, Blocks.GLASS.defaultBlockState(), 2);
        }

        float yaw = player.getYRot();
        player.teleportTo(level, ox, oy, oz, yaw, 34.0f);
    }

    /** 传送到目标地表并按其建议朝向站定。 */
    public static void teleport(ServerLevel level, ServerPlayer player, Site site) {
        player.teleportTo(level, site.pos().getX() + 0.5, site.pos().getY(),
            site.pos().getZ() + 0.5, site.yaw(), 0.0f);
    }
}
