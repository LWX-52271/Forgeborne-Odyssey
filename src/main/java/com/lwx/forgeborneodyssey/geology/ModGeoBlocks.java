package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.blocks.geology.GeoRockBlock;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public class ModGeoBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(ForgeRegistries.BLOCKS, ForgeborneOdyssey.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, ForgeborneOdyssey.MOD_ID);

    public static final Map<RockClass, Supplier<Block>> GEO_ROCKS = new LinkedHashMap<>();
    public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_STAIRS = new LinkedHashMap<>();
    public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_SLABS = new LinkedHashMap<>();
    public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_WALLS = new LinkedHashMap<>();

    static {
        for (RockClass rock : RockClass.values()) {

            if (rock.isVanilla()) {
                GEO_ROCKS.put(rock, rock.vanillaBlock);
                continue;
            }

            String name = "geo_" + rock.serializedName;

            RegistryObject<Block> block = BLOCKS.register(name,
                () -> new GeoRockBlock(rock));
            GEO_ROCKS.put(rock, block);
            ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));

            RegistryObject<Block> stair = BLOCKS.register(name + "_stairs",
                () -> new StairBlock(() -> block.get().defaultBlockState(),
                    Block.Properties.copy(block.get())));
            GEO_ROCK_STAIRS.put(rock, stair);
            ITEMS.register(name + "_stairs", () -> new BlockItem(stair.get(), new Item.Properties()));

            RegistryObject<Block> slab = BLOCKS.register(name + "_slab",
                () -> new SlabBlock(Block.Properties.copy(block.get())));
            GEO_ROCK_SLABS.put(rock, slab);
            ITEMS.register(name + "_slab", () -> new BlockItem(slab.get(), new Item.Properties()));

            RegistryObject<Block> wall = BLOCKS.register(name + "_wall",
                () -> new WallBlock(Block.Properties.copy(block.get())));
            GEO_ROCK_WALLS.put(rock, wall);
            ITEMS.register(name + "_wall", () -> new BlockItem(wall.get(), new Item.Properties()));
        }
    }

    public static final Supplier<Block> BASALT_BLOCK = GEO_ROCKS.get(RockClass.BASALT);

    public static Block getBlock(RockClass rock) {
        Supplier<Block> supplier = GEO_ROCKS.get(rock);
        if (supplier != null) return supplier.get();
        return GEO_ROCKS.get(RockClass.SANDSTONE).get();
    }
}