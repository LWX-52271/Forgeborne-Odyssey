package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;
import com.lwx.forgeborneodyssey.world.xia.XiaCapitalPlanner;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.util.RandomSource;
import java.util.List;

/**
 * 夏朝都邑（D6 蓝图层重写）。整座城由一个 pure-Java {@link XiaBlueprint} 规划（见
 * {@link XiaCapitalPlanner}），本 piece 只把蓝图里属于当前写区块 {@code box} 的格子搬运进世界。
 * 因此无论区块生成顺序如何，每个世界坐标看到的都是同一份布局。
 *
 * <p>局部坐标 (lx, lz) 相对都邑中心；y 相对都邑地表列顶 y=0。
 */
public class XiaCapitalPiece extends StructurePiece {

    public static final int BOX_RADIUS = XiaCapitalPlanner.RADIUS;
    public static final int FLOOR_DEPTH = -XiaCapitalPlanner.MIN_Y;
    public static final int CLEAR_HEIGHT = XiaCapitalPlanner.MAX_Y;

    private final int baseY, centerX, centerZ;
    private final long layoutSeed;
    /** 本 piece 解析出的调色板状态缓存（按蓝图 palette 顺序，index 0/1 为空）。 */
    private volatile BlockState[] paletteStates;


    public XiaCapitalPiece(BlockPos center, int baseY, long seed, int sx, int sz) {
        super(ModStructures.XIA_CAPITAL_PIECE.get(), 0, new BoundingBox(
                center.getX() + CapitalGrid.min(sx), baseY - FLOOR_DEPTH, center.getZ() + CapitalGrid.min(sz),
                center.getX() + CapitalGrid.max(sx), baseY + CLEAR_HEIGHT, center.getZ() + CapitalGrid.max(sz)));
        centerX = center.getX();
        centerZ = center.getZ();
        this.baseY = baseY;
        this.layoutSeed = seed;
    }

