package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.SurfaceCobblestoneBlock;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.lwx.forgeborneodyssey.quality.PurityTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePieceAccessor;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public class OpenPitMineRuinPiece extends StructurePiece {

    /** 当前 postProcess 只应写本区块；越界写入会被 WorldGenRegion 拒收并刷
     *  "Detected setBlock in a far chunk"。 */
    private BoundingBox writeBox;

    private void putBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (this.writeBox == null || this.writeBox.isInside(pos)) {
            level.setBlock(pos, state, 3);
        }
    }

    private static final int MIN_PIT_RADIUS = 10;
    private static final int MAX_PIT_RADIUS = 18;
    private static final int MIN_PIT_DEPTH = 8;
    private static final int MAX_PIT_DEPTH = 14;

    private static final Block[] SHALLOW_COPPER_ORES = {
        ModBlocks.MALACHITE_ORE.get(),
        ModBlocks.AZURITE_ORE.get(),
        ModBlocks.CUPRITE_ORE.get(),
        ModBlocks.CHRYSOCOLLA_ORE.get(),
        ModBlocks.NATIVE_COPPER_ORE.get()
    };

    private static final Block[] DEEP_COPPER_ORES = {
        ModBlocks.CHALCOPYRITE_ORE.get(),
        ModBlocks.BORNITE_ORE.get(),
        ModBlocks.CHALCOCITE_ORE.get(),
        ModBlocks.COVELLITE_ORE.get(),
        ModBlocks.TETRAHEDRITE_ORE.get()
    };

    private static final Block[] WALL_ROCKS = {
        ModGeoBlocks.getBlock(RockClass.SHALE),
        ModGeoBlocks.getBlock(RockClass.LIMESTONE),
        Blocks.GRANITE,
        Blocks.ANDESITE
    };

    private int pitRadius;
    private int pitDepth;
    private int pitCenterY;
    private double stretchX = 1.0;
    private double stretchZ = 1.0;

    public OpenPitMineRuinPiece(StructurePieceType type, int genDepth, BoundingBox boundingBox) {
        super(type, genDepth, boundingBox);
    }

    public OpenPitMineRuinPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.OPEN_PIT_MINE_RUIN_PIECE.get(), tag);
        this.pitRadius = tag.getInt("PitRadius");
        this.pitDepth = tag.getInt("PitDepth");
        this.pitCenterY = tag.getInt("PitCenterY");
        this.stretchX = tag.contains("StretchX") ? tag.getDouble("StretchX") : 1.0;
        this.stretchZ = tag.contains("StretchZ") ? tag.getDouble("StretchZ") : 1.0;
    }

    private static final int CLEAR_HEIGHT = 25;

    public OpenPitMineRuinPiece(BlockPos center, int pitRadius, int pitDepth) {
        super(ModStructures.OPEN_PIT_MINE_RUIN_PIECE.get(), 0,
                new BoundingBox(
                        center.getX() - pitRadius - 2, center.getY() - pitDepth + 1, center.getZ() - pitRadius - 2,
                        center.getX() + pitRadius + 2, center.getY() + CLEAR_HEIGHT, center.getZ() + pitRadius + 2));
        this.pitRadius = pitRadius;
        this.pitDepth = pitDepth;
        this.pitCenterY = center.getY();

        long seed = (long) center.getX() * 0x8da6b343L + (long) center.getZ() * 0xd8163841L;
        this.stretchX = 0.75 + ((seed & 0x7fff) / (double) 0x7fff) * 0.5;
        this.stretchZ = 0.75 + (((seed >> 16) & 0x7fff) / (double) 0x7fff) * 0.5;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("PitRadius", pitRadius);
        tag.putInt("PitDepth", pitDepth);
        tag.putInt("PitCenterY", pitCenterY);
        tag.putDouble("StretchX", stretchX);
        tag.putDouble("StretchZ", stretchZ);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        this.writeBox = box;

        int centerX = this.boundingBox.getCenter().getX();
        int centerZ = this.boundingBox.getCenter().getZ();


        BlockPos center = new BlockPos(centerX, pitCenterY, centerZ);

        if (isBottomHollow(level, center, pitRadius, pitDepth)) {
            return;
        }

        Block wallRock = WALL_ROCKS[random.nextInt(WALL_ROCKS.length)];

        clearSurfaceAbove(level, center, pitRadius);
        carvePit(level, center, pitRadius, pitDepth, wallRock, random);
        handleSnowfall(level, center, pitRadius, pitDepth, random);
        placeWoodenSupports(level, center, pitRadius, pitDepth, random);
        placeLadders(level, center, pitRadius, pitDepth, random);
        placeWorkerBenches(level, center, pitRadius, pitDepth, random);
        placeCopperOres(level, center, pitRadius, pitDepth, random);
        placeBottomFeatures(level, center, pitRadius, pitDepth, random);
        placeToolDebris(level, center, pitRadius, pitDepth, random);
        placeRimFeatures(level, center, pitRadius, random);
        scatterSurfaceDebris(level, center, pitRadius, random);
    }

    private static boolean isBlockBelowSolid(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).isSolid();
    }

    private static boolean isBottomHollow(WorldGenLevel level, BlockPos center, int pitRadius, int pitDepth) {
        int bottomY = center.getY() - pitDepth + 1;
        float bottomRadius = pitRadius * (1.0f - (float) (pitDepth - 1) / pitDepth * 0.45f);
        int r = (int) Math.ceil(bottomRadius);
        int airCount = 0;
        int totalCount = 0;

        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.sqrt(dx * dx + dz * dz) > bottomRadius) continue;
                totalCount++;
                BlockPos checkPos = new BlockPos(center.getX() + dx, bottomY, center.getZ() + dz);
                if (level.getBlockState(checkPos).isAir()) {
                    airCount++;
                }
            }
        }

        return totalCount > 0 && (float) airCount / totalCount > 0.90f;
    }

    private void clearSurfaceAbove(WorldGenLevel level, BlockPos center, int radius) {
        int topY = center.getY();
        int clearRadius = radius + 2;
        Set<BlockPos> treeCleared = new HashSet<>();

        for (int dx = -clearRadius; dx <= clearRadius; dx++) {
            for (int dz = -clearRadius; dz <= clearRadius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist <= clearRadius) {
                    for (int y = 1; y <= 35; y++) {
                        BlockPos pos = new BlockPos(center.getX() + dx, topY + y, center.getZ() + dz);
                        BlockState state = level.getBlockState(pos);
                        if (!state.isAir() && !state.canBeReplaced()) {
                            if (isTreeOrMushroomBlock(state) && !treeCleared.contains(pos)) {
                                clearFullTree(level, pos, treeCleared);
                            } else if (!treeCleared.contains(pos)) {
                                putBlock(level, pos, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isTreeOrMushroomBlock(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)
                || state.is(Blocks.MUSHROOM_STEM)
                || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK);
    }

    private void clearFullTree(WorldGenLevel level, BlockPos start, Set<BlockPos> cleared) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            if (cleared.contains(pos)) continue;

            BlockState state = level.getBlockState(pos);
            if (!isTreeOrMushroomBlock(state)) continue;

            cleared.add(pos);
            putBlock(level, pos, Blocks.AIR.defaultBlockState());

            for (Direction dir : Direction.values()) {
                BlockPos neighbor = pos.relative(dir);
                if (!cleared.contains(neighbor)) {
                    int dx = neighbor.getX() - start.getX();
                    int dy = neighbor.getY() - start.getY();
                    int dz = neighbor.getZ() - start.getZ();
                    if (dx * dx + dy * dy + dz * dz < 20 * 20) {
                        queue.add(neighbor);
                    }
                }
            }
        }
    }

    private void handleSnowfall(WorldGenLevel level, BlockPos center, int radius, int depth,
                                 RandomSource random) {
        int topY = center.getY();
        int bottomY = center.getY() - depth + 1;
        float bottomRadius = radius * (1.0f - (float) (depth - 1) / depth * 0.45f);
        int clearRadius = radius + 2;

        boolean hasSnow = false;
        for (int dx = -clearRadius; dx <= clearRadius; dx++) {
            for (int dz = -clearRadius; dz <= clearRadius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > clearRadius) continue;
                for (int y = 1; y <= 25; y++) {
                    BlockPos pos = new BlockPos(center.getX() + dx, topY + y, center.getZ() + dz);
                    if (level.getBlockState(pos).is(Blocks.SNOW)) {
                        putBlock(level, pos, Blocks.AIR.defaultBlockState());
                        hasSnow = true;
                    }
                }
            }
        }

        if (!hasSnow) return;

        int r = (int) Math.ceil(bottomRadius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > bottomRadius - 0.5) continue;
                if (random.nextFloat() > 0.6f) continue;

                BlockPos pos = new BlockPos(center.getX() + dx, bottomY, center.getZ() + dz);
                BlockState currentState = level.getBlockState(pos);
                if (currentState.isAir() || currentState.canBeReplaced()) {
                    int layers = 1 + random.nextInt(4);
                    putBlock(level, pos, Blocks.SNOW.defaultBlockState()
                            .setValue(SnowLayerBlock.LAYERS, layers));
                }
            }
        }
    }

    private void carvePit(WorldGenLevel level, BlockPos center, int radius, int depth,
                          Block wallRock, RandomSource random) {
        int topY = center.getY();
        int cx = center.getX();
        int cz = center.getZ();

        for (int y = 0; y < depth; y++) {
            int currentY = topY - y;
            float stepProgress = (float) y / depth;
            float currentRadius = radius * (1.0f - stepProgress * 0.45f);
            int loopRadius = (int) Math.ceil(currentRadius + 2.5);

            for (int dx = -loopRadius; dx <= loopRadius; dx++) {
                for (int dz = -loopRadius; dz <= loopRadius; dz++) {
                    double dist = getIrregularDist(dx, dz);
                    double edgeNoise = getEdgeNoise(cx, cz, currentY, dx, dz);
                    double effectiveRadius = currentRadius + edgeNoise;

                    // 坑体不能超出 clearSurfaceAbove 的清理半径（radius+2，按真实 x/z 距离），
                    // 否则会在坑缘山坡下方掏空一层，留下悬空的草方块/树。
                    // 注意 getIrregularDist 是按 stretch 归一化后的距离，不能用它和 radius+2 比。
                    double rawDist = Math.sqrt((double) dx * dx + (double) dz * dz);
                    if (rawDist > radius + 2.0) continue;

                    if (dist <= effectiveRadius) {
                        BlockPos pos = new BlockPos(cx + dx, currentY, cz + dz);
                        BlockState currentState = level.getBlockState(pos);

                        if (y == 0) {
                            if (currentState.isAir() || currentState.canBeReplaced()) {
                                continue;
                            }
                            putBlock(level, pos, Blocks.AIR.defaultBlockState());
                            continue;
                        }

                        boolean isEdge = dist > effectiveRadius - 1.2 && dist <= effectiveRadius;

                        if (isEdge) {
                            if (!currentState.isAir() && currentState.isSolid()
                                    && isBlockBelowSolid(level, pos)) {
                                putBlock(level, pos, wallRock.defaultBlockState());
                            }
                        } else {
                            if (!currentState.isAir() && currentState.isSolid()) {
                                putBlock(level, pos, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
    }

    private double getIrregularDist(int dx, int dz) {
        double ex = dx / stretchX;
        double ez = dz / stretchZ;
        return Math.sqrt(ex * ex + ez * ez);
    }

    private double getEdgeNoise(int cx, int cz, int currentY, int dx, int dz) {
        double ex = dx / stretchX;
        double ez = dz / stretchZ;
        double angle = Math.atan2(ez, ex);
        return Math.sin(angle * 3.0 + cx * 0.137) * 1.5
             + Math.cos(angle * 5.0 + cz * 0.173) * 1.0
             + Math.sin(angle * 7.0 - currentY * 0.2) * 0.7;
    }

    private void placeCopperOres(WorldGenLevel level, BlockPos center, int radius, int depth,
                                 RandomSource random) {
        int topY = center.getY();

        for (int y = 1; y < depth; y++) {
            int currentY = topY - y;
            float depthRatio = (float) y / depth;
            float currentRadius = radius * (1.0f - depthRatio * 0.45f);

            Block[] orePool = depthRatio < 0.4f ? SHALLOW_COPPER_ORES : DEEP_COPPER_ORES;

            for (int dx = -(int) Math.ceil(currentRadius); dx <= (int) Math.ceil(currentRadius); dx++) {
                for (int dz = -(int) Math.ceil(currentRadius); dz <= (int) Math.ceil(currentRadius); dz++) {
                    double dist = Math.sqrt(dx * dx + dz * dz);

                    boolean isWallZone = dist > currentRadius - 1.5 && dist <= currentRadius;
                    if (!isWallZone) {
                        continue;
                    }

                    float oreChance = 0.15f + depthRatio * 0.25f;
                    if (random.nextFloat() < oreChance) {
                        BlockPos pos = new BlockPos(center.getX() + dx, currentY, center.getZ() + dz);
                        BlockState currentState = level.getBlockState(pos);

                        if (currentState.isSolid() && !currentState.isAir()
                                    && isBlockBelowSolid(level, pos)) {
                            Block ore = orePool[random.nextInt(orePool.length)];
                            putBlock(level, pos, ore.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private void placeBottomFeatures(WorldGenLevel level, BlockPos center, int radius, int depth,
                                     RandomSource random) {
        int bottomY = center.getY() - depth + 1;
        float bottomRadius = radius * (1.0f - (float) (depth - 1) / depth * 0.45f);

        placeLootChest(level, center, bottomY, bottomRadius, random);
        placeAshPile(level, center, bottomY, bottomRadius, random);

        for (int dx = -(int) Math.ceil(bottomRadius); dx <= (int) Math.ceil(bottomRadius); dx++) {
            for (int dz = -(int) Math.ceil(bottomRadius); dz <= (int) Math.ceil(bottomRadius); dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > bottomRadius - 0.3 || (dx == 0 && dz == 0)) {
                    continue;
                }
                BlockPos pos = new BlockPos(center.getX() + dx, bottomY, center.getZ() + dz);
                BlockState currentState = level.getBlockState(pos);

                if (currentState.isAir() || currentState.canBeReplaced()) {
                    if (random.nextFloat() < 0.3f && isBlockBelowSolid(level, pos)) {
                        Block ore = DEEP_COPPER_ORES[random.nextInt(DEEP_COPPER_ORES.length)];
                        putBlock(level, pos, ore.defaultBlockState());
                    }
                } else if (currentState.isSolid() && dist < 1.5
                            && currentState.getBlock() != Blocks.CHEST) {
                    if (random.nextFloat() < 0.5f && isBlockBelowSolid(level, pos)) {
                        Block ore = DEEP_COPPER_ORES[random.nextInt(DEEP_COPPER_ORES.length)];
                        putBlock(level, pos, ore.defaultBlockState());
                    }
                }
            }
        }
    }

    private static ItemStack createDamagedTool(Item item, RandomSource random,
                                                 float minPercent, float maxPercent) {
        ItemStack stack = new ItemStack(item);
        int maxDamage = stack.getMaxDamage();
        float percent = minPercent + random.nextFloat() * (maxPercent - minPercent);
        int damage = maxDamage - Math.round(maxDamage * percent);
        stack.setDamageValue(Math.max(1, damage));
        return stack;
    }

    private static ItemStack createRandomGradedFragment(ItemStack template, RandomSource random) {
        ItemStack stack = template.copy();
        stack.setCount(1);
        CompoundTag tag = stack.getOrCreateTag();
        float purity = random.nextFloat();
        float quality = random.nextFloat();
        tag.putString("purity_tier", PurityTier.fromFloat(purity).getName());
        tag.putFloat("ore_quality", quality);
        return stack;
    }

    private void placeLootChest(WorldGenLevel level, BlockPos center, int bottomY, float bottomRadius,
                                RandomSource random) {
        for (int attempt = 0; attempt < 8; attempt++) {
            int chestX = center.getX() + random.nextInt(Math.max(1, (int) bottomRadius - 2)) * (random.nextBoolean() ? 1 : -1);
            int chestZ = center.getZ() + random.nextInt(Math.max(1, (int) bottomRadius - 2)) * (random.nextBoolean() ? 1 : -1);

            BlockPos chestPos = new BlockPos(chestX, bottomY, chestZ);
            BlockState currentState = level.getBlockState(chestPos);
            if (currentState.isAir()) {
                Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                BlockState chestState = Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, facing);

                putBlock(level, chestPos, chestState);

                BlockEntity blockEntity = level.getBlockEntity(chestPos);
                if (blockEntity instanceof ChestBlockEntity chest) {
                    fillChestWithLoot(chest, random);
                }
                return;
            }
        }
    }

    private void fillChestWithLoot(ChestBlockEntity chest, RandomSource random) {
        ItemStack[] rawOrePool = {
            new ItemStack(ModItems.RAW_MALACHITE.get()),
            new ItemStack(ModItems.RAW_AZURITE.get()),
            new ItemStack(ModItems.RAW_CUPRITE.get()),
            new ItemStack(ModItems.RAW_CHRYSOCOLLA.get()),
            new ItemStack(ModItems.RAW_NATIVE_COPPER.get()),
            new ItemStack(ModItems.RAW_CHALCOPYRITE.get()),
            new ItemStack(ModItems.RAW_BORNITE.get()),
            new ItemStack(ModItems.RAW_CHALCOCITE.get()),
            new ItemStack(ModItems.RAW_COVELLITE.get()),
            new ItemStack(ModItems.RAW_TETRAHEDRITE.get())
        };

        ItemStack[] rubblePool = {
            new ItemStack(ModItems.SHALE_RUBBLE.get()),
            new ItemStack(ModItems.LIMESTONE_RUBBLE.get()),
            new ItemStack(ModItems.SANDSTONE_RUBBLE.get()),
            new ItemStack(ModItems.CHLORITE_RUBBLE.get()),
            new ItemStack(ModItems.QUARTZITE_RUBBLE.get()),
            new ItemStack(ModItems.GABBRO_RUBBLE.get())
        };

        Item[] toolPool = {
            ModItems.FLINT_KNIFE.get(),
            ModItems.STONE_CHISEL.get(),
            ModItems.FLINT_SHOVEL.get(),
            ModItems.WOODEN_CLAMP.get(),
            ModItems.HANDLE_STONE_HAMMER.get(),
            ModItems.FLINT_SICKLE.get()
        };

        int slotCount = 6 + random.nextInt(8);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(i);
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));

        for (int i = 0; i < slotCount; i++) {
            float roll = random.nextFloat();
            ItemStack item;

            if (roll < 0.22f) {
                ItemStack ore = createRandomGradedFragment(
                    rawOrePool[random.nextInt(rawOrePool.length)], random);
                ore.setCount(1 + random.nextInt(4));
                item = ore;
            } else if (roll < 0.35f) {
                item = new ItemStack(random.nextBoolean()
                    ? ModItems.COPPER_BILLET.get()
                    : ModItems.SOFT_COPPER_BILLET.get(),
                    1 + random.nextInt(3));
            } else if (roll < 0.42f) {
                item = new ItemStack(random.nextBoolean()
                    ? ModItems.GOLD_BILLET.get()
                    : ModItems.SILVER_BILLET.get(),
                    1 + random.nextInt(2));
            } else if (roll < 0.48f) {
                item = new ItemStack(ModItems.SOFT_COPPER_STRIP.get(),
                    1 + random.nextInt(3));
            } else if (roll < 0.53f) {
                item = new ItemStack(random.nextBoolean()
                    ? ModItems.COPPER_SHEET.get()
                    : ModItems.SILVER_SHEET.get(), 1);
            } else if (roll < 0.68f) {
                item = createDamagedTool(toolPool[random.nextInt(toolPool.length)],
                    random, 0.25f, 0.70f);
            } else if (roll < 0.72f) {
                item = createDamagedTool(ModItems.WROUGHT_COPPER_AXE.get(),
                    random, 0.15f, 0.45f);
            } else if (roll < 0.74f) {
                item = createDamagedTool(ModItems.FIRE_DRILL.get(),
                    random, 0.30f, 0.60f);
            } else if (roll < 0.80f) {
                item = createRandomGradedFragment(
                    rubblePool[random.nextInt(rubblePool.length)], random);
                item.setCount(1 + random.nextInt(3));
            } else if (roll < 0.84f) {
                item = createRandomGradedFragment(
                    rubblePool[random.nextInt(rubblePool.length)], random);
            } else {
                item = switch (random.nextInt(5)) {
                    case 0 -> new ItemStack(net.minecraft.world.item.Items.STICK, 2 + random.nextInt(6));
                    case 1 -> new ItemStack(net.minecraft.world.item.Items.STRING, 1 + random.nextInt(3));
                    case 2 -> new ItemStack(net.minecraft.world.item.Items.FLINT, 1 + random.nextInt(3));
                    case 3 -> new ItemStack(net.minecraft.world.item.Items.TORCH, 1 + random.nextInt(4));
                    default -> new ItemStack(net.minecraft.world.item.Items.BREAD, 1 + random.nextInt(2));
                };
            }

            chest.setItem(slots.get(i), item);
        }
    }

    private void fillBarrelWithLoot(BarrelBlockEntity barrel, RandomSource random) {
        ItemStack[] rawOrePool = {
            new ItemStack(ModItems.RAW_MALACHITE.get()),
            new ItemStack(ModItems.RAW_AZURITE.get()),
            new ItemStack(ModItems.RAW_NATIVE_COPPER.get()),
            new ItemStack(ModItems.RAW_CHALCOPYRITE.get()),
            new ItemStack(ModItems.RAW_BORNITE.get())
        };

        ItemStack[] rubblePool = {
            new ItemStack(ModItems.SHALE_RUBBLE.get()),
            new ItemStack(ModItems.LIMESTONE_RUBBLE.get()),
            new ItemStack(ModItems.SANDSTONE_RUBBLE.get()),
            new ItemStack(ModItems.CHLORITE_RUBBLE.get()),
            new ItemStack(ModItems.QUARTZITE_RUBBLE.get()),
            new ItemStack(ModItems.GABBRO_RUBBLE.get())
        };

        Item[] toolPool = {
            ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get(),
            ModItems.FLINT_KNIFE.get(),
            ModItems.STONE_CHISEL.get()
        };

        int slotCount = 4 + random.nextInt(5);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(i);
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));

        for (int i = 0; i < slotCount; i++) {
            float roll = random.nextFloat();
            ItemStack item;

            if (roll < 0.30f) {
                ItemStack ore = createRandomGradedFragment(
                    rawOrePool[random.nextInt(rawOrePool.length)], random);
                ore.setCount(1 + random.nextInt(3));
                item = ore;
            } else if (roll < 0.48f) {
                item = new ItemStack(random.nextBoolean()
                    ? ModItems.COPPER_BILLET.get()
                    : ModItems.SOFT_COPPER_BILLET.get(),
                    1 + random.nextInt(2));
            } else if (roll < 0.55f) {
                item = new ItemStack(random.nextBoolean()
                    ? ModItems.GOLD_BILLET.get()
                    : ModItems.SILVER_BILLET.get(), 1);
            } else if (roll < 0.62f) {
                item = new ItemStack(ModItems.SOFT_COPPER_STRIP.get(),
                    1 + random.nextInt(2));
            } else if (roll < 0.75f) {
                item = createDamagedTool(toolPool[random.nextInt(toolPool.length)],
                    random, 0.20f, 0.55f);
            } else if (roll < 0.80f) {
                item = createRandomGradedFragment(
                    rubblePool[random.nextInt(rubblePool.length)], random);
                item.setCount(1 + random.nextInt(2));
            } else {
                item = switch (random.nextInt(5)) {
                    case 0 -> new ItemStack(net.minecraft.world.item.Items.STICK, 2 + random.nextInt(5));
                    case 1 -> new ItemStack(net.minecraft.world.item.Items.STRING, 1 + random.nextInt(2));
                    case 2 -> new ItemStack(net.minecraft.world.item.Items.FLINT, 1 + random.nextInt(2));
                    case 3 -> new ItemStack(net.minecraft.world.item.Items.CLAY_BALL, 1 + random.nextInt(3));
                    default -> new ItemStack(net.minecraft.world.item.Items.BREAD, 1);
                };
            }

            barrel.setItem(slots.get(i), item);
        }
    }

    private void placeAshPile(WorldGenLevel level, BlockPos center, int bottomY, float bottomRadius,
                              RandomSource random) {
        for (int i = 0; i < 2; i++) {
            int ashX = center.getX() + random.nextInt((int) bottomRadius) * (random.nextBoolean() ? 1 : -1);
            int ashZ = center.getZ() + random.nextInt((int) bottomRadius) * (random.nextBoolean() ? 1 : -1);
            BlockPos ashPos = new BlockPos(ashX, bottomY, ashZ);

            BlockState currentState = level.getBlockState(ashPos);
            if ((currentState.isAir() || currentState.canBeReplaced())
                    && isBlockBelowSolid(level, ashPos)) {
                putBlock(level, ashPos, ModBlocks.KILN_ASH_PILE.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
                        Direction.Plane.HORIZONTAL.getRandomDirection(random)));
            }
        }
    }

    private void placeWoodenSupports(WorldGenLevel level, BlockPos center, int radius, int depth,
                                     RandomSource random) {
        int topY = center.getY();

        for (int y = 1; y < depth; y += 2) {
            int currentY = topY - y;
            float depthRatio = (float) y / depth;
            float currentRadius = radius * (1.0f - depthRatio * 0.45f);

            int supports = 4 + random.nextInt(5);
            for (int i = 0; i < supports; i++) {
                double angle = (2.0 * Math.PI * i) / supports + random.nextDouble() * 0.3;
                int dx = (int) Math.round(Math.cos(angle) * (currentRadius - 0.5));
                int dz = (int) Math.round(Math.sin(angle) * (currentRadius - 0.5));

                BlockPos pos = new BlockPos(center.getX() + dx, currentY, center.getZ() + dz);
                BlockState currentState = level.getBlockState(pos);

                if (currentState.isSolid() && !currentState.isAir()
                                && isBlockBelowSolid(level, pos)) {
                            putBlock(level, pos, Blocks.OAK_LOG.defaultBlockState());
                        }
            }
        }
    }

    private void placeLadders(WorldGenLevel level, BlockPos center, int radius, int depth,
                              RandomSource random) {
        int topY = center.getY();
        int ladderCount = 2 + random.nextInt(2);

        for (int i = 0; i < ladderCount; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int surfaceX = center.getX() + (int) Math.round(Math.cos(angle) * (radius - 0.8));
            int surfaceZ = center.getZ() + (int) Math.round(Math.sin(angle) * (radius - 0.8));

            for (int y = 0; y < depth - 2; y++) {
                int currentY = topY - y;
                float depthRatio = (float) y / depth;
                float currentRadius = radius * (1.0f - depthRatio * 0.45f);

                int dx = (int) Math.round(Math.cos(angle) * (currentRadius - 0.8));
                int dz = (int) Math.round(Math.sin(angle) * (currentRadius - 0.8));
                BlockPos wallPos = new BlockPos(center.getX() + dx, currentY, center.getZ() + dz);

                BlockState wallState = level.getBlockState(wallPos);
                if (wallState.isSolid() && !wallState.isAir()) {
                    Direction facing = Direction.fromYRot((float) Math.toDegrees(angle) + 180);
                    BlockPos ladderPos = wallPos.relative(facing);
                    BlockState ladderState = level.getBlockState(ladderPos);
                    if (ladderState.isAir() || ladderState.canBeReplaced()) {
                        putBlock(level, ladderPos,
                            Blocks.LADDER.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.LadderBlock.FACING, facing));
                    }
                }
            }
        }
    }

    private void placeWorkerBenches(WorldGenLevel level, BlockPos center, int radius, int depth,
                                    RandomSource random) {
        int topY = center.getY();
        int benchLevels = 1 + random.nextInt(2);

        for (int b = 0; b < benchLevels; b++) {
            int y = 2 + random.nextInt(depth - 3);
            int currentY = topY - y;
            float depthRatio = (float) y / depth;
            float currentRadius = radius * (1.0f - depthRatio * 0.45f);

            int benchCount = 2 + random.nextInt(3);
            for (int i = 0; i < benchCount; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                int dx = (int) Math.round(Math.cos(angle) * (currentRadius - 1.5));
                int dz = (int) Math.round(Math.sin(angle) * (currentRadius - 1.5));

                for (int bx = 0; bx < 2 + random.nextInt(2); bx++) {
                    for (int bz = 0; bz < 2 + random.nextInt(2); bz++) {
                        BlockPos pos = new BlockPos(center.getX() + dx + bx, currentY,
                            center.getZ() + dz + bz);
                        BlockState currentState = level.getBlockState(pos);
                        if (currentState.isAir() || currentState.canBeReplaced()) {
                            putBlock(level, pos, Blocks.OAK_PLANKS.defaultBlockState());
                        }
                    }
                }

                if (random.nextFloat() < 0.4f) {
                    int barrelDx = (int) Math.round(Math.cos(angle) * (currentRadius - 1.5));
                    int barrelDz = (int) Math.round(Math.sin(angle) * (currentRadius - 1.5));
                    BlockPos barrelPos = new BlockPos(center.getX() + barrelDx, currentY + 1,
                        center.getZ() + barrelDz);
                    if (level.getBlockState(barrelPos).isAir()) {
                        putBlock(level, barrelPos,
                            Blocks.BARREL.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
                        BlockEntity be = level.getBlockEntity(barrelPos);
                        if (be instanceof BarrelBlockEntity barrel) {
                            fillBarrelWithLoot(barrel, random);
                        }
                    }
                }
            }
        }
    }

    private void placeToolDebris(WorldGenLevel level, BlockPos center, int radius, int depth,
                                 RandomSource random) {
        int bottomY = center.getY() - depth + 1;
        float bottomRadius = radius * (1.0f - (float) (depth - 1) / depth * 0.45f);

        for (int i = 0; i < 5 + random.nextInt(6); i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = random.nextDouble() * (bottomRadius - 1);
            int dx = (int) Math.round(Math.cos(angle) * dist);
            int dz = (int) Math.round(Math.sin(angle) * dist);

            BlockPos pos = new BlockPos(center.getX() + dx, bottomY, center.getZ() + dz);
            BlockState currentState = level.getBlockState(pos);

            if (currentState.isSolid() && !currentState.isAir()
                    && isBlockBelowSolid(level, pos)) {
                putBlock(level, pos, Blocks.COBBLESTONE.defaultBlockState());
            }
        }
    }

    private void placeRimFeatures(WorldGenLevel level, BlockPos center, int radius,
                                  RandomSource random) {
        int topY = center.getY();
        int postCount = 6 + random.nextInt(6);

        for (int i = 0; i < postCount; i++) {
            double angle = (2.0 * Math.PI * i) / postCount + random.nextDouble() * 0.2;
            int dx = (int) Math.round(Math.cos(angle) * (radius + 1));
            int dz = (int) Math.round(Math.sin(angle) * (radius + 1));

            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,
                new BlockPos(center.getX() + dx, topY, center.getZ() + dz));
            if (Math.abs(surfacePos.getY() - topY) > 4) {
                continue;
            }

            BlockPos belowPos = surfacePos.below();
            BlockState belowState = level.getBlockState(belowPos);
            if (!belowState.isSolid()) {
                continue;
            }

            if (random.nextFloat() < 0.5f) {
                putBlock(level, surfacePos, Blocks.OAK_FENCE.defaultBlockState());
                if (random.nextFloat() < 0.5f) {
                    BlockPos torchPos = surfacePos.above();
                    if (level.getBlockState(torchPos).isAir()) {
                        putBlock(level, torchPos, Blocks.TORCH.defaultBlockState());
                    }
                }
            } else {
                putBlock(level, surfacePos, Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
        }

        if (random.nextFloat() < 0.6f) {
            double angle = random.nextDouble() * Math.PI * 2;
            int dx = (int) Math.round(Math.cos(angle) * (radius + 1));
            int dz = (int) Math.round(Math.sin(angle) * (radius + 1));
            BlockPos grindPos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,
                new BlockPos(center.getX() + dx, topY, center.getZ() + dz));
            BlockState below = level.getBlockState(grindPos.below());
            if (below.isSolid()) {
                putBlock(level, grindPos,
                    Blocks.GRINDSTONE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.GrindstoneBlock.FACING,
                            Direction.Plane.HORIZONTAL.getRandomDirection(random)));
            }
        }
    }

    private void scatterSurfaceDebris(WorldGenLevel level, BlockPos center, int radius,
                                      RandomSource random) {
        int topY = center.getY() + 1;

        for (int i = 0; i < 6 + random.nextInt(8); i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = radius + 1 + random.nextDouble() * 4;
            int dx = (int) Math.round(Math.cos(angle) * dist);
            int dz = (int) Math.round(Math.sin(angle) * dist);

            BlockPos pos = new BlockPos(center.getX() + dx, topY, center.getZ() + dz);
            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, pos);

            if (surfacePos.getY() < center.getY() - 2 || surfacePos.getY() > center.getY() + 5) {
                continue;
            }

            BlockState surfaceState = level.getBlockState(surfacePos);
            if (!surfaceState.isAir() && !surfaceState.canBeReplaced()) {
                continue;
            }
            BlockState belowState = level.getBlockState(surfacePos.below());
            if (!belowState.isFaceSturdy(level, surfacePos.below(), Direction.UP)) {
                continue;
            }

            float r = random.nextFloat();
            if (r < 0.4f) {
                BlockState rock = GeoStrataReplacer.getSurfaceRock(surfacePos.getX(), surfacePos.getZ(),
                    ((net.minecraft.server.level.ServerLevel) level.getLevel()).getSeed());
                putBlock(level, surfacePos, rock);
            } else if (r < 0.6f) {
                putBlock(level, surfacePos, Blocks.GRAVEL.defaultBlockState());
            } else if (r < 0.75f) {
                putBlock(level, surfacePos, ModGeoBlocks.getBlock(RockClass.LIMESTONE).defaultBlockState());
            }
        }

        placeCopperGrassFlowers(level, center, radius, random);
    }

    private void placeCopperGrassFlowers(WorldGenLevel level, BlockPos center, int radius,
                                         RandomSource random) {
        int topY = center.getY();

        for (int i = 0; i < 3 + random.nextInt(4); i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = radius + 1 + random.nextDouble() * 3;
            int dx = (int) Math.round(Math.cos(angle) * dist);
            int dz = (int) Math.round(Math.sin(angle) * dist);

            BlockPos pos = new BlockPos(center.getX() + dx, topY, center.getZ() + dz);
            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, pos);

            if (Math.abs(surfacePos.getY() - center.getY()) > 3) {
                continue;
            }

            BlockState belowState = level.getBlockState(surfacePos.below());
            if (belowState.is(Blocks.GRASS_BLOCK) || belowState.is(Blocks.DIRT)) {
                BlockState flowerState = ModBlocks.COPPER_GRASS_FLOWER.get().defaultBlockState();
                if (flowerState.canSurvive(level, surfacePos)) {
                    putBlock(level, surfacePos, flowerState);
                }
            }
        }
    }
}