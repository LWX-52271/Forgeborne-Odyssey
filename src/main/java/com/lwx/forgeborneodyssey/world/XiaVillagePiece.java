package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.FieldRidgeBlock;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaCropBlock;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 夏朝自然村（无墙版）：河边一块整平的圆形台地，上面 2~3 簇房子、井、窖穴群、灰坑、
 * 陶窑、畜圈、田块、路土，村外一圈陶器随葬的平民墓。
 *
 * <p>跨区块怎么保证拼得对：结构 piece 的 boundingBox 一次盖住整座村（半径 70），
 * 每个区块的 {@code postProcess} 只写自己 chunk 的 {@code writeBox}；布局由
 * {@code layoutSeed} 完全决定、每次调用全量重算（不存中间状态），所以相邻区块
 * 各自算出来的布局逐格一致，跨区块边界不会错位。模板放置用
 * {@code StructurePlaceSettings.setBoundingBox(writeBox)} 让 vanilla 自己过滤，
 * 其余写入全部走 {@link #put}。
 */
public class XiaVillagePiece extends StructurePiece {

    /** 结构包围盒水平半径：村 40 + 墓 70。 */
    public static final int BOX_RADIUS = 70;
    public static final int FLOOR_DEPTH = 18;
    public static final int CLEAR_HEIGHT = 42;

    /** 树木/道路的保守半径（外壳半径最小 37，留 9 格过渡）。 */
    private static final double STRUCTURE_LIMIT = 28.0;
    private static final double OUTER_BASE = 40.5;
    private static final double WOBBLE_A = 2.0;
    private static final double WOBBLE_B = 1.2;
    private static final double WOBBLE_C = 0.3;
    private static final double BLEND = 9.0;
    private static final double ROAD_LIMIT = 27.0;
    /** 整平核能达到的最远半径：外缘最大半径减缓坡宽（44-9=35）。房子、田、圈按角度用实际边界 inFlat 判断。 */
    private static final double FLAT_LIMIT = OUTER_BASE + WOBBLE_A + WOBBLE_B + WOBBLE_C - BLEND;

    private static final String[] HOUSE_TEMPLATES = {
            "square_shallow_pit_house",
            "round_single_chamber_pit_house",
            "round_deep_pit_house",
            "round_ground_house",
            "two_room_pit_house",
            "rectangular_pit_house_with_hall",
            "gallery_ground_house",
            "raised_platform_house"
    };

    private final int baseY;
    private final long layoutSeed;
    /** 当前 postProcess 调用的本区块可写范围；只在 postProcess 内有值。 */
    private BoundingBox writeBox;

    public XiaVillagePiece(BlockPos center, int baseY, long seed) {
        super(ModStructures.XIA_VILLAGE_PIECE.get(), 0, new BoundingBox(
                center.getX() - BOX_RADIUS, baseY - FLOOR_DEPTH, center.getZ() - BOX_RADIUS,
                center.getX() + BOX_RADIUS, baseY + CLEAR_HEIGHT, center.getZ() + BOX_RADIUS));
        this.baseY = baseY;
        this.layoutSeed = seed;
    }

    public XiaVillagePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.XIA_VILLAGE_PIECE.get(), tag);
        this.baseY = tag.getInt("BaseY");
        this.layoutSeed = tag.getLong("Seed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("BaseY", this.baseY);
        tag.putLong("Seed", this.layoutSeed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        this.writeBox = box;
        int cx = (this.boundingBox.minX() + this.boundingBox.maxX()) / 2;
        int cz = (this.boundingBox.minZ() + this.boundingBox.maxZ()) / 2;
        if (intersectsSquare(box, cx, cz, (int) Math.ceil(OUTER_BASE + WOBBLE_A + WOBBLE_B + WOBBLE_C) + 3)) {
            this.shapeGround(level, cx, cz, box);
        }
        if (intersectsSquare(box, cx, cz, (int) Math.ceil(FLAT_LIMIT) + 4)) {
            this.buildVillage(level, level.getLevel(), cx, cz);
        }
        if (intersectsSquare(box, cx, cz, BOX_RADIUS + 2)) {
            this.buildGraves(level, cx, cz, chunkPos);
        }
        this.writeBox = null;
    }

    // ------------------------------------------------------------------ 写入过滤

    private boolean isWritable(BlockPos p) {
        return this.writeBox == null || this.writeBox.isInside(p);
    }

    private void put(WorldGenLevel level, BlockPos p, BlockState state) {
        if (this.isWritable(p)) {
            level.setBlock(p, state, 2);
        }
    }

    private void put(WorldGenLevel level, int x, int y, int z, BlockState state) {
        this.put(level, new BlockPos(x, y, z), state);
    }

    private static boolean intersectsSquare(BoundingBox box, int cx, int cz, int r) {
        return box.minX() <= cx + r && box.maxX() >= cx - r && box.minZ() <= cz + r && box.maxZ() >= cz - r;
    }

    // ------------------------------------------------------------------ 外缘与整平

    private double phase1() {
        return ((this.layoutSeed >>> 11) & 0xFFFFL) / 65536.0 * (Math.PI * 2.0);
    }

    private double phase2() {
        return ((this.layoutSeed >>> 33) & 0xFFFFL) / 65536.0 * (Math.PI * 2.0);
    }

    private double phase3() {
        return ((this.layoutSeed >>> 21) & 0xFFFFL) / 65536.0 * (Math.PI * 2.0);
    }

    /** 村的外缘半径：基础 40.5 格，带 3/5/7 次谐波起伏，落点 37~44 格（直径 74~88）。 */
    private double outerRadius(int dx, int dz) {
        double th = Math.atan2(dz, dx);
        return OUTER_BASE + WOBBLE_A * Math.sin(3.0 * th + this.phase1())
                + WOBBLE_B * Math.sin(5.0 * th + this.phase2())
                + WOBBLE_C * Math.sin(7.0 * th + this.phase3());
    }

    /** 目标地表顶层 y：平坦核压到 baseY，外缘 9 格按 smoothstep 缓坡混回原地形（限 ±10 格），不再切出黄土陡坎。 */
    private int targetTopY(int dx, int dz, int ground) {
        double r = Math.sqrt((double) dx * dx + (double) dz * dz);
        double radius = this.outerRadius(dx, dz);
        double flat = radius - BLEND;
        if (r <= flat) {
            return this.baseY;
        }
        double t = Math.max(0.0D, Math.min(1.0D, (r - flat) / BLEND));
        t = t * t * (3.0D - 2.0D * t);
        int g = Math.max(this.baseY - 10, Math.min(this.baseY + 10, ground));
        return this.baseY + (int) Math.round((g - this.baseY) * t);
    }

    /** 本列当前“地面”高度：从 baseY+36 往下扫，跳过空气、叶、原木、可替换植物，第一个实体方块即为地表。 */
    private int surfaceGroundY(WorldGenLevel level, int x, int z) {
        int top = this.baseY + CLEAR_HEIGHT - 2;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = top; y >= this.baseY - FLOOR_DEPTH + 2; y--) {
            BlockState state = level.getBlockState(m.set(x, y, z));
            if (state.isAir()) {
                continue;
            }
            if (state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.LOGS)
                    || state.canBeReplaced()) {
                continue;
            }
            return y;
        }
        return this.baseY;
    }

    /** 整平本区块负责的列：清地面以上、补土到目标高度、顶面一律铺草方块（村内不再是一片黄土）。 */
    private void shapeGround(WorldGenLevel level, int cx, int cz, BoundingBox box) {
        int limit = (int) Math.ceil(OUTER_BASE + WOBBLE_A + WOBBLE_B + WOBBLE_C) + 1;
        int x0 = Math.max(box.minX(), cx - limit);
        int x1 = Math.min(box.maxX(), cx + limit);
        int z0 = Math.max(box.minZ(), cz - limit);
        int z1 = Math.min(box.maxZ(), cz + limit);
        int clearTop = this.baseY + CLEAR_HEIGHT;
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int dx = x - cx;
                int dz = z - cz;
                double r = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (r > this.outerRadius(dx, dz)) {
                    continue;
                }
                int ground = this.surfaceGroundY(level, x, z);
                int target = this.targetTopY(dx, dz, ground);
                // 整根树跨区块/跨村界时只清到一半会留下半截树：这一列里只要还留着原木或树叶，就整列不动
                boolean treeColumn = false;
                for (int y = target + 1; y <= clearTop; y++) {
                    BlockState s = level.getBlockState(m.set(x, y, z));
                    if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES)) {
                        treeColumn = true;
                        break;
                    }
                }
                if (treeColumn) {
                    continue;
                }
                for (int y = target + 1; y <= clearTop; y++) {
                    m.set(x, y, z);
                    if (!level.getBlockState(m).isAir()) {
                        level.setBlock(m, air, 2);
                    }
                }
                if (ground < target) {
                    for (int y = ground + 1; y < target; y++) {
                        level.setBlock(m.set(x, y, z), dirt, 2);
                    }
                }
                level.setBlock(m.set(x, target, z), grass, 2);
            }
        }
    }

    // ------------------------------------------------------------------ 布局小工具

    private static int[] rect(int minX, int maxX, int minZ, int maxZ) {
        return new int[]{minX, maxX, minZ, maxZ};
    }

    private static int[] expand(int[] r, int pad) {
        return new int[]{r[0] - pad, r[1] + pad, r[2] - pad, r[3] + pad};
    }

    private static boolean overlap(int[] a, int[] b) {
        return a[0] <= b[1] && a[1] >= b[0] && a[2] <= b[3] && a[3] >= b[2];
    }

    private static boolean isFree(List<int[]> taken, int[] r) {
        for (int[] t : taken) {
            if (overlap(t, r)) {
                return false;
            }
        }
        return true;
    }

    private static boolean insideAny(List<int[]> rects, int x, int z) {
        for (int[] r : rects) {
            if (x >= r[0] && x <= r[1] && z >= r[2] && z <= r[3]) {
                return true;
            }
        }
        return false;
    }

    /**
     * 矩形是否完全落在整平核内：按每个角自己的角度取外缘半径减去缓坡宽（再留 1 格安全边），
     * 而不是固定 28 圆。整平核半径随外缘起伏在 28~35 之间，外圈能多出一圈可放田/圈/房的地方。
     */
    private boolean inFlat(int[] r) {
        int[] xs = {r[0], r[1]};
        int[] zs = {r[2], r[3]};
        for (int x : xs) {
            for (int z : zs) {
                double rr = Math.sqrt((double) x * x + (double) z * z);
                if (rr > this.outerRadius(x, z) - BLEND - 1.0D) {
                    return false;
                }
            }
        }
        return true;
    }

    private static Direction toward(int fromX, int fromZ, int toX, int toZ) {
        int dx = toX - fromX;
        int dz = toZ - fromZ;
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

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

    private static void shuffle(int[] a, RandomSource rng) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    private static StructureTemplate template(ServerLevel server, String name) {
        return server.getStructureManager().get(new ResourceLocation(ForgeborneOdyssey.MOD_ID, name)).orElse(null);
    }

    // ------------------------------------------------------------------ 房子

    private record Footprint(String name, StructureTemplate template, Rotation rotation, BlockPos pivot,
                             BlockPos corner, Vec3i size, Vec3i rotSize,
                             int minX, int maxX, int minZ, int maxZ,
                             BlockPos frontLocal, Direction facing) {
    }

    /** 跟 SettlementFeature.measure 同一套：旋转后真实包围盒、放置角点（户外地面层对 baseY）。 */
    private static Footprint measure(StructureTemplate template, String name, BlockPos pos, Direction facing) {
        Vec3i size = template.getSize();
        BlockPos front = HouseGround.frontPos(template);
        BlockPos centerTpl = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
        Direction frontDir = front == null ? null : toward(centerTpl.getX(), centerTpl.getZ(), front.getX(), front.getZ());
        Rotation rotation = frontDir == null ? Rotation.NONE : rotationFor(frontDir, facing);
        Vec3i rotSize = template.getSize(rotation);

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
        return new Footprint(name, template, rotation, pivot, corner, size, rotSize,
                cornerX + rotMinX, cornerX + rotMaxX, cornerZ + rotMinZ, cornerZ + rotMaxZ,
                front, facing);
    }

    /** 门前 3×2 门坪是否都不压在已占用区上（不然别家的房子/田会被门坪啃掉一块）。 */
    private static boolean apronFree(Footprint fp, int cx, int cz, List<int[]> taken) {
        BlockPos front = fp.frontLocal();
        if (front == null) {
            return true;
        }
        Vec3i size = fp.size();
        BlockPos centerTpl = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
        Direction outward = toward(centerTpl.getX(), centerTpl.getZ(), front.getX(), front.getZ());
        Direction side = outward.getClockWise();
        for (int d = 1; d <= 2; d++) {
            for (int i = -1; i <= 1; i++) {
                int lx = front.getX() + outward.getStepX() * d + side.getStepX() * i;
                int lz = front.getZ() + outward.getStepZ() * d + side.getStepZ() * i;
                if (lx >= 0 && lx < size.getX() && lz >= 0 && lz < size.getZ()) {
                    continue;
                }
                BlockPos p = StructureTemplate.transform(new BlockPos(lx, 0, lz), Mirror.NONE, fp.rotation(), fp.pivot())
                        .offset(fp.corner().getX(), 0, fp.corner().getZ());
                int dx = p.getX() - cx;
                int dz = p.getZ() - cz;
                if (!isFree(taken, rect(dx, dx, dz, dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void placeHouse(WorldGenLevel level, RandomSource rng, Footprint fp) {
        long seed = rng.nextLong();
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(fp.rotation())
                .setRotationPivot(fp.pivot())
                .setIgnoreEntities(true)
                .setKnownShape(true)
                .setBoundingBox(this.writeBox);
        fp.template().placeInWorld(level, fp.corner(), fp.pivot(), settings, RandomSource.create(seed), 2);
        this.levelDoorApron(level, fp);
        this.scrubHelpers(level, fp.corner(), fp.rotSize());
        // 房里的火塘生成即点着（长明火种），村民傍晚围着取暖才有火可用
        Vec3i rs = fp.rotSize();
        for (int dx = 0; dx < rs.getX(); dx++) {
            for (int dy = 0; dy < rs.getY(); dy++) {
                for (int dz = 0; dz < rs.getZ(); dz++) {
                    BlockPos p = new BlockPos(fp.corner().getX() + dx, fp.corner().getY() + dy, fp.corner().getZ() + dz);
                    if (!this.isWritable(p)) {
                        continue;
                    }
                    if (level.getBlockState(p).is(ModBlocks.FIRE_PIT_BLOCK.get())) {
                        PitHouseFeature.igniteVillageHearth(level, p);
                    }
                }
            }
        }
    }

    /** 门坪 3×2 的世界坐标格子：跟 HouseGround.levelDoorApron 同一套算法。 */
    private void forEachApronCell(Footprint fp, java.util.function.BiConsumer<Integer, Integer> action) {
        BlockPos front = fp.frontLocal();
        if (front == null) {
            return;
        }
        Vec3i size = fp.size();
        BlockPos centerTpl = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
        Direction outward = toward(centerTpl.getX(), centerTpl.getZ(), front.getX(), front.getZ());
        Direction side = outward.getClockWise();
        for (int d = 1; d <= 2; d++) {
            for (int i = -1; i <= 1; i++) {
                int lx = front.getX() + outward.getStepX() * d + side.getStepX() * i;
                int lz = front.getZ() + outward.getStepZ() * d + side.getStepZ() * i;
                if (lx >= 0 && lx < size.getX() && lz >= 0 && lz < size.getZ()) {
                    continue;
                }
                BlockPos p = StructureTemplate.transform(new BlockPos(lx, 0, lz), Mirror.NONE, fp.rotation(), fp.pivot())
                        .offset(fp.corner().getX(), 0, fp.corner().getZ());
                action.accept(p.getX(), p.getZ());
            }
        }
    }

    /** 门口整平：跟 HouseGround.levelDoorApron 一样的 3×2，但每次写入都过 writeBox 过滤。 */
    private void levelDoorApron(WorldGenLevel level, Footprint fp) {
        int groundY = fp.corner().getY() + HouseGround.top(fp.name());
        this.forEachApronCell(fp, (gx, gz) -> {
                // 门坪所在列：清掉可能挡住入口的高台，低洼处补土，再铺粗泥地
                for (int dy = 1; dy <= 8; dy++) {
                    this.put(level, gx, groundY + dy, gz, Blocks.AIR.defaultBlockState());
                }
                for (int dy = 1; dy <= 4; dy++) {
                    BlockPos below = new BlockPos(gx, groundY - dy, gz);
                    if (this.isWritable(below) && level.getBlockState(below).isAir()) {
                        this.put(level, below, Blocks.DIRT.defaultBlockState());
                    }
                }
                this.put(level, gx, groundY, gz, Blocks.COARSE_DIRT.defaultBlockState());
        });
    }

    /** 模板里忘了清的结构方块、拼图方块、屏障，摆完一律抹成空气（只读本区块内的格子）。 */
    private void scrubHelpers(WorldGenLevel level, BlockPos corner, Vec3i size) {
        for (int dx = -1; dx <= size.getX(); dx++) {
            for (int dy = -1; dy <= size.getY() + 1; dy++) {
                for (int dz = -1; dz <= size.getZ(); dz++) {
                    BlockPos p = new BlockPos(corner.getX() + dx, corner.getY() + dy, corner.getZ() + dz);
                    if (!this.isWritable(p)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(p);
                    if (state.is(Blocks.STRUCTURE_BLOCK) || state.is(Blocks.JIGSAW) || state.is(Blocks.BARRIER)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 自然村主体

    private void buildVillage(WorldGenLevel level, ServerLevel server, int cx, int cz) {
        RandomSource rng = RandomSource.create(this.layoutSeed);
        List<int[]> taken = new ArrayList<>();
        List<int[]> occupied = new ArrayList<>();

        // 0) 村心大井 + 地下核心块（不在地上占格，免得在路面挖个看不见的洞）
        occupied.add(rect(-2, 1, -2, 1));
        taken.add(rect(-4, 3, -4, 3));
        this.placeBigWell(level, cx, cz);
        this.put(level, cx + 2, this.baseY - 1, cz + 2, ModBlocks.VILLAGE_CORE.get().defaultBlockState());

        // 1) 读模板（模板缺一个就跳过那个模板）
        List<String> names = new ArrayList<>();
        List<StructureTemplate> templates = new ArrayList<>();
        for (String name : HOUSE_TEMPLATES) {
            StructureTemplate t = template(server, name);
            if (t != null) {
                names.add(name);
                templates.add(t);
            }
        }
        if (templates.isEmpty()) {
            return;
        }

        // 2) 分簇：2 簇时 8~9 户、3 簇时 9~10 户，每簇 3~5 户
        int clusterCount = 2 + rng.nextInt(2);
        int houseCount = clusterCount == 3 ? 9 + rng.nextInt(2) : 8 + rng.nextInt(2);
        int[] perCluster = new int[clusterCount];
        if (clusterCount == 2) {
            perCluster[0] = houseCount - houseCount / 2;
            perCluster[1] = houseCount / 2;
        } else {
            Arrays.fill(perCluster, 3);
            int extra = houseCount - 9;
            for (int i = 0; i < extra; i++) {
                perCluster[rng.nextInt(clusterCount)]++;
            }
        }
        int[] clusterDx = new int[clusterCount];
        int[] clusterDz = new int[clusterCount];
        double rot0 = rng.nextDouble() * (Math.PI * 2.0);
        for (int c = 0; c < clusterCount; c++) {
            double ang = rot0 + c * (Math.PI * 2.0 / clusterCount) + (rng.nextDouble() - 0.5D) * 0.45D;
            double dist = (clusterCount == 2 ? 12.5D + rng.nextDouble() * 2.5D : 12.5D + rng.nextDouble() * 3.0D);
            clusterDx[c] = (int) Math.round(Math.cos(ang) * dist);
            clusterDz[c] = (int) Math.round(Math.sin(ang) * dist);
        }

        int pool = templates.size();
        int[] order = new int[pool];
        for (int i = 0; i < pool; i++) {
            order[i] = i;
        }
        shuffle(order, rng);
        int orderPos = 0;
        List<Footprint> houses = new ArrayList<>();

        for (int c = 0; c < clusterCount; c++) {
            int placed = 0;
            for (int attempt = 0; attempt < 700 && placed < perCluster[c]; attempt++) {
                if (orderPos >= pool) {
                    shuffle(order, rng);
                    orderPos = 0;
                }
                int ti = order[orderPos++];
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 2.0D + rng.nextDouble() * 7.0D;
                int dx = clusterDx[c] + (int) Math.round(Math.cos(ang) * rr);
                int dz = clusterDz[c] + (int) Math.round(Math.sin(ang) * rr);
                Direction facing = toward(dx, dz, clusterDx[c], clusterDz[c]);
                Footprint fp = measure(templates.get(ti), names.get(ti),
                        new BlockPos(cx + dx, this.baseY, cz + dz), facing);
                int[] r = rect(fp.minX() - cx, fp.maxX() - cx, fp.minZ() - cz, fp.maxZ() - cz);
                if (!inFlat(r) || !isFree(taken, r) || !apronFree(fp, cx, cz, taken)) {
                    continue;
                }
                taken.add(expand(r, 1));
                occupied.add(r);
                houses.add(fp);
                placed++;
            }
            // 兜底：随机尝试放不满时系统扫描（先在簇心附近找，再扫全村），保证每簇户数
            for (int pass = 0; pass < 2 && placed < perCluster[c]; pass++) {
                for (int dx = -27; dx <= 27 && placed < perCluster[c]; dx++) {
                    for (int dz = -27; dz <= 27 && placed < perCluster[c]; dz++) {
                        if (dx * dx + dz * dz > 27 * 27 || ((dx * 3 + dz * 5 + pass) & 1) != 0) {
                            continue;
                        }
                        int ex = dx - clusterDx[c];
                        int ez = dz - clusterDz[c];
                        if (pass == 0 && ex * ex + ez * ez > 12 * 12) {
                            continue;
                        }
                        if (orderPos >= pool) {
                            shuffle(order, rng);
                            orderPos = 0;
                        }
                        int ti = order[orderPos++];
                        Direction facing = toward(dx, dz, clusterDx[c], clusterDz[c]);
                        Footprint fp = measure(templates.get(ti), names.get(ti),
                                new BlockPos(cx + dx, this.baseY, cz + dz), facing);
                        int[] r = rect(fp.minX() - cx, fp.maxX() - cx, fp.minZ() - cz, fp.maxZ() - cz);
                        if (!inFlat(r) || !isFree(taken, r) || !apronFree(fp, cx, cz, taken)) {
                            continue;
                        }
                        taken.add(expand(r, 1));
                        occupied.add(r);
                        houses.add(fp);
                        placed++;
                    }
                }
            }
        }
        for (Footprint fp : houses) {
            this.placeHouse(level, rng, fp);
        }

        // 3) 畜圈先占位：1~2 个，在整平核外圈找地（常规尺寸随机 → 常规网格 → 紧凑 5×6 网格兜底），不再被小物件挤掉
        int pens = 1 + rng.nextInt(2);
        for (int n = 0; n < pens; n++) {
            boolean placed = false;
            for (int attempt = 0; attempt < 600 && !placed; attempt++) {
                int w = 7 + rng.nextInt(3);
                int d = 8 + rng.nextInt(4);
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 9.0D + rng.nextDouble() * 15.0D;
                int cdx = (int) Math.round(Math.cos(ang) * rr);
                int cdz = (int) Math.round(Math.sin(ang) * rr);
                int left = cdx - w / 2;
                int top = cdz - d / 2;
                int[] r = rect(left, left + w - 1, top, top + d - 1);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(expand(r, 1));
                occupied.add(r);
                this.placePen(level, rng, cx + left, cz + top, w, d);
                placed = true;
            }
            // 兜底：第一层常规 7×8，第二层紧凑 5×6，各扫遍整平核
            int[][] penSizes = {{7, 8}, {5, 6}};
            for (int si = 0; si < penSizes.length && !placed; si++) {
                int w = penSizes[si][0];
                int d = penSizes[si][1];
                for (int gx = -34; gx <= 34 && !placed; gx++) {
                    for (int gz = -34; gz <= 34 && !placed; gz++) {
                        if (((gx * 3 + gz * 5 + si) & 1) != 0) {
                            continue;
                        }
                        int left = gx - w / 2;
                        int top = gz - d / 2;
                        int[] r = rect(left, left + w - 1, top, top + d - 1);
                        if (!inFlat(r) || !isFree(taken, r)) {
                            continue;
                        }
                        taken.add(expand(r, 1));
                        occupied.add(r);
                        this.placePen(level, rng, cx + left, cz + top, w, d);
                        placed = true;
                    }
                }
            }
        }

        // 4) 田块先占位：4~6 块，前 4 块必含粟、黍、稻、豆各一种（常规尺寸随机 → 常规网格 → 紧凑 5×6 网格兜底）
        XiaCropBlock.Kind[] kinds = XiaCropBlock.Kind.values();
        XiaCropBlock.Kind[] baseKinds = {XiaCropBlock.Kind.MILLET, XiaCropBlock.Kind.RICE,
                XiaCropBlock.Kind.BROOMCORN_MILLET, XiaCropBlock.Kind.SOYBEAN};
        for (int i = 0; i < baseKinds.length; i++) {
            int j = i + rng.nextInt(baseKinds.length - i);
            XiaCropBlock.Kind t = baseKinds[i];
            baseKinds[i] = baseKinds[j];
            baseKinds[j] = t;
        }
        int fields = 4 + rng.nextInt(3);
        for (int n = 0; n < fields; n++) {
            XiaCropBlock.Kind kind = n < baseKinds.length ? baseKinds[n] : kinds[rng.nextInt(kinds.length)];
            boolean placed = false;
            for (int attempt = 0; attempt < 600 && !placed; attempt++) {
                int w = 6 + rng.nextInt(2);
                int d = 7 + rng.nextInt(2);
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 8.0D + rng.nextDouble() * 15.0D;
                int cdx = (int) Math.round(Math.cos(ang) * rr);
                int cdz = (int) Math.round(Math.sin(ang) * rr);
                int left = cdx - w / 2;
                int top = cdz - d / 2;
                int[] r = rect(left, left + w - 1, top, top + d - 1);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(expand(r, 1));
                occupied.add(r);
                this.placeField(level, rng, cx + left, cz + top, w, d, kind);
                placed = true;
            }
            // 兜底：第一层常规 6×7，第二层紧凑 5×6，各扫遍整平核
            int[][] fieldSizes = {{6, 7}, {5, 6}};
            for (int si = 0; si < fieldSizes.length && !placed; si++) {
                int w = fieldSizes[si][0];
                int d = fieldSizes[si][1];
                for (int gx = -34; gx <= 34 && !placed; gx++) {
                    for (int gz = -34; gz <= 34 && !placed; gz++) {
                        if (((gx * 5 + gz * 3 + si) & 1) != 0) {
                            continue;
                        }
                        int left = gx - w / 2;
                        int top = gz - d / 2;
                        int[] r = rect(left, left + w - 1, top, top + d - 1);
                        if (!inFlat(r) || !isFree(taken, r)) {
                            continue;
                        }
                        taken.add(expand(r, 1));
                        occupied.add(r);
                        this.placeField(level, rng, cx + left, cz + top, w, d, kind);
                        placed = true;
                    }
                }
            }
        }

        // 5) 小井 1~2 口（村心大井之外）
        int smallWells = 1 + rng.nextInt(2);
        for (int n = 0; n < smallWells; n++) {
            for (int attempt = 0; attempt < 160; attempt++) {
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 8.0D + rng.nextDouble() * 18.0D;
                int dx = (int) Math.round(Math.cos(ang) * rr);
                int dz = (int) Math.round(Math.sin(ang) * rr);
                int[] r = rect(dx - 2, dx + 2, dz - 2, dz + 2);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(expand(r, 1));
                occupied.add(rect(dx - 1, dx + 1, dz - 1, dz + 1));
                this.placeSmallWell(level, cx + dx, cz + dz);
                break;
            }
        }

        // 4) 窖穴群 4~6 个
        int pits = 4 + rng.nextInt(3);
        for (int n = 0; n < pits; n++) {
            for (int attempt = 0; attempt < 200; attempt++) {
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 7.0D + rng.nextDouble() * 19.0D;
                int dx = (int) Math.round(Math.cos(ang) * rr);
                int dz = (int) Math.round(Math.sin(ang) * rr);
                int[] r = rect(dx - 1, dx + 2, dz - 1, dz + 2);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(r);
                occupied.add(rect(dx, dx + 1, dz, dz + 1));
                this.placeStoragePit(level, rng, cx + dx, this.baseY, cz + dz);
                break;
            }
        }

        // 5) 灰坑 2~4 个（2~3 格见方、下挖 1 格，坑底灰烬/碎陶）
        int ashPits = 2 + rng.nextInt(3);
        for (int n = 0; n < ashPits; n++) {
            for (int attempt = 0; attempt < 200; attempt++) {
                int w = 2 + rng.nextInt(2);
                int d = 2 + rng.nextInt(2);
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 7.0D + rng.nextDouble() * 19.0D;
                int dx = (int) Math.round(Math.cos(ang) * rr);
                int dz = (int) Math.round(Math.sin(ang) * rr);
                int[] r = rect(dx - 1, dx + w, dz - 1, dz + d);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(r);
                occupied.add(rect(dx, dx + w - 1, dz, dz + d - 1));
                this.placeAshPit(level, rng, cx + dx, cz + dz, w, d);
                break;
            }
        }

        // 6) 陶窑 2 座（一台 pit_kiln + 旁边一堆窑灰）
        for (int n = 0; n < 2; n++) {
            for (int attempt = 0; attempt < 260; attempt++) {
                double ang = rng.nextDouble() * (Math.PI * 2.0);
                double rr = 8.0D + rng.nextDouble() * 18.0D;
                int dx = (int) Math.round(Math.cos(ang) * rr);
                int dz = (int) Math.round(Math.sin(ang) * rr);
                int[] r = rect(dx - 1, dx + 2, dz - 1, dz + 1);
                if (!inFlat(r) || !isFree(taken, r)) {
                    continue;
                }
                taken.add(r);
                occupied.add(rect(dx, dx + 1, dz, dz));
                Direction kf = Direction.from2DDataValue(rng.nextInt(4));
                BlockState kiln = ModBlocks.PIT_KILN.get().defaultBlockState();
                if (kiln.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    kiln = kiln.setValue(BlockStateProperties.HORIZONTAL_FACING, kf);
                }
                this.put(level, cx + dx, this.baseY + 1, cz + dz, kiln);
                Direction af = Direction.from2DDataValue(rng.nextInt(4));
                BlockState ash = ModBlocks.KILN_ASH_PILE.get().defaultBlockState();
                if (ash.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    ash = ash.setValue(BlockStateProperties.HORIZONTAL_FACING, af);
                }
                this.put(level, cx + dx + 1, this.baseY + 1, cz + dz, ash);
                break;
            }
        }

        // 7) 畜圈/田块已在上方（第 3、4 步）先占位，这里不再重复放置

        // 9) 路土：村心小广场（半径 ~3.2 格）+ 到每个簇心的 L 形 3 宽路
        BlockState road = ModBlocks.ROAD_SOIL.get().defaultBlockState();
        int maskOff = 36;
        boolean[][] blocked = new boolean[maskOff * 2 + 1][maskOff * 2 + 1];
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10.5D) {
                    continue;
                }
                if (insideAny(occupied, dx, dz)) {
                    continue;
                }
                blocked[dx + maskOff][dz + maskOff] = true;
                this.put(level, cx + dx, this.baseY, cz + dz, road);
            }
        }
        for (int c = 0; c < clusterCount; c++) {
            int tx = clusterDx[c];
            int tz = clusterDz[c];
            for (int x = Math.min(0, tx); x <= Math.max(0, tx); x++) {
                for (int off = -1; off <= 1; off++) {
                    this.roadCell(level, cx, cz, x, off, occupied, road, blocked, maskOff);
                }
            }
            for (int z = Math.min(0, tz); z <= Math.max(0, tz); z++) {
                for (int off = -1; off <= 1; off++) {
                    this.roadCell(level, cx, cz, tx + off, z, occupied, road, blocked, maskOff);
                }
            }
        }
        // 门坪也算「不可长草」的格子
        for (Footprint fp : houses) {
            this.forEachApronCell(fp, (gx, gz) -> {
                int ax = gx - cx;
                int az = gz - cz;
                if (ax >= -maskOff && ax <= maskOff && az >= -maskOff && az <= maskOff) {
                    blocked[ax + maskOff][az + maskOff] = true;
                }
            });
        }

        // 10) 绿化：空地上长草、蕨、野花、高草和零星小树（橡树/白桦）
        this.plantVegetation(level, cx, cz, taken, occupied, blocked, maskOff);
    }

    private void roadCell(WorldGenLevel level, int cx, int cz, int dx, int dz, List<int[]> occupied, BlockState road,
                          boolean[][] blocked, int maskOff) {
        if (dx * dx + dz * dz > ROAD_LIMIT * ROAD_LIMIT) {
            return;
        }
        if (insideAny(occupied, dx, dz)) {
            return;
        }
        if (Math.abs(dx) <= maskOff && Math.abs(dz) <= maskOff) {
            blocked[dx + maskOff][dz + maskOff] = true;
        }
        this.put(level, cx + dx, this.baseY, cz + dz, road);
    }

    // ------------------------------------------------------------------ 绿化

    private static long mix64(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private long cellHash(int dx, int dz, long salt) {
        long h = this.layoutSeed ^ ((long) dx * 0x9E3779B97F4A7C15L)
                ^ ((long) dz * 0xC2B2AE3D27D4EB4FL) ^ salt;
        return mix64(h);
    }

    private static final Block[] FLOWERS = {
            Blocks.DANDELION, Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET
    };

    /**
     * 在空地（不在建筑/田/圈/路/门坪上）的草方块上撒植被：约 30% 的格子长东西，
     * 其中 3/10 野花、1/6 高草、余下短草（夹杂少量蕨）。每格结果只由 layoutSeed 和坐标哈希决定，
     * 不同区块各自重算得到完全相同的花草；只写写得了的格子，读方块前先确认在本区块 writeBox 内。
     */
    private void plantVegetation(WorldGenLevel level, int cx, int cz, List<int[]> taken, List<int[]> occupied,
                                 boolean[][] blocked, int maskOff) {
        int lim = maskOff;
        for (int dx = -lim; dx <= lim; dx++) {
            for (int dz = -lim; dz <= lim; dz++) {
                double r = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (r > this.outerRadius(dx, dz) - BLEND) {
                    continue;
                }
                if (insideAny(taken, dx, dz) || insideAny(occupied, dx, dz)) {
                    continue;
                }
                if (blocked[dx + maskOff][dz + maskOff]) {
                    continue;
                }
                long h = this.cellHash(dx, dz, 0x2F6E2B1A7C4D5E3FL);
                double roll = ((h >>> 48) & 0xFFFFL) / 65536.0;
                if (roll >= 0.30D) {
                    continue;
                }
                BlockPos base = new BlockPos(cx + dx, this.baseY, cz + dz);
                if (!this.isWritable(base)) {
                    continue;
                }
                if (!level.getBlockState(base).is(Blocks.GRASS_BLOCK)) {
                    continue;
                }
                BlockPos above = base.above();
                if (!level.getBlockState(above).isAir()) {
                    continue;
                }
                BlockState plant;
                boolean tall = false;
                if (roll < 0.09D) {
                    plant = FLOWERS[(int) ((h >>> 8) % FLOWERS.length)].defaultBlockState();
                } else if (roll < 0.14D) {
                    tall = true;
                    plant = Blocks.TALL_GRASS.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
                } else {
                    boolean fern = ((h >>> 20) & 7L) == 0L;
                    plant = (fern ? Blocks.FERN : Blocks.GRASS).defaultBlockState();
                }
                this.put(level, above, plant);
                if (tall) {
                    this.put(level, above.above(), Blocks.TALL_GRASS.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                }
            }
        }
        RandomSource treeRng = RandomSource.create(this.layoutSeed ^ 0x51ED270B4A1F3C2DL);
        List<int[]> trees = new ArrayList<>();
        int treesWanted = 6 + treeRng.nextInt(3);
        for (int attempt = 0; attempt < 500 && trees.size() < treesWanted; attempt++) {
            int dx = treeRng.nextInt(53) - 26;
            int dz = treeRng.nextInt(53) - 26;
            double r = Math.sqrt((double) dx * dx + (double) dz * dz);
            double edge = this.outerRadius(dx, dz) - BLEND - 2.0;
            if (r < 8.0D || r > Math.min(edge, STRUCTURE_LIMIT - 1.0D)) {
                continue;
            }
            if (!isFree(taken, rect(dx - 2, dx + 2, dz - 2, dz + 2))) {
                continue;
            }
            boolean onRoad = false;
            for (int ax = dx - 2; ax <= dx + 2 && !onRoad; ax++) {
                for (int az = dz - 2; az <= dz + 2 && !onRoad; az++) {
                    if (Math.abs(ax) <= lim && Math.abs(az) <= lim && blocked[ax + lim][az + lim]) {
                        onRoad = true;
                    }
                }
            }
            if (onRoad) {
                continue;
            }
            boolean tooClose = false;
            for (int[] t : trees) {
                if (Math.abs(t[0] - dx) <= 5 && Math.abs(t[1] - dz) <= 5) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            trees.add(new int[]{dx, dz});
        }
        for (int[] t : trees) {
            this.placeTree(level, cx + t[0], cz + t[1], treeRng);
        }
    }

    /** 一棵小树：橡树或白桦，树干 4~5 格，树冠半径 2（去掉四角）+ 顶部一圈。 */
    private void placeTree(WorldGenLevel level, int x, int z, RandomSource rng) {
        boolean birch = rng.nextFloat() < 0.35F;
        int h = 4 + rng.nextInt(2);
        Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
        Block leaves = birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES;
        BlockState leafState = leaves.defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, Boolean.TRUE)
                .setValue(LeavesBlock.DISTANCE, 7);
        for (int dy = 1; dy <= h; dy++) {
            this.put(level, x, this.baseY + dy, z, log.defaultBlockState());
        }
        for (int dy = h - 2; dy <= h; dy++) {
            for (int lx = -2; lx <= 2; lx++) {
                for (int lz = -2; lz <= 2; lz++) {
                    if (Math.abs(lx) == 2 && Math.abs(lz) == 2) {
                        continue;
                    }
                    if (lx == 0 && lz == 0) {
                        continue;
                    }
                    this.put(level, x + lx, this.baseY + dy, z + lz, leafState);
                }
            }
        }
        for (int lx = -1; lx <= 1; lx++) {
            for (int lz = -1; lz <= 1; lz++) {
                if (Math.abs(lx) == 1 && Math.abs(lz) == 1) {
                    continue;
                }
                this.put(level, x + lx, this.baseY + h + 1, z + lz, leafState);
            }
        }
    }

    // ------------------------------------------------------------------ 井

    /** 村心大井：4×4 铺石井台，中间 2×2 木框 5 层到水面，水面 2×2 水。全部整体抬在 baseY+1 上。 */
    private void placeBigWell(WorldGenLevel level, int cx, int cz) {
        int topY = this.baseY + 1;
        BlockState paving = ModBlocks.WELL_PAVING.get().defaultBlockState();
        BlockState frame = ModBlocks.WELL_SHAFT_CORNER.get().defaultBlockState();
        for (int dx = -2; dx <= 1; dx++) {
            for (int dz = -2; dz <= 1; dz++) {
                boolean mouth = dx >= -1 && dx <= 0 && dz >= -1 && dz <= 0;
                if (mouth) {
                    continue;
                }
                this.put(level, cx + dx, topY, cz + dz, paving);
            }
        }
        int depth = 5;
        for (int d = 0; d < depth; d++) {
            int y = topY - d;
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    Direction f = cornerFacing(dx, dz);
                    BlockState st = frame.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                            ? frame.setValue(BlockStateProperties.HORIZONTAL_FACING, f) : frame;
                    this.put(level, cx + dx, y, cz + dz, st);
                }
            }
        }
        for (int dx = -1; dx <= 0; dx++) {
            for (int dz = -1; dz <= 0; dz++) {
                this.put(level, cx + dx, topY - depth, cz + dz, Blocks.WATER.defaultBlockState());
            }
        }
    }

    /** 小井：3×3 井台石环 + 中间 1 格井圈往下 3 层井圈 + 水面（顶面同样在 baseY+1）。 */
    private void placeSmallWell(WorldGenLevel level, int x, int z) {
        int topY = this.baseY + 1;
        BlockState paving = ModBlocks.WELL_PAVING.get().defaultBlockState();
        BlockState casing = ModBlocks.WELL_CASING.get().defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                this.put(level, x + dx, topY, z + dz, paving);
            }
        }
        this.put(level, x, topY, z, Blocks.AIR.defaultBlockState());
        for (int d = 1; d <= 3; d++) {
            this.put(level, x, topY - d, z, casing);
        }
        this.put(level, x, topY - 4, z, Blocks.WATER.defaultBlockState());
    }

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

    // ------------------------------------------------------------------ 窖穴 / 灰坑

    /** 窖穴：1×1 坑口（storage_pit_mouth 盖口）、下方 2×2 储物空间、夯壁夯底、坑底 1~2 只陶罐。 */
    private void placeStoragePit(WorldGenLevel level, RandomSource rng, int x, int y, int z) {
        BlockState mud = ModBlocks.RAMMED_EARTH.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int d = 0; d <= 2; d++) {
            this.put(level, x, y - d, z, air);
        }
        for (int d = 3; d <= 4; d++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    this.put(level, x + dx, y - d, z + dz, air);
                }
            }
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int d = 1; d <= 4; d++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    boolean edge = dx == -1 || dz == -1 || dx == 2 || dz == 2;
                    if (!edge) {
                        continue;
                    }
                    m.set(x + dx, y - d, z + dz);
                    if (this.isWritable(m) && !level.getBlockState(m).isAir()) {
                        level.setBlock(m, mud, 2);
                    }
                }
            }
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                this.put(level, x + dx, y - 5, z + dz, mud);
            }
        }
        BlockState pot = ModBlocks.STORAGE_POT_BLOCK.get().defaultBlockState();
        this.put(level, x + rng.nextInt(2), y - 4, z + rng.nextInt(2), pot);
        if (rng.nextFloat() < 0.6F) {
            this.put(level, x + rng.nextInt(2), y - 4, z + rng.nextInt(2), pot);
        }
        this.put(level, x, y + 1, z, ModBlocks.STORAGE_PIT_MOUTH.get().defaultBlockState());
    }

    /** 灰坑：下挖 1 格，坑底铺灰烬碎屑（偶混碎陶片）。 */
    private void placeAshPit(WorldGenLevel level, RandomSource rng, int x, int z, int w, int d) {
        for (int ix = 0; ix < w; ix++) {
            for (int iz = 0; iz < d; iz++) {
                this.put(level, x + ix, this.baseY, z + iz, Blocks.AIR.defaultBlockState());
                BlockState floor = rng.nextFloat() < 0.22F
                        ? ModBlocks.POTTERY_LITTER.get().defaultBlockState()
                        : ModBlocks.ASH_LITTER.get().defaultBlockState();
                this.put(level, x + ix, this.baseY - 1, z + iz, floor);
            }
        }
    }

    // ------------------------------------------------------------------ 畜圈

    /** 栅栏圈：朝村心一侧留 1 格栏门（关着，右击开），圈内放 1 个木槽并预装 8 份麦作料。 */
    private void placePen(WorldGenLevel level, RandomSource rng, int x0, int z0, int w, int d) {
        int cdx = x0 + w / 2;
        int cdz = z0 + d / 2;
        Direction toward = toward(cdx, cdz, 0, 0);
        int gx;
        int gz;
        Direction gateFacing;
        switch (toward) {
            case NORTH -> {
                gx = x0 + w / 2;
                gz = z0;
                gateFacing = Direction.NORTH;
            }
            case SOUTH -> {
                gx = x0 + w / 2;
                gz = z0 + d - 1;
                gateFacing = Direction.NORTH;
            }
            case WEST -> {
                gx = x0;
                gz = z0 + d / 2;
                gateFacing = Direction.EAST;
            }
            default -> {
                gx = x0 + w - 1;
                gz = z0 + d / 2;
                gateFacing = Direction.EAST;
            }
        }
        boolean[][] fence = new boolean[d][w];
        for (int iz = 0; iz < d; iz++) {
            for (int ix = 0; ix < w; ix++) {
                boolean perimeter = ix == 0 || ix == w - 1 || iz == 0 || iz == d - 1;
                if (!perimeter) {
                    continue;
                }
                if (x0 + ix == gx && z0 + iz == gz) {
                    continue;
                }
                fence[iz][ix] = true;
            }
        }
        BlockState fenceBase = ModBlocks.WOODEN_FENCE.get().defaultBlockState();
        for (int iz = 0; iz < d; iz++) {
            for (int ix = 0; ix < w; ix++) {
                if (!fence[iz][ix]) {
                    continue;
                }
                boolean north = this.penConn(fence, x0, z0, gx, gz, ix, iz, 0, -1, w, d);
                boolean east = this.penConn(fence, x0, z0, gx, gz, ix, iz, 1, 0, w, d);
                boolean south = this.penConn(fence, x0, z0, gx, gz, ix, iz, 0, 1, w, d);
                boolean west = this.penConn(fence, x0, z0, gx, gz, ix, iz, -1, 0, w, d);
                BlockState st = fenceBase
                        .setValue(com.lwx.forgeborneodyssey.blocks.WoodenFenceBlock.NORTH, north)
                        .setValue(com.lwx.forgeborneodyssey.blocks.WoodenFenceBlock.EAST, east)
                        .setValue(com.lwx.forgeborneodyssey.blocks.WoodenFenceBlock.SOUTH, south)
                        .setValue(com.lwx.forgeborneodyssey.blocks.WoodenFenceBlock.WEST, west);
                this.put(level, x0 + ix, this.baseY + 1, z0 + iz, st);
            }
        }
        BlockState gate = ModBlocks.PEN_GATE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, gateFacing)
                .setValue(BlockStateProperties.OPEN, Boolean.FALSE);
        this.put(level, gx, this.baseY + 1, gz, gate);

        // 圈内木槽
        int tx = x0 + 1 + rng.nextInt(Math.max(1, w - 2));
        int tz = z0 + 1 + rng.nextInt(Math.max(1, d - 2));
        Direction troughFacing = Direction.from2DDataValue(rng.nextInt(4));
        BlockState troughState = ModBlocks.WOOD_TROUGH.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, troughFacing);
        BlockPos troughPos = new BlockPos(tx, this.baseY + 1, tz);
        this.put(level, troughPos, troughState);
        if (this.isWritable(troughPos) && level.getBlockEntity(troughPos) instanceof WoodTroughBlockEntity trough) {
            trough.insert(new ItemStack(Items.WHEAT, 8));
            trough.setChanged();
        }
    }

    private boolean penConn(boolean[][] fence, int x0, int z0, int gx, int gz, int ix, int iz,
                            int ddx, int ddz, int w, int d) {
        int nx = ix + ddx;
        int nz = iz + ddz;
        if (nx < 0 || nx >= w || nz < 0 || nz >= d) {
            return false;
        }
        if (x0 + nx == gx && z0 + nz == gz) {
            return true;
        }
        return fence[nz][nx];
    }

    // ------------------------------------------------------------------ 田块

    private static boolean isRidge(int ix, int iz, int w, int d) {
        return ix >= 0 && ix < w && iz >= 0 && iz < d && (ix == 0 || ix == w - 1 || iz == 0 || iz == d - 1);
    }

    private void placeField(WorldGenLevel level, RandomSource rng, int x0, int z0, int w, int d, XiaCropBlock.Kind kind) {
        Block cropBlock = switch (kind) {
            case MILLET -> ModBlocks.MILLET_CROP.get();
            case BROOMCORN_MILLET -> ModBlocks.BROOMCORN_MILLET_CROP.get();
            case RICE -> ModBlocks.RICE_CROP.get();
            case SOYBEAN -> ModBlocks.SOYBEAN_CROP.get();
        };
        BlockState ridgeBase = ModBlocks.FIELD_RIDGE.get().defaultBlockState();
        BlockState farmland = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
        for (int ix = 0; ix < w; ix++) {
            for (int iz = 0; iz < d; iz++) {
                if (ix == 0 || ix == w - 1 || iz == 0 || iz == d - 1) {
                    boolean n = isRidge(ix, iz - 1, w, d);
                    boolean e = isRidge(ix + 1, iz, w, d);
                    boolean s = isRidge(ix, iz + 1, w, d);
                    boolean west = isRidge(ix - 1, iz, w, d);
                    BlockState ridge = ridgeBase;
                    boolean alongZ = n || s;
                    boolean alongX = e || west;
                    if (alongZ && alongX) {
                        Direction f;
                        if (n && e) {
                            f = Direction.NORTH;
                        } else if (e && s) {
                            f = Direction.EAST;
                        } else if (s && west) {
                            f = Direction.SOUTH;
                        } else {
                            f = Direction.WEST;
                        }
                        ridge = ridge.setValue(FieldRidgeBlock.SHAPE, FieldRidgeBlock.Shape.CORNER)
                                .setValue(BlockStateProperties.HORIZONTAL_FACING, f);
                    } else if (alongX) {
                        ridge = ridge.setValue(FieldRidgeBlock.SHAPE, FieldRidgeBlock.Shape.STRAIGHT)
                                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
                    } else {
                        ridge = ridge.setValue(FieldRidgeBlock.SHAPE, FieldRidgeBlock.Shape.STRAIGHT)
                                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
                    }
                    this.put(level, x0 + ix, this.baseY + 1, z0 + iz, ridge);
                } else if (kind == XiaCropBlock.Kind.RICE && (ix - 1) % 3 == 1) {
                    // 稻田每 3 列留 1 条水渠（水源方块），保证作物 ±4 格内有水
                    this.put(level, x0 + ix, this.baseY, z0 + iz, Blocks.WATER.defaultBlockState());
                } else {
                    int age = 2 + rng.nextInt(5);
                    this.put(level, x0 + ix, this.baseY, z0 + iz, farmland);
                    this.put(level, x0 + ix, this.baseY + 1, z0 + iz,
                            cropBlock.defaultBlockState().setValue(XiaCropBlock.AGE, age));
                }
            }
        }
    }

    // ------------------------------------------------------------------ 村外平民墓

    private void buildGraves(WorldGenLevel level, int cx, int cz, ChunkPos chunkPos) {
        RandomSource rng = RandomSource.create(this.layoutSeed ^ 0x9E3779B97F4A7C15L);
        int clusters = 2 + rng.nextInt(2);
        double baseAngle = rng.nextDouble() * (Math.PI * 2.0);
        for (int c = 0; c < clusters; c++) {
            double ang = baseAngle + c * (Math.PI * 2.0 / clusters) + (rng.nextDouble() - 0.5D) * 0.6D;
            double dist = 55.0D + rng.nextDouble() * 6.0D;
            int gx0 = cx + (int) Math.round(Math.cos(ang) * dist);
            int gz0 = cz + (int) Math.round(Math.sin(ang) * dist);
            int count = 3 + rng.nextInt(3);
            double tangent = ang + Math.PI / 2.0D;
            for (int i = 0; i < count; i++) {
                double off = (i - (count - 1) / 2.0D) * 3.0D;
                int gx = gx0 + (int) Math.round(Math.cos(tangent) * off);
                int gz = gz0 + (int) Math.round(Math.sin(tangent) * off);
                int dx = gx - cx;
                int dz = gz - cz;
                if ((double) dx * dx + (double) dz * dz > (BOX_RADIUS - 3.0) * (BOX_RADIUS - 3.0)) {
                    continue;
                }
                // 墓两格宽，必须落在同一个区块里才动它，否则另一列读不到、结果也会随区块变
                if (Math.floorDiv(gx, 16) != chunkPos.x || Math.floorDiv(gz, 16) != chunkPos.z) {
                    continue;
                }
                if (Math.floorMod(gx, 16) > 14) {
                    continue;
                }
                this.placeGrave(level, gx, gz);
            }
        }
    }

    private void placeGrave(WorldGenLevel level, int gx, int gz) {
        int top0 = this.scanGroundTop(level, gx, gz);
        int top1 = this.scanGroundTop(level, gx + 1, gz);
        if (Math.abs(top0 - top1) > 1) {
            return;
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockState s0 = level.getBlockState(m.set(gx, top0, gz));
        BlockState s1 = level.getBlockState(m.set(gx + 1, top1, gz));
        if (s0.isAir() || s1.isAir() || !s0.getFluidState().isEmpty() || !s1.getFluidState().isEmpty()) {
            return;
        }
        if (s0.is(net.minecraft.tags.BlockTags.LEAVES) || s0.is(net.minecraft.tags.BlockTags.LOGS)
                || s1.is(net.minecraft.tags.BlockTags.LEAVES) || s1.is(net.minecraft.tags.BlockTags.LOGS)) {
            return;
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        this.put(level, gx, top0, gz, air);
        this.put(level, gx, top0 - 1, gz, air);
        this.put(level, gx + 1, top1, gz, air);
        this.put(level, gx + 1, top1 - 1, gz, air);
        this.put(level, gx, top0 - 1, gz, ModBlocks.POTTERY_LI.get().defaultBlockState());
        this.put(level, gx + 1, top1 - 1, gz, ModBlocks.POTTERY_LITTER.get().defaultBlockState());
    }

    /** 找某列的地表实顶（跳过水/叶/木/可替换植物）。 */
    private int scanGroundTop(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = this.baseY + 30; y >= this.baseY - 20; y--) {
            BlockState st = level.getBlockState(m.set(x, y, z));
            if (st.isAir() || st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)
                    || st.canBeReplaced() || !st.getFluidState().isEmpty()) {
                continue;
            }
            return y;
        }
        return this.baseY;
    }
}
