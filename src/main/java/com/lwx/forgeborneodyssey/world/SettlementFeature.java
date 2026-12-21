package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 聚落：沿着原地形长出来的一圈不规则夯土墙（东/西开两座木构门楼），
 * 墙里保留了缓坡起伏，只把广场、门内、每栋房、工坊院这几块各自压平；
 * 正中是圆形夯土广场和井，房子分居主路两侧、门朝主路，各自落在自己的台地上，
 * 门前用一格一格的土路台阶接到主路；工坊院在垂直于主路的一条轴带里，
 * 没有第五栋房时另一侧轴带是树园，空出来的象限也种树。
 *
 * 只做组织，不复制房屋本身——每栋房子还是各自的模板，这里负责选址、找平、朝向和连接。
 */
public class SettlementFeature extends Feature<NoneFeatureConfiguration> {
    /** 聚落里会用到的 7 种房屋模板（round_deep 进深 17 格，只作散屋，不进聚落）。 */
    private static final String[] SETTLEMENT_TEMPLATES = {
            "square_shallow_pit_house",
            "two_room_pit_house",
            "round_single_chamber_pit_house",
            "rectangular_pit_house_with_hall",
            "raised_platform_house",
            "round_ground_house",
            "gallery_ground_house"
    };

    /** 进深 9 格以内的窄模板，留给第 5 栋的轴心房。 */
    private static final String[] NARROW_TEMPLATES = {
            "square_shallow_pit_house",
            "raised_platform_house"
    };

    /** 整个可写区域半宽（feature 最远能写到 chunk 中心 ±23 格）；墙的最大半径约 21.6。 */
    private static final int REGION = 23;
    /** 轮廓基准半轴：超椭圆 |x/A|^p + |z/A|^p = (1+wobble)^p，四角圆润、边缘带低频率波动。 */
    private static final double OUTLINE_A = 20.8D;
    private static final int PLAZA_RADIUS = 6;      // 圆形夯土广场半径
    private static final int PLAZA_PAD_RADIUS = 7; // 广场压平范围（含外圈草边）
    private static final int GATE_HALF = 2;         // 门洞半宽（净宽 5）
    private static final int QUAD_OFFSET = 11;      // 四象限房基准中心（可再抖动 1 格）
    private static final int AXIS_OFFSET = 12;      // 第 5 栋轴心房沿 z 的基准偏移
    private static final int YARD_S0 = 7;           // 工坊院局部坐标 z=side*7..18，x=±4
    private static final int YARD_S1 = 18;
    private static final int YARD_T = 4;

    /** 旋转后房子在世界里的真实整数占地。 */
    private record Footprint(String name, StructureTemplate template, Rotation rotation, BlockPos pivot, BlockPos corner,
                             Vec3i size, Vec3i rotSize, int minX, int maxX, int minZ, int maxZ,
                             BlockPos door, BlockPos frontLocal, Direction facing) {
    }

    /** 一栋规划好的房子：占地、所在台地高度、门在 canonical 坐标里的位置与朝向。 */
    private record HousePlan(Footprint fp, int minDx, int maxDx, int minDz, int maxDz, int padY,
                             Direction facing, int doorDx, int doorDz) {
    }

    /**
     * canonical 坐标框：主路永远沿 canonical X、两侧门在 ±X，工坊院沿 canonical Z。
     * transposed 时把 (canonical x, canonical z) 映射成世界 (z, x)——也就是把整座聚落转 90°。
     */
    private record Frame(BlockPos center, boolean transposed) {
        BlockPos at(int dx, int dz, int y) {
            return new BlockPos(center.getX() + (transposed ? dz : dx), y,
                    center.getZ() + (transposed ? dx : dz));
        }
    }

    /** 逐列地形高度表：h[dx + REGION][dz + REGION]，被台地找平/修路/墙基实时改写。 */
    private static final class Site {
        final WorldGenLevel level;
        final Frame frame;
        final int[][] h;

        Site(WorldGenLevel level, Frame frame) {
            this.level = level;
            this.frame = frame;
            this.h = new int[2 * REGION + 1][2 * REGION + 1];
        }

        boolean in(int dx, int dz) {
            return dx >= -REGION && dx <= REGION && dz >= -REGION && dz <= REGION;
        }

        int get(int dx, int dz) {
            return h[dx + REGION][dz + REGION];
        }

        void set(int dx, int dz, int y) {
            h[dx + REGION][dz + REGION] = y;
        }
    }

    /** 聚落轮廓：圆角超椭圆 + 若干低频率半径扰动，边界不再是方直的。 */
    private static final class Outline {
        final double p;
        final double ph1;
        final double ph2;
        final double ph3;

        Outline(RandomSource random) {
            this.p = 4.4D + random.nextDouble() * 0.4D;
            this.ph1 = random.nextDouble() * Math.PI * 2.0D;
            this.ph2 = random.nextDouble() * Math.PI * 2.0D;
            this.ph3 = random.nextDouble() * Math.PI * 2.0D;
        }

        double u(double dx, double dz) {
            double x = Math.abs(dx) / OUTLINE_A;
            double z = Math.abs(dz) / OUTLINE_A;
            return Math.pow(Math.pow(x, p) + Math.pow(z, p), 1.0D / p);
        }

        double wobble(double dx, double dz) {
            double th = Math.atan2(dz, dx);
            return 0.018D * Math.sin(2.0D * th + ph1)
                    + 0.012D * Math.sin(3.0D * th + ph2)
                    + 0.006D * Math.sin(5.0D * th + ph3);
        }

        boolean contains(double dx, double dz) {
            return u(dx, dz) <= 1.0D + wobble(dx, dz);
        }
    }

    public SettlementFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        // 世界生成时 level 是 WorldGenRegion，不是 ServerLevel：模板要跟真实 ServerLevel 要，
        // 方块仍写进 level，才能落进当前正在生成的 chunk 区域里
        ServerLevel serverLevel = level.getLevel();

        // 聚落卡在 chunk 正中：feature 的写方块范围是当前 chunk ±1 块（约 48 格宽），
        // 以 chunk 中心为圆心，所有方块都落在 ±23 内
        int centerX = (origin.getX() >> 4) * 16 + 8;
        int centerZ = (origin.getZ() >> 4) * 16 + 8;

        boolean gatesEW = random.nextBoolean();     // true：世界东/西墙开门；false：南/北墙开门
        Frame f = new Frame(new BlockPos(centerX, 0, centerZ), !gatesEW);
        Site site = new Site(level, f);

        // 1. 采样自然地面：不整块推平，只要求区域里没有流体、总坡差 ≤4（保留起伏，但不会太陡）
        int[] sampled = sampleHeights(site);
        if (sampled == null) {
            return false;
        }
        int baseY = sampled[sampled.length / 2];

