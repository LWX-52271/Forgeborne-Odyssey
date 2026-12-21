package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.blocks.GroundLitterBlock;
import com.lwx.forgeborneodyssey.blocks.XiaDisplayBlock;
import com.lwx.forgeborneodyssey.blocks.WovenAwningBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.QuartziteAnvilBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.QuartzSandstoneAnvilBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.CoarseSandstoneAnvilBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.BasaltAnvilBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.AnvilBlockEntity;
import com.lwx.forgeborneodyssey.blocks.naturalmetals.NaturalCopperBlock;
import com.lwx.forgeborneodyssey.blocks.naturalmetals.NaturalGoldBlock;
import com.lwx.forgeborneodyssey.blocks.naturalmetals.NaturalSilverBlock;

import com.lwx.forgeborneodyssey.blocks.HideFrameBlock;
import com.lwx.forgeborneodyssey.blocks.HideFrameBlockEntity;
import com.lwx.forgeborneodyssey.blocks.LimePitBlock;
import com.lwx.forgeborneodyssey.blocks.LimePitBlockEntity;
import com.lwx.forgeborneodyssey.blocks.ShaftFrameBlock;
import com.lwx.forgeborneodyssey.blocks.WellShaftCornerBlock;
import com.lwx.forgeborneodyssey.blocks.RammedEarthBlock;
import com.lwx.forgeborneodyssey.blocks.RammedEarthStairsBlock;
import com.lwx.forgeborneodyssey.blocks.ThatchBlock;
import com.lwx.forgeborneodyssey.blocks.ThatchRoofStairBlock;
import com.lwx.forgeborneodyssey.blocks.WoodenHookBlock;
import com.lwx.forgeborneodyssey.blocks.WoodenHookBlockEntity;
import com.lwx.forgeborneodyssey.blocks.TimberPillarBlock;
import com.lwx.forgeborneodyssey.blocks.TimberPillarOnSlabBlock;
import com.lwx.forgeborneodyssey.blocks.DarkTimberBeamBlock;
import com.lwx.forgeborneodyssey.blocks.PaleDaubWallBlock;
import com.lwx.forgeborneodyssey.blocks.DirectionalShapeBlock;
import com.lwx.forgeborneodyssey.blocks.PostBaseBlock;
import com.lwx.forgeborneodyssey.blocks.FormworkEarthWallBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryDrainPipeBlock;
import com.lwx.forgeborneodyssey.blocks.WoodenDoubleDoorBlock;
import com.lwx.forgeborneodyssey.blocks.XiaGateBlock;
import com.lwx.forgeborneodyssey.blocks.XiaGateEntity;
import com.lwx.forgeborneodyssey.blocks.XiaGateWing;
import com.lwx.forgeborneodyssey.blocks.WattleDaubBlock;
import com.lwx.forgeborneodyssey.blocks.LowWallBlock;
import com.lwx.forgeborneodyssey.blocks.MudWallBlock;
import com.lwx.forgeborneodyssey.blocks.WellCasingBlock;
import com.lwx.forgeborneodyssey.blocks.WellPavingBlock;
import com.lwx.forgeborneodyssey.blocks.TunnelSupportBlock;
import com.lwx.forgeborneodyssey.blocks.BoulderBlock;
import com.lwx.forgeborneodyssey.blocks.RegolithBlock;
import com.lwx.forgeborneodyssey.blocks.LoessBlock;
import com.lwx.forgeborneodyssey.blocks.ShatteredBedrockBlock;
import com.lwx.forgeborneodyssey.blocks.SoilBlock;
import com.lwx.forgeborneodyssey.blocks.SoilType;
import com.lwx.forgeborneodyssey.blocks.SettlementCoreBlock;
import com.lwx.forgeborneodyssey.blocks.SettlementCoreBlockEntity;
import com.lwx.forgeborneodyssey.blocks.VillageCoreBlock;
import com.lwx.forgeborneodyssey.blocks.SurfaceCobblestoneBlock;
import com.lwx.forgeborneodyssey.blocks.FirePitBlock;
import com.lwx.forgeborneodyssey.blocks.FireMouthBlock;
import com.lwx.forgeborneodyssey.blocks.KilnLidBlock;
import com.lwx.forgeborneodyssey.blocks.KilnLidBlockEntity;
import com.lwx.forgeborneodyssey.blocks.GrateBlock;
import com.lwx.forgeborneodyssey.blocks.PitKilnBlock;
import com.lwx.forgeborneodyssey.blocks.PitKilnBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PitFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.PitFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.blocks.KilnAshPileBlock;
import com.lwx.forgeborneodyssey.blocks.RoastingPileBlock;
import com.lwx.forgeborneodyssey.blocks.RoastingPileBlockEntity;
import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBellowsBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaFurnacePartBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnacePotBlock;
import com.lwx.forgeborneodyssey.blocks.TarKilnBlock;
import com.lwx.forgeborneodyssey.blocks.TarKilnBlockEntity;
import com.lwx.forgeborneodyssey.blocks.CharcoalRingBlock;

import com.lwx.forgeborneodyssey.blocks.GreaseTorchBlock;
import com.lwx.forgeborneodyssey.blocks.CopperGrassFlowerBlock;
import com.lwx.forgeborneodyssey.blocks.IndicatorFlowerBlock;
import com.lwx.forgeborneodyssey.blocks.DryingRackBlock;
import com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity;
import com.lwx.forgeborneodyssey.blocks.FirePitBlockEntity;
import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
import com.lwx.forgeborneodyssey.blocks.LoomBlock;
import com.lwx.forgeborneodyssey.blocks.StrawCurtainBlock;
import com.lwx.forgeborneodyssey.blocks.StrawDoorBlock;
import com.lwx.forgeborneodyssey.blocks.LoomBlockEntity;
import com.lwx.forgeborneodyssey.blocks.TanneryVatBlock;
import com.lwx.forgeborneodyssey.blocks.TanneryVatBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StoneMortarBlock;
import com.lwx.forgeborneodyssey.blocks.StoneMortarBlockEntity;
import com.lwx.forgeborneodyssey.blocks.QuernBlock;
import com.lwx.forgeborneodyssey.blocks.QuernBlockEntity;
import com.lwx.forgeborneodyssey.blocks.GrindstoneBlock;
import com.lwx.forgeborneodyssey.blocks.GrindstoneBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StoragePotBlock;
import com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity;
import com.lwx.forgeborneodyssey.blocks.GrassBasketBlock;
import com.lwx.forgeborneodyssey.blocks.GrassBasketBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StrawMatBlock;
import com.lwx.forgeborneodyssey.blocks.CastMoldBlock;
import com.lwx.forgeborneodyssey.blocks.CastMoldBlockEntity;
import com.lwx.forgeborneodyssey.blocks.IngotMoldBlock;
import com.lwx.forgeborneodyssey.blocks.IngotMoldBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PotteryVesselBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryVesselBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StoragePitMouthBlock;
import com.lwx.forgeborneodyssey.blocks.StoragePitMouthBlockEntity;
import com.lwx.forgeborneodyssey.blocks.WoodenFenceBlock;
import com.lwx.forgeborneodyssey.blocks.PenGateBlock;
import com.lwx.forgeborneodyssey.blocks.FieldRidgeBlock;
import com.lwx.forgeborneodyssey.blocks.RoadSoilBlock;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlock;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaCropBlock;

