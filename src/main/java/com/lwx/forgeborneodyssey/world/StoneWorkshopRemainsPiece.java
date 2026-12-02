package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;

public class StoneWorkshopRemainsPiece extends StructurePiece {

    /** 当前 postProcess 只应写本区块；越界写入会被 WorldGenRegion 拒收并刷
     *  "Detected setBlock in a far chunk"。 */
    private BoundingBox writeBox;

    private void putBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (this.writeBox == null || this.writeBox.isInside(pos)) {
            level.setBlock(pos, state, 3);
        }
    }

    private static final int SIZE = 2;
    private static final int[][] POT_OFFSETS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {-1, -1}, {1, -1}, {-1, 1}
    };
    private static final Block[] RUBBLE_TYPES = {
            ModGeoBlocks.getBlock(RockClass.SHALE),
            ModGeoBlocks.getBlock(RockClass.SANDSTONE),
            ModGeoBlocks.getBlock(RockClass.LIMESTONE),
            Blocks.COBBLESTONE,
            Blocks.STONE
    };
    private static final Item[] RUBBLE_ITEMS = {
            ModItems.SHALE_RUBBLE.get(),
            ModItems.SANDSTONE_RUBBLE.get(),
            ModItems.LIMESTONE_RUBBLE.get(),
            ModItems.CHLORITE_RUBBLE.get(),
            ModItems.QUARTZITE_RUBBLE.get(),
            ModItems.GABBRO_RUBBLE.get()
    };

    public StoneWorkshopRemainsPiece(BlockPos center) {
        super(ModStructures.STONE_WORKSHOP_REMAINS_PIECE.get(), 0,
                new BoundingBox(
                        center.getX() - SIZE, center.getY(), center.getZ() - SIZE,
                        center.getX() + SIZE, center.getY() + 1, center.getZ() + SIZE));
    }

    public StoneWorkshopRemainsPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.STONE_WORKSHOP_REMAINS_PIECE.get(), tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        this.writeBox = box;

        int centerX = this.boundingBox.getCenter().getX();
        int centerZ = this.boundingBox.getCenter().getZ();
        int topY = this.boundingBox.minY();

        BlockPos groundPos = new BlockPos(centerX, topY, centerZ);

        if (!level.getBlockState(groundPos).isSolid()) {
            return;
        }

        BlockPos quernPos = groundPos.above();
        if (box.isInside(quernPos) && level.getBlockState(quernPos).isAir()) {
            putBlock(level, quernPos, ModBlocks.QUERN.get().defaultBlockState());
        }

        // 碎石与构件直接作为方块散落在地表，不再生成掉落物实体。
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos basePos = groundPos.offset(dx, 0, dz);
                BlockPos decorPos = basePos.above();
                if (!box.isInside(decorPos)) continue;
                if (!level.getBlockState(basePos).isSolid()) continue;
                if (!level.getBlockState(decorPos).isAir()) continue;
                if (random.nextFloat() >= 0.30f) continue;
                Block rubble = RUBBLE_TYPES[random.nextInt(RUBBLE_TYPES.length)];
                putBlock(level, decorPos, rubble.defaultBlockState());
            }
        }

        placeLootPot(level, box, groundPos, random);
    }

    /**
     * 战利品放进陶罐（石作坊的储物容器），而不是以 ItemEntity 形式散在地上。
     */
    private void placeLootPot(WorldGenLevel level, BoundingBox box, BlockPos groundPos, RandomSource random) {
        int start = random.nextInt(POT_OFFSETS.length);
        for (int i = 0; i < POT_OFFSETS.length; i++) {
            int[] offset = POT_OFFSETS[(start + i) % POT_OFFSETS.length];
            BlockPos potPos = groundPos.offset(offset[0], 1, offset[1]);
            if (!box.isInside(potPos)) continue;
            if (!level.getBlockState(potPos).isAir()) continue;
            if (!level.getBlockState(potPos.below()).isSolid()) continue;

            putBlock(level, potPos, ModBlocks.STORAGE_POT_BLOCK.get().defaultBlockState());
            BlockEntity blockEntity = level.getBlockEntity(potPos);
            if (blockEntity instanceof StoragePotBlockEntity pot) {
                pot.loadGeneratedLoot(createLoot(random));
            }
            return;
        }
    }

    private static List<ItemStack> createLoot(RandomSource random) {
        List<ItemStack> loot = new ArrayList<>();

        int flintCount = 2 + random.nextInt(3);
        while (flintCount > 0) {
            int stackSize = Math.min(flintCount, 4);
            loot.add(new ItemStack(Items.FLINT, stackSize));
            flintCount -= stackSize;
        }

        int rubbleCount = 1 + random.nextInt(3);
        for (int i = 0; i < rubbleCount; i++) {
            loot.add(new ItemStack(RUBBLE_ITEMS[random.nextInt(RUBBLE_ITEMS.length)]));
        }

        if (random.nextFloat() < 0.5f) {
            loot.add(new ItemStack(ModItems.POLISHED_AXE_HEAD.get()));
        }

        return loot;
    }
}