        Outline outline = new Outline(random);
        boolean[][] inside = new boolean[2 * REGION + 1][2 * REGION + 1];
        boolean[][] ring = new boolean[2 * REGION + 1][2 * REGION + 1];
        for (int dx = -REGION; dx <= REGION; dx++) {
            for (int dz = -REGION; dz <= REGION; dz++) {
                inside[dx + REGION][dz + REGION] = outline.contains(dx, dz);
            }
        }
        for (int dx = -REGION; dx <= REGION; dx++) {
            for (int dz = -REGION; dz <= REGION; dz++) {
                int i = dx + REGION;
                int j = dz + REGION;
                if (!inside[i][j]) {
                    continue;
                }
                boolean edge = dx == -REGION || dx == REGION || dz == -REGION || dz == REGION
                        || !inside[dx - 1 + REGION][j] || !inside[dx + 1 + REGION][j]
                        || !inside[i][dz - 1 + REGION] || !inside[i][dz + 1 + REGION];
                ring[i][j] = edge;
            }
        }
        // 两道门在 canonical 主轴 ±X 上的墙线位置（约 20~21），保证门楼和挑檐都不超出可写区域
        int gxE = 0;
        int gxW = 0;
        for (int d = 1; d <= REGION; d++) {
            if (inside[d + REGION][REGION]) {
                gxE = d;
            }
            if (inside[-d + REGION][REGION]) {
                gxW = d;
            }
        }
        if (gxE < 8 || gxW < 8) {
            return false;
        }

        int plazaY = site.get(0, 0);
        int houses = 3 + random.nextInt(3);
        int yardSide = random.nextBoolean() ? 1 : -1;
        int yardMinZ = yardSide > 0 ? YARD_S0 : -YARD_S1;
        int yardMaxZ = yardSide > 0 ? YARD_S1 : -YARD_S0;
        int[] yardBox = {-YARD_T, YARD_T, yardMinZ, yardMaxZ};

        // 2. 清掉轮廓内（以及门外门楼范围）地表以上的树、雪、枝叶，只留原地形
        for (int dx = -REGION; dx <= REGION; dx++) {
            for (int dz = -REGION; dz <= REGION; dz++) {
                boolean gatePad = (dx >= gxE - 2 && dx <= gxE + 2 || dx >= -gxW - 2 && dx <= -gxW + 2)
                        && dz >= -5 && dz <= 5;
                if (!inside[dx + REGION][dz + REGION] && !gatePad) {
                    continue;
                }
                int gy = site.get(dx, dz);
                BlockPos col = f.at(dx, dz, gy);
                int top = Math.min(level.getHeight(Heightmap.Types.MOTION_BLOCKING, col.getX(), col.getZ()),
                        baseY + 40);
                for (int y = gy + 1; y <= top; y++) {
                    BlockPos p = f.at(dx, dz, y);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        // 3. 广场与井：只压平广场一圈（半径 7 压平，半径 6 铺夯土），外圈保留原地形
        for (int dx = -PLAZA_PAD_RADIUS; dx <= PLAZA_PAD_RADIUS; dx++) {
            for (int dz = -PLAZA_PAD_RADIUS; dz <= PLAZA_PAD_RADIUS; dz++) {
                if (dx * dx + dz * dz <= PLAZA_PAD_RADIUS * PLAZA_PAD_RADIUS) {
                    levelCell(site, dx, dz, plazaY, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }
        BlockState rammed = ModBlocks.RAMMED_EARTH.get().defaultBlockState();
        for (int dx = -PLAZA_RADIUS; dx <= PLAZA_RADIUS; dx++) {
            for (int dz = -PLAZA_RADIUS; dz <= PLAZA_RADIUS; dz++) {
                if (dx * dx + dz * dz <= PLAZA_RADIUS * PLAZA_RADIUS) {
                    level.setBlock(f.at(dx, dz, plazaY), rammed, 2);
                }
            }
        }
        if (houses <= 3) {
            placeSmallWell(level, f.at(0, 0, plazaY));
        } else {
            placeWell(level, f.at(0, 0, plazaY));
        }

        // 4. 两座门内找平：门楼范围 5×11 压到同一个高度，门楼柱子和挑檐才站得稳
        int gateYE = flattenGatePad(site, gxE, 1);
        int gateYW = flattenGatePad(site, gxW, -1);

        // 5. 主路：沿 canonical X 以 1 格为步长做缓坡，左右各 1 格共 3 格宽；中途按正弦轻微摆动
        gradeMainRoad(site, gxW, gxE, gateYW, gateYE);

        // 6. 选房子：四象限基准位置 ±11（可向内/侧向抖 1 格），5 栋时在非工坊侧轴心加一栋窄房
        Map<String, StructureTemplate> templates = new HashMap<>();
        List<String> pool = new ArrayList<>();
        for (String name : SETTLEMENT_TEMPLATES) {
            pool.add(name);
        }
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        for (String name : new ArrayList<>(pool)) {
            StructureTemplate tpl = template(serverLevel, name);
            if (tpl == null) {
                pool.remove(name);
            } else {
                templates.put(name, tpl);
            }
        }

        List<int[]> taken = new ArrayList<>();
        taken.add(yardBox);
        List<HousePlan> plans = new ArrayList<>();
        if (houses == 5) {
            int axisSide = -yardSide;
            Direction axisFacing = axisSide > 0 ? Direction.NORTH : Direction.SOUTH;
            HousePlan axis = offerSlot(site, f, 0, axisSide * AXIS_OFFSET, axisFacing, pool, templates,
                    taken, random, true, inside, ring, gxW, gxE);
            if (axis != null) {
                plans.add(axis);
            } else {
                houses--;
            }
        }
        List<int[]> quadSlots = new ArrayList<>();
        quadSlots.add(new int[]{-1, -1});
        quadSlots.add(new int[]{1, -1});
        quadSlots.add(new int[]{-1, 1});
        quadSlots.add(new int[]{1, 1});
        Collections.shuffle(quadSlots, new java.util.Random(random.nextLong()));
        int quadNeed = houses == 5 ? 4 : houses;
        List<int[]> emptyQuads = new ArrayList<>();
        for (int i = 0; i < quadSlots.size(); i++) {
            int[] slot = quadSlots.get(i);
            if (i >= quadNeed) {
                emptyQuads.add(slot);
                continue;
            }
            Direction facing = slot[1] > 0 ? Direction.NORTH : Direction.SOUTH;
            HousePlan plan = offerSlot(site, f, slot[0] * QUAD_OFFSET, slot[1] * QUAD_OFFSET, facing, pool,
                    templates, taken, random, false, inside, ring, gxW, gxE);
            if (plan != null) {
                plans.add(plan);
            } else {
                emptyQuads.add(slot);
            }
        }

        // 7. 逐栋找平台地并摆房：脚印内压到 padY，外围一圈（去掉四个角）和门前阶梯格也顺平；
        //    不碰别的房子和工坊院
        for (int i = 0; i < plans.size(); i++) {
            HousePlan plan = plans.get(i);
            List<int[]> skip = new ArrayList<>();
            skip.add(yardBox);
            for (int j = 0; j < plans.size(); j++) {
                if (j != i) {
                    HousePlan other = plans.get(j);
                    skip.add(new int[]{other.minDx(), other.maxDx(), other.minDz(), other.maxDz()});
                }
            }
            int minX = plan.minDx() - 1;
            int maxX = plan.maxDx() + 1;
            int minZ = plan.minDz() - 1;
            int maxZ = plan.maxDz() + 1;
            for (int dx = minX; dx <= maxX; dx++) {
                for (int dz = minZ; dz <= maxZ; dz++) {
                    boolean inFoot = dx >= plan.minDx() && dx <= plan.maxDx()
                            && dz >= plan.minDz() && dz <= plan.maxDz();
                    boolean corner = (dx < plan.minDx() || dx > plan.maxDx())
                            && (dz < plan.minDz() || dz > plan.maxDz());
                    if (!inFoot && corner) {
                        continue;
                    }
                    if (!site.in(dx, dz)) {
                        continue;
                    }
                    if (!inFoot) {
                        if (!inside[dx + REGION][dz + REGION] || ring[dx + REGION][dz + REGION]
                                || inAnyBox(skip, dx, dz)) {
                            continue;
                        }
                    }
                    levelCell(site, dx, dz, plan.padY(), Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
            for (int[] cell : apronCells(plan.doorDx(), plan.doorDz(), plan.facing())) {
                int dx = cell[0];
                int dz = cell[1];
                if (!site.in(dx, dz) || inAnyBox(skip, dx, dz)) {
                    continue;
                }
                levelCell(site, dx, dz, plan.padY(), Blocks.GRASS_BLOCK.defaultBlockState());
            }
        }
        int placed = 0;
        for (HousePlan plan : plans) {
            if (placeHouse(level, random, plan.fp())) {
                placed++;
            }
        }

        // 8. 工坊院：压平台地（高度贴着广场），再摆成行的作坊物件
        int yardY = medianOfRect(site, -YARD_T, YARD_T, yardMinZ, yardMaxZ, plazaY - 1, plazaY + 1);
        for (int dx = -YARD_T; dx <= YARD_T; dx++) {
            for (int dz = yardMinZ; dz <= yardMaxZ; dz++) {
                if (!site.in(dx, dz)) {
                    continue;
                }
                if (inAnyBox(houseBoxes(plans), dx, dz)) {
                    continue;
                }
                levelCell(site, dx, dz, yardY, Blocks.GRASS_BLOCK.defaultBlockState());
            }
        }
        paveYard(site, random, yardY, yardSide);

        // 9. 入户巷：从每栋房门往外，以整数格 1 格一步接向主路（或广场边），3 格宽
        gradeLanes(site, plans, gxW, gxE, taken, plazaY);

        // 10. 围墙 + 两座门楼（墙随坡走，每一列都从自己的地面长出来）
        buildWalls(site, ring, gxW, gxE);
        buildGatehouse(level, f, gateYW, gxW, -1);
        buildGatehouse(level, f, gateYE, gxE, 1);

        // 11. 井边埋下聚落核心：等它 tick 时把居民刷到各自的草席旁
        level.setBlock(f.at(2, 0, plazaY + 1), ModBlocks.SETTLEMENT_CORE.get().defaultBlockState(), 2);

        // 12. 空地和井的装饰：空轴心带种四棵树的树园，空象限种三棵树的小林
        if (plans.size() < 5) {
            int opp = -yardSide;
            plantTree(site, f, -2, opp * 10, taken, inside, ring);
            plantTree(site, f, 2, opp * 10, taken, inside, ring);
            plantTree(site, f, -2, opp * 14, taken, inside, ring);
            plantTree(site, f, 2, opp * 14, taken, inside, ring);
        }
        for (int[] slot : emptyQuads) {
            int cx = slot[0] * QUAD_OFFSET;
            int cz = slot[1] * QUAD_OFFSET;
            plantTree(site, f, cx, cz, taken, inside, ring);
            plantTree(site, f, cx + slot[0] * 3, cz, taken, inside, ring);
            plantTree(site, f, cx, cz + slot[1] * 3, taken, inside, ring);
        }

        return placed > 0;
    }

    // ------------------------------------------------------------------ 地形

    /** 逐列采样自然地面高度；有流体或不是自然地面返回 null；坡差过大返回 null；返回按高度排序的副本。 */
    private static int[] sampleHeights(Site site) {
        int side = 2 * REGION + 1;
        int[] heights = new int[side * side];
        int i = 0;
        for (int dx = -REGION; dx <= REGION; dx++) {
            for (int dz = -REGION; dz <= REGION; dz++) {
                BlockPos p = site.frame.at(dx, dz, 0);
                int y = groundHeight(site.level, p.getX(), p.getZ());
                if (y == Integer.MIN_VALUE) {
                    return null;
                }
                site.set(dx, dz, y);
                heights[i++] = y;
            }
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int y : heights) {
            min = Math.min(min, y);
            max = Math.max(max, y);
        }
        if (max - min > 4) {
            return null;
        }
        int[] sorted = heights.clone();
        java.util.Arrays.sort(sorted);
        return sorted;
    }

    /**
     * 自然地面高度：从（不含树叶的）运动阻挡高度图往下扫，跳过空气和植被/原木/雪/石头，
     * 落到第一块自然地面；途中遇到水/岩浆则这个位置不适合建聚落。
     */
    private static int groundHeight(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int d = 0; d < 24 && y > level.getMinBuildHeight(); d++, y--) {
            BlockState state = level.getBlockState(m.set(x, y, z));
            if (state.isAir()) {
                continue;
            }
            if (!state.getFluidState().isEmpty()) {
                return Integer.MIN_VALUE;
            }
            if (isNaturalGround(state)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isNaturalGround(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.DIRT || block == Blocks.GRASS_BLOCK || block == Blocks.SAND
                || block == Blocks.GRAVEL || block == Blocks.CLAY || block == Blocks.MOSS_BLOCK
                || block == Blocks.STONE || block == Blocks.ANDESITE || block == Blocks.GRANITE
                || block == Blocks.DIORITE || block == Blocks.TUFF
                || block == ModBlocks.SURFACE_COBBLESTONE_BLOCK.get();
    }

    private static boolean isPavable(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.PODZOL) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MUD);
    }

    /**
     * 把一格压平/垫高到 y：低了填土、高了削平、顶面放 top；同时更新高度表。
     * 只动地表这一列，天然基岩和地下洞穴保持原样。
     */
    private static void levelCell(Site site, int dx, int dz, int y, BlockState top) {
        WorldGenLevel level = site.level;
        Frame f = site.frame;
        int old = site.get(dx, dz);
        if (old < y) {
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            for (int yy = old + 1; yy < y; yy++) {
                level.setBlock(f.at(dx, dz, yy), dirt, 2);
            }
        } else if (old > y) {
            for (int yy = y + 1; yy <= old; yy++) {
                BlockPos p = f.at(dx, dz, yy);
                if (!level.getBlockState(p).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        level.setBlock(f.at(dx, dz, y), top, 2);
        site.set(dx, dz, y);
    }

    private static int medianOfRect(Site site, int minX, int maxX, int minZ, int maxZ, int clampLo, int clampHi) {
        List<Integer> values = new ArrayList<>();
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dz = minZ; dz <= maxZ; dz++) {
                if (site.in(dx, dz)) {
                    values.add(site.get(dx, dz));
                }
            }
        }
        if (values.isEmpty()) {
            return Math.round((clampLo + clampHi) / 2.0F);
        }
        Collections.sort(values);
        int m = values.get(values.size() / 2);
        return Math.max(clampLo, Math.min(clampHi, m));
    }

    // ------------------------------------------------------------------ 主路与门内

    /** 主路中线沿 canonical x 的 z 偏移（±1 格内轻微摆动，两端和中心都回到 0）。 */
    private static int roadOffset(int dx, int gxW, int gxE) {
        double t;
        if (dx < 0) {
            t = dx / (double) gxW;
        } else if (dx > 0) {
            t = dx / (double) gxE;
        } else {
            return 0;
        }
        double v = 1.4D * Math.sin(2.0D * Math.PI * t) * (1.0D - t * t);
        return (int) Math.round(v);
    }

    private static int flattenGatePad(Site site, int gx, int side) {
        int wallMain = side > 0 ? gx : -gx;
        List<Integer> values = new ArrayList<>();
        for (int dx = wallMain - 2; dx <= wallMain + 2; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (site.in(dx, dz)) {
                    values.add(site.get(dx, dz));
                }
            }
        }
        Collections.sort(values);
        int gateY = values.isEmpty() ? site.get(wallMain, 0) : values.get(values.size() / 2);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int dx = wallMain - 2; dx <= wallMain + 2; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (site.in(dx, dz)) {
                    levelCell(site, dx, dz, gateY, grass);
                }
            }
        }
        return gateY;
    }

    private static void gradeMainRoad(Site site, int gxW, int gxE, int gateYW, int gateYE) {
        BlockState path = Blocks.DIRT_PATH.defaultBlockState();
        int prevY = gateYW;
        for (int dx = -gxW; dx <= gxE; dx++) {
            int target = site.get(dx, 0);
            int y = prevY + Math.max(-1, Math.min(1, target - prevY));
            int remain = gxE - dx;
            if (Math.abs(gateYE - y) > remain) {
                y += Integer.signum(gateYE - y);
            }
            int off = roadOffset(dx, gxW, gxE);
            for (int dz = off - 1; dz <= off + 1; dz++) {
                if (dx * dx + dz * dz <= PLAZA_RADIUS * PLAZA_RADIUS) {
                    continue;
                }
                if (!site.in(dx, dz)) {
                    continue;
                }
                levelCell(site, dx, dz, y, path);
            }
            prevY = y;
        }
    }

    // ------------------------------------------------------------------ 房子

    private static boolean isNarrow(String name) {
        for (String n : NARROW_TEMPLATES) {
            if (n.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static StructureTemplate template(ServerLevel server, String name) {
        return server.getStructureManager().get(new ResourceLocation(ForgeborneOdyssey.MOD_ID, name)).orElse(null);
    }

    private static Direction worldDir(Frame f, Direction canonical) {
        if (!f.transposed()) {
            return canonical;
        }
        return switch (canonical) {
            case EAST -> Direction.SOUTH;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.NORTH;
            default -> Direction.WEST;
        };
    }

    /** 算出一栋房旋转后的真实世界包围盒、放置角点和门的世界位置。 */
    private static Footprint measure(StructureTemplate template, String name, BlockPos pos, Direction facing) {
        Vec3i size = template.getSize();
        BlockPos front = HouseGround.frontPos(template);
        BlockPos centerTpl = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
        Direction frontDir = front == null ? null : toward(centerTpl, new BlockPos(front.getX(), 0, front.getZ()));
        Rotation rotation = frontDir == null ? Rotation.NONE : rotationFor(frontDir, facing);
        Vec3i rotSize = template.getSize(rotation);

        // 旋转轴心是模板本地坐标：vanilla 先绕 pivot 转、再整体平移到 pos
        BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        int rotMinX = Integer.MAX_VALUE;
        int rotMaxX = Integer.MIN_VALUE;
        int rotMinZ = Integer.MAX_VALUE;
        int rotMaxZ = Integer.MIN_VALUE;
        for (int cx : new int[]{0, size.getX() - 1}) {
            for (int cz : new int[]{0, size.getZ() - 1}) {
                BlockPos p = StructureTemplate.transform(new BlockPos(cx, 0, cz), Mirror.NONE, rotation, pivot);
                rotMinX = Math.min(rotMinX, p.getX());
                rotMaxX = Math.max(rotMaxX, p.getX());
                rotMinZ = Math.min(rotMinZ, p.getZ());
                rotMaxZ = Math.max(rotMaxZ, p.getZ());
            }
        }
        int cornerX = pos.getX() - (rotMinX + rotMaxX) / 2;
        int cornerZ = pos.getZ() - (rotMinZ + rotMaxZ) / 2;
        int cornerY = pos.getY() - HouseGround.top(name);
        BlockPos corner = new BlockPos(cornerX, cornerY, cornerZ);

        int doorX = cornerX;
        int doorZ = cornerZ;
        if (front != null) {
            BlockPos tf = StructureTemplate.transform(new BlockPos(front.getX(), 0, front.getZ()), Mirror.NONE, rotation, pivot);
            doorX = cornerX + tf.getX();
            doorZ = cornerZ + tf.getZ();
        }
        BlockPos door = new BlockPos(doorX, pos.getY(), doorZ);
        return new Footprint(name, template, rotation, pivot, corner, size, rotSize,
                cornerX + rotMinX, cornerX + rotMaxX, cornerZ + rotMinZ, cornerZ + rotMaxZ,
                door, front, facing);
    }

    private static int toDx(Frame f, BlockPos world) {
        return f.transposed() ? world.getZ() - f.center().getZ() : world.getX() - f.center().getX();
    }

    private static int toDz(Frame f, BlockPos world) {
        return f.transposed() ? world.getX() - f.center().getX() : world.getZ() - f.center().getZ();
    }

    private static int[] canonicalBox(Frame f, Footprint fp) {
        if (f.transposed()) {
            return new int[]{fp.minZ() - f.center().getZ(), fp.maxZ() - f.center().getZ(),
                    fp.minX() - f.center().getX(), fp.maxX() - f.center().getX()};
        }
        return new int[]{fp.minX() - f.center().getX(), fp.maxX() - f.center().getX(),
                fp.minZ() - f.center().getZ(), fp.maxZ() - f.center().getZ()};
    }

    private static boolean overlap(int[] a, int[] b) {
        return a[0] <= b[1] && a[1] >= b[0] && a[2] <= b[3] && a[3] >= b[2];
    }

    private static boolean inBox(int[] box, int x, int z) {
        return x >= box[0] && x <= box[1] && z >= box[2] && z <= box[3];
    }

    private static boolean inAnyBox(List<int[]> boxes, int x, int z) {
        for (int[] b : boxes) {
            if (inBox(b, x, z)) {
                return true;
            }
        }
        return false;
    }

    private static List<int[]> houseBoxes(List<HousePlan> plans) {
        List<int[]> out = new ArrayList<>();
        for (HousePlan p : plans) {
            out.add(new int[]{p.minDx(), p.maxDx(), p.minDz(), p.maxDz()});
        }
        return out;
    }

    private static List<int[]> apronCells(int doorDx, int doorDz, Direction facing) {
        List<int[]> out = new ArrayList<>();
        int step = facing == Direction.SOUTH ? 1 : -1;
        for (int d = 1; d <= 2; d++) {
            for (int l = -1; l <= 1; l++) {
                out.add(new int[]{doorDx + l, doorDz + step * d});
            }
        }
        return out;
    }

    private static boolean boxOk(Site site, boolean[][] inside, boolean[][] ring, int[] box,
                                 List<int[]> taken) {
        if (box[0] < -REGION || box[1] > REGION || box[2] < -REGION || box[3] > REGION) {
            return false;
        }
        int nx = Math.max(box[0], Math.min(0, box[1]));
        int nz = Math.max(box[2], Math.min(0, box[3]));
        if (Math.hypot(nx, nz) < PLAZA_RADIUS + 1) {
            return false;
        }
        for (int[] b : taken) {
            if (overlap(box, b)) {
                return false;
            }
        }
        for (int dx = box[0]; dx <= box[1]; dx++) {
            for (int dz = box[2]; dz <= box[3]; dz++) {
                int i = dx + REGION;
                int j = dz + REGION;
                if (!inside[i][j] || ring[i][j]) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 在一处基准位置上挑模板和小抖动，直到有一座完全合规的房子：占地不压墙、不压广场、不压别的房子/工坊院。
     * 成功时把模板从池里拿走、把占地记进 taken。
     */
    private static HousePlan offerSlot(Site site, Frame f, int slotX, int slotZ, Direction facing,
                                       List<String> pool, Map<String, StructureTemplate> templates,
                                       List<int[]> taken, RandomSource random, boolean narrowFirst,
                                       boolean[][] inside, boolean[][] ring, int gxW, int gxE) {
        List<int[]> offsets = new ArrayList<>();
        offsets.add(new int[]{0, 0});
        offsets.add(new int[]{1, 0});
        offsets.add(new int[]{-1, 0});
        offsets.add(new int[]{0, 1});
        offsets.add(new int[]{0, -1});
        offsets.add(new int[]{1, 1});
        offsets.add(new int[]{-1, -1});
        offsets.add(new int[]{1, -1});
        offsets.add(new int[]{-1, 1});
        Collections.shuffle(offsets, new java.util.Random(random.nextLong()));
        List<String> order = new ArrayList<>();
        if (narrowFirst) {
            for (String name : pool) {
                if (isNarrow(name)) {
                    order.add(name);
                }
            }
            for (String name : pool) {
                if (!isNarrow(name)) {
                    order.add(name);
                }
            }
        } else {
            order.addAll(pool);
        }
        Direction worldFacing = worldDir(f, facing);
        for (int[] off : offsets) {
            int px = slotX + off[0];
            int pz = slotZ + off[1];
            BlockPos pos0 = f.at(px, pz, 0);
            for (String name : order) {
                StructureTemplate tpl = templates.get(name);
                if (tpl == null) {
                    continue;
                }
                Footprint fp0 = measure(tpl, name, pos0, worldFacing);
                int[] box = canonicalBox(f, fp0);
                if (!boxOk(site, inside, ring, box, taken)) {
                    continue;
                }
                int doorDx = toDx(f, fp0.door());
                int doorDz = toDz(f, fp0.door());
                List<int[]> apron = apronCells(doorDx, doorDz, facing);
                boolean apronOk = true;
                for (int[] cell : apron) {
                    int dx = cell[0];
                    int dz = cell[1];
                    if (!site.in(dx, dz)) {
                        apronOk = false;
                        break;
                    }
                    if (!inside[dx + REGION][dz + REGION] || ring[dx + REGION][dz + REGION]
                            || inAnyBox(taken, dx, dz)
                            || dx * dx + dz * dz <= PLAZA_RADIUS * PLAZA_RADIUS
                            || Math.abs(dz - roadOffset(dx, gxW, gxE)) <= 1) {
                        apronOk = false;
                        break;
                    }
                }
                if (!apronOk) {
                    continue;
                }
                int padY = computePadY(site, box, apron);
                int roadY = site.get(doorDx, roadOffset(doorDx, gxW, gxE));
                padY = Math.max(roadY - 2, Math.min(roadY + 2, padY));
                Footprint fp = measure(tpl, name, new BlockPos(pos0.getX(), padY, pos0.getZ()), worldFacing);
                taken.add(box);
                pool.remove(name);
                return new HousePlan(fp, box[0], box[1], box[2], box[3], padY, facing, doorDx, doorDz);
            }
        }
        return null;
    }

    private static int computePadY(Site site, int[] box, List<int[]> apron) {
        List<Integer> values = new ArrayList<>();
        for (int dx = box[0]; dx <= box[1]; dx++) {
            for (int dz = box[2]; dz <= box[3]; dz++) {
                if (site.in(dx, dz)) {
                    values.add(site.get(dx, dz));
                }
            }
        }
        for (int[] cell : apron) {
            if (site.in(cell[0], cell[1])) {
                values.add(site.get(cell[0], cell[1]));
            }
        }
        Collections.sort(values);
        return values.isEmpty() ? site.get(0, 0) : values.get(values.size() / 2);
    }

    private static boolean placeHouse(WorldGenLevel level, RandomSource random, Footprint fp) {
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(fp.rotation())
                .setRotationPivot(fp.pivot())
                .setIgnoreEntities(true);
        if (!fp.template().placeInWorld(level, fp.corner(), fp.pivot(), settings, random, 2)) {
            return false;
        }
        // 门前 3×2 门坪：补粗土、上方清空（门口组件在模板本地朝外的方向）
        if (fp.frontLocal() != null) {
            Vec3i size = fp.size();
            BlockPos centerTpl = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
            Direction outward = toward(centerTpl, new BlockPos(fp.frontLocal().getX(), 0, fp.frontLocal().getZ()));
            HouseGround.levelDoorApron(level, fp.corner(), fp.rotation(), fp.pivot(), size, fp.frontLocal(), outward,
                    fp.corner().getY() + HouseGround.top(fp.name()));
        }
        scrubHelpers(level, fp.corner(), fp.rotSize());
        // 房里的火塘生成即点着（长明火种），村民傍晚围着取暖才有火可用
        for (int dx = 0; dx < fp.rotSize().getX(); dx++) {
            for (int dy = 0; dy < fp.rotSize().getY(); dy++) {
                for (int dz = 0; dz < fp.rotSize().getZ(); dz++) {
                    BlockPos p = new BlockPos(fp.corner().getX() + dx, fp.corner().getY() + dy, fp.corner().getZ() + dz);
                    if (level.getBlockState(p).is(ModBlocks.FIRE_PIT_BLOCK.get())) {
                        PitHouseFeature.igniteVillageHearth(level, p);
                    }
                }
            }
        }
        return true;
    }

    /** 模板里忘了清的结构方块、拼图方块、屏障，摆完一律抹成空气 */
    private static void scrubHelpers(WorldGenLevel level, BlockPos corner, Vec3i size) {
        for (int dx = -1; dx <= size.getX(); dx++) {
            for (int dy = -1; dy <= size.getY() + 1; dy++) {
                for (int dz = -1; dz <= size.getZ(); dz++) {
                    BlockPos p = new BlockPos(corner.getX() + dx, corner.getY() + dy, corner.getZ() + dz);
                    BlockState state = level.getBlockState(p);
                    if (state.is(Blocks.STRUCTURE_BLOCK) || state.is(Blocks.JIGSAW) || state.is(Blocks.BARRIER)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** 找一个把 from 转到 to 的旋转量 */
    private static Rotation rotationFor(Direction from, Direction to) {
        if (from == to) {
            return Rotation.NONE;
        }
        if (from.getClockWise() == to) {
            return Rotation.CLOCKWISE_90;
        }
        if (from.getOpposite() == to) {
            return Rotation.CLOCKWISE_180;
        }
        return Rotation.COUNTERCLOCKWISE_90;
    }

    private static Direction toward(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX();
        int dz = to.getZ() - from.getZ();
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    // ------------------------------------------------------------------ 井

    /**
     * 小井：井口只有一格，外面围一圈井台石，井壁用井圈一路垒到水面。
     */
    private static void placeSmallWell(WorldGenLevel level, BlockPos centerPos) {
        BlockPos mouth = centerPos.above();
        BlockState paving = ModBlocks.WELL_PAVING.get().defaultBlockState();
        BlockState casing = ModBlocks.WELL_CASING.get().defaultBlockState();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                level.setBlock(mouth.offset(dx, 0, dz), paving, 2);
            }
        }

        int depth = 0;
        for (int d = 1; d <= 8; d++) {
            if (level.getBlockState(mouth.below(d)).is(Blocks.WATER)) {
                depth = d;
                break;
            }
        }
        if (depth == 0) {
            depth = 4;
        }
        for (int d = 1; d <= depth; d++) {
            BlockPos p = mouth.below(d);
            level.setBlock(p, d == depth ? Blocks.WATER.defaultBlockState() : casing, 2);
        }
    }

    /**
     * 井：4×4 铺石井台，中间 2×2 木框一路叠到水面，水面那一层放水。
     */
    private static void placeWell(WorldGenLevel level, BlockPos centerPos) {
        BlockPos center = centerPos.above();
        BlockState paving = ModBlocks.WELL_PAVING.get().defaultBlockState();
        BlockState frame = ModBlocks.WELL_SHAFT_CORNER.get().defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

        for (int dx = -2; dx <= 1; dx++) {
            for (int dz = -2; dz <= 1; dz++) {
                boolean mouth = dx >= -1 && dx <= 0 && dz >= -1 && dz <= 0;
                if (mouth) {
                    continue;
                }
                m.set(center.getX() + dx, center.getY(), center.getZ() + dz);
                level.setBlock(m, paving, 2);
            }
        }

        int depth = 0;
        for (int d = 1; d <= 12; d++) {
            BlockPos p = new BlockPos(center.getX(), center.getY() - d, center.getZ());
            BlockState state = level.getBlockState(p);
            if (state.is(Blocks.WATER)) {
                depth = d;
                break;
            }
        }
        if (depth == 0) {
            depth = 5;
        }

        for (int d = 1; d <= depth; d++) {
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    m.set(center.getX() + dx, center.getY() - d, center.getZ() + dz);
                    if (d == depth) {
                        level.setBlock(m, Blocks.WATER.defaultBlockState(), 2);
                    } else {
                        level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        for (int d = 1; d <= depth; d++) {
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    m.set(center.getX() + dx, center.getY() - d + 1, center.getZ() + dz);
                    Direction toward = cornerFacing(dx, dz);
                    BlockState placed = frame;
                    if (placed.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                        placed = placed.setValue(BlockStateProperties.HORIZONTAL_FACING, toward);
                    }
                    level.setBlock(m, placed, 2);
                }
            }
        }
    }

    /**
     * 井筒 2×2 那四格各转一个朝向，让井字那两面永远贴着井壁朝井心。
     */
    private static Direction cornerFacing(int dx, int dz) {
        boolean east = dx == 0;
        boolean south = dz == 0;
        if (east && !south) {
            return Direction.NORTH;
        }
        if (east) {
            return Direction.EAST;
        }
        if (south) {
            return Direction.SOUTH;
        }
        return Direction.WEST;
    }

    // ------------------------------------------------------------------ 工坊院

    private static void paveYard(Site site, RandomSource random, int yardY, int side) {
        Direction facing = side > 0 ? Direction.NORTH : Direction.SOUTH;
        WorldGenLevel level = site.level;
        Frame f = site.frame;
        BlockState yard = Blocks.COARSE_DIRT.defaultBlockState();
        for (int s = YARD_S0; s <= YARD_S1; s++) {
            for (int t = -YARD_T; t <= YARD_T; t++) {
                BlockPos p = yardAt(f, side, s, t, yardY);
                if (level.getBlockState(p).is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir()) {
                    level.setBlock(p, yard, 2);
                }
            }
        }
        placeYardLog(site, yardY, side, 7, 3);
        placeYardLog(site, yardY, side, 7, 4);

        placeYardBlock(site, yardY, side, 8, -3, facing, ModBlocks.DRYING_RACK.get());
        placeYardBlock(site, yardY, side, 8, 3, facing, ModBlocks.DRYING_RACK.get());

        placeYardBlock(site, yardY, side, 9, -4, facing, ModBlocks.STORAGE_POT_BLOCK.get());
        placeYardBlock(site, yardY, side, 9, -3, facing, ModBlocks.STORAGE_POT_BLOCK.get());
        placeYardBlock(site, yardY, side, 9, 3, facing, ModBlocks.GRASS_BASKET.get());
        placeYardBlock(site, yardY, side, 9, 4, facing, ModBlocks.GRASS_BASKET.get());

        placeYardBlock(site, yardY, side, 10, -3, facing, ModBlocks.POTTERY_WHEEL.get());
        placeYardBlock(site, yardY, side, 10, 1, facing, ModBlocks.POTTERY_WHEEL.get());

        placeYardBlock(site, yardY, side, 12, -3, facing, ModBlocks.STONE_MORTAR.get());
        placeYardBlock(site, yardY, side, 12, 0, facing, ModBlocks.STONE_MORTAR.get());
        placeYardBlock(site, yardY, side, 12, 3, facing, ModBlocks.LOOM.get());

        placeYardBlock(site, yardY, side, 13, -3, facing, ModBlocks.GRINDSTONE.get());
        placeYardBlock(site, yardY, side, 13, 0, facing, ModBlocks.CARPENTRY_STUMP.get());
        placeYardBlock(site, yardY, side, 13, 3, facing, ModBlocks.STORAGE_POT_BLOCK.get());

        placeYardBlock(site, yardY, side, 14, -4, facing, ModBlocks.STORAGE_POT_BLOCK.get());
        placeYardBlock(site, yardY, side, 14, -3, facing, ModBlocks.PIT_KILN.get());
        placeYardBlock(site, yardY, side, 14, 1, facing, ModBlocks.PIT_KILN.get());
        placeYardBlock(site, yardY, side, 14, 3, facing, ModBlocks.GRASS_BASKET.get());
        placeYardBlock(site, yardY, side, 14, 4, facing, ModBlocks.KILN_ASH_PILE.get());

        placeYardLitter(site, yardY, side, 14, -2, ModBlocks.ASH_LITTER.get());
        placeYardLitter(site, yardY, side, 13, 1, ModBlocks.ASH_LITTER.get());
        placeYardLitter(site, yardY, side, 12, 4, ModBlocks.ASH_LITTER.get());
        placeYardLitter(site, yardY, side, 13, -1, ModBlocks.POTTERY_LITTER.get());
        placeYardLitter(site, yardY, side, 14, 0, ModBlocks.POTTERY_LITTER.get());
        placeYardLitter(site, yardY, side, 11, 4, ModBlocks.POTTERY_LITTER.get());

        // 两口窖穴：placeStoragePit 的 4×4 足迹沿 +x/+z 外扩，反向轴带时中心顺移一格保持在同一段院里
        int pitS = side > 0 ? 16 : 17;
        placeStoragePit(level, random, yardAt(f, side, pitS, -3, yardY));
        placeStoragePit(level, random, yardAt(f, side, pitS, 2, yardY));
    }

    private static BlockPos yardAt(Frame f, int side, int s, int t, int yardY) {
        return f.at(t, s * side, yardY);
    }

    private static void placeYardBlock(Site site, int yardY, int side, int s, int t, Direction facing, Block block) {
        BlockPos p = yardAt(site.frame, side, s, t, yardY);
        if (!site.level.getBlockState(p.above()).isAir()) {
            return;
        }
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, worldDir(site.frame, facing));
        }
        site.level.setBlock(p.above(), state, 2);
    }

    private static void placeYardLog(Site site, int yardY, int side, int s, int t) {
        BlockPos p = yardAt(site.frame, side, s, t, yardY);
        if (!site.level.getBlockState(p.above()).isAir()) {
            return;
        }
        BlockState state = Blocks.OAK_LOG.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            state = state.setValue(BlockStateProperties.AXIS, site.frame.transposed() ? Direction.Axis.X : Direction.Axis.Z);
        }
        site.level.setBlock(p.above(), state, 2);
    }

    private static void placeYardLitter(Site site, int yardY, int side, int s, int t, Block block) {
        BlockPos p = yardAt(site.frame, side, s, t, yardY);
        if (site.level.getBlockState(p).is(Blocks.COARSE_DIRT) && site.level.getBlockState(p.above()).isAir()) {
            site.level.setBlock(p.above(), block.defaultBlockState(), 2);
        }
    }

    /** 窖穴：1×1 坑口 + 地下 2×2 储物空间，夯土井壁，口上盖栅栏、坑底放陶罐。 */
    private static void placeStoragePit(WorldGenLevel level, RandomSource random, BlockPos center) {
        BlockState mud = ModBlocks.RAMMED_EARTH.get().defaultBlockState();
        int x = center.getX();
        int y = center.getY();
        int z = center.getZ();

        for (int d = 1; d <= 2; d++) {
            level.setBlock(new BlockPos(x, y - d, z), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int d = 3; d <= 4; d++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    level.setBlock(new BlockPos(x + dx, y - d, z + dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (int d = 1; d <= 4; d++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    boolean edge = dx == -1 || dz == -1 || dx == 2 || dz == 2;
                    if (!edge) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x + dx, y - d, z + dz);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, mud, 2);
                    }
                }
            }
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                level.setBlock(new BlockPos(x + dx, y - 5, z + dz), mud, 2);
            }
        }
        BlockState pot = ModBlocks.STORAGE_POT_BLOCK.get().defaultBlockState();
        level.setBlock(new BlockPos(x + random.nextInt(2), y - 4, z + random.nextInt(2)), pot, 2);
        if (random.nextFloat() < 0.6F) {
            level.setBlock(new BlockPos(x + random.nextInt(2), y - 4, z + random.nextInt(2)), pot, 2);
        }
        level.setBlock(new BlockPos(x, y, z), Blocks.OAK_FENCE.defaultBlockState(), 2);
    }

    // ------------------------------------------------------------------ 入户巷

    private static void gradeLanes(Site site, List<HousePlan> plans, int gxW, int gxE,
                                   List<int[]> taken, int plazaY) {
        WorldGenLevel level = site.level;
        Frame f = site.frame;
        BlockState path = Blocks.DIRT_PATH.defaultBlockState();
        for (HousePlan plan : plans) {
            int doorDx = plan.doorDx();
            int doorDz = plan.doorDz();
            int step = plan.facing() == Direction.SOUTH ? 1 : -1;
            int off = roadOffset(doorDx, gxW, gxE);
            int kEnd = -1;
            for (int k = 1; k <= 16; k++) {
                int z = doorDz + step * k;
                if (!site.in(doorDx, z)) {
                    break;
                }
                if (Math.abs(z - off) <= 1 || doorDx * doorDx + z * z <= PLAZA_RADIUS * PLAZA_RADIUS) {
                    kEnd = k;
                    break;
                }
            }
            if (kEnd < 0) {
                continue;
            }
            int targetZ = doorDz + step * kEnd;
            int targetY = site.get(doorDx, targetZ);
            int padY = plan.padY();
            for (int k = 1; k < kEnd; k++) {
                int z = doorDz + step * k;
                int y = padY + (int) Math.round((targetY - padY) * (double) k / (double) kEnd);
                for (int dx = doorDx - 1; dx <= doorDx + 1; dx++) {
                    if (!site.in(dx, z) || inAnyBox(taken, dx, z)) {
                        continue;
                    }
                    if (dx * dx + z * z <= PLAZA_RADIUS * PLAZA_RADIUS) {
                        continue;
                    }
                    levelCell(site, dx, z, y, path);
                }
            }
        }
    }

    // ------------------------------------------------------------------ 围墙与门楼

    private static void buildWalls(Site site, boolean[][] ring, int gxW, int gxE) {
        WorldGenLevel level = site.level;
        Frame f = site.frame;
        BlockState wall = ModBlocks.RAMMED_EARTH.get().defaultBlockState();
        BlockState cap = ModBlocks.RAMMED_EARTH_SLAB.get().defaultBlockState();
        for (int dx = -REGION; dx <= REGION; dx++) {
            for (int dz = -REGION; dz <= REGION; dz++) {
                int i = dx + REGION;
                int j = dz + REGION;
                if (!ring[i][j]) {
                    continue;
                }
                boolean opening = dz >= -GATE_HALF && dz <= GATE_HALF
                        && ((dx > 0 && dx >= gxE - 1) || (dx < 0 && dx <= -gxW + 1));
                if (opening) {
                    continue;
                }
                int g = site.get(dx, dz);
                level.setBlock(f.at(dx, dz, g + 1), wall, 2);
                level.setBlock(f.at(dx, dz, g + 2), wall, 2);
                level.setBlock(f.at(dx, dz, g + 3), cap, 2);
            }
        }
    }

    /**
     * 木构门楼：墙线内外各一排立柱（沿墙 ±3，共 4 根，高 3），
     * 上面架 2 格深、9 格长的茅草横梁（y+4），再盖 11 格长、向外挑 1 的编织顶棚（y+5）。
     *
     * @param gx     canonical 主轴上的墙线绝对值
     * @param side   +1 东门（+X），-1 西门（-X）
     * @param gateY  门内压平后的地面高度
     */
    private static void buildGatehouse(WorldGenLevel level, Frame f, int gateY, int gx, int side) {
        int wallMain = side > 0 ? gx : -gx;
        int inward = wallMain - side;

        BlockState pillar = ModBlocks.TIMBER_PILLAR.get().defaultBlockState();
        if (pillar.hasProperty(BlockStateProperties.AXIS)) {
            pillar = pillar.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        }
        for (int xx : new int[]{wallMain, inward}) {
            for (int dz = -3; dz <= 3; dz += 6) {
                for (int h = 1; h <= 3; h++) {
                    level.setBlock(f.at(xx, dz, gateY + h), pillar, 2);
                }
            }
        }

        BlockState beam = ModBlocks.THATCH_BLOCK.get().defaultBlockState();
        for (int xx : new int[]{wallMain, inward}) {
            for (int dz = -4; dz <= 4; dz++) {
                level.setBlock(f.at(xx, dz, gateY + 4), beam, 2);
            }
        }

        BlockState awning = ModBlocks.WOVEN_AWNING.get().defaultBlockState();
        int dMin = Math.min(wallMain, inward) - 1;
        int dMax = Math.max(wallMain, inward) + 1;
        for (int xx = dMin; xx <= dMax; xx++) {
            for (int dz = -5; dz <= 5; dz++) {
                level.setBlock(f.at(xx, dz, gateY + 5), awning, 2);
            }
        }
    }

    // ------------------------------------------------------------------ 树

    /** 橡树：5 格高树干，两圈 5×5 叶冠 + 3×3 + 十字顶；叶子只替换空气，不压房子。 */
    private static void plantTree(Site site, Frame f, int dx, int dz, List<int[]> taken,
                                  boolean[][] inside, boolean[][] ring) {
        if (!site.in(dx, dz)) {
            return;
        }
        if (inAnyBox(taken, dx, dz)) {
            return;
        }
        if (!inside[dx + REGION][dz + REGION] || ring[dx + REGION][dz + REGION]) {
            return;
        }
        int g = site.get(dx, dz);
        BlockPos base = f.at(dx, dz, g);
        BlockState ground = site.level.getBlockState(base);
        if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.DIRT) && !ground.is(Blocks.PODZOL)
                && !ground.is(Blocks.ROOTED_DIRT) && !ground.is(Blocks.MOSS_BLOCK)) {
            return;
        }
        for (int h = 1; h <= 7; h++) {
            BlockPos p = f.at(dx, dz, g + h);
            if (!site.level.getBlockState(p).isAir()) {
                return;
            }
        }
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        if (log.hasProperty(BlockStateProperties.AXIS)) {
            log = log.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        }
        for (int h = 1; h <= 5; h++) {
            site.level.setBlock(f.at(dx, dz, g + h), log, 2);
        }
        leafLayer(site, f, dx, dz, g + 4, 2, true);
        leafLayer(site, f, dx, dz, g + 5, 2, true);
        leafLayer(site, f, dx, dz, g + 6, 1, false);
        leafLayer(site, f, dx, dz, g + 7, 1, true);
    }

    private static void leafLayer(Site site, Frame f, int dx, int dz, int y, int radius, boolean trimCorners) {
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState();
        for (int ax = -radius; ax <= radius; ax++) {
            for (int az = -radius; az <= radius; az++) {
                if (trimCorners && Math.abs(ax) == radius && Math.abs(az) == radius) {
                    continue;
                }
                int x = dx + ax;
                int z = dz + az;
                if (!site.in(x, z)) {
                    continue;
                }
                BlockPos p = f.at(x, z, y);
                if (site.level.getBlockState(p).isAir()) {
                    site.level.setBlock(p, leaf, 2);
                }
            }
        }
    }
}