import com.lwx.forgeborneodyssey.blocks.StressBlock;
import com.lwx.forgeborneodyssey.blocks.StressBlockEntity;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.ChloriteRockStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.LimeConcreteStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.LimeMortarCobblestoneStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.LimeMortarStoneBricksStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.QuartzVeinStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.stairs.SericitizedRockStairsBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.ChloriteRockSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.LimeConcreteSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.LimeMortarCobblestoneSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.LimeMortarStoneBricksSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.QuartzVeinSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.slabs.SericitizedRockSlabBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.ChloriteRockWallBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.LimeConcreteWallBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.LimeMortarCobblestoneWallBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.LimeMortarStoneBricksWallBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.QuartzVeinWallBlock;
import com.lwx.forgeborneodyssey.blocks.rockvariants.walls.SericitizedRockWallBlock;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    /** 转角块是两块拼的：一层盖满的板加一个抬起的四分之一角，跟楼梯转角一个理。 */
    private static final VoxelShape CORNER_SHAPE = Shapes.or(
            Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 4.0D / 16, 1.0D),
            Shapes.box(8.0D / 16, 4.0D / 16, 8.0D / 16, 1.0D, 8.0D / 16, 1.0D));

    private static final VoxelShape CORNER_UPPER_SHAPE = Shapes.or(
            Shapes.box(0.0D, 8.0D / 16, 0.0D, 1.0D, 12.0D / 16, 1.0D),
            Shapes.box(8.0D / 16, 12.0D / 16, 8.0D / 16, 1.0D, 1.0D, 1.0D));

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ForgeborneOdyssey.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ForgeborneOdyssey.MOD_ID);

    private static RegistryObject<Block> ore(String name, MapColor color, float strength) {
        return BLOCKS.register(name, () -> new StressBlock(Block.Properties.of()
            .mapColor(color)
            .strength(strength, strength)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()));
    }

    private static RegistryObject<Block> ore(String name, MapColor color) {
        return ore(name, color, 3.0f);
    }

    private static RegistryObject<Block> rock(String name, MapColor color, float strength) {
        return BLOCKS.register(name, () -> new StressBlock(Block.Properties.of()
            .mapColor(color)
            .strength(strength, strength * 3.0f)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()));
    }

    private static RegistryObject<Block> stair(String name, java.util.function.Supplier<Block> supplier) {
        return BLOCKS.register(name + "_stairs", supplier);
    }

    private static RegistryObject<Block> slab(String name, java.util.function.Supplier<Block> supplier) {
        return BLOCKS.register(name + "_slab", supplier);
    }

    private static RegistryObject<Block> wall(String name, java.util.function.Supplier<Block> supplier) {
        return BLOCKS.register(name + "_wall", supplier);
    }

    // 铜相关矿物方块
    public static final RegistryObject<Block> CHALCOPYRITE_ORE = ore("chalcopyrite_ore", MapColor.STONE);

    // 岩石方块
    public static final RegistryObject<Block> POLISHED_LIMESTONE_BLOCK = rock("polished_limestone_block", MapColor.TERRACOTTA_WHITE, 2.5f);
    public static final RegistryObject<Block> QUARTZ_VEIN_BLOCK = rock("quartz_vein_block", MapColor.QUARTZ, 2.5f);
    // Phase 7 沉积矿产
    public static final RegistryObject<Block> COAL_SEAM = rock("coal_seam", MapColor.COLOR_BLACK, 2.0f);
    public static final RegistryObject<Block> ROCK_SALT_BLOCK = rock("rock_salt_block", MapColor.QUARTZ, 1.5f);
    public static final RegistryObject<Block> GYPSUM_BLOCK = rock("gypsum_block", MapColor.SAND, 1.8f);
    public static final RegistryObject<Block> OIL_SHALE_BLOCK = rock("oil_shale_block", MapColor.DEEPSLATE, 2.2f);
    public static final RegistryObject<Block> SERICITIZED_ROCK_BLOCK = rock("sericitized_rock_block", MapColor.TERRACOTTA_LIGHT_GRAY, 2.0f);
    public static final RegistryObject<Block> CHLORITE_ROCK_BLOCK = rock("chlorite_rock_block", MapColor.COLOR_GREEN, 2.0f);

    // 地表圆石方块
    public static final RegistryObject<Block> SURFACE_COBBLESTONE_BLOCK = BLOCKS.register("surface_cobblestone_block", SurfaceCobblestoneBlock::new);

    // 扁平大砾石方块
    public static final RegistryObject<Block> QUARTZITE_BOULDER = BLOCKS.register("quartzite_boulder", BoulderBlock::new);
    public static final RegistryObject<Block> QUARTZ_SANDSTONE_BOULDER = BLOCKS.register("quartz_sandstone_boulder", BoulderBlock::new);
    public static final RegistryObject<Block> COARSE_SANDSTONE_BOULDER = BLOCKS.register("coarse_sandstone_boulder", BoulderBlock::new);
    public static final RegistryObject<Block> BASALT_BOULDER = BLOCKS.register("basalt_boulder", BoulderBlock::new);

    // 赭石结核
    public static final RegistryObject<Block> OCHRE_DEPOSIT = BLOCKS.register("ochre_deposit", () ->
        new StressBlock(Block.Properties.of()
            .mapColor(MapColor.TERRACOTTA_ORANGE)
            .strength(0.8f, 1.5f)
            .sound(SoundType.GRAVEL)));

    // 风化壳 - 土壤与新鲜基岩之间的残积层
    public static final RegistryObject<Block> REGOLITH = BLOCKS.register("regolith", RegolithBlock::new);

    // 黄土 - 风积粉砂：能立成崖（不吃重力），一泡水就湿陷成泥
    public static final RegistryObject<Block> LOESS = BLOCKS.register("loess", LoessBlock::new);

    // 碎裂基岩 - 风化壳与新鲜基岩之间的过渡带
    public static final RegistryObject<Block> SHATTERED_BEDROCK = BLOCKS.register("shattered_bedrock", ShatteredBedrockBlock::new);

    // ── 土壤系列：8 种 USDA 土壤类型，每种有草皮和裸土两个变体（共 16 个方块）──
    public static final RegistryObject<Block> MOLLISOL_GRASS_SOIL = BLOCKS.register("mollisol_grass_soil", () -> new SoilBlock(SoilType.MOLLISOL, true));
    public static final RegistryObject<Block> MOLLISOL_SOIL      = BLOCKS.register("mollisol_soil",      () -> new SoilBlock(SoilType.MOLLISOL, false));
    public static final RegistryObject<Block> ALFISOL_GRASS_SOIL  = BLOCKS.register("alfisol_grass_soil",  () -> new SoilBlock(SoilType.ALFISOL, true));
    public static final RegistryObject<Block> ALFISOL_SOIL        = BLOCKS.register("alfisol_soil",        () -> new SoilBlock(SoilType.ALFISOL, false));
    public static final RegistryObject<Block> SPODOSOL_GRASS_SOIL = BLOCKS.register("spodosol_grass_soil", () -> new SoilBlock(SoilType.SPODOSOL, true));
    public static final RegistryObject<Block> SPODOSOL_SOIL       = BLOCKS.register("spodosol_soil",       () -> new SoilBlock(SoilType.SPODOSOL, false));
    public static final RegistryObject<Block> OXISOL_GRASS_SOIL   = BLOCKS.register("oxisol_grass_soil",   () -> new SoilBlock(SoilType.OXISOL, true));
    public static final RegistryObject<Block> OXISOL_SOIL         = BLOCKS.register("oxisol_soil",         () -> new SoilBlock(SoilType.OXISOL, false));
    public static final RegistryObject<Block> VERTISOL_GRASS_SOIL = BLOCKS.register("vertisol_grass_soil", () -> new SoilBlock(SoilType.VERTISOL, true));
    public static final RegistryObject<Block> VERTISOL_SOIL       = BLOCKS.register("vertisol_soil",       () -> new SoilBlock(SoilType.VERTISOL, false));
    public static final RegistryObject<Block> HISTOSOL_GRASS_SOIL = BLOCKS.register("histosol_grass_soil", () -> new SoilBlock(SoilType.HISTOSOL, true));
    public static final RegistryObject<Block> HISTOSOL_SOIL       = BLOCKS.register("histosol_soil",       () -> new SoilBlock(SoilType.HISTOSOL, false));
    public static final RegistryObject<Block> ENTISOL_GRASS_SOIL  = BLOCKS.register("entisol_grass_soil",  () -> new SoilBlock(SoilType.ENTISOL, true));
    public static final RegistryObject<Block> ENTISOL_SOIL        = BLOCKS.register("entisol_soil",        () -> new SoilBlock(SoilType.ENTISOL, false));
    public static final RegistryObject<Block> GELISOL_GRASS_SOIL  = BLOCKS.register("gelisol_grass_soil",  () -> new SoilBlock(SoilType.GELISOL, true));
    public static final RegistryObject<Block> GELISOL_SOIL        = BLOCKS.register("gelisol_soil",        () -> new SoilBlock(SoilType.GELISOL, false));

    public static final RegistryObject<Block> BORNITE_ORE = ore("bornite_ore", MapColor.STONE);
    public static final RegistryObject<Block> CHALCOCITE_ORE = ore("chalcocite_ore", MapColor.STONE);
    public static final RegistryObject<Block> COVELLITE_ORE = ore("covellite_ore", MapColor.STONE);
    public static final RegistryObject<Block> CUBANITE_ORE = ore("cubanite_ore", MapColor.STONE);
    public static final RegistryObject<Block> MALACHITE_ORE = ore("malachite_ore", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> AZURITE_ORE = ore("azurite_ore", MapColor.COLOR_BLUE);
    public static final RegistryObject<Block> CUPRITE_ORE = ore("cuprite_ore", MapColor.TERRACOTTA_RED);
    public static final RegistryObject<Block> TENORITE_ORE = ore("tenorite_ore", MapColor.TERRACOTTA_BLACK);
    public static final RegistryObject<Block> CHALCANTHITE_ORE = ore("chalcanthite_ore", MapColor.COLOR_CYAN, 2.5f);
    public static final RegistryObject<Block> BROCHANTITE_ORE = ore("brochantite_ore", MapColor.COLOR_GREEN, 2.5f);
    public static final RegistryObject<Block> MIXED_COPPER_ORE = ore("mixed_copper_ore", MapColor.COLOR_ORANGE, 3.5f);

    public static final RegistryObject<Block> NATIVE_COPPER_ORE = BLOCKS.register("native_copper_ore", () ->
        new StressBlock(Block.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(3.0f, 3.0f)
            .sound(SoundType.COPPER)
            .requiresCorrectToolForDrops()));

    public static final RegistryObject<Block> TETRAHEDRITE_ORE = ore("tetrahedrite_ore", MapColor.STONE);
    public static final RegistryObject<Block> TENNANTITE_ORE = ore("tennantite_ore", MapColor.STONE);
    public static final RegistryObject<Block> TORBERNITE_ORE = ore("torbernite_ore", MapColor.COLOR_GREEN, 2.5f);
    public static final RegistryObject<Block> CUPROVANADITE_ORE = ore("cuprovanadite_ore", MapColor.COLOR_YELLOW);
    public static final RegistryObject<Block> CHRYSOCOLLA_ORE = ore("chrysocolla_ore", MapColor.COLOR_CYAN, 2.5f);
    
    // 自然金属�?
    public static final RegistryObject<Block> NATURAL_GOLD_BLOCK = BLOCKS.register("natural_gold_block", NaturalGoldBlock::new);
    public static final RegistryObject<Block> NATURAL_SILVER_BLOCK = BLOCKS.register("natural_silver_block", NaturalSilverBlock::new);
    public static final RegistryObject<Block> NATURAL_COPPER_BLOCK = BLOCKS.register("natural_copper_block", NaturalCopperBlock::new);
    
    // 大砾石石砧
    public static final RegistryObject<Block> QUARTZITE_ANVIL = BLOCKS.register("quartzite_anvil", QuartziteAnvilBlock::new);
    public static final RegistryObject<Block> QUARTZ_SANDSTONE_ANVIL = BLOCKS.register("quartz_sandstone_anvil", QuartzSandstoneAnvilBlock::new);
    public static final RegistryObject<Block> COARSE_SANDSTONE_ANVIL = BLOCKS.register("coarse_sandstone_anvil", CoarseSandstoneAnvilBlock::new);
    public static final RegistryObject<Block> BASALT_ANVIL = BLOCKS.register("basalt_anvil", BasaltAnvilBlock::new);
    
    // 石砧方块实体类型
    public static final RegistryObject<BlockEntityType<AnvilBlockEntity>> ANVIL_BLOCK_ENTITY = BLOCK_ENTITIES.register("anvil_block_entity", 
        () -> BlockEntityType.Builder.of(AnvilBlockEntity::new, 
            QUARTZITE_ANVIL.get(), QUARTZ_SANDSTONE_ANVIL.get(),
            COARSE_SANDSTONE_ANVIL.get(), BASALT_ANVIL.get()).build(null));
    
    // 岩石楼梯/半砖/墙方块
    public static final RegistryObject<Block> QUARTZ_VEIN_STAIRS = stair("quartz_vein", QuartzVeinStairsBlock::new);
    public static final RegistryObject<Block> SERICITIZED_ROCK_STAIRS = stair("sericitized_rock", SericitizedRockStairsBlock::new);
    public static final RegistryObject<Block> CHLORITE_ROCK_STAIRS = stair("chlorite_rock", ChloriteRockStairsBlock::new);

    public static final RegistryObject<Block> QUARTZ_VEIN_SLAB = slab("quartz_vein", QuartzVeinSlabBlock::new);
    public static final RegistryObject<Block> SERICITIZED_ROCK_SLAB = slab("sericitized_rock", SericitizedRockSlabBlock::new);
    public static final RegistryObject<Block> CHLORITE_ROCK_SLAB = slab("chlorite_rock", ChloriteRockSlabBlock::new);

    public static final RegistryObject<Block> QUARTZ_VEIN_WALL = wall("quartz_vein", QuartzVeinWallBlock::new);
    public static final RegistryObject<Block> SERICITIZED_ROCK_WALL = wall("sericitized_rock", SericitizedRockWallBlock::new);
    public static final RegistryObject<Block> CHLORITE_ROCK_WALL = wall("chlorite_rock", ChloriteRockWallBlock::new);
    
    // 火塘方块
    public static final RegistryObject<Block> FIRE_PIT_BLOCK = BLOCKS.register("fire_pit_block", FirePitBlock::new);

    // 坩埚地炉（M0）：地面上挖个浅坑，坑底坐灰陶坩埚，人拿吹管把火吹到能化铜
    public static final RegistryObject<Block> PIT_FURNACE = BLOCKS.register("pit_furnace", PitFurnaceBlock::new);
    
    // 竖穴窑方块
    public static final RegistryObject<Block> PIT_KILN = BLOCKS.register("pit_kiln",
            () -> new PitKilnBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(0.6F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
            ));

    // 灰烬堆
    public static final RegistryObject<Block> KILN_ASH_PILE = BLOCKS.register("kiln_ash_pile", KilnAshPileBlock::new);

    // 焙烧堆（M1：硫化物矿焖烧成氧化物焙砂）
    public static final RegistryObject<Block> ROASTING_PILE = BLOCKS.register("roasting_pile",
            () -> new RoastingPileBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.2F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()
                    .instabreak()
                    .isViewBlocking((s, l, p) -> false)
            ));

    // 熔炼炉（M2：焙砂鼓风炼粗铜）
    public static final RegistryObject<Block> SMELTING_FURNACE = BLOCKS.register("smelting_furnace",
            () -> new SmeltingFurnaceBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(2.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    // 几何体由 GeckoLib 渲染器画，方块本身不遮挡也不透光：关掉自遮挡，避免相邻面被剔掉
                    .noOcclusion()
            ));

    // 铜绿山式竖炉：一口泥筑的炼铜炉，鼓风口朝正面，铜液积在炉缸里
    public static final RegistryObject<Block> XIA_FURNACE = BLOCKS.register("xia_furnace",
            () -> new XiaFurnaceBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(2.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
            ));

    // 晾晒架
    public static final RegistryObject<Block> DRYING_RACK = BLOCKS.register("drying_rack", DryingRackBlock::new);

    // 浸灰池：生皮倒插石灰水里泡，毛根松了才能刮毛揉皮
    public static final RegistryObject<Block> LIME_PIT = BLOCKS.register("lime_pit", LimePitBlock::new);

    // 绷皮架：刮肉去脂、揉油、缝囊、装舌阀，全在这架子上过手
    public static final RegistryObject<Block> HIDE_FRAME = BLOCKS.register("hide_frame", HideFrameBlock::new);

    // 火门
    public static final RegistryObject<Block> FIRE_MOUTH = BLOCKS.register("fire_mouth", FireMouthBlock::new);

    // 窑顶盖
    public static final RegistryObject<Block> KILN_LID = BLOCKS.register("kiln_lid", KilnLidBlock::new);

    // 窑箅
    public static final RegistryObject<Block> GRATE_BLOCK = BLOCKS.register("grate_block", GrateBlock::new);

    // 油脂火把
    public static final RegistryObject<Block> BRIDGE_POST_CAP = BLOCKS.register("bridge_post_cap",
            () -> new DirectionalShapeBlock(Block.box(4,0,4,12,6,12), MapColor.WOOD, SoundType.WOOD));
    public static final RegistryObject<Block> HANGING_OIL_LAMP = BLOCKS.register("hanging_oil_lamp",
            () -> new DirectionalShapeBlock(Block.box(4,1,4,12,16,12), MapColor.WOOD, SoundType.STONE, false, 0.6F, 1F, 14));
    public static final RegistryObject<Block> GREASE_TORCH = BLOCKS.register("grease_torch", GreaseTorchBlock::new);

    // 铜草花
    public static final RegistryObject<Block> COPPER_GRASS_FLOWER = BLOCKS.register("copper_grass_flower", CopperGrassFlowerBlock::new);

    // Phase 5（P5-4）：矿床指示植物
    public static final RegistryObject<Block> INDICATOR_FLOWER = BLOCKS.register("indicator_flower", IndicatorFlowerBlock::new);

    // 竖穴窑方块实体类型
    public static final RegistryObject<BlockEntityType<PitKilnBlockEntity>> PIT_KILN_BLOCK_ENTITY = BLOCK_ENTITIES.register("pit_kiln_block_entity",
            () -> BlockEntityType.Builder.of(PitKilnBlockEntity::new, PIT_KILN.get()).build(null));

    // 坩埚地炉方块实体类型
    public static final RegistryObject<BlockEntityType<PitFurnaceBlockEntity>> PIT_FURNACE_BLOCK_ENTITY = BLOCK_ENTITIES.register("pit_furnace_block_entity",
            () -> BlockEntityType.Builder.of(PitFurnaceBlockEntity::new, PIT_FURNACE.get()).build(null));

    // 焙烧堆方块实体类型
    public static final RegistryObject<BlockEntityType<RoastingPileBlockEntity>> ROASTING_PILE_BLOCK_ENTITY = BLOCK_ENTITIES.register("roasting_pile_block_entity",
            () -> BlockEntityType.Builder.of(RoastingPileBlockEntity::new, ROASTING_PILE.get()).build(null));

    // 熔炼炉方块实体类型
    public static final RegistryObject<BlockEntityType<SmeltingFurnaceBlockEntity>> SMELTING_FURNACE_BLOCK_ENTITY = BLOCK_ENTITIES.register("smelting_furnace_block_entity",
            () -> BlockEntityType.Builder.of(SmeltingFurnaceBlockEntity::new, SMELTING_FURNACE.get()).build(null));

    /** 竖炉 2×2 底座的另外三格，没有物品形态、不渲染。 */
    public static final RegistryObject<Block> XIA_FURNACE_PART = BLOCKS.register("xia_furnace_part",
            () -> new XiaFurnacePartBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(2.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .noLootTable()
            ));

    // 竖炉方块实体类型
    public static final RegistryObject<BlockEntityType<XiaFurnaceBlockEntity>> XIA_FURNACE_BLOCK_ENTITY = BLOCK_ENTITIES.register("xia_furnace_block_entity",
            () -> BlockEntityType.Builder.of(XiaFurnaceBlockEntity::new, XIA_FURNACE.get()).build(null));

    /** 鼓风口上的带管鼓风皮囊：一格隐形方块，只负责碰撞、准星框和「压一下」。 */
    public static final RegistryObject<Block> XIA_FURNACE_BELLOWS = BLOCKS.register("xia_furnace_bellows",
            () -> new XiaFurnaceBellowsBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(1.0F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .noLootTable()
            ));

    /** 金门口那格隐形方块：坩埚摆上去后，玩家直接点它就能查看/取走。 */
    public static final RegistryObject<Block> XIA_FURNACE_POT = BLOCKS.register("xia_furnace_pot",
            () -> new XiaFurnacePotBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(0.1F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()
                    .noLootTable()
            ));

    // 焦油窑方块
    public static final RegistryObject<Block> TAR_KILN = BLOCKS.register("tar_kiln",
            () -> new TarKilnBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(0.6F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
            ));

    // 焦油窑方块实体类型
    public static final RegistryObject<BlockEntityType<TarKilnBlockEntity>> TAR_KILN_BLOCK_ENTITY = BLOCK_ENTITIES.register("tar_kiln_block_entity",
            () -> BlockEntityType.Builder.of(TarKilnBlockEntity::new, TAR_KILN.get()).build(null));

    // 外围炭火环方块
    public static final RegistryObject<Block> CHARCOAL_RING = BLOCKS.register("charcoal_ring",
            () -> new CharcoalRingBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BLACK)
                    .strength(0.3F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(CharcoalRingBlock.LIT) ? 13 : 0)
            ));

    // 窑顶盖方块实体类型
    public static final RegistryObject<BlockEntityType<KilnLidBlockEntity>> KILN_LID_BLOCK_ENTITY = BLOCK_ENTITIES.register("kiln_lid_block_entity",
            () -> BlockEntityType.Builder.of(KilnLidBlockEntity::new, KILN_LID.get()).build(null));

    // 晾晒架方块实体类型
    public static final RegistryObject<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK_BLOCK_ENTITY = BLOCK_ENTITIES.register("drying_rack_block_entity",
            () -> BlockEntityType.Builder.of(DryingRackBlockEntity::new, DRYING_RACK.get()).build(null));

    // 浸灰池方块实体类型
    public static final RegistryObject<BlockEntityType<LimePitBlockEntity>> LIME_PIT_BLOCK_ENTITY = BLOCK_ENTITIES.register("lime_pit_block_entity",
            () -> BlockEntityType.Builder.of(LimePitBlockEntity::new, LIME_PIT.get()).build(null));

    // 绷皮架方块实体类型
    public static final RegistryObject<BlockEntityType<HideFrameBlockEntity>> HIDE_FRAME_BLOCK_ENTITY = BLOCK_ENTITIES.register("hide_frame_block_entity",
            () -> BlockEntityType.Builder.of(HideFrameBlockEntity::new, HIDE_FRAME.get()).build(null));

    // 石磨盘
    public static final RegistryObject<Block> QUERN = BLOCKS.register("quern", QuernBlock::new);

    // 磨石：砂岩板上加水磨刃（骨器 / 石斧坯）
    public static final RegistryObject<Block> GRINDSTONE = BLOCKS.register("grindstone", GrindstoneBlock::new);

    // 磨石方块实体类型
    public static final RegistryObject<BlockEntityType<GrindstoneBlockEntity>> GRINDSTONE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("grindstone_block_entity",
                    () -> BlockEntityType.Builder.of(GrindstoneBlockEntity::new, GRINDSTONE.get()).build(null));

    // 陶轮：按泥、蹬轮提拉，快轮成器
    public static final RegistryObject<Block> POTTERY_WHEEL = BLOCKS.register("pottery_wheel", PotteryWheelBlock::new);

    // 陶轮方块实体类型
    public static final RegistryObject<BlockEntityType<PotteryWheelBlockEntity>> POTTERY_WHEEL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("pottery_wheel_block_entity",
                    () -> BlockEntityType.Builder.of(PotteryWheelBlockEntity::new, POTTERY_WHEEL.get()).build(null));

    // 织机：经架绷草纤维，一纬一纬织成织草布
    public static final RegistryObject<Block> LOOM = BLOCKS.register("loom", LoomBlock::new);

    // 织机方块实体类型
    public static final RegistryObject<BlockEntityType<LoomBlockEntity>> LOOM_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("loom_block_entity",
                    () -> BlockEntityType.Builder.of(LoomBlockEntity::new, LOOM.get()).build(null));

    // 木工墩：劈木、削枝的地方
    public static final RegistryObject<Block> CARPENTRY_STUMP = BLOCKS.register("carpentry_stump", CarpentryStumpBlock::new);

    // 木工墩方块实体类型
    public static final RegistryObject<BlockEntityType<CarpentryStumpBlockEntity>> CARPENTRY_STUMP_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("carpentry_stump_block_entity",
                    () -> BlockEntityType.Builder.of(CarpentryStumpBlockEntity::new, CARPENTRY_STUMP.get()).build(null));

    // 制革槽：注水投树皮调单宁液，把干皮泡成鞣革
    public static final RegistryObject<Block> TANNERY_VAT = BLOCKS.register("tannery_vat", TanneryVatBlock::new);

    // 制革槽方块实体类型
    public static final RegistryObject<BlockEntityType<TanneryVatBlockEntity>> TANNERY_VAT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("tannery_vat_block_entity",
                    () -> BlockEntityType.Builder.of(TanneryVatBlockEntity::new, TANNERY_VAT.get()).build(null));

    // 石臼：凿了凹坑的石头，杵插在旁边，靠上下捣击脱壳、捣碎
    public static final RegistryObject<Block> STONE_MORTAR = BLOCKS.register("stone_mortar", StoneMortarBlock::new);

    public static final RegistryObject<BlockEntityType<StoneMortarBlockEntity>> STONE_MORTAR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("stone_mortar_block_entity",
                    () -> BlockEntityType.Builder.of(StoneMortarBlockEntity::new, STONE_MORTAR.get()).build(null));

    // 石磨盘方块实体类型
    public static final RegistryObject<BlockEntityType<QuernBlockEntity>> QUERN_BLOCK_ENTITY = BLOCK_ENTITIES.register("quern_block_entity",
            () -> BlockEntityType.Builder.of(QuernBlockEntity::new, QUERN.get()).build(null));

    // 陶罐
    public static final RegistryObject<Block> STORAGE_POT_BLOCK = BLOCKS.register("storage_pot", StoragePotBlock::new);
    public static final RegistryObject<Block> STRAW_CURTAIN = BLOCKS.register("straw_curtain", StrawCurtainBlock::new);
    public static final RegistryObject<Block> STRAW_DOOR = BLOCKS.register("straw_door", StrawDoorBlock::new);

    // 陶罐方块实体类型
    public static final RegistryObject<BlockEntityType<StoragePotBlockEntity>> STORAGE_POT_BLOCK_ENTITY = BLOCK_ENTITIES.register("storage_pot_block_entity",
            () -> BlockEntityType.Builder.of(StoragePotBlockEntity::new, STORAGE_POT_BLOCK.get()).build(null));

    // 草席：织草布拼缝而成的一领薄席，铺在地上能躺下过夜（单块，继承 BedBlock）
    public static final RegistryObject<Block> STRAW_MAT = BLOCKS.register("straw_mat", StrawMatBlock::new);

    // 聚落核心：worldgen 时埋在井边的隐形标记块，chunk 加载后由 BE 把村民刷到各自草席旁
    public static final RegistryObject<Block> SETTLEMENT_CORE = BLOCKS.register("settlement_core", SettlementCoreBlock::new);
    public static final RegistryObject<BlockEntityType<SettlementCoreBlockEntity>> SETTLEMENT_CORE_BLOCK_ENTITY = BLOCK_ENTITIES.register("settlement_core_block_entity",
            () -> BlockEntityType.Builder.of(SettlementCoreBlockEntity::new, SETTLEMENT_CORE.get()).build(null));

    // 自然村核心：B3 无墙自然村埋在村心井旁地下的隐形标记块，复用 SettlementCoreBlockEntity 的发村民逻辑
    public static final RegistryObject<Block> VILLAGE_CORE = BLOCKS.register("village_core", VillageCoreBlock::new);
    public static final RegistryObject<BlockEntityType<SettlementCoreBlockEntity>> VILLAGE_CORE_BLOCK_ENTITY = BLOCK_ENTITIES.register("village_core_block_entity",
            () -> BlockEntityType.Builder.of(SettlementCoreBlockEntity::new, VILLAGE_CORE.get()).build(null));

    // 摆出来的草编篮：没有方块物品，靠草编篮自身右键地面放置
    public static final RegistryObject<Block> GRASS_BASKET = BLOCKS.register("grass_basket", GrassBasketBlock::new);

    public static final RegistryObject<BlockEntityType<GrassBasketBlockEntity>> GRASS_BASKET_BLOCK_ENTITY = BLOCK_ENTITIES.register("grass_basket_block_entity",
            () -> BlockEntityType.Builder.of(GrassBasketBlockEntity::new, GRASS_BASKET.get()).build(null));

    // 陶制锭模：一锭一穴，浇满等它凉透脱模
    public static final RegistryObject<Block> INGOT_MOLD = BLOCKS.register("ceramic_ingot_mold",
            () -> new IngotMoldBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(1.0F, 2.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    // 锰模方块实体类型
    public static final RegistryObject<BlockEntityType<IngotMoldBlockEntity>> INGOT_MOLD_BLOCK_ENTITY = BLOCK_ENTITIES.register("ceramic_ingot_mold_block_entity",
            () -> BlockEntityType.Builder.of(IngotMoldBlockEntity::new, INGOT_MOLD.get()).build(null));

    // ===== A期：夏代日用陶器（陶鬲 / 陶豆 / 陶盆）=====
    // 陶鬲：三袋足炊器，架在点着的火塘正上方投生食煮熟
    public static final RegistryObject<Block> POTTERY_LI = BLOCKS.register("pottery_li",
            () -> new PotteryVesselBlock(PotteryVesselBlock.VesselKind.LI,
                    Block.Properties.of()
                            .mapColor(MapColor.COLOR_GRAY)
                            .strength(0.6F, 1.5F)
                            .sound(SoundType.DECORATED_POT)
                            .noOcclusion()));
    // 陶豆：高座浅盘，盛熟食瓜果
    public static final RegistryObject<Block> POTTERY_DOU = BLOCKS.register("pottery_dou",
            () -> new PotteryVesselBlock(PotteryVesselBlock.VesselKind.DOU,
                    Block.Properties.of()
                            .mapColor(MapColor.COLOR_GRAY)
                            .strength(0.5F, 1.2F)
                            .sound(SoundType.DECORATED_POT)
                            .noOcclusion()));
    // 陶盆：宽沿平底盆，放粮放物
    public static final RegistryObject<Block> POTTERY_BASIN = BLOCKS.register("pottery_basin",
            () -> new PotteryVesselBlock(PotteryVesselBlock.VesselKind.BASIN,
                    Block.Properties.of()
                            .mapColor(MapColor.COLOR_GRAY)
                            .strength(0.6F, 1.5F)
                            .sound(SoundType.DECORATED_POT)
                            .noOcclusion()));

    public static final RegistryObject<BlockEntityType<PotteryVesselBlockEntity>> POTTERY_VESSEL_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "pottery_vessel_block_entity",
            () -> BlockEntityType.Builder.of(PotteryVesselBlockEntity::new,
                    POTTERY_LI.get(), POTTERY_DOU.get(), POTTERY_BASIN.get()).build(null));

    // ===== A期：窖穴口（带木盖的粮窖）=====
    public static final RegistryObject<Block> STORAGE_PIT_MOUTH = BLOCKS.register("storage_pit_mouth",
            () -> new StoragePitMouthBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(1.0F, 2.0F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()));

    public static final RegistryObject<BlockEntityType<StoragePitMouthBlockEntity>> STORAGE_PIT_MOUTH_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "storage_pit_mouth_block_entity",
            () -> BlockEntityType.Builder.of(StoragePitMouthBlockEntity::new, STORAGE_PIT_MOUTH.get()).build(null));

    // ===== B期（B1）：畜圈 / 田地 / 道路三组生产面方块 =====
    // 木栅栏：竖木桩 + 横臂，四面连接态，与栏门互连
    public static final RegistryObject<Block> WOODEN_FENCE = BLOCKS.register("wooden_fence",
            () -> new WoodenFenceBlock(Block.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    // 栏门：圈栏线上的木栅门，右击开关
    public static final RegistryObject<Block> PEN_GATE = BLOCKS.register("pen_gate",
            () -> new PenGateBlock(Block.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    // 木槽：掏空的长木槽，右击放料/取料（内部料堆在方块实体里）
    public static final RegistryObject<Block> WOOD_TROUGH = BLOCKS.register("wood_trough",
            () -> new WoodTroughBlock(Block.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.2F, 2.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final RegistryObject<BlockEntityType<WoodTroughBlockEntity>> WOOD_TROUGH_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "wood_trough_block_entity",
            () -> BlockEntityType.Builder.of(WoodTroughBlockEntity::new, WOOD_TROUGH.get()).build(null));

    // 田垄：7 像素高的土垄，四邻决定直/转角，沿线连成垄
    public static final RegistryObject<Block> FIELD_RIDGE = BLOCKS.register("field_ridge",
            () -> new FieldRidgeBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.6F, 0.6F)
                    .sound(SoundType.GRAVEL)
                    .noOcclusion()));
    // 路土：15 像素高的踩实硬土面，走上去略快
    public static final RegistryObject<Block> ROAD_SOIL = BLOCKS.register("road_soil",
            () -> new RoadSoilBlock(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.6F, 0.6F)
                    .sound(SoundType.GRAVEL)));
    // 车辙路土：同一层硬土面，多两道压凹的平行辙印，可换轴
    public static final RegistryObject<Block> RUTTED_ROAD_SOIL = BLOCKS.register("rutted_road_soil",
            () -> new RoadSoilBlock.Rutted(Block.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.6F, 0.6F)
                    .sound(SoundType.GRAVEL)));

    // ===== B2（B期作物线）：粟 / 黍 / 稻 / 大豆，AGE 0~7 共 8 阶段 =====
    // 种子右键耕地播种；成熟 AGE=7 用镰刀 3×3 收割；稻需近水
    public static final RegistryObject<Block> MILLET_CROP = BLOCKS.register("millet_crop",
            () -> new XiaCropBlock(Block.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), XiaCropBlock.Kind.MILLET));
    public static final RegistryObject<Block> BROOMCORN_MILLET_CROP = BLOCKS.register("broomcorn_millet_crop",
            () -> new XiaCropBlock(Block.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), XiaCropBlock.Kind.BROOMCORN_MILLET));
    public static final RegistryObject<Block> RICE_CROP = BLOCKS.register("rice_crop",
            () -> new XiaCropBlock(Block.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), XiaCropBlock.Kind.RICE));
    public static final RegistryObject<Block> SOYBEAN_CROP = BLOCKS.register("soybean_crop",
            () -> new XiaCropBlock(Block.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), XiaCropBlock.Kind.SOYBEAN));

    // 合范立在地上浇注：两片陶范竖着合缝、抹泥捆绳、底下培土、顶上是浇口杯
    public static final RegistryObject<Block> CAST_MOLD = BLOCKS.register("cast_mold",
            () -> new CastMoldBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.5F, 1.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final RegistryObject<BlockEntityType<CastMoldBlockEntity>> CAST_MOLD_BLOCK_ENTITY = BLOCK_ENTITIES.register("cast_mold_block_entity",
            () -> BlockEntityType.Builder.of(CastMoldBlockEntity::new, CAST_MOLD.get()).build(null));

    // 火塘方块实体类型
    public static final RegistryObject<BlockEntityType<FirePitBlockEntity>> FIRE_PIT_BLOCK_ENTITY = BLOCK_ENTITIES.register("fire_pit_block_entity", 
        () -> BlockEntityType.Builder.of(FirePitBlockEntity::new, FIRE_PIT_BLOCK.get()).build(null));

    // 井台铺石：围在井口外那一圈台面
    public static final RegistryObject<Block> WELL_PAVING = BLOCKS.register("well_paving", WellPavingBlock::new);

    // 井壁木框转角块：朝井心的两面才有井字木条
    public static final RegistryObject<Block> WELL_SHAFT_CORNER = BLOCKS.register("well_shaft_corner", WellShaftCornerBlock::new);
    public static final RegistryObject<Block> WELL_CASING = BLOCKS.register("well_casing",
            () -> new WellCasingBlock(WellCasingBlock.props()));
    // 木骨泥墙：A 期的整块泥墙原样保留（旧存档与 5 个旧屋模板依赖它，不要原地改）
    public static final RegistryObject<Block> WATTLE_DAUB = BLOCKS.register("wattle_daub",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6F).sound(SoundType.GRAVEL)));

    // ===== C 期（C1）：都邑构件与建筑件 =====
    // 柱础：整格高石础墩，顶面 y=16，细木柱放正上方就落在顶面上
    public static final RegistryObject<Block> POST_BASE = BLOCKS.register("post_base",
            () -> new PostBaseBlock(Block.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    // 版筑夯土墙：两侧留木模板夹痕与夯层的宫墙 / 台基用块
    public static final RegistryObject<Block> FORMWORK_EARTH_WALL = BLOCKS.register("formwork_earth_wall",
            () -> new FormworkEarthWallBlock(FormworkEarthWallBlock.props()));
    // 陶排水管：直管 / 弯头 / 三通，右击换形制、潜行空手右击转朝向
    public static final RegistryObject<Block> POTTERY_DRAIN_PIPE = BLOCKS.register("pottery_drain_pipe",
            () -> new PotteryDrainPipeBlock(Block.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(0.8F, 1.5F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()));
    // 板门：两格高、一格宽、同格双扇，右击开关
    public static final RegistryObject<Block> XIA_GATE = BLOCKS.register("xia_gate", XiaGateBlock.Controller::new);
    public static final RegistryObject<Block> XIA_GATE_PART = BLOCKS.register("xia_gate_part", XiaGateBlock::new);
    public static final RegistryObject<Block> XIA_GATE_WING = BLOCKS.register("xia_gate_wing", XiaGateWing::new);
    public static final RegistryObject<BlockEntityType<XiaGateEntity>> XIA_GATE_ENTITY = BLOCK_ENTITIES.register("xia_gate",
            () -> BlockEntityType.Builder.of(XiaGateEntity::new, XIA_GATE.get()).build(null));
    public static final RegistryObject<Block> PALACE_DOOR_TOP =
            BLOCKS.register("palace_door_top", WoodenDoubleDoorBlock.Crown::new);
    public static final RegistryObject<Block> WOODEN_DOUBLE_DOOR = BLOCKS.register("wooden_double_door",
            () -> new WoodenDoubleDoorBlock(Block.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F, 4.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    // BEGIN hall parts
    public static final RegistryObject<Block> HALL_FOOT = BLOCKS.register("hall_foot",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 16, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_POST = BLOCKS.register("hall_post",
            () -> new DirectionalShapeBlock(Block.box(2, 0, 2, 14, 16, 14), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_CAPITAL = BLOCKS.register("hall_capital",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 16, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_BEAM = BLOCKS.register("hall_beam",
            () -> DirectionalShapeBlock.solidCube(Block.box(0, 0, 0, 16, 16, 16), MapColor.WOOD, SoundType.WOOD));
    public static final RegistryObject<Block> HALL_LINTEL = BLOCKS.register("hall_lintel",
            () -> DirectionalShapeBlock.solidCube(Block.box(0, 0, 0, 16, 16, 16), MapColor.WOOD, SoundType.WOOD));
    public static final RegistryObject<Block> HALL_PANEL = BLOCKS.register("hall_panel",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 10), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_WINGS = BLOCKS.register("hall_wings",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 10), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_BORDER = BLOCKS.register("hall_border",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 10), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_PLINTH = BLOCKS.register("hall_plinth",
            () -> DirectionalShapeBlock.solidCube(Block.box(0, 0, 0, 16, 16, 16), MapColor.DIRT, SoundType.GRAVEL));
    public static final RegistryObject<Block> HALL_COPING = BLOCKS.register("hall_coping",
            () -> DirectionalShapeBlock.solidCube(Block.box(0, 0, 0, 16, 16, 16), MapColor.DIRT, SoundType.GRAVEL));
    public static final RegistryObject<Block> HALL_SEAT = BLOCKS.register("hall_seat",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 2, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_ROYAL_MAT = BLOCKS.register("hall_royal_mat",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 3, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_TABLE = BLOCKS.register("hall_table",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 1, 16, 9, 15), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_THATCH = BLOCKS.register("hall_thatch",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 8, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_EAVE = BLOCKS.register("hall_eave",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 0, 16, 16, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_LIGHT = BLOCKS.register("hall_light",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 9), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_SEAL = BLOCKS.register("hall_seal",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 10), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> HALL_DOOR_LEAF = BLOCKS.register("hall_door_leaf",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 6, 16, 16, 10), MapColor.WOOD, SoundType.WOOD, false));
    // END hall parts
    public static final RegistryObject<Block> COURT_WELL_AXLE = BLOCKS.register("court_well_axle",
            () -> new DirectionalShapeBlock(Block.box(2, 2, 0, 14, 14, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> FOUNDRY_HIDE_BELLOWS = BLOCKS.register("foundry_hide_bellows",
            () -> new DirectionalShapeBlock(Block.box(1, 0, 0, 15, 10, 16), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> BONE_BLANK_TRAY = BLOCKS.register("bone_blank_tray",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 2, 16, 3.2, 14), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> RAMIE_REEL = BLOCKS.register("ramie_reel",
            () -> new DirectionalShapeBlock(Block.box(1, 0, 4, 15, 13, 12), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> REED_SHUTTER = BLOCKS.register("reed_shutter",
            () -> new DirectionalShapeBlock(Block.box(0, 0, 2, 16, 16, 11), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> PALACE_COFFER = BLOCKS.register("palace_coffer",
            () -> new DirectionalShapeBlock(Block.box(1, 0, 3, 15, 10, 13), MapColor.WOOD, SoundType.WOOD, false));
    public static final RegistryObject<Block> PALACE_HEADREST = BLOCKS.register("palace_headrest",
            () -> new DirectionalShapeBlock(Block.box(2, 0, 1, 14, 5, 8), MapColor.WOOD, SoundType.WOOD, false));
    // 茅草檐口：屋檐边垂下的草穗，facing 指向檐外，潜行空手右击转四向
    // 放置时 facing 直接取玩家水平朝向（facingByLook=true），檐口落在玩家对侧那一沿，顺手
    public static final RegistryObject<Block> THATCH_EAVE = BLOCKS.register("thatch_eave",
            () -> new DirectionalShapeBlock(Block.box(0.0D, 9.5D, 0.0D, 16.0D, 16.0D, 4.5D), MapColor.COLOR_YELLOW, SoundType.GRASS, true));
    // 木骨泥墙板：半格厚、四向可接的墙板（WattleDaubBlock），给 D 期都邑大屋用；旧 wattle_daub 整块泥墙不动
    public static final RegistryObject<Block> WATTLE_DAUB_WALL = BLOCKS.register("wattle_daub_wall",
            () -> new WattleDaubBlock(WattleDaubBlock.props()));

    public static final RegistryObject<Block> MUD_LOW_WALL = BLOCKS.register("mud_low_wall",
            () -> new LowWallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL).noOcclusion()));

    public static final RegistryObject<Block> MUD_WALL = BLOCKS.register("mud_wall",
            () -> new MudWallBlock());

    public static final RegistryObject<Block> RAMMED_EARTH = BLOCKS.register("rammed_earth",
            () -> new RammedEarthBlock(RammedEarthBlock.props()));

    public static final RegistryObject<Block> RAMMED_EARTH_STAIRS = BLOCKS.register("rammed_earth_stairs",
            () -> new RammedEarthStairsBlock(RammedEarthStairsBlock.props()));

    // 茅草块与茅草楼梯：半地穴房的屋顶
    public static final RegistryObject<Block> THATCH_BLOCK = BLOCKS.register("thatch_block",
            () -> new ThatchBlock(ThatchBlock.props()));


    // 细木柱：六像素见方，撑屋顶用
    public static final RegistryObject<Block> TIMBER_PILLAR = BLOCKS.register("timber_pillar", TimberPillarBlock::new);
    // 细木柱（半砖上）：拿细木柱右键下半砖时，柱子放进半砖上面那一格，半砖本身不动
    public static final RegistryObject<Block> TIMBER_PILLAR_ON_SLAB = BLOCKS.register("timber_pillar_on_slab",
            () -> new TimberPillarOnSlabBlock());

    /** 夯土半砖：跟原版半砖一样，能放下半也能放上半。 */
    public static final RegistryObject<Block> RAMMED_EARTH_SLAB = BLOCKS.register("rammed_earth_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(1.2F, 4.0F)
                    .sound(SoundType.GRAVEL)
                    .requiresCorrectToolForDrops()));

    public static final RegistryObject<Block> RAMMED_EARTH_WALL = BLOCKS.register("rammed_earth_wall", () -> new DirectionalShapeBlock(Shapes.block(), MapColor.DIRT, SoundType.GRAVEL));
    public static final RegistryObject<Block> WOODEN_HOOK = BLOCKS.register("wooden_hook",
            () -> new WoodenHookBlock());

    public static final RegistryObject<BlockEntityType<WoodenHookBlockEntity>> WOODEN_HOOK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("wooden_hook_block_entity",
                    () -> BlockEntityType.Builder.of(WoodenHookBlockEntity::new, WOODEN_HOOK.get()).build(null));

    /** 草屋顶下段：照原版楼梯做的半高楼梯，踏步铺在 FACING 那一侧。 */
    public static final RegistryObject<Block> THATCH_ROOF = BLOCKS.register("thatch_roof",
            () -> new ThatchRoofStairBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.0F, 1.0F)
                    .sound(SoundType.GRASS)
                    .noOcclusion(), false));

    /** 草屋顶上段：同一套几何整体抬高八像素，单独一个方块。 */
    public static final RegistryObject<Block> THATCH_ROOF_UPPER = BLOCKS.register("thatch_roof_upper",
            () -> new ThatchRoofStairBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.0F, 1.0F)
                    .sound(SoundType.GRASS)
                    .noOcclusion(), true));

    /** 草屋顶脊：压在最上面那一排。 */
    public static final RegistryObject<Block> THATCH_ROOF_RIDGE = BLOCKS.register("thatch_roof_ridge", () -> new DirectionalShapeBlock(Block.box(0,0,0,16,5,16), MapColor.COLOR_YELLOW, SoundType.GRASS));

    // ===== D 期（夏/二里头都邑）：宫殿与高等级建筑构件 =====
    /** 深色粗木梁（枋）：八像素见方承重梁，AXIS 取 y 竖放 / x、z 横放。 */
    public static final RegistryObject<Block> DARK_TIMBER_BEAM = BLOCKS.register("dark_timber_beam", DarkTimberBeamBlock::new);
    /** 茅草正脊：三层叠压的茅草压顶 + 两道草绳捆扎；FACING=north 时沿南北（Z）走向。 */
    public static final RegistryObject<Block> THATCH_RIDGE_CAP = BLOCKS.register("thatch_ridge_cap",
            () -> new DirectionalShapeBlock(Block.box(2.0D, 0.0D, 0.0D, 14.0D, 10.0D, 16.0D), MapColor.COLOR_YELLOW, SoundType.GRASS, false, 0.7F, 1.0F));
    /** 茅草垂脊：屋面转角的斜向草脊 + 转角垫层；FACING=north 时外角在西北（模型沿北→东南斜上爬升）。 */
    public static final RegistryObject<Block> THATCH_HIP_CAP_UPPER = BLOCKS.register("thatch_hip_cap_upper",
            () -> new DirectionalShapeBlock(Block.box(0,0,0,16,16,16), MapColor.COLOR_YELLOW, SoundType.GRASS, false, 0.7F, 1.0F));
    public static final RegistryObject<Block> THATCH_EAVE_CORNER = BLOCKS.register("thatch_eave_corner",
            () -> new DirectionalShapeBlock(Block.box(0,8,0,16,16,16), MapColor.COLOR_YELLOW, SoundType.GRASS, false, 0.7F, 1.0F));
    public static final RegistryObject<Block> THATCH_HIP_CAP = BLOCKS.register("thatch_hip_cap",
            () -> new DirectionalShapeBlock(Block.box(0.0D, 0.0D, 0.0D, 16.0D, 14.0D, 16.0D), MapColor.COLOR_YELLOW, SoundType.GRASS, false, 0.7F, 1.0F));
    /** 直棂木格栅：三根竖棂 + 两根横撑的早期木窗/屏；FACING=north 时面板立在 XY 平面（z 6..10）。 */
    public static final RegistryObject<Block> TIMBER_LATTICE = BLOCKS.register("timber_lattice",
            () -> new DirectionalShapeBlock(Block.box(0.0D, 0.0D, 6.0D, 16.0D, 16.0D, 10.0D), MapColor.WOOD, SoundType.WOOD, false, 1.5F, 3.0F));
    /** 白灰泥墙：浅暖灰白抹面墙，高等级建筑用的整格实心墙。 */
    public static final RegistryObject<Block> PALE_DAUB_WALL = BLOCKS.register("pale_daub_wall", PaleDaubWallBlock::new);





    // 井台石：井口上那块中间开孔的石头

    // 竖井框架方块
    public static final RegistryObject<Block> SHAFT_FRAME = BLOCKS.register("shaft_frame", ShaftFrameBlock::new);

    // 平巷支护方块
    public static final RegistryObject<Block> TUNNEL_SUPPORT = BLOCKS.register("tunnel_support", TunnelSupportBlock::new);

    // 矽卡岩矿床方块
    public static final RegistryObject<Block> ENDOSKARN_BLOCK = rock("endoskarn_block", MapColor.TERRACOTTA_BROWN, 4.0f);
    public static final RegistryObject<Block> GARNET_SKARN_BLOCK = rock("garnet_skarn_block", MapColor.TERRACOTTA_RED, 3.5f);
    public static final RegistryObject<Block> PYROXENE_SKARN_BLOCK = rock("pyroxene_skarn_block", MapColor.COLOR_GREEN, 3.5f);
    public static final RegistryObject<Block> WOLLASTONITE_SKARN_BLOCK = rock("wollastonite_skarn_block", MapColor.TERRACOTTA_WHITE, 3.0f);
    public static final RegistryObject<Block> MASSIVE_SKARN_ORE = rock("massive_skarn_ore", MapColor.TERRACOTTA_BROWN, 4.0f);

    // 退化蚀变矽卡岩（湿矽卡岩阶段）
    public static final RegistryObject<Block> EPIDOTE_SKARN_BLOCK = rock("epidote_skarn_block", MapColor.COLOR_GREEN, 3.5f);
    public static final RegistryObject<Block> ACTINOLITE_SKARN_BLOCK = rock("actinolite_skarn_block", MapColor.COLOR_GREEN, 3.5f);
    public static final RegistryObject<Block> TREMOLITE_SKARN_BLOCK = rock("tremolite_skarn_block", MapColor.TERRACOTTA_WHITE, 3.0f);

    // 矽卡岩型多金属矿石
    public static final RegistryObject<Block> MAGNETITE_ORE = rock("magnetite_ore", MapColor.TERRACOTTA_BLACK, 4.0f);
    public static final RegistryObject<Block> SCHEELITE_ORE = rock("scheelite_ore", MapColor.TERRACOTTA_WHITE, 3.5f);
    public static final RegistryObject<Block> GALENA_ORE = rock("galena_ore", MapColor.COLOR_GRAY, 3.5f);
    public static final RegistryObject<Block> SPHALERITE_ORE = rock("sphalerite_ore", MapColor.TERRACOTTA_BROWN, 3.5f);
    public static final RegistryObject<Block> MOLYBDENITE_ORE = rock("molybdenite_ore", MapColor.COLOR_GRAY, 3.5f);

    // 冲积砂锡矿
    public static final RegistryObject<Block> CASSITERITE_PLACER_BLOCK = BLOCKS.register("cassiterite_placer_block", () ->
        new StressBlock(Block.Properties.of()
            .mapColor(MapColor.TERRACOTTA_BROWN)
            .strength(0.8f, 0.8f)
            .sound(SoundType.SAND)
            .requiresCorrectToolForDrops()));

    // 石灰砂浆砌筑碎石
    public static final RegistryObject<Block> LIME_MORTAR_COBBLESTONE = BLOCKS.register("lime_mortar_cobblestone", () ->
        new Block(Block.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.5f, 5.0f)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()));

    // 石灰混凝土
    public static final RegistryObject<Block> LIME_CONCRETE = BLOCKS.register("lime_concrete", () ->
        new Block(Block.Properties.of()
            .mapColor(MapColor.SAND)
            .strength(2.0f, 4.0f)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()));

    // 石灰砂浆砌筑石砖
    public static final RegistryObject<Block> LIME_MORTAR_STONE_BRICKS = BLOCKS.register("lime_mortar_stone_bricks", () ->
        new Block(Block.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.0f, 6.0f)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()));

    // 石灰砂浆/混凝土 楼梯/半砖/墙
    public static final RegistryObject<Block> LIME_MORTAR_COBBLESTONE_STAIRS = stair("lime_mortar_cobblestone", LimeMortarCobblestoneStairsBlock::new);
    public static final RegistryObject<Block> LIME_MORTAR_COBBLESTONE_SLAB = slab("lime_mortar_cobblestone", LimeMortarCobblestoneSlabBlock::new);
    public static final RegistryObject<Block> LIME_MORTAR_COBBLESTONE_WALL = wall("lime_mortar_cobblestone", LimeMortarCobblestoneWallBlock::new);

    public static final RegistryObject<Block> LIME_CONCRETE_STAIRS = stair("lime_concrete", LimeConcreteStairsBlock::new);
    public static final RegistryObject<Block> LIME_CONCRETE_SLAB = slab("lime_concrete", LimeConcreteSlabBlock::new);
    public static final RegistryObject<Block> LIME_CONCRETE_WALL = wall("lime_concrete", LimeConcreteWallBlock::new);

    public static final RegistryObject<Block> LIME_MORTAR_STONE_BRICKS_STAIRS = stair("lime_mortar_stone_bricks", LimeMortarStoneBricksStairsBlock::new);
    public static final RegistryObject<Block> LIME_MORTAR_STONE_BRICKS_SLAB = slab("lime_mortar_stone_bricks", LimeMortarStoneBricksSlabBlock::new);
    public static final RegistryObject<Block> LIME_MORTAR_STONE_BRICKS_WALL = wall("lime_mortar_stone_bricks", LimeMortarStoneBricksWallBlock::new);

    /** 贴地碎屑：灰烬、碎陶堆。聚落里做生活痕迹用，只有两像素厚。 */
    public static final RegistryObject<Block> ASH_LITTER = BLOCKS.register("ash_litter",
            () -> new GroundLitterBlock(net.minecraft.world.level.material.MapColor.COLOR_BLACK,
                    net.minecraft.world.level.block.SoundType.SAND, 2));

    public static final RegistryObject<Block> POTTERY_LITTER = BLOCKS.register("pottery_litter",
            () -> new GroundLitterBlock(net.minecraft.world.level.material.MapColor.TERRACOTTA_ORANGE,
                    net.minecraft.world.level.block.SoundType.SAND, 2));

    // ===== D5 夏都复原：二里头礼器、绿松石/铸铜作坊与墓葬装饰方块（静态模型，无方块实体）=====
    public static final RegistryObject<Block> BRONZE_JUE = BLOCKS.register("bronze_jue",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.2F, 4.0F)
                    .sound(SoundType.METAL).noOcclusion(), 3.5D, 0.0D, 2.5D, 12.5D, 11.0D, 13.5D));
    public static final RegistryObject<Block> BRONZE_DING = BLOCKS.register("bronze_ding",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.6F, 5.0F)
                    .sound(SoundType.METAL).noOcclusion(), 3.0D, 0.0D, 3.0D, 13.0D, 12.5D, 13.0D));
    public static final RegistryObject<Block> WHITE_POTTERY_DOU = BLOCKS.register("white_pottery_dou",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.QUARTZ).strength(0.5F, 1.2F)
                    .sound(SoundType.DECORATED_POT).noOcclusion(), 2.5D, 0.0D, 2.5D, 13.5D, 11.0D, 13.5D));
    public static final RegistryObject<Block> CRUCIBLE = BLOCKS.register("crucible",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8F, 1.6F)
                    .sound(SoundType.DECORATED_POT).noOcclusion(), 2.0D, 0.0D, 2.0D, 14.0D, 9.0D, 14.0D));
    public static final RegistryObject<Block> POTTERY_MOLD = BLOCKS.register("pottery_mold",
            () -> new GroundLitterBlock(MapColor.TERRACOTTA_ORANGE, net.minecraft.world.level.block.SoundType.DECORATED_POT, 2));
    public static final RegistryObject<Block> BRONZE_SLAG_PILE = BLOCKS.register("bronze_slag_pile",
            () -> new GroundLitterBlock(MapColor.COLOR_BLACK, net.minecraft.world.level.block.SoundType.GRAVEL, 3));
    public static final RegistryObject<Block> TURQUOISE_RAW_PILE = BLOCKS.register("turquoise_raw_pile",
            () -> new GroundLitterBlock(MapColor.COLOR_LIGHT_BLUE, net.minecraft.world.level.block.SoundType.SAND, 3));
    public static final RegistryObject<Block> TURQUOISE_BLANK_PILE = BLOCKS.register("turquoise_blank_pile",
            () -> new GroundLitterBlock(MapColor.COLOR_CYAN, net.minecraft.world.level.block.SoundType.SAND, 2));
    public static final RegistryObject<Block> JADE_CONG = BLOCKS.register("jade_cong",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN).strength(1.5F, 4.0F)
                    .sound(SoundType.AMETHYST).noOcclusion(), 4.5D, 0.0D, 4.5D, 11.5D, 8.0D, 11.5D));
    public static final RegistryObject<Block> LACQUER_TRAY = BLOCKS.register("lacquer_tray",
            () -> new XiaDisplayBlock(Block.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(0.5F, 1.0F)
                    .sound(SoundType.WOOD).noOcclusion(), 2.0D, 0.0D, 2.0D, 14.0D, 3.0D, 14.0D));
    public static final RegistryObject<Block> CINNABAR_LAYER = BLOCKS.register("cinnabar_layer",
            () -> new GroundLitterBlock(MapColor.COLOR_RED, net.minecraft.world.level.block.SoundType.SAND, 1));

    // 应力方块实体类型
    public static final RegistryObject<BlockEntityType<StressBlockEntity>> STRESS_BLOCK_ENTITY = BLOCK_ENTITIES.register("stress_block_entity",
        () -> BlockEntityType.Builder.of(StressBlockEntity::new, collectStressBlocks()).build(null));

    public static final RegistryObject<Block> WOVEN_AWNING = BLOCKS.register("woven_awning",
            () -> new WovenAwningBlock());

    /**
     * 收集所有继承 {@link StressBlock} 的方块（矿石、岩石、矿床方块……），
     * 在方块注册完成之后调用，避免手工维护白名单时漏掉新方块。
     */
    private static Block[] collectStressBlocks() {
        java.util.List<Block> blocks = new java.util.ArrayList<>();
        for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (block instanceof StressBlock) {
                blocks.add(block);
            }
        }
        return blocks.toArray(new Block[0]);
    }


}