    public XiaCapitalPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.XIA_CAPITAL_PIECE.get(), tag);
        centerX = tag.contains("CenterX") ? tag.getInt("CenterX") : boundingBox.minX() + BOX_RADIUS;
        centerZ = tag.contains("CenterZ") ? tag.getInt("CenterZ") : boundingBox.minZ() + BOX_RADIUS;
        this.baseY = tag.getInt("BaseY");
        this.layoutSeed = tag.getLong("Seed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CenterX", centerX);
        tag.putInt("CenterZ", centerZ);
        tag.putInt("BaseY", this.baseY);
        tag.putLong("Seed", this.layoutSeed);
    }

    private BlockState[] states(ServerLevel level, XiaBlueprint bp) {
        BlockState[] cache = this.paletteStates;
        List<String> palette = bp.palette();
        if (cache != null && cache.length == palette.size()) {
            return cache;
        }
        cache = new BlockState[palette.size()];
        cache[0] = Blocks.AIR.defaultBlockState();
        cache[1] = Blocks.AIR.defaultBlockState();
        for (int i = 2; i < palette.size(); i++) {
            String key = palette.get(i);
            try {
                cache[i] = BlockStateParser.parseForBlock(
                        level.registryAccess().lookupOrThrow(Registries.BLOCK), key, false).blockState();
            } catch (CommandSyntaxException e) {
                // Do not propagate a bad palette entry into the chunk generation worker.
                // Preserve the original world block at those cells and report the exact state.
                com.mojang.logging.LogUtils.getLogger().error("Skipping invalid Xia capital block state {}", key, e);
            }
        }
        this.paletteStates = cache;
        return cache;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        XiaBlueprint bp = XiaCapitalPlanner.blueprint(layoutSeed);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        ServerLevel server = level.getLevel();
        BlockState[] states = states(server, bp);
        int cx = centerX, cz = centerZ;
        int lx0 = Math.max(boundingBox.minX(), box.minX()) - cx;
        int lx1 = Math.min(boundingBox.maxX(), box.maxX()) - cx;
        int lz0 = Math.max(boundingBox.minZ(), box.minZ()) - cz;
        int lz1 = Math.min(boundingBox.maxZ(), box.maxZ()) - cz;
        int ly0 = Math.max(bp.minY(), box.minY() - this.baseY);
        int ly1 = Math.min(bp.maxY(), box.maxY() - this.baseY);
        if (lx0 > lx1 || lz0 > lz1 || ly0 > ly1) {
            return;
        }
        short[] cells = bp.raw();
        int minX = bp.minX(), minZ = bp.minZ(), minY = bp.minY();
        int sizeZ = bp.sizeZ(), sizeY = bp.sizeY();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int lx = lx0; lx <= lx1; lx++) {
            int ax = cx + lx;
            for (int lz = lz0; lz <= lz1; lz++) {
                int az = cz + lz;
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, ax, az) - 1;
                if (Math.abs(lx) > BOX_RADIUS || Math.abs(lz) > BOX_RADIUS) {
                    blend(level, mpos, box, lx, lz, ax, az, surface);
                    continue;
                }
                // A valley can be deeper than the stored eight layers. Cap caves
                // under the foundation and clear peaks above the blueprint ceiling.
                support(level, mpos, ax, az, baseY + ly0 - 1, box.minY());
                for (int y = Math.min(surface, box.maxY()); y > baseY + ly1; y--) {
                    level.setBlock(mpos.set(ax, y, az), air, 2);
                }
                int base = ((lx - minX) * sizeZ + (lz - minZ)) * sizeY;
                for (int ly = ly0; ly <= ly1; ly++) {
                    int id = cells[base + (ly - minY)] & 0xFFFF;
                    if (id == XiaBlueprint.UNSET || (id == XiaBlueprint.AIR && baseY + ly > surface)) {
                        continue;
                    }
                    BlockState st = id == XiaBlueprint.AIR ? air : states[id];
                    if (st == null) continue;
                    if (st.getBlock() instanceof com.lwx.forgeborneodyssey.blocks.WoodenDoubleDoorBlock
                            || st.getBlock() instanceof com.lwx.forgeborneodyssey.blocks.WoodenDoubleDoorBlock.Crown) {
                        // Use blueprint neighbours, including across chunk boundaries.
                        var right = st.getValue(net.minecraft.world.level.block.DoorBlock.FACING).getClockWise();
                        if (bp.getId(lx - right.getStepX(), ly, lz - right.getStepZ()) == id
                                && bp.getId(lx + right.getStepX(), ly, lz + right.getStepZ()) != id)
                            st = st.setValue(net.minecraft.world.level.block.DoorBlock.HINGE,
                                    net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT);
                    }
                    level.setBlock(mpos.set(ax, this.baseY + ly, az), st, 2);
                }
            }
        }
    }

    private static void support(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                int x, int z, int from, int bottom) {
        for (int y = from; y >= bottom; y--) {
            BlockState below = level.getBlockState(pos.set(x, y, z));
            if (below.isSolidRender(level, pos)) break;
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
    }

    private void blend(WorldGenLevel level, BlockPos.MutableBlockPos pos, BoundingBox box,
                       int x, int z, int ax, int az, int surface) {
        if (CapitalGrid.distance(x, z) >= CapitalGrid.WIDTH) return;
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, ax, az) - 1;
        if (ground < box.minY()) return;
        int top = CapitalGrid.grade(x, z, baseY, ground, layoutSeed);
        if (top < box.minY() + 3 || top > box.maxY()) return;
        boolean water = surface > ground && level.getFluidState(pos.set(ax, surface, az))
                .is(net.minecraft.tags.FluidTags.WATER);
        boolean shore = water && top <= surface + 1;
        boolean path = !shore && CapitalGrid.trail(x, z);
        if (top == ground && !path) return;
        BlockState original = level.getBlockState(pos.set(ax, ground, az));
        int clearTo = water ? Math.max(surface, top) : top;
        for (int y = Math.min(surface, box.maxY()); y > clearTo; y--) {
            level.setBlock(pos.set(ax, y, az), Blocks.AIR.defaultBlockState(), 2);
        }
        support(level, pos, ax, az, top - 3, box.minY());
        Block soil = original.is(Blocks.SAND) ? Blocks.SANDSTONE :
                original.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE : Blocks.DIRT;
        level.setBlock(pos.set(ax, top - 2, az), soil.defaultBlockState(), 2);
        level.setBlock(pos.set(ax, top - 1, az), soil.defaultBlockState(), 2);
        int patch = (int)com.lwx.forgeborneodyssey.world.xia.XiaCapitalLayout.hash(ax, az, (int)layoutSeed);
        Block cap;
        if (shore) cap = (patch & 3) == 0 ? Blocks.GRAVEL : Blocks.SAND;
        else if (path) cap = (patch & 7) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT;
        else if (original.is(Blocks.SAND) || original.is(Blocks.RED_SAND) || original.is(Blocks.PODZOL)
                || original.is(Blocks.SNOW_BLOCK) || original.is(Blocks.MYCELIUM)) cap = original.getBlock();
        else cap = Blocks.GRASS_BLOCK;
        level.setBlock(pos.set(ax, top, az), cap.defaultBlockState(), 2);
        if (cap == Blocks.GRASS_BLOCK && top < box.maxY() && (patch & 15) == 0
                && level.isEmptyBlock(pos.set(ax, top + 1, az))) {
            level.setBlock(pos, Blocks.GRASS.defaultBlockState(), 2);
        }
    }
}
