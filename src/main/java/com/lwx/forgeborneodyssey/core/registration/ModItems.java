package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.items.*;
import com.lwx.forgeborneodyssey.items.metalbillets.GoldBilletItem;
import com.lwx.forgeborneodyssey.items.metalbillets.SilverBilletItem;
import com.lwx.forgeborneodyssey.items.metalbillets.CopperBilletItem;
import com.lwx.forgeborneodyssey.items.metalbars.GoldBarItem;
import com.lwx.forgeborneodyssey.items.metalbars.SilverBarItem;
import com.lwx.forgeborneodyssey.items.metalcurves.CopperCurveItem;
import com.lwx.forgeborneodyssey.items.metalcurves.SilverCurveItem;
import com.lwx.forgeborneodyssey.items.metalcurves.GoldCurveItem;
import com.lwx.forgeborneodyssey.items.metalslots.CopperSlotItem;
import com.lwx.forgeborneodyssey.items.metalslots.SilverSlotItem;
import com.lwx.forgeborneodyssey.items.metalslots.GoldSlotItem;
import com.lwx.forgeborneodyssey.items.metalaxes.CopperAxeItem;
import com.lwx.forgeborneodyssey.items.metalaxes.SilverAxeItem;
import com.lwx.forgeborneodyssey.items.metalaxes.GoldAxeItem;

import com.lwx.forgeborneodyssey.items.armor.GoldPinArmorItem;
import com.lwx.forgeborneodyssey.items.armor.SilverPinArmorItem;
import com.lwx.forgeborneodyssey.items.armor.CopperPinArmorItem;
import com.lwx.forgeborneodyssey.items.armor.GrassArmorItem;
import com.lwx.forgeborneodyssey.items.armor.HideArmorItem;
import com.lwx.forgeborneodyssey.items.tools.ScraperItem;
import com.lwx.forgeborneodyssey.items.softmetalbillets.SoftCopperBilletItem;
import com.lwx.forgeborneodyssey.items.softmetalstrips.SoftCopperStripItem;

import com.lwx.forgeborneodyssey.items.tools.FlintShovelItem;
import com.lwx.forgeborneodyssey.items.tools.CrudeFlintKnifeItem;
import com.lwx.forgeborneodyssey.items.tools.CrudeFlintShovelItem;
import com.lwx.forgeborneodyssey.items.tools.CrudeFlintSickleItem;

import com.lwx.forgeborneodyssey.items.tools.FlintKnifeItem;
import com.lwx.forgeborneodyssey.items.tools.FlintSickleItem;
import com.lwx.forgeborneodyssey.items.tools.FireDrillItem;
import com.lwx.forgeborneodyssey.items.tools.StoneHoeItem;
import com.lwx.forgeborneodyssey.items.tools.HandleStoneHammerItem;
import com.lwx.forgeborneodyssey.items.tools.StoneChiselItem;
import com.lwx.forgeborneodyssey.items.tools.BronzeTools;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import com.lwx.forgeborneodyssey.items.tools.LongWoodenTongsItem;
import com.lwx.forgeborneodyssey.items.tools.WroughtCopperAxeItem;
import com.lwx.forgeborneodyssey.items.tools.WroughtSilverAxeItem;
import com.lwx.forgeborneodyssey.items.tools.WroughtGoldAxeItem;
import com.lwx.forgeborneodyssey.items.FiberRopeItem;
import com.lwx.forgeborneodyssey.items.WaterskinItem;
import com.lwx.forgeborneodyssey.items.CeramicWaterJugItem;
import com.lwx.forgeborneodyssey.items.PlasterItem;
import com.lwx.forgeborneodyssey.items.TooltipItem;
import com.lwx.forgeborneodyssey.items.TutorialGuideBookItem;
import com.lwx.forgeborneodyssey.items.tools.CopperFishingRodItem;
import com.lwx.forgeborneodyssey.items.tools.SimpleFishingRodItem;
import com.lwx.forgeborneodyssey.items.BoneFishHookItem;
import com.lwx.forgeborneodyssey.items.CeramicBlowpipeItem;
import com.lwx.forgeborneodyssey.items.GrayCrucibleItem;
import com.lwx.forgeborneodyssey.items.GreenwareItem;
import com.lwx.forgeborneodyssey.items.HerbPoulticeItem;
import com.lwx.forgeborneodyssey.items.QuicklimeItem;
import com.lwx.forgeborneodyssey.items.weapons.MetalKnifeItem;
import com.lwx.forgeborneodyssey.items.weapons.MetalSwordBladeItem;
import com.lwx.forgeborneodyssey.items.weapons.SlingItem;
import com.lwx.forgeborneodyssey.items.weapons.PolishedStoneAxeItem;
import com.lwx.forgeborneodyssey.items.weapons.StoneSpearItem;
import com.lwx.forgeborneodyssey.items.weapons.CrudeStoneSpearItem;
import com.lwx.forgeborneodyssey.items.weapons.WroughtMetalSwordItem;
import com.lwx.forgeborneodyssey.items.weapons.SimpleBowItem;
import com.lwx.forgeborneodyssey.items.weapons.StoneArrowItem;
import com.lwx.forgeborneodyssey.items.weapons.BoneArrowItem;
import com.lwx.forgeborneodyssey.items.tools.BoneNeedleItem;
import com.lwx.forgeborneodyssey.items.AnimalFatItem;
import com.lwx.forgeborneodyssey.items.RawhideItem;
import com.lwx.forgeborneodyssey.items.DriedHideItem;
import com.lwx.forgeborneodyssey.items.LimedHideItem;
import com.lwx.forgeborneodyssey.items.TannedLeatherItem;
import com.lwx.forgeborneodyssey.items.ThrowableSurfaceCobblestoneItem;
import com.lwx.forgeborneodyssey.items.GrassBasketItem;
import com.lwx.forgeborneodyssey.items.StoragePotBlockItem;
import com.lwx.forgeborneodyssey.items.beads.GoldBeadItem;
import com.lwx.forgeborneodyssey.items.beads.SilverBeadItem;
import com.lwx.forgeborneodyssey.items.beads.CopperBeadItem;
import com.lwx.forgeborneodyssey.items.metalpins.GoldPinItem;
import com.lwx.forgeborneodyssey.items.metalpins.SilverPinItem;
import com.lwx.forgeborneodyssey.items.metalpins.CopperPinItem;
import com.lwx.forgeborneodyssey.items.rings.CopperRingItem;
import com.lwx.forgeborneodyssey.items.metalhooks.CopperHookItem;
import com.lwx.forgeborneodyssey.items.fragments.CopperFragmentItem;
import com.lwx.forgeborneodyssey.items.fragments.SilverFragmentItem;
import com.lwx.forgeborneodyssey.items.fragments.GoldFragmentItem;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import net.minecraft.network.chat.Component;
import javax.annotation.Nullable;
import java.util.List;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ForgeborneOdyssey.MOD_ID);

    // 按金属类型分组的物品容器
    public static MetalItems COPPER_ITEMS;
    public static MetalItems SILVER_ITEMS;
    public static MetalItems GOLD_ITEMS;

    // 铜相关矿物物品（作为方块的对应物品）
    public static final RegistryObject<Item> CHALCOPYRITE_ORE_ITEM = createBlockItem("chalcopyrite_ore", ModBlocks.CHALCOPYRITE_ORE);
    public static final RegistryObject<Item> BORNITE_ORE_ITEM = createBlockItem("bornite_ore", ModBlocks.BORNITE_ORE);
    public static final RegistryObject<Item> CHALCOCITE_ORE_ITEM = createBlockItem("chalcocite_ore", ModBlocks.CHALCOCITE_ORE);
    public static final RegistryObject<Item> COVELLITE_ORE_ITEM = createBlockItem("covellite_ore", ModBlocks.COVELLITE_ORE);
    public static final RegistryObject<Item> CUBANITE_ORE_ITEM = createBlockItem("cubanite_ore", ModBlocks.CUBANITE_ORE);
    public static final RegistryObject<Item> MALACHITE_ORE_ITEM = createBlockItem("malachite_ore", ModBlocks.MALACHITE_ORE);
    public static final RegistryObject<Item> AZURITE_ORE_ITEM = createBlockItem("azurite_ore", ModBlocks.AZURITE_ORE);
    public static final RegistryObject<Item> CUPRITE_ORE_ITEM = createBlockItem("cuprite_ore", ModBlocks.CUPRITE_ORE);
    public static final RegistryObject<Item> TENORITE_ORE_ITEM = createBlockItem("tenorite_ore", ModBlocks.TENORITE_ORE);
    public static final RegistryObject<Item> CHALCANTHITE_ORE_ITEM = createBlockItem("chalcanthite_ore", ModBlocks.CHALCANTHITE_ORE);
    public static final RegistryObject<Item> BROCHANTITE_ORE_ITEM = createBlockItem("brochantite_ore", ModBlocks.BROCHANTITE_ORE);
    public static final RegistryObject<Item> MIXED_COPPER_ORE_ITEM = createBlockItem("mixed_copper_ore", ModBlocks.MIXED_COPPER_ORE);
    public static final RegistryObject<Item> NATIVE_COPPER_ORE_ITEM = createBlockItem("native_copper_ore", ModBlocks.NATIVE_COPPER_ORE);
    public static final RegistryObject<Item> TETRAHEDRITE_ORE_ITEM = createBlockItem("tetrahedrite_ore", ModBlocks.TETRAHEDRITE_ORE);
    public static final RegistryObject<Item> TENNANTITE_ORE_ITEM = createBlockItem("tennantite_ore", ModBlocks.TENNANTITE_ORE);
    public static final RegistryObject<Item> TORBERNITE_ORE_ITEM = createBlockItem("torbernite_ore", ModBlocks.TORBERNITE_ORE);
    public static final RegistryObject<Item> CUPROVANADITE_ORE_ITEM = createBlockItem("cuprovanadite_ore", ModBlocks.CUPROVANADITE_ORE);
    public static final RegistryObject<Item> CHRYSOCOLLA_ORE_ITEM = createBlockItem("chrysocolla_ore", ModBlocks.CHRYSOCOLLA_ORE);

    // 岩石物品
    public static final RegistryObject<Item> POLISHED_LIMESTONE_BLOCK_ITEM = createBlockItem("polished_limestone_block", ModBlocks.POLISHED_LIMESTONE_BLOCK);
    public static final RegistryObject<Item> QUARTZ_VEIN_BLOCK_ITEM = createBlockItem("quartz_vein_block", ModBlocks.QUARTZ_VEIN_BLOCK);
    public static final RegistryObject<Item> COAL_SEAM_ITEM = createBlockItem("coal_seam", ModBlocks.COAL_SEAM);
    public static final RegistryObject<Item> ROCK_SALT_BLOCK_ITEM = createBlockItem("rock_salt_block", ModBlocks.ROCK_SALT_BLOCK);
    public static final RegistryObject<Item> GYPSUM_BLOCK_ITEM = createBlockItem("gypsum_block", ModBlocks.GYPSUM_BLOCK);
    public static final RegistryObject<Item> OIL_SHALE_BLOCK_ITEM = createBlockItem("oil_shale_block", ModBlocks.OIL_SHALE_BLOCK);
    // Phase 7-4 利用链：蒸发岩精炼出的盐、油页岩干馏出的页岩油
    public static final RegistryObject<Item> SALT = simpleItem("salt");
    public static final RegistryObject<Item> SHALE_OIL = simpleItem("shale_oil");
    public static final RegistryObject<Item> SERICITIZED_ROCK_BLOCK_ITEM = createBlockItem("sericitized_rock_block", ModBlocks.SERICITIZED_ROCK_BLOCK);
    public static final RegistryObject<Item> CHLORITE_ROCK_BLOCK_ITEM = createBlockItem("chlorite_rock_block", ModBlocks.CHLORITE_ROCK_BLOCK);

    // 地表圆石物品
    public static final RegistryObject<Item> SURFACE_COBBLESTONE_BLOCK_ITEM = ITEMS.register("surface_cobblestone_block", () -> new ThrowableSurfaceCobblestoneItem(ModBlocks.SURFACE_COBBLESTONE_BLOCK.get()));

    // 风化壳物品
    public static final RegistryObject<Item> REGOLITH_ITEM = createBlockItem("regolith", ModBlocks.REGOLITH);

    // 黄土物品
    public static final RegistryObject<Item> LOESS_ITEM = createBlockItem("loess", ModBlocks.LOESS);

    // 碎裂基岩物品
    public static final RegistryObject<Item> SHATTERED_BEDROCK_ITEM = createBlockItem("shattered_bedrock", ModBlocks.SHATTERED_BEDROCK);

    // ── 土壤系列物品（16 个）──
    public static final RegistryObject<Item> MOLLISOL_GRASS_SOIL_ITEM = createBlockItem("mollisol_grass_soil", ModBlocks.MOLLISOL_GRASS_SOIL);
    public static final RegistryObject<Item> MOLLISOL_SOIL_ITEM      = createBlockItem("mollisol_soil",      ModBlocks.MOLLISOL_SOIL);
    public static final RegistryObject<Item> ALFISOL_GRASS_SOIL_ITEM  = createBlockItem("alfisol_grass_soil",  ModBlocks.ALFISOL_GRASS_SOIL);
    public static final RegistryObject<Item> ALFISOL_SOIL_ITEM        = createBlockItem("alfisol_soil",        ModBlocks.ALFISOL_SOIL);
    public static final RegistryObject<Item> SPODOSOL_GRASS_SOIL_ITEM = createBlockItem("spodosol_grass_soil", ModBlocks.SPODOSOL_GRASS_SOIL);
    public static final RegistryObject<Item> SPODOSOL_SOIL_ITEM       = createBlockItem("spodosol_soil",       ModBlocks.SPODOSOL_SOIL);
    public static final RegistryObject<Item> OXISOL_GRASS_SOIL_ITEM   = createBlockItem("oxisol_grass_soil",   ModBlocks.OXISOL_GRASS_SOIL);
    public static final RegistryObject<Item> OXISOL_SOIL_ITEM         = createBlockItem("oxisol_soil",         ModBlocks.OXISOL_SOIL);
    public static final RegistryObject<Item> VERTISOL_GRASS_SOIL_ITEM = createBlockItem("vertisol_grass_soil", ModBlocks.VERTISOL_GRASS_SOIL);
    public static final RegistryObject<Item> VERTISOL_SOIL_ITEM       = createBlockItem("vertisol_soil",       ModBlocks.VERTISOL_SOIL);
    public static final RegistryObject<Item> HISTOSOL_GRASS_SOIL_ITEM = createBlockItem("histosol_grass_soil", ModBlocks.HISTOSOL_GRASS_SOIL);
    public static final RegistryObject<Item> HISTOSOL_SOIL_ITEM       = createBlockItem("histosol_soil",       ModBlocks.HISTOSOL_SOIL);
    public static final RegistryObject<Item> ENTISOL_GRASS_SOIL_ITEM  = createBlockItem("entisol_grass_soil",  ModBlocks.ENTISOL_GRASS_SOIL);
    public static final RegistryObject<Item> ENTISOL_SOIL_ITEM        = createBlockItem("entisol_soil",        ModBlocks.ENTISOL_SOIL);
    public static final RegistryObject<Item> GELISOL_GRASS_SOIL_ITEM  = createBlockItem("gelisol_grass_soil",  ModBlocks.GELISOL_GRASS_SOIL);
    public static final RegistryObject<Item> GELISOL_SOIL_ITEM        = createBlockItem("gelisol_soil",        ModBlocks.GELISOL_SOIL);

    // 竖井框架物品
    public static final RegistryObject<Item> SHAFT_FRAME_ITEM = createBlockItem("shaft_frame", ModBlocks.SHAFT_FRAME);

    // 井台石物品

    // 井壁木框转角块物品
    public static final RegistryObject<Item> WELL_SHAFT_CORNER_ITEM = createBlockItem("well_shaft_corner", ModBlocks.WELL_SHAFT_CORNER);

    // 井壁木框直边段

    // 井台铺石物品
    public static final RegistryObject<Item> WELL_PAVING_ITEM = createBlockItem("well_paving", ModBlocks.WELL_PAVING);
    public static final RegistryObject<Item> WELL_CASING_ITEM = createBlockItem("well_casing", ModBlocks.WELL_CASING);
    public static final RegistryObject<Item> WATTLE_DAUB_ITEM = createBlockItem("wattle_daub", ModBlocks.WATTLE_DAUB);
    public static final RegistryObject<Item> WATTLE_DAUB_WALL_ITEM = createBlockItem("wattle_daub_wall", ModBlocks.WATTLE_DAUB_WALL);
    public static final RegistryObject<Item> MUD_LOW_WALL_ITEM = createBlockItem("mud_low_wall", ModBlocks.MUD_LOW_WALL);
    public static final RegistryObject<Item> MUD_WALL_ITEM = createBlockItem("mud_wall", ModBlocks.MUD_WALL);

    public static final RegistryObject<Item> RAMMED_EARTH_ITEM = createBlockItem("rammed_earth", ModBlocks.RAMMED_EARTH);
    public static final RegistryObject<Item> RAMMED_EARTH_STAIRS_ITEM = createBlockItem("rammed_earth_stairs", ModBlocks.RAMMED_EARTH_STAIRS);
    public static final RegistryObject<Item> RAMMED_EARTH_SLAB_ITEM = createBlockItem("rammed_earth_slab", ModBlocks.RAMMED_EARTH_SLAB);

    public static final RegistryObject<Item> THATCH_BLOCK_ITEM = createBlockItem("thatch_block", ModBlocks.THATCH_BLOCK);
    public static final RegistryObject<Item> TIMBER_PILLAR_ITEM = ITEMS.register("timber_pillar", () -> new TimberPillarItem(ModBlocks.TIMBER_PILLAR.get(), new Item.Properties()));

    public static final RegistryObject<Item> RAMMED_EARTH_WALL_ITEM = ITEMS.register("rammed_earth_wall", () -> new BlockItem(ModBlocks.RAMMED_EARTH_WALL.get(), new Item.Properties()));
    public static final RegistryObject<Item> THATCH_ROOF_RIDGE_ITEM = ITEMS.register("thatch_roof_ridge", () -> new BlockItem(ModBlocks.THATCH_ROOF_RIDGE.get(), new Item.Properties()));

    public static final RegistryObject<Item> WOODEN_HOOK_ITEM = createBlockItem("wooden_hook", ModBlocks.WOODEN_HOOK);

    public static final RegistryObject<Item> THATCH_ROOF_ITEM = ITEMS.register("thatch_roof",
            () -> new BlockItem(ModBlocks.THATCH_ROOF.get(), new Item.Properties()));
    public static final RegistryObject<Item> THATCH_ROOF_UPPER_ITEM = ITEMS.register("thatch_roof_upper",
            () -> new BlockItem(ModBlocks.THATCH_ROOF_UPPER.get(), new Item.Properties()));


    public static final RegistryObject<Item> WOVEN_AWNING_ITEM = createBlockItem("woven_awning", ModBlocks.WOVEN_AWNING);
    public static final RegistryObject<Item> ASH_LITTER_ITEM = createBlockItem("ash_litter", ModBlocks.ASH_LITTER);
    public static final RegistryObject<Item> POTTERY_LITTER_ITEM = createBlockItem("pottery_litter", ModBlocks.POTTERY_LITTER);

    // 平巷支护物品
    public static final RegistryObject<Item> TUNNEL_SUPPORT_ITEM = createBlockItem("tunnel_support", ModBlocks.TUNNEL_SUPPORT);

    // 矽卡岩矿床物品
    public static final RegistryObject<Item> ENDOSKARN_BLOCK_ITEM = createBlockItem("endoskarn_block", ModBlocks.ENDOSKARN_BLOCK);
    public static final RegistryObject<Item> GARNET_SKARN_BLOCK_ITEM = createBlockItem("garnet_skarn_block", ModBlocks.GARNET_SKARN_BLOCK);
    public static final RegistryObject<Item> PYROXENE_SKARN_BLOCK_ITEM = createBlockItem("pyroxene_skarn_block", ModBlocks.PYROXENE_SKARN_BLOCK);
    public static final RegistryObject<Item> WOLLASTONITE_SKARN_BLOCK_ITEM = createBlockItem("wollastonite_skarn_block", ModBlocks.WOLLASTONITE_SKARN_BLOCK);
    public static final RegistryObject<Item> MASSIVE_SKARN_ORE_ITEM = createBlockItem("massive_skarn_ore", ModBlocks.MASSIVE_SKARN_ORE);

    // 退化蚀变矽卡岩物品
    public static final RegistryObject<Item> EPIDOTE_SKARN_BLOCK_ITEM = createBlockItem("epidote_skarn_block", ModBlocks.EPIDOTE_SKARN_BLOCK);
    public static final RegistryObject<Item> ACTINOLITE_SKARN_BLOCK_ITEM = createBlockItem("actinolite_skarn_block", ModBlocks.ACTINOLITE_SKARN_BLOCK);
    public static final RegistryObject<Item> TREMOLITE_SKARN_BLOCK_ITEM = createBlockItem("tremolite_skarn_block", ModBlocks.TREMOLITE_SKARN_BLOCK);

    // 矽卡岩型多金属矿石物品
    public static final RegistryObject<Item> MAGNETITE_ORE_ITEM = createBlockItem("magnetite_ore", ModBlocks.MAGNETITE_ORE);
    public static final RegistryObject<Item> SCHEELITE_ORE_ITEM = createBlockItem("scheelite_ore", ModBlocks.SCHEELITE_ORE);
    public static final RegistryObject<Item> GALENA_ORE_ITEM = createBlockItem("galena_ore", ModBlocks.GALENA_ORE);
    public static final RegistryObject<Item> SPHALERITE_ORE_ITEM = createBlockItem("sphalerite_ore", ModBlocks.SPHALERITE_ORE);
    public static final RegistryObject<Item> MOLYBDENITE_ORE_ITEM = createBlockItem("molybdenite_ore", ModBlocks.MOLYBDENITE_ORE);
    public static final RegistryObject<Item> CASSITERITE_PLACER_BLOCK_ITEM = createBlockItem("cassiterite_placer_block", ModBlocks.CASSITERITE_PLACER_BLOCK);

    // 自然金属块对应的物品
    public static final RegistryObject<Item> NATURAL_GOLD_BLOCK_ITEM = createBlockItem("natural_gold_block", ModBlocks.NATURAL_GOLD_BLOCK);
    public static final RegistryObject<Item> NATURAL_SILVER_BLOCK_ITEM = createBlockItem("natural_silver_block", ModBlocks.NATURAL_SILVER_BLOCK);
    public static final RegistryObject<Item> NATURAL_COPPER_BLOCK_ITEM = createBlockItem("natural_copper_block", ModBlocks.NATURAL_COPPER_BLOCK);

    // 岩石楼梯物品
    public static final RegistryObject<Item> QUARTZ_VEIN_STAIRS_ITEM = createBlockItem("quartz_vein_stairs", ModBlocks.QUARTZ_VEIN_STAIRS);
    public static final RegistryObject<Item> SERICITIZED_ROCK_STAIRS_ITEM = createBlockItem("sericitized_rock_stairs", ModBlocks.SERICITIZED_ROCK_STAIRS);
    public static final RegistryObject<Item> CHLORITE_ROCK_STAIRS_ITEM = createBlockItem("chlorite_rock_stairs", ModBlocks.CHLORITE_ROCK_STAIRS);

    // 岩石半砖物品
    public static final RegistryObject<Item> QUARTZ_VEIN_SLAB_ITEM = createBlockItem("quartz_vein_slab", ModBlocks.QUARTZ_VEIN_SLAB);
    public static final RegistryObject<Item> SERICITIZED_ROCK_SLAB_ITEM = createBlockItem("sericitized_rock_slab", ModBlocks.SERICITIZED_ROCK_SLAB);
    public static final RegistryObject<Item> CHLORITE_ROCK_SLAB_ITEM = createBlockItem("chlorite_rock_slab", ModBlocks.CHLORITE_ROCK_SLAB);

    // 岩石墙物品
    public static final RegistryObject<Item> QUARTZ_VEIN_WALL_ITEM = createBlockItem("quartz_vein_wall", ModBlocks.QUARTZ_VEIN_WALL);
    public static final RegistryObject<Item> SERICITIZED_ROCK_WALL_ITEM = createBlockItem("sericitized_rock_wall", ModBlocks.SERICITIZED_ROCK_WALL);
    public static final RegistryObject<Item> CHLORITE_ROCK_WALL_ITEM = createBlockItem("chlorite_rock_wall", ModBlocks.CHLORITE_ROCK_WALL);
    public static final RegistryObject<Item> GOLD_BILLET = ITEMS.register("gold_billet", GoldBilletItem::new);
    public static final RegistryObject<Item> SILVER_BILLET = ITEMS.register("silver_billet", SilverBilletItem::new);
    public static final RegistryObject<Item> COPPER_BILLET = ITEMS.register("copper_billet", CopperBilletItem::new);

    // 软化金属坯料
    public static final RegistryObject<Item> SOFT_COPPER_BILLET = ITEMS.register("soft_copper_billet", SoftCopperBilletItem::new);

    // 软化金属条
    public static final RegistryObject<Item> SOFT_COPPER_STRIP = ITEMS.register("soft_copper_strip", SoftCopperStripItem::new);

    // 扁平大砾石物品
    public static final RegistryObject<Item> QUARTZITE_BOULDER_ITEM = createBlockItem("quartzite_boulder", ModBlocks.QUARTZITE_BOULDER);
    public static final RegistryObject<Item> QUARTZ_SANDSTONE_BOULDER_ITEM = createBlockItem("quartz_sandstone_boulder", ModBlocks.QUARTZ_SANDSTONE_BOULDER);
    public static final RegistryObject<Item> COARSE_SANDSTONE_BOULDER_ITEM = createBlockItem("coarse_sandstone_boulder", ModBlocks.COARSE_SANDSTONE_BOULDER);
    public static final RegistryObject<Item> BASALT_BOULDER_ITEM = createBlockItem("basalt_boulder", ModBlocks.BASALT_BOULDER);

    // 大砾石石砧物品
    public static final RegistryObject<Item> QUARTZITE_ANVIL_ITEM = createBlockItem("quartzite_anvil", ModBlocks.QUARTZITE_ANVIL);
    public static final RegistryObject<Item> QUARTZ_SANDSTONE_ANVIL_ITEM = createBlockItem("quartz_sandstone_anvil", ModBlocks.QUARTZ_SANDSTONE_ANVIL);
    public static final RegistryObject<Item> COARSE_SANDSTONE_ANVIL_ITEM = createBlockItem("coarse_sandstone_anvil", ModBlocks.COARSE_SANDSTONE_ANVIL);
    public static final RegistryObject<Item> BASALT_ANVIL_ITEM = createBlockItem("basalt_anvil", ModBlocks.BASALT_ANVIL);

    // 工具物品
    public static final RegistryObject<Item> FLINT_SHOVEL = ITEMS.register("flint_shovel", FlintShovelItem::new);
    public static final RegistryObject<Item> FLINT_KNIFE = ITEMS.register("flint_knife", FlintKnifeItem::new);
    public static final RegistryObject<Item> FLINT_SICKLE = ITEMS.register("flint_sickle", FlintSickleItem::new);

    public static final RegistryObject<Item> CRUDE_FLINT_KNIFE = ITEMS.register("crude_flint_knife", CrudeFlintKnifeItem::new);
    public static final RegistryObject<Item> CRUDE_FLINT_SHOVEL = ITEMS.register("crude_flint_shovel", CrudeFlintShovelItem::new);
    public static final RegistryObject<Item> CRUDE_FLINT_SICKLE = ITEMS.register("crude_flint_sickle", CrudeFlintSickleItem::new);
    public static final RegistryObject<Item> FIRE_DRILL = ITEMS.register("fire_drill", FireDrillItem::new);
    public static final RegistryObject<Item> HANDLE_STONE_HAMMER = ITEMS.register("handle_stone_hammer", HandleStoneHammerItem::new);
    public static final RegistryObject<Item> STONE_CHISEL = ITEMS.register("stone_chisel", StoneChiselItem::new);
    public static final RegistryObject<Item> WOODEN_CLAMP = ITEMS.register("wooden_clamp", WoodenTongsItem::new);
    /** 长柄木夹钳：韧性树枝 + 刀削出来，行为同木钳，耐久翻倍。 */
    public static final RegistryObject<Item> LONG_WOODEN_TONGS = ITEMS.register("long_wooden_tongs", LongWoodenTongsItem::new);
    public static final RegistryObject<Item> WROUGHT_COPPER_AXE = ITEMS.register("wrought_copper_axe", WroughtCopperAxeItem::new);
    public static final RegistryObject<Item> WROUGHT_SILVER_AXE = ITEMS.register("wrought_silver_axe", WroughtSilverAxeItem::new);
    public static final RegistryObject<Item> WROUGHT_GOLD_AXE = ITEMS.register("wrought_gold_axe", WroughtGoldAxeItem::new);

    // 石器武器
    public static final RegistryObject<Item> STONE_SPEAR = ITEMS.register("stone_spear", StoneSpearItem::new);
    public static final RegistryObject<Item> CRUDE_STONE_SPEAR = ITEMS.register("crude_stone_spear", CrudeStoneSpearItem::new);
    public static final RegistryObject<Item> POLISHED_STONE_AXE = ITEMS.register("polished_stone_axe", PolishedStoneAxeItem::new);
    /** 磨制石锛：横刃削木，木工墩上剖板比斧少一下。 */
    public static final RegistryObject<Item> POLISHED_STONE_ADZE = ITEMS.register("polished_stone_adze",
            com.lwx.forgeborneodyssey.items.weapons.PolishedStoneAdzeItem::new);
    /** 磨制石铲：掘黏土用，刃比燧石铲宽。 */
    public static final RegistryObject<Item> POLISHED_STONE_SHOVEL = ITEMS.register("polished_stone_shovel",
            com.lwx.forgeborneodyssey.items.tools.PolishedStoneShovelItem::new);
    /** 磨制石镰：弧形镰刃，割草比燧石镰干净。 */
    public static final RegistryObject<Item> POLISHED_STONE_SICKLE = ITEMS.register("polished_stone_sickle",
            com.lwx.forgeborneodyssey.items.tools.PolishedStoneSickleItem::new);
    public static final RegistryObject<Item> STONE_HOE = ITEMS.register("stone_hoe", StoneHoeItem::new);
    public static final RegistryObject<Item> SLING = ITEMS.register("sling", SlingItem::new);

    // 简易弓与箭
    public static final RegistryObject<Item> SIMPLE_BOW = ITEMS.register("simple_bow", SimpleBowItem::new);
    public static final RegistryObject<Item> STONE_ARROW = ITEMS.register("stone_arrow", StoneArrowItem::new);
    public static final RegistryObject<Item> BONE_ARROW = ITEMS.register("bone_arrow", BoneArrowItem::new);

    // 材料物品
    public static final RegistryObject<Item> ANIMAL_FAT = ITEMS.register("animal_fat", AnimalFatItem::new);
    // 火塘熬出来的脂油：同样可食，能量比生脂高得多
    public static final RegistryObject<Item> RENDERED_FAT = ITEMS.register("rendered_fat",
            () -> new com.lwx.forgeborneodyssey.items.TooltipItem(
                    new Item.Properties().food(
                            new net.minecraft.world.food.FoodProperties.Builder()
                                    .nutrition(6).saturationMod(0.8F).build()),
                    "item.forgeborneodyssey.rendered_fat.tooltip"));
    public static final RegistryObject<Item> BONE_NEEDLE = ITEMS.register("bone_needle", BoneNeedleItem::new);

    // 桦树皮与桦木焦油
    public static final RegistryObject<Item> BIRCH_BARK = simpleItem("birch_bark");
    public static final RegistryObject<Item> BIRCH_TAR = simpleItem("birch_tar");

    // 草编护甲
    public static final RegistryObject<Item> GRASS_HELMET = ITEMS.register("grass_helmet",
            () -> new GrassArmorItem(ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> GRASS_CHESTPLATE = ITEMS.register("grass_chestplate",
            () -> new GrassArmorItem(ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> GRASS_LEGGINGS = ITEMS.register("grass_leggings",
            () -> new GrassArmorItem(ArmorItem.Type.LEGGINGS));

    // 兽皮加工链
    public static final RegistryObject<Item> RAWHIDE = ITEMS.register("rawhide", RawhideItem::new);
    public static final RegistryObject<Item> LIMED_HIDE = ITEMS.register("limed_hide", LimedHideItem::new);
    public static final RegistryObject<Item> DRIED_HIDE = ITEMS.register("dried_hide", DriedHideItem::new);
    public static final RegistryObject<Item> SCRAPER = ITEMS.register("scraper", ScraperItem::new);
    public static final RegistryObject<Item> TANNED_LEATHER = ITEMS.register("tanned_leather", TannedLeatherItem::new);

    /** 净皮：生皮在绷皮架上刮掉肉屑和油脂，皮子透亮，才好去浸灰。 */
    public static final RegistryObject<Item> SCRAPED_HIDE =
            tooltipItem("scraped_hide", "item.forgeborneodyssey.scraped_hide.tooltip", 16);

    /** 油揉软革：干皮拿动物油反复搓揉，软到能当风囊，不裂不硬。 */
    public static final RegistryObject<Item> SOFT_LEATHER =
            tooltipItem("soft_leather", "item.forgeborneodyssey.soft_leather.tooltip", 16);

    /** 筋线：从兽骨上刮下来的筋腱接成线，缝皮囊比草绳耐操。 */
    public static final RegistryObject<Item> SINEW_THREAD =
            tooltipItem("sinew_thread", "item.forgeborneodyssey.sinew_thread.tooltip", 16);

    /** 皮舌阀：一小片软革，缝在进气口上，吸气掀开、压气贴死。 */
    public static final RegistryObject<Item> HIDE_FLAP =
            tooltipItem("hide_flap", "item.forgeborneodyssey.hide_flap.tooltip", 16);

    // 兽皮护甲
    public static final RegistryObject<Item> HIDE_HELMET = ITEMS.register("hide_helmet",
            () -> new HideArmorItem(ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> HIDE_CHESTPLATE = ITEMS.register("hide_chestplate",
            () -> new HideArmorItem(ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> HIDE_LEGGINGS = ITEMS.register("hide_leggings",
            () -> new HideArmorItem(ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> HIDE_BOOTS = ITEMS.register("hide_boots",
            () -> new HideArmorItem(ArmorItem.Type.BOOTS));

    // 草编篮
    public static final RegistryObject<Item> GRASS_BASKET = ITEMS.register("grass_basket", GrassBasketItem::new);

    // 材料物品

    // 工具配件（敲击台产出）
    public static final RegistryObject<Item> FLINT_KNIFE_HEAD = simpleItem("flint_knife_head");
    public static final RegistryObject<Item> FLINT_ARROWHEAD = simpleItem("flint_arrowhead");
    public static final RegistryObject<Item> FLINT_SPEARHEAD = simpleItem("flint_spearhead");
    public static final RegistryObject<Item> FLINT_SHOVEL_HEAD = simpleItem("flint_shovel_head");
    public static final RegistryObject<Item> FLINT_SICKLE_HEAD = simpleItem("flint_sickle_head");
    public static final RegistryObject<Item> STONE_AXE_HEAD = simpleItem("stone_axe_head");
    public static final RegistryObject<Item> STONE_ADZE_HEAD = simpleItem("stone_adze_head");
    public static final RegistryObject<Item> STONE_SHOVEL_HEAD = simpleItem("stone_shovel_head");
    public static final RegistryObject<Item> STONE_SICKLE_HEAD = simpleItem("stone_sickle_head");
    public static final RegistryObject<Item> STONE_HOE_HEAD = simpleItem("stone_hoe_head");
    public static final RegistryObject<Item> POLISHED_AXE_HEAD = simpleItem("polished_axe_head");
    public static final RegistryObject<Item> POLISHED_ADZE_HEAD = simpleItem("polished_adze_head");
    public static final RegistryObject<Item> POLISHED_SHOVEL_HEAD = simpleItem("polished_shovel_head");
    public static final RegistryObject<Item> POLISHED_SICKLE_HEAD = simpleItem("polished_sickle_head");

    // 石器加工基础材料
    public static final RegistryObject<Item> FLINT_PEBBLE = simpleItem("flint_pebble");

    // 泥土块：挖土掉下来的散土，小/中/大按质量四合一
    public static final RegistryObject<Item> DIRT_CHUNK_SMALL = ITEMS.register("dirt_chunk_small",
        () -> new com.lwx.forgeborneodyssey.items.DirtChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> DIRT_CHUNK = ITEMS.register("dirt_chunk",
        () -> new com.lwx.forgeborneodyssey.items.DirtChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> DIRT_CHUNK_LARGE = ITEMS.register("dirt_chunk_large",
        () -> new com.lwx.forgeborneodyssey.items.DirtChunkItem(new Item.Properties().stacksTo(64)));

    // 沙堆：挖沙子掉下来的散沙，同样小/中/大四合一
    public static final RegistryObject<Item> SAND_CHUNK_SMALL = ITEMS.register("sand_chunk_small",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> SAND_CHUNK = ITEMS.register("sand_chunk",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> SAND_CHUNK_LARGE = ITEMS.register("sand_chunk_large",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));

    // 红沙堆：与沙堆同构，只是回的是红沙，所以要单独一套
    public static final RegistryObject<Item> RED_SAND_CHUNK_SMALL = ITEMS.register("red_sand_chunk_small",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> RED_SAND_CHUNK = ITEMS.register("red_sand_chunk",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> RED_SAND_CHUNK_LARGE = ITEMS.register("red_sand_chunk_large",
        () -> new com.lwx.forgeborneodyssey.items.SandChunkItem(new Item.Properties().stacksTo(64)));

    // 黄土块：挖黄土掉下来的散粉砂，同构但密度按 LOESS 算
    public static final RegistryObject<Item> LOESS_CHUNK_SMALL = ITEMS.register("loess_chunk_small",
        () -> new com.lwx.forgeborneodyssey.items.LoessChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> LOESS_CHUNK = ITEMS.register("loess_chunk",
        () -> new com.lwx.forgeborneodyssey.items.LoessChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> LOESS_CHUNK_LARGE = ITEMS.register("loess_chunk_large",
        () -> new com.lwx.forgeborneodyssey.items.LoessChunkItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> STONE_CORE = simpleItem("stone_core");
    public static final RegistryObject<Item> FLINT_FLAKE = ITEMS.register("flint_flake", FlintFlakeItem::new);
    public static final RegistryObject<Item> STONE_DEBITAGE = simpleItem("stone_debitage");

    // 红铜片物品
    public static final RegistryObject<Item> COPPER_SHEET = ITEMS.register("copper_sheet", CopperSheetItem::new);

    // 银片物品
    public static final RegistryObject<Item> SILVER_SHEET = ITEMS.register("silver_sheet", SilverSheetItem::new);

    // 金片物品
    public static final RegistryObject<Item> GOLD_SHEET = ITEMS.register("gold_sheet", GoldSheetItem::new);

    // 灰烬物品（骨粉效果）
    public static final RegistryObject<Item> ASH = ITEMS.register("ash", AshItem::new);

    // 火塘物品
    public static final RegistryObject<Item> FIRE_PIT_ITEM = ITEMS.register("fire_pit_block", () -> new FirePitItem(ModBlocks.FIRE_PIT_BLOCK.get()));

    // 竖穴窑物品
    public static final RegistryObject<Item> PIT_KILN_ITEM = ITEMS.register("pit_kiln", () -> new BlockItem(ModBlocks.PIT_KILN.get(), new Item.Properties()));

    // 坩埚地炉物品（M0）：放下是一个空坑，灰陶坩埚要自己坐进去
    public static final RegistryObject<Item> PIT_FURNACE_ITEM = ITEMS.register("pit_furnace", () -> new BlockItem(ModBlocks.PIT_FURNACE.get(), new Item.Properties()));

    // 焦油窑物品
    public static final RegistryObject<Item> TAR_KILN_ITEM = ITEMS.register("tar_kiln", () -> new BlockItem(ModBlocks.TAR_KILN.get(), new Item.Properties()));

    // 外围炭火环物品
    public static final RegistryObject<Item> CHARCOAL_RING_ITEM = ITEMS.register("charcoal_ring", () -> new BlockItem(ModBlocks.CHARCOAL_RING.get(), new Item.Properties()));

    // 火门物品
    public static final RegistryObject<Item> FIRE_MOUTH_ITEM = ITEMS.register("fire_mouth", () -> new FireMouthItem(ModBlocks.FIRE_MOUTH.get()));

    // 窑顶盖物品
    public static final RegistryObject<Item> KILN_LID_ITEM = ITEMS.register("kiln_lid", () -> new BlockItem(ModBlocks.KILN_LID.get(), new Item.Properties()));

    // 窑箅物品
    public static final RegistryObject<Item> GRATE_BLOCK_ITEM = ITEMS.register("grate_block", () -> new BlockItem(ModBlocks.GRATE_BLOCK.get(), new Item.Properties()));

    // 油脂火把物品
    public static final RegistryObject<Item> GREASE_TORCH_ITEM = ITEMS.register("grease_torch", () -> new BlockItem(ModBlocks.GREASE_TORCH.get(), new Item.Properties()));

    // 铜草花物品
    public static final RegistryObject<Item> COPPER_GRASS_FLOWER_ITEM = createBlockItem("copper_grass_flower", ModBlocks.COPPER_GRASS_FLOWER);
    public static final RegistryObject<Item> INDICATOR_FLOWER_ITEM = createBlockItem("indicator_flower", ModBlocks.INDICATOR_FLOWER);

    // 灰烬堆物品
    public static final RegistryObject<Item> KILN_ASH_PILE_ITEM = ITEMS.register("kiln_ash_pile", () -> new BlockItem(ModBlocks.KILN_ASH_PILE.get(), new Item.Properties()));

    // 焙烧堆（M1）
    public static final RegistryObject<Item> ROASTING_PILE_ITEM = ITEMS.register("roasting_pile", () -> new BlockItem(ModBlocks.ROASTING_PILE.get(), new Item.Properties()));

    // 焙烧产物：铜焙砂 / 铅焙砂 / 烧结块（失败品）
    public static final RegistryObject<Item> ROASTED_COPPER_CONCENTRATE = tooltipItem("roasted_copper_concentrate",
        "item.forgeborneodyssey.roasted_copper_concentrate.tooltip");
    public static final RegistryObject<Item> ROASTED_LEAD_CONCENTRATE = tooltipItem("roasted_lead_concentrate",
        "item.forgeborneodyssey.roasted_lead_concentrate.tooltip");
    public static final RegistryObject<Item> SINTERED_ORE_CLUMP = tooltipItem("sintered_ore_clump",
        "item.forgeborneodyssey.sintered_ore_clump.tooltip");

    // 熔炼炉（M2）
    public static final RegistryObject<Item> SMELTING_FURNACE_ITEM = ITEMS.register("smelting_furnace", () -> new BlockItem(ModBlocks.SMELTING_FURNACE.get(), new Item.Properties()));

    // 夏代城外竖炉
    public static final RegistryObject<Item> XIA_FURNACE_ITEM = ITEMS.register("xia_furnace", () -> new BlockItem(ModBlocks.XIA_FURNACE.get(), new Item.Properties()));

    // 熔炼产物：粗铜锭 / 铜粒 / 炼渣 / 炉瘤（失败品）
    public static final RegistryObject<Item> CRUDE_COPPER_INGOT = tooltipItem("crude_copper_ingot",
        "item.forgeborneodyssey.crude_copper_ingot.tooltip");
    public static final RegistryObject<Item> COPPER_PRILL = tooltipItem("copper_prill",
        "item.forgeborneodyssey.copper_prill.tooltip");
    /** 冰铜（铜銇）：焙烧矿还原熔炼出来的中间产物，得薄炭猛吹才成铜。 */
    public static final RegistryObject<Item> COPPER_MATTE = tooltipItem("copper_matte",
        "item.forgeborneodyssey.copper_matte.tooltip");
    public static final RegistryObject<Item> COPPER_SLAG = tooltipItem("copper_slag",
        "item.forgeborneodyssey.copper_slag.tooltip");
    public static final RegistryObject<Item> FURNACE_MASS = tooltipItem("furnace_mass",
        "item.forgeborneodyssey.furnace_mass.tooltip");
    public static final RegistryObject<Item> CRUDE_TIN_INGOT = tooltipItem("crude_tin_ingot",
        "item.forgeborneodyssey.crude_tin_ingot.tooltip");
    public static final RegistryObject<Item> CRUDE_LEAD_INGOT = tooltipItem("crude_lead_ingot",
        "item.forgeborneodyssey.crude_lead_ingot.tooltip");

    // M3 合金：只有一种青铜锭。配比（铜锡铅砷）记在锭自己身上，成色由配比说话，
    // 不再按“脆青铜 / 铅青铜 / 砷铜”分好几种锭——那是把连续的手艺切成了四个台阶
    public static final RegistryObject<Item> BRONZE_INGOT = ITEMS.register("bronze_ingot",
        () -> new BronzeIngotItem(new Item.Properties().stacksTo(64),
            "item.forgeborneodyssey.bronze_ingot.tooltip"));

    // M3.1 范铸：铜水浇进红陶范得到毛坯，毛坯上石砧比着样子冷锻成器
    public static final RegistryObject<Item> BRONZE_BLANK = ITEMS.register("bronze_blank", BronzeBlankItem::new);
    public static final RegistryObject<Item> BRONZE_SCRAP = tooltipItem("bronze_scrap",
        "item.forgeborneodyssey.bronze_scrap.tooltip");
    public static final RegistryObject<Item> BRONZE_CHISEL = ITEMS.register("bronze_chisel",
        () -> BronzeTools.chisel());
    public static final RegistryObject<Item> BRONZE_KNIFE = ITEMS.register("bronze_knife",
        () -> BronzeTools.knife());
    public static final RegistryObject<Item> BRONZE_ARROWHEAD = ITEMS.register("bronze_arrowhead",
        () -> new BronzeArrowheadItem(new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_AWL = ITEMS.register("bronze_awl",
        () -> BronzeTools.awl());
    public static final RegistryObject<Item> BRONZE_AXE = ITEMS.register("bronze_axe",
        () -> BronzeTools.axe());

    // 晾晒架物品
    public static final RegistryObject<Item> DRYING_RACK_ITEM = ITEMS.register("drying_rack", () -> new BlockItem(ModBlocks.DRYING_RACK.get(), new Item.Properties()));

    // 浸灰池物品
    public static final RegistryObject<Item> LIME_PIT_ITEM = ITEMS.register("lime_pit", () -> new BlockItem(ModBlocks.LIME_PIT.get(), new Item.Properties()));

    // 绷皮架物品
    public static final RegistryObject<Item> HIDE_FRAME_ITEM = ITEMS.register("hide_frame", () -> new BlockItem(ModBlocks.HIDE_FRAME.get(), new Item.Properties()));

    // 石磨盘
    public static final RegistryObject<Item> QUERN_ITEM = ITEMS.register("quern", () -> new BlockItem(ModBlocks.QUERN.get(), new Item.Properties()));

    // 磨石
    public static final RegistryObject<Item> GRINDSTONE_ITEM = createBlockItem("grindstone", ModBlocks.GRINDSTONE);

    // 制革槽（方块只有一个，物品按木板分成十件，槽帮木纹与手里的木板才对得上）
    private static RegistryObject<Item> createTanneryVatItem(String name, String wood) {
        return ITEMS.register(name, () -> new TanneryVatItem(ModBlocks.TANNERY_VAT.get(), new Item.Properties(), wood));
    }

    public static final RegistryObject<Item> TANNERY_VAT_ITEM = createTanneryVatItem("tannery_vat", "oak");
    public static final RegistryObject<Item> TANNERY_VAT_SPRUCE_ITEM = createTanneryVatItem("tannery_vat_spruce", "spruce");
    public static final RegistryObject<Item> TANNERY_VAT_BIRCH_ITEM = createTanneryVatItem("tannery_vat_birch", "birch");
    public static final RegistryObject<Item> TANNERY_VAT_JUNGLE_ITEM = createTanneryVatItem("tannery_vat_jungle", "jungle");
    public static final RegistryObject<Item> TANNERY_VAT_ACACIA_ITEM = createTanneryVatItem("tannery_vat_acacia", "acacia");
    public static final RegistryObject<Item> TANNERY_VAT_DARK_OAK_ITEM = createTanneryVatItem("tannery_vat_dark_oak", "dark_oak");
    public static final RegistryObject<Item> TANNERY_VAT_MANGROVE_ITEM = createTanneryVatItem("tannery_vat_mangrove", "mangrove");
    public static final RegistryObject<Item> TANNERY_VAT_CHERRY_ITEM = createTanneryVatItem("tannery_vat_cherry", "cherry");
    public static final RegistryObject<Item> TANNERY_VAT_CRIMSON_ITEM = createTanneryVatItem("tannery_vat_crimson", "crimson");
    public static final RegistryObject<Item> TANNERY_VAT_WARPED_ITEM = createTanneryVatItem("tannery_vat_warped", "warped");

    // 石臼
    public static final RegistryObject<Item> STONE_MORTAR_ITEM = createBlockItem("stone_mortar", ModBlocks.STONE_MORTAR);

    // 陶轮（方块只有一个，物品按木板分成十件，名字和转盘贴图才对得上）
    private static RegistryObject<Item> createPotteryWheelItem(String name, String wood) {
        return ITEMS.register(name, () -> new PotteryWheelItem(ModBlocks.POTTERY_WHEEL.get(), new Item.Properties(), wood));
    }

    public static final RegistryObject<Item> POTTERY_WHEEL_ITEM = createPotteryWheelItem("pottery_wheel", "oak");
    public static final RegistryObject<Item> POTTERY_WHEEL_SPRUCE_ITEM = createPotteryWheelItem("pottery_wheel_spruce", "spruce");
    public static final RegistryObject<Item> POTTERY_WHEEL_BIRCH_ITEM = createPotteryWheelItem("pottery_wheel_birch", "birch");
    public static final RegistryObject<Item> POTTERY_WHEEL_JUNGLE_ITEM = createPotteryWheelItem("pottery_wheel_jungle", "jungle");
    public static final RegistryObject<Item> POTTERY_WHEEL_ACACIA_ITEM = createPotteryWheelItem("pottery_wheel_acacia", "acacia");
    public static final RegistryObject<Item> POTTERY_WHEEL_DARK_OAK_ITEM = createPotteryWheelItem("pottery_wheel_dark_oak", "dark_oak");
    public static final RegistryObject<Item> POTTERY_WHEEL_MANGROVE_ITEM = createPotteryWheelItem("pottery_wheel_mangrove", "mangrove");
    public static final RegistryObject<Item> POTTERY_WHEEL_CHERRY_ITEM = createPotteryWheelItem("pottery_wheel_cherry", "cherry");
    public static final RegistryObject<Item> POTTERY_WHEEL_CRIMSON_ITEM = createPotteryWheelItem("pottery_wheel_crimson", "crimson");
    public static final RegistryObject<Item> POTTERY_WHEEL_WARPED_ITEM = createPotteryWheelItem("pottery_wheel_warped", "warped");

    // 织机（方块只有一个，物品按木头分成十件，木纹与木板才跟得上）
    private static RegistryObject<Item> createLoomItem(String name, String wood) {
        return ITEMS.register(name, () -> new LoomBlockItem(ModBlocks.LOOM.get(), new Item.Properties(), wood));
    }

    public static final RegistryObject<Item> LOOM_ITEM = createLoomItem("loom", "oak");
    public static final RegistryObject<Item> LOOM_SPRUCE_ITEM = createLoomItem("loom_spruce", "spruce");
    public static final RegistryObject<Item> LOOM_BIRCH_ITEM = createLoomItem("loom_birch", "birch");
    public static final RegistryObject<Item> LOOM_JUNGLE_ITEM = createLoomItem("loom_jungle", "jungle");
    public static final RegistryObject<Item> LOOM_ACACIA_ITEM = createLoomItem("loom_acacia", "acacia");
    public static final RegistryObject<Item> LOOM_DARK_OAK_ITEM = createLoomItem("loom_dark_oak", "dark_oak");
    public static final RegistryObject<Item> LOOM_MANGROVE_ITEM = createLoomItem("loom_mangrove", "mangrove");
    public static final RegistryObject<Item> LOOM_CHERRY_ITEM = createLoomItem("loom_cherry", "cherry");
    public static final RegistryObject<Item> LOOM_CRIMSON_ITEM = createLoomItem("loom_crimson", "crimson");
    public static final RegistryObject<Item> LOOM_WARPED_ITEM = createLoomItem("loom_warped", "warped");

    // 木工墩（方块只有一个，物品按木头分成十件，图标和名字才对得上）
    private static RegistryObject<Item> createStumpItem(String name, String wood) {
        return ITEMS.register(name, () -> new StumpBlockItem(ModBlocks.CARPENTRY_STUMP.get(), new Item.Properties(), wood));
    }

    public static final RegistryObject<Item> CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump", "oak");
    public static final RegistryObject<Item> SPRUCE_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_spruce", "spruce");
    public static final RegistryObject<Item> BIRCH_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_birch", "birch");
    public static final RegistryObject<Item> JUNGLE_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_jungle", "jungle");
    public static final RegistryObject<Item> ACACIA_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_acacia", "acacia");
    public static final RegistryObject<Item> DARK_OAK_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_dark_oak", "dark_oak");
    public static final RegistryObject<Item> MANGROVE_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_mangrove", "mangrove");
    public static final RegistryObject<Item> CHERRY_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_cherry", "cherry");
    public static final RegistryObject<Item> CRIMSON_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_crimson", "crimson");
    public static final RegistryObject<Item> WARPED_CARPENTRY_STUMP_ITEM = createStumpItem("carpentry_stump_warped", "warped");

    // 木板料：斧劈原木出的那一步，三四条拼一块木板方块（按木头分十件，拼出来的板才不会串种）
    private static RegistryObject<Item> plankStrip(String wood) {
        return simpleItem("plank_strip_" + wood);
    }

    public static final RegistryObject<Item> PLANK_STRIP_OAK = plankStrip("oak");
    public static final RegistryObject<Item> PLANK_STRIP_SPRUCE = plankStrip("spruce");
    public static final RegistryObject<Item> PLANK_STRIP_BIRCH = plankStrip("birch");
    public static final RegistryObject<Item> PLANK_STRIP_JUNGLE = plankStrip("jungle");
    public static final RegistryObject<Item> PLANK_STRIP_ACACIA = plankStrip("acacia");
    public static final RegistryObject<Item> PLANK_STRIP_DARK_OAK = plankStrip("dark_oak");
    public static final RegistryObject<Item> PLANK_STRIP_MANGROVE = plankStrip("mangrove");
    public static final RegistryObject<Item> PLANK_STRIP_CHERRY = plankStrip("cherry");
    public static final RegistryObject<Item> PLANK_STRIP_CRIMSON = plankStrip("crimson");
    public static final RegistryObject<Item> PLANK_STRIP_WARPED = plankStrip("warped");

    public static final RegistryObject<Item> QUERN_UPPER = ITEMS.register("quern_upper", () -> new Item(new Item.Properties()));

    // 面粉
    public static final RegistryObject<Item> FLOUR = ITEMS.register("flour", FlourItem::new);
    // 净谷：臼里舂掉壳的谷粒，磨盘磨它才出面粉
    public static final RegistryObject<Item> HULLED_GRAIN = tooltipItem("hulled_grain", "item.forgeborneodyssey.hulled_grain.tooltip", 64);
    public static final RegistryObject<Item> DOUGH = simpleItem("dough");
    // 火塘石板烙出来的饼：夏代主食是粟黍稻，面粉只做饼不做面包
    public static final RegistryObject<Item> FLATBREAD = ITEMS.register("flatbread",
            () -> new Item(new Item.Properties().food(
                    new net.minecraft.world.food.FoodProperties.Builder()
                            .nutrition(5).saturationMod(0.6F).build())));

    // ===== B2 作物线：粟 / 黍 / 稻 / 大豆 —— 4 种子 + 4 产物 =====
    public static final RegistryObject<Item> MILLET_SEEDS = ITEMS.register("millet_seeds",
            () -> new CropSeedItem(ModBlocks.MILLET_CROP.get(), new Item.Properties().stacksTo(64),
                    "item.forgeborneodyssey.millet_seeds.tooltip"));
    public static final RegistryObject<Item> MILLET_GRAIN = tooltipItem("millet_grain",
            "item.forgeborneodyssey.millet_grain.tooltip", 64);
    public static final RegistryObject<Item> BROOMCORN_MILLET_SEEDS = ITEMS.register("broomcorn_millet_seeds",
            () -> new CropSeedItem(ModBlocks.BROOMCORN_MILLET_CROP.get(), new Item.Properties().stacksTo(64),
                    "item.forgeborneodyssey.broomcorn_millet_seeds.tooltip"));
    public static final RegistryObject<Item> BROOMCORN_MILLET_GRAIN = tooltipItem("broomcorn_millet_grain",
            "item.forgeborneodyssey.broomcorn_millet_grain.tooltip", 64);
    public static final RegistryObject<Item> RICE_SEEDS = ITEMS.register("rice_seeds",
            () -> new CropSeedItem(ModBlocks.RICE_CROP.get(), new Item.Properties().stacksTo(64),
                    "item.forgeborneodyssey.rice_seeds.tooltip"));
    public static final RegistryObject<Item> PADDY = tooltipItem("paddy",
            "item.forgeborneodyssey.paddy.tooltip", 64);
    public static final RegistryObject<Item> SOYBEAN_SEEDS = ITEMS.register("soybean_seeds",
            () -> new CropSeedItem(ModBlocks.SOYBEAN_CROP.get(), new Item.Properties().stacksTo(64),
                    "item.forgeborneodyssey.soybean_seeds.tooltip"));
    public static final RegistryObject<Item> SOYBEAN = ITEMS.register("soybean",
            () -> new Item(new Item.Properties().food(
                    new net.minecraft.world.food.FoodProperties.Builder()
                            .nutrition(2).saturationMod(0.4F).build()).stacksTo(64)));

    // 饰针胸甲物品（可装备形式）
    public static final RegistryObject<Item> GOLD_PIN_CHESTPLATE = ITEMS.register("gold_pin_chestplate", GoldPinArmorItem::new);
    public static final RegistryObject<Item> SILVER_PIN_CHESTPLATE = ITEMS.register("silver_pin_chestplate", SilverPinArmorItem::new);
    public static final RegistryObject<Item> COPPER_PIN_CHESTPLATE = ITEMS.register("copper_pin_chestplate", CopperPinArmorItem::new);

    // 金属珠物品
    public static final RegistryObject<Item> GOLD_BEAD = ITEMS.register("gold_bead", GoldBeadItem::new);
    public static final RegistryObject<Item> SILVER_BEAD = ITEMS.register("silver_bead", SilverBeadItem::new);
    public static final RegistryObject<Item> COPPER_BEAD = ITEMS.register("copper_bead", CopperBeadItem::new);

    // 铜环物品
    public static final RegistryObject<Item> COPPER_RING = ITEMS.register("copper_ring", CopperRingItem::new);

    // 红铜钩物品
    public static final RegistryObject<Item> COPPER_HOOK = ITEMS.register("copper_hook", CopperHookItem::new);

    // 金属条物品
    public static final RegistryObject<Item> GOLD_BAR = ITEMS.register("gold_bar", GoldBarItem::new);
    public static final RegistryObject<Item> SILVER_BAR = ITEMS.register("silver_bar", SilverBarItem::new);

    // 金属弯片物品
    public static final RegistryObject<Item> COPPER_CURVE = ITEMS.register("copper_curve", CopperCurveItem::new);
    public static final RegistryObject<Item> SILVER_CURVE = ITEMS.register("silver_curve", SilverCurveItem::new);
    public static final RegistryObject<Item> GOLD_CURVE = ITEMS.register("gold_curve", GoldCurveItem::new);

    // 金属槽片物品
    public static final RegistryObject<Item> COPPER_SLOT = ITEMS.register("copper_slot", CopperSlotItem::new);
    public static final RegistryObject<Item> SILVER_SLOT = ITEMS.register("silver_slot", SilverSlotItem::new);
    public static final RegistryObject<Item> GOLD_SLOT = ITEMS.register("gold_slot", GoldSlotItem::new);

    // 金属碎片物品
    public static final RegistryObject<Item> COPPER_FRAGMENT = ITEMS.register("copper_fragment", CopperFragmentItem::new);
    public static final RegistryObject<Item> SILVER_FRAGMENT = ITEMS.register("silver_fragment", SilverFragmentItem::new);
    public static final RegistryObject<Item> GOLD_FRAGMENT = ITEMS.register("gold_fragment", GoldFragmentItem::new);

    // 铜矿石碎块（18种）
    public static final RegistryObject<Item> RAW_CHALCOPYRITE = simpleItem("raw_chalcopyrite");
    public static final RegistryObject<Item> RAW_BORNITE = simpleItem("raw_bornite");
    public static final RegistryObject<Item> RAW_CHALCOCITE = simpleItem("raw_chalcocite");
    public static final RegistryObject<Item> RAW_COVELLITE = simpleItem("raw_covellite");
    public static final RegistryObject<Item> RAW_CUBANITE = simpleItem("raw_cubanite");
    public static final RegistryObject<Item> RAW_MALACHITE = simpleItem("raw_malachite");
    public static final RegistryObject<Item> RAW_AZURITE = simpleItem("raw_azurite");
    public static final RegistryObject<Item> RAW_CUPRITE = simpleItem("raw_cuprite");
    public static final RegistryObject<Item> RAW_TENORITE = simpleItem("raw_tenorite");
    public static final RegistryObject<Item> RAW_CHALCANTHITE = simpleItem("raw_chalcanthite");
    public static final RegistryObject<Item> RAW_BROCHANTITE = simpleItem("raw_brochantite");
    public static final RegistryObject<Item> RAW_MIXED_COPPER = simpleItem("raw_mixed_copper");
    public static final RegistryObject<Item> RAW_NATIVE_COPPER = simpleItem("raw_native_copper");
    public static final RegistryObject<Item> RAW_TETRAHEDRITE = simpleItem("raw_tetrahedrite");
    public static final RegistryObject<Item> RAW_TENNANTITE = simpleItem("raw_tennantite");
    public static final RegistryObject<Item> RAW_TORBERNITE = simpleItem("raw_torbernite");
    public static final RegistryObject<Item> RAW_CUPROVANADITE = simpleItem("raw_cuprovanadite");
    public static final RegistryObject<Item> RAW_CHRYSOCOLLA = simpleItem("raw_chrysocolla");

    // 矽卡岩型矿床原矿碎块（6种）
    public static final RegistryObject<Item> RAW_MAGNETITE = simpleItem("raw_magnetite");
    public static final RegistryObject<Item> RAW_SCHEELITE = simpleItem("raw_scheelite");
    public static final RegistryObject<Item> RAW_GALENA = simpleItem("raw_galena");
    public static final RegistryObject<Item> RAW_SPHALERITE = simpleItem("raw_sphalerite");
    public static final RegistryObject<Item> RAW_MOLYBDENITE = simpleItem("raw_molybdenite");
    public static final RegistryObject<Item> RAW_CASSITERITE = simpleItem("raw_cassiterite");
    public static final RegistryObject<Item> RAW_CASSITERITE_SAND = simpleItem("raw_cassiterite_sand");
    public static final RegistryObject<Item> ROUGH_CASSITERITE_SAND = simpleItem("rough_cassiterite_sand");
    public static final RegistryObject<Item> CASSITERITE_CONCENTRATE = ITEMS.register("cassiterite_concentrate",
        () -> new Item(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> TIN_OXIDE_SCORIA = ITEMS.register("tin_oxide_scoria",
        () -> new Item(new Item.Properties().stacksTo(16)));

    // 铜矿石颗粒（18种）
    public static final RegistryObject<Item> CHALCOPYRITE_GRAIN = simpleItem("chalcopyrite_grain");
    public static final RegistryObject<Item> BORNITE_GRAIN = simpleItem("bornite_grain");
    public static final RegistryObject<Item> CHALCOCITE_GRAIN = simpleItem("chalcocite_grain");
    public static final RegistryObject<Item> COVELLITE_GRAIN = simpleItem("covellite_grain");
    public static final RegistryObject<Item> CUBANITE_GRAIN = simpleItem("cubanite_grain");
    public static final RegistryObject<Item> MALACHITE_GRAIN = simpleItem("malachite_grain");
    public static final RegistryObject<Item> AZURITE_GRAIN = simpleItem("azurite_grain");
    public static final RegistryObject<Item> CUPRITE_GRAIN = simpleItem("cuprite_grain");
    public static final RegistryObject<Item> TENORITE_GRAIN = simpleItem("tenorite_grain");
    public static final RegistryObject<Item> CHALCANTHITE_GRAIN = simpleItem("chalcanthite_grain");
    public static final RegistryObject<Item> BROCHANTITE_GRAIN = simpleItem("brochantite_grain");
    public static final RegistryObject<Item> MIXED_COPPER_GRAIN = simpleItem("mixed_copper_grain");
    public static final RegistryObject<Item> NATIVE_COPPER_GRAIN = simpleItem("native_copper_grain");
    public static final RegistryObject<Item> TETRAHEDRITE_GRAIN = simpleItem("tetrahedrite_grain");
    public static final RegistryObject<Item> TENNANTITE_GRAIN = simpleItem("tennantite_grain");
    public static final RegistryObject<Item> TORBERNITE_GRAIN = simpleItem("torbernite_grain");
    public static final RegistryObject<Item> CUPROVANADITE_GRAIN = simpleItem("cuprovanadite_grain");
    public static final RegistryObject<Item> CHRYSOCOLLA_GRAIN = simpleItem("chrysocolla_grain");

    // 矽卡岩型矿床原矿颗粒（5种）
    public static final RegistryObject<Item> MAGNETITE_GRAIN = simpleItem("magnetite_grain");
    public static final RegistryObject<Item> SCHEELITE_GRAIN = simpleItem("scheelite_grain");
    public static final RegistryObject<Item> GALENA_GRAIN = simpleItem("galena_grain");
    public static final RegistryObject<Item> SPHALERITE_GRAIN = simpleItem("sphalerite_grain");
    public static final RegistryObject<Item> MOLYBDENITE_GRAIN = simpleItem("molybdenite_grain");

    // 岩石碎片（8种）
    public static final RegistryObject<Item> SHALE_RUBBLE = simpleItem("shale_rubble");
    public static final RegistryObject<Item> SANDSTONE_RUBBLE = simpleItem("sandstone_rubble");
    public static final RegistryObject<Item> LIMESTONE_RUBBLE = simpleItem("limestone_rubble");
    public static final RegistryObject<Item> QUARTZITE_RUBBLE = simpleItem("quartzite_rubble");
    public static final RegistryObject<Item> GABBRO_RUBBLE = simpleItem("gabbro_rubble");
    public static final RegistryObject<Item> QUARTZ_VEIN_RUBBLE = simpleItem("quartz_vein_rubble");
    public static final RegistryObject<Item> SERICITIZED_RUBBLE = simpleItem("sericitized_rubble");
    public static final RegistryObject<Item> CHLORITE_RUBBLE = simpleItem("chlorite_rubble");
    

    // 金属针物品
    public static final RegistryObject<Item> COPPER_PIN = ITEMS.register("copper_pin", CopperPinItem::new);
    public static final RegistryObject<Item> SILVER_PIN = ITEMS.register("silver_pin", SilverPinItem::new);
    public static final RegistryObject<Item> GOLD_PIN = ITEMS.register("gold_pin", GoldPinItem::new);

    // 金属刀物品（武器）
    public static final RegistryObject<Item> COPPER_KNIFE = ITEMS.register("primitive_copper_knife", MetalKnifeItem::createCopperKnife);
    public static final RegistryObject<Item> SILVER_KNIFE = ITEMS.register("primitive_silver_knife", MetalKnifeItem::createSilverKnife);
    public static final RegistryObject<Item> GOLD_KNIFE = ITEMS.register("primitive_gold_knife", MetalKnifeItem::createGoldKnife);

    // 金属剑刃物品（非武器，制作材料）
    public static final RegistryObject<Item> COPPER_SWORD_BLADE = ITEMS.register("copper_sword_blade", MetalSwordBladeItem::new);
    public static final RegistryObject<Item> SILVER_SWORD_BLADE = ITEMS.register("silver_sword_blade", MetalSwordBladeItem::new);
    public static final RegistryObject<Item> GOLD_SWORD_BLADE = ITEMS.register("gold_sword_blade", MetalSwordBladeItem::new);

    // 打制金属剑物品（武器）
    public static final RegistryObject<Item> WROUGHT_COPPER_SWORD = ITEMS.register("wrought_copper_sword", WroughtMetalSwordItem::createWroughtCopperSword);
    public static final RegistryObject<Item> WROUGHT_SILVER_SWORD = ITEMS.register("wrought_silver_sword", WroughtMetalSwordItem::createWroughtSilverSword);
    public static final RegistryObject<Item> WROUGHT_GOLD_SWORD = ITEMS.register("wrought_gold_sword", WroughtMetalSwordItem::createWroughtGoldSword);

    // 金属斧头物品（非工具）
    public static final RegistryObject<Item> COPPER_AXE = ITEMS.register("copper_axe", CopperAxeItem::new);
    public static final RegistryObject<Item> SILVER_AXE = ITEMS.register("silver_axe", SilverAxeItem::new);
    public static final RegistryObject<Item> GOLD_AXE = ITEMS.register("gold_axe", GoldAxeItem::new);

    // 铜鱼竿物品
    public static final RegistryObject<Item> COPPER_FISHING_ROD = ITEMS.register("copper_fishing_rod", CopperFishingRodItem::new);

    // 石器时代钓鱼
    public static final RegistryObject<Item> BONE_FISH_HOOK = ITEMS.register("bone_fish_hook", BoneFishHookItem::new);
    public static final RegistryObject<Item> SIMPLE_FISHING_ROD = ITEMS.register("simple_fishing_rod", SimpleFishingRodItem::new);

    // 蚯蚓
    public static final RegistryObject<Item> EARTHWORM = ITEMS.register("earthworm", EarthwormItem::new);

    // 草药敷料
    public static final RegistryObject<Item> HERB_POULTICE = ITEMS.register("herb_poultice", HerbPoulticeItem::new);

    // 新手教程书
    public static final RegistryObject<Item> TUTORIAL_GUIDE_BOOK = ITEMS.register("tutorial_guide_book", TutorialGuideBookItem::new);

    // 第三类：基础原材料（陶器系统）
    public static final RegistryObject<Item> RAW_CLAY = ITEMS.register("raw_clay", RawClayItem::new);
    public static final RegistryObject<Item> TEMPER_GROG = ITEMS.register("temper_grog", TemperGrogItem::new);
    public static final RegistryObject<Item> GRASS_FIBER = ITEMS.register("grass_fiber", GrassFiberItem::new);
    public static final RegistryObject<Item> FIBER_ROPE = ITEMS.register("fiber_rope", FiberRopeItem::new);

    /** 有韧性的树枝：打树叶掉下来的新枝，弯而不断，拿来捆扎、做柄。 */
    public static final RegistryObject<Item> FLEXIBLE_BRANCH =
            tooltipItem("flexible_branch", "item.forgeborneodyssey.flexible_branch.tooltip");
    public static final RegistryObject<Item> WATERSKIN = ITEMS.register("waterskin", WaterskinItem::new);

    /** 鼓风皮囊：揉软的皮缝成风囊，扎口插一根木吹管。眼下只是一件能拿在手里的东西。 */
    public static final RegistryObject<Item> BELLOWS_BAG =
            tooltipItem("bellows_bag", "item.forgeborneodyssey.bellows_bag.tooltip", 1);

    /** 带管鼓风皮囊：陶吹管拿纤维绳缠死在囊口上，陶管耐烧，能直接抵着火门吹。 */
    public static final RegistryObject<Item> BELLOWS_BAG_TUBED =
            tooltipItem("bellows_bag_tubed", "item.forgeborneodyssey.bellows_bag_tubed.tooltip", 1);
    public static final RegistryObject<Item> RICE_HUSK = tooltipItem("rice_husk", "item.forgeborneodyssey.rice_husk.tooltip");

    // 第四类：加工半成品（陶器系统）
    /** 范料：原生黏土掺细砂与草木灰。捏母模、捏陶坯都靠它，焦油窑与炭窑也拿它封泥。 */
    public static final RegistryObject<Item> MOLD_CLAY = tooltipItem("mold_clay", "item.forgeborneodyssey.mold_clay.tooltip", 16);

    /** 草拌泥：黏土掺草茎纤维，合范时抹在接缝上，靠草筋把两半咬住。 */
    public static final RegistryObject<Item> DAUB = tooltipItem("daub", "item.forgeborneodyssey.daub.tooltip", 16);

    /** 母模：范料雕出来的模，挂炉口浇注。带型式，浇一次四分之一概率裂。 */
    public static final RegistryObject<Item> MOLD_MASTER = ITEMS.register("mold_master",
            () -> new MoldMasterItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> GREENWARE_CRUCIBLE = ITEMS.register("greenware_crucible",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_crucible.tooltip"));
    public static final RegistryObject<Item> GREENWARE_BRICK = ITEMS.register("greenware_brick",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_brick.tooltip"));
    public static final RegistryObject<Item> GREENWARE_BLOWPIPE = tooltipItem("greenware_blowpipe", "item.forgeborneodyssey.greenware_blowpipe.tooltip", 16);
    public static final RegistryObject<Item> GREENWARE_STORAGE_POT = ITEMS.register("greenware_storage_pot",
        () -> new TooltipItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_storage_pot.tooltip") {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, level, tooltip, flag);
                if (stack.hasTag() && stack.getTag().getBoolean("Dried")) {
                    tooltip.add(Component.translatable("tooltip.forgeborneodyssey.greenware.dried"));
                } else {
                    tooltip.add(Component.translatable("tooltip.forgeborneodyssey.greenware.undried"));
                }
            }
        });
    public static final RegistryObject<Item> GREENWARE_WATER_JUG = ITEMS.register("greenware_water_jug",
        () -> new GreenwareItem(new Item.Properties().stacksTo(1), "item.forgeborneodyssey.greenware_water_jug.tooltip"));
    public static final RegistryObject<Item> GREENWARE_SPINNING_WHORL = ITEMS.register("greenware_spinning_whorl",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_spinning_whorl.tooltip"));
    public static final RegistryObject<Item> GREENWARE_SLING_BULLET = ITEMS.register("greenware_sling_bullet",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_sling_bullet.tooltip"));
    /** 浇勺生坯：捏出来是湿的，阴干后入窑烧成陶制浇勺。 */
    public static final RegistryObject<Item> GREENWARE_LADLE = ITEMS.register("greenware_ladle",
        () -> new GreenwareItem(new Item.Properties().stacksTo(1), "item.forgeborneodyssey.greenware_ladle.tooltip"));
    /** 锭模生坯：捏成后晒干入窑，烧成后才是能浇铸的陶制锭模。 */
    public static final RegistryObject<Item> GREENWARE_INGOT_MOLD = ITEMS.register("greenware_ingot_mold",
        () -> new GreenwareItem(new Item.Properties().stacksTo(1), "item.forgeborneodyssey.greenware_ingot_mold.tooltip"));
    /** 陶鬲生坯：三袋足炊器，阴干入窑烧成灰陶鬲。 */
    public static final RegistryObject<Item> GREENWARE_LI = ITEMS.register("greenware_li",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_li.tooltip"));
    /** 陶豆生坯：高座浅盘，阴干入窑烧成陶豆。 */
    public static final RegistryObject<Item> GREENWARE_DOU = ITEMS.register("greenware_dou",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_dou.tooltip"));
    /** 陶盆生坯：宽沿平底盆，阴干入窑烧成陶盆。 */
    public static final RegistryObject<Item> GREENWARE_BASIN = ITEMS.register("greenware_basin",
        () -> new GreenwareItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.greenware_basin.tooltip"));
    // 第五类：燃料与气氛控制物（陶器系统）
    public static final RegistryObject<Item> FIREWOOD = tooltipItem("firewood", "item.forgeborneodyssey.firewood.tooltip");
    public static final RegistryObject<Item> STRAW_BALE = tooltipItem("straw_bale", "item.forgeborneodyssey.straw_bale.tooltip");
    /** 织草布：织机把草纤维一纬一纬织成的一匹布，草甲三件都从它裁。 */
    public static final RegistryObject<Item> STRAW_CLOTH = tooltipItem("straw_cloth", "item.forgeborneodyssey.straw_cloth.tooltip");
    /** 草席：三匹布两条绳手缝成一领席，铺在地上能躺下过夜。 */
    public static final RegistryObject<Item> STRAW_MAT_ITEM = ITEMS.register("straw_mat",
        () -> new TooltipBlockItem(ModBlocks.STRAW_MAT.get(), new Item.Properties(),
            "item.forgeborneodyssey.straw_mat.tooltip"));
    public static final RegistryObject<Item> RICE_HUSK_CHAR = tooltipItem("rice_husk_char", "item.forgeborneodyssey.rice_husk_char.tooltip");

    // 第六类：最终成品（陶器系统）
    public static final RegistryObject<Item> GRAY_CRUCIBLE = ITEMS.register("gray_crucible", GrayCrucibleItem::new);
    /** 陶芯：撑出器物的内腔（銎），两片范合好后插进去才能浇出中空的器。 */
    public static final RegistryObject<Item> MOLD_CORE = ITEMS.register("mold_core",
            () -> new MoldCoreItem(new Item.Properties().stacksTo(16), "item.forgeborneodyssey.mold_core.tooltip"));
    public static final RegistryObject<Item> FIRED_BRICK = tooltipItem("fired_brick", "item.forgeborneodyssey.fired_brick.tooltip");
    /** 营造图：右键打开多方块结构面板，选点建起整座建筑。 */
    public static final RegistryObject<Item> BUILDING_PLAN = ITEMS.register("building_plan",
            com.lwx.forgeborneodyssey.items.BuildingPlanItem::new);
    /** 铸铜谱：右手翻开，几炉配比与浇出来的器一眼对照。 */
    public static final RegistryObject<Item> BRONZE_MANUAL = ITEMS.register("bronze_manual",
            com.lwx.forgeborneodyssey.items.BronzeManualItem::new);
    public static final RegistryObject<Item> CERAMIC_BLOWPIPE = ITEMS.register("ceramic_blowpipe",
        CeramicBlowpipeItem::new);
    public static final RegistryObject<Item> CERAMIC_WATER_JUG = ITEMS.register("ceramic_water_jug",
        CeramicWaterJugItem::new);
    public static final RegistryObject<Item> SILT_FINES = tooltipItem("silt_fines", "item.forgeborneodyssey.silt_fines.tooltip");
    public static final RegistryObject<Item> FINE_SAND = tooltipItem("fine_sand", "item.forgeborneodyssey.fine_sand.tooltip");
    public static final RegistryObject<Item> WET_MUD_SHEET = ITEMS.register("wet_mud_sheet",
            () -> new WetMudSheetItem(new Item.Properties().stacksTo(16),
                    "item.forgeborneodyssey.wet_mud_sheet.tooltip"));
    public static final RegistryObject<Item> MOLD_BLANK = ITEMS.register("mold_blank",
            () -> new MoldBlankItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> WRAPPED_MOLD = ITEMS.register("wrapped_mold",
            () -> new com.lwx.forgeborneodyssey.items.WrappedMoldItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> FIRED_MOLD = ITEMS.register("fired_mold",
            () -> new com.lwx.forgeborneodyssey.items.FiredMoldItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> JOINED_MOLD = ITEMS.register("joined_mold",
            () -> new com.lwx.forgeborneodyssey.items.JoinedMoldItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CERAMIC_SPINNING_WHORL = ITEMS.register("ceramic_spinning_whorl",
        () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CERAMIC_SLING_BULLET = ITEMS.register("ceramic_sling_bullet",
        () -> new Item(new Item.Properties().stacksTo(64)));
    /** 陶制浇勺：舀铜水用的勺，浇注那一段还得重做，眼下先当一件能拿在手上的陶器。 */
    public static final RegistryObject<Item> CERAMIC_LADLE = tooltipItem("ceramic_ladle", "item.forgeborneodyssey.ceramic_ladle.tooltip", 1);
    /** 陶制锭模：一穴一锭，浇满凉透后脱模。 */
    public static final RegistryObject<Item> CERAMIC_INGOT_MOLD = createBlockItem("ceramic_ingot_mold", ModBlocks.INGOT_MOLD);
    /** 躺在地上的合范：浇注时用的那一步。 */
    public static final RegistryObject<Item> CAST_MOLD = createBlockItem("cast_mold", ModBlocks.CAST_MOLD);
    public static final RegistryObject<Item> STORAGE_POT = ITEMS.register("storage_pot",
        () -> new StoragePotBlockItem(ModBlocks.STORAGE_POT_BLOCK.get(), new Item.Properties().stacksTo(1)));
    /** 陶鬲：夏代三袋足灰陶炊器，架在点着的火塘正上方投生食煮熟。 */
    // 陶鬲只能对着火塘右键架进去，不允许当普通方块摆在地上（见 PotteryLiBlockItem）
    public static final RegistryObject<Item> POTTERY_LI = ITEMS.register("pottery_li", () -> new PotteryLiBlockItem(ModBlocks.POTTERY_LI.get(), new Item.Properties()));
    /** 陶豆：高座浅盘，盛熟食瓜果。 */
    public static final RegistryObject<Item> POTTERY_DOU = createBlockItem("pottery_dou", ModBlocks.POTTERY_DOU);
    /** 陶盆：宽沿平底盆，放粮放物。 */
    public static final RegistryObject<Item> POTTERY_BASIN = createBlockItem("pottery_basin", ModBlocks.POTTERY_BASIN);
    /** 窖穴口：地下粮窖露出地面的夯土口沿加木盖。 */
    public static final RegistryObject<Item> STORAGE_PIT_MOUTH = createBlockItem("storage_pit_mouth", ModBlocks.STORAGE_PIT_MOUTH);

    // ===== B期（B1）：畜圈 / 田地 / 道路三组生产面方块的物品 =====
    /** 木栅栏：竖木桩 + 横臂，围畜圈。 */
    public static final RegistryObject<Item> WOODEN_FENCE = createBlockItem("wooden_fence", ModBlocks.WOODEN_FENCE);
    /** 栏门：圈栏线上的木栅门。 */
    public static final RegistryObject<Item> PEN_GATE = createBlockItem("pen_gate", ModBlocks.PEN_GATE);
    /** 木槽：给牲口放草料谷料的长木槽。 */
    public static final RegistryObject<Item> WOOD_TROUGH = createBlockItem("wood_trough", ModBlocks.WOOD_TROUGH);
    /** 田垄：种谷的土垄。 */
    public static final RegistryObject<Item> FIELD_RIDGE = createBlockItem("field_ridge", ModBlocks.FIELD_RIDGE);
    /** 路土：踩实的土路面。 */
    public static final RegistryObject<Item> ROAD_SOIL = createBlockItem("road_soil", ModBlocks.ROAD_SOIL);
    /** 车辙路土：带两道车辙印的土路面。 */
    public static final RegistryObject<Item> RUTTED_ROAD_SOIL = createBlockItem("rutted_road_soil", ModBlocks.RUTTED_ROAD_SOIL);

    // ===== C 期（C1）：都邑构件与建筑件的物品 =====
    /** 柱础：整格高石础墩，顶面立细木柱。 */
    public static final RegistryObject<Item> POST_BASE = createBlockItem("post_base", ModBlocks.POST_BASE);
    /** 版筑夯土墙：带木模板夹痕与夯层的墙块。 */
    public static final RegistryObject<Item> FORMWORK_EARTH_WALL = createBlockItem("formwork_earth_wall", ModBlocks.FORMWORK_EARTH_WALL);
    /** 陶排水管：右击换直管 / 弯头 / 三通。 */
    public static final RegistryObject<Item> POTTERY_DRAIN_PIPE = createBlockItem("pottery_drain_pipe", ModBlocks.POTTERY_DRAIN_PIPE);
    /** 板门：两格高的双扇板门。 */
    public static final RegistryObject<Item> XIA_GATE = ITEMS.register("xia_gate", () -> new com.lwx.forgeborneodyssey.blocks.XiaGateItem(0));
    public static final RegistryObject<Item> XIA_HOUSE_GATE = ITEMS.register("xia_house_gate", () -> new com.lwx.forgeborneodyssey.blocks.XiaGateItem(3));
    public static final RegistryObject<Item> XIA_STORE_GATE = ITEMS.register("xia_store_gate", () -> new com.lwx.forgeborneodyssey.blocks.XiaGateItem(6));
    public static final RegistryObject<Item> WOODEN_DOUBLE_DOOR = createBlockItem("wooden_double_door", ModBlocks.WOODEN_DOUBLE_DOOR);
    /** 茅草檐口：屋檐边垂下的草穗。 */
    public static final RegistryObject<Item> THATCH_EAVE = createBlockItem("thatch_eave", ModBlocks.THATCH_EAVE);

    // ===== D 期（夏/二里头都邑）：宫殿与高等级建筑构件物品 =====
    /** 深色粗木梁：八像素见方承重梁，竖放立柱、横放成梁。 */
    public static final RegistryObject<Item> DARK_TIMBER_BEAM_ITEM = createBlockItem("dark_timber_beam", ModBlocks.DARK_TIMBER_BEAM);
    /** 茅草正脊：屋脊压顶的捆扎茅草帽。 */
    public static final RegistryObject<Item> THATCH_RIDGE_CAP_ITEM = createBlockItem("thatch_ridge_cap", ModBlocks.THATCH_RIDGE_CAP);
    /** 茅草垂脊：屋面转角的斜向草脊帽。 */
    public static final RegistryObject<Item> THATCH_HIP_CAP_ITEM = createBlockItem("thatch_hip_cap", ModBlocks.THATCH_HIP_CAP);
    /** 直棂木格栅：竖条直棂木窗/屏。 */
    public static final RegistryObject<Item> TIMBER_LATTICE_ITEM = createBlockItem("timber_lattice", ModBlocks.TIMBER_LATTICE);
    /** 白灰泥墙：浅暖灰白抹面墙。 */
    public static final RegistryObject<Item> PALE_DAUB_WALL_ITEM = createBlockItem("pale_daub_wall", ModBlocks.PALE_DAUB_WALL);
    public static final RegistryObject<Item> STRAW_CURTAIN_ITEM = ITEMS.register("straw_curtain", () -> new BlockItem(ModBlocks.STRAW_CURTAIN.get(), new Item.Properties()));
    public static final RegistryObject<Item> STRAW_DOOR_ITEM = ITEMS.register("straw_door", () -> new BlockItem(ModBlocks.STRAW_DOOR.get(), new Item.Properties()));

    // 第七类：副产物与失败品（陶器系统）
    public static final RegistryObject<Item> KILN_WASTE_SHARD = tooltipItem("kiln_waste_shard", "item.forgeborneodyssey.kiln_waste_shard.tooltip");
    // 草木灰本身已是烧尽之物，fireResistant 让掉落物实体免疫火焰与岩浆，不会被火再烧掉
    public static final RegistryObject<Item> PLANT_ASH = ITEMS.register("plant_ash",
            () -> new TooltipItem(new Item.Properties().stacksTo(64).fireResistant(),
                    "item.forgeborneodyssey.plant_ash.tooltip"));
    public static final RegistryObject<Item> CHARCOAL_CLUMP = tooltipItem("charcoal_clump", "item.forgeborneodyssey.charcoal_clump.tooltip");

    // 第八类：石灰烧制产物
    public static final RegistryObject<Item> QUICKLIME = ITEMS.register("quicklime",
        () -> new QuicklimeItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.quicklime.tooltip"));
    public static final RegistryObject<Item> SLAKED_LIME = ITEMS.register("slaked_lime",
        () -> new PlasterItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.slaked_lime.tooltip"));
    public static final RegistryObject<Item> LIME_MORTAR = tooltipItem("lime_mortar", "item.forgeborneodyssey.lime_mortar.tooltip", 16);

    // 第九类：赭石颜料
    public static final RegistryObject<Item> YELLOW_OCHRE = tooltipItem("yellow_ochre", "item.forgeborneodyssey.yellow_ochre.tooltip");
    public static final RegistryObject<Item> RED_OCHRE = tooltipItem("red_ochre", "item.forgeborneodyssey.red_ochre.tooltip");
    public static final RegistryObject<Item> BLACK_OCHRE = tooltipItem("black_ochre", "item.forgeborneodyssey.black_ochre.tooltip");
    public static final RegistryObject<Item> DARK_RED_OCHRE = tooltipItem("dark_red_ochre", "item.forgeborneodyssey.dark_red_ochre.tooltip");

    // 彩色灰泥
    public static final RegistryObject<Item> RED_PLASTER = ITEMS.register("red_plaster",
        () -> new PlasterItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.red_plaster.tooltip", 0xFFBC4A3C));
    public static final RegistryObject<Item> YELLOW_PLASTER = ITEMS.register("yellow_plaster",
        () -> new PlasterItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.yellow_plaster.tooltip", 0xFFD4A043));
    public static final RegistryObject<Item> BLACK_PLASTER = ITEMS.register("black_plaster",
        () -> new PlasterItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.black_plaster.tooltip", 0xFF3D3636));
    public static final RegistryObject<Item> DARK_RED_PLASTER = ITEMS.register("dark_red_plaster",
        () -> new PlasterItem(new Item.Properties().stacksTo(64), "item.forgeborneodyssey.dark_red_plaster.tooltip", 0xFF8B2A1F));

    // 赭石结核方块物品
    public static final RegistryObject<Item> OCHRE_DEPOSIT_ITEM = createBlockItem("ochre_deposit", ModBlocks.OCHRE_DEPOSIT);

    // 石灰建筑方块对应的物品
    public static final RegistryObject<Item> LIME_MORTAR_COBBLESTONE_ITEM = createBlockItem("lime_mortar_cobblestone", ModBlocks.LIME_MORTAR_COBBLESTONE);
    public static final RegistryObject<Item> LIME_CONCRETE_ITEM = createBlockItem("lime_concrete", ModBlocks.LIME_CONCRETE);
    public static final RegistryObject<Item> LIME_MORTAR_STONE_BRICKS_ITEM = createBlockItem("lime_mortar_stone_bricks", ModBlocks.LIME_MORTAR_STONE_BRICKS);

    // 石灰砂浆砌筑碎石 - 楼梯/半砖/墙
    public static final RegistryObject<Item> LIME_MORTAR_COBBLESTONE_STAIRS_ITEM = createBlockItem("lime_mortar_cobblestone_stairs", ModBlocks.LIME_MORTAR_COBBLESTONE_STAIRS);
    public static final RegistryObject<Item> LIME_MORTAR_COBBLESTONE_SLAB_ITEM = createBlockItem("lime_mortar_cobblestone_slab", ModBlocks.LIME_MORTAR_COBBLESTONE_SLAB);
    public static final RegistryObject<Item> LIME_MORTAR_COBBLESTONE_WALL_ITEM = createBlockItem("lime_mortar_cobblestone_wall", ModBlocks.LIME_MORTAR_COBBLESTONE_WALL);

    // 石灰混凝土 - 楼梯/半砖/墙
    public static final RegistryObject<Item> LIME_CONCRETE_STAIRS_ITEM = createBlockItem("lime_concrete_stairs", ModBlocks.LIME_CONCRETE_STAIRS);
    public static final RegistryObject<Item> LIME_CONCRETE_SLAB_ITEM = createBlockItem("lime_concrete_slab", ModBlocks.LIME_CONCRETE_SLAB);
    public static final RegistryObject<Item> LIME_CONCRETE_WALL_ITEM = createBlockItem("lime_concrete_wall", ModBlocks.LIME_CONCRETE_WALL);

    // 石灰砂浆砌筑石砖 - 楼梯/半砖/墙
    public static final RegistryObject<Item> LIME_MORTAR_STONE_BRICKS_STAIRS_ITEM = createBlockItem("lime_mortar_stone_bricks_stairs", ModBlocks.LIME_MORTAR_STONE_BRICKS_STAIRS);
    public static final RegistryObject<Item> LIME_MORTAR_STONE_BRICKS_SLAB_ITEM = createBlockItem("lime_mortar_stone_bricks_slab", ModBlocks.LIME_MORTAR_STONE_BRICKS_SLAB);
    public static final RegistryObject<Item> LIME_MORTAR_STONE_BRICKS_WALL_ITEM = createBlockItem("lime_mortar_stone_bricks_wall", ModBlocks.LIME_MORTAR_STONE_BRICKS_WALL);

    /**
     * 初始化金属物品容器（在所有物品注册完成后调用）
     */
    public static void initMetalContainers() {
        COPPER_ITEMS = new MetalItems(
                MetalType.COPPER,
                COPPER_BILLET,
                SOFT_COPPER_BILLET,
                SOFT_COPPER_STRIP,
                COPPER_BEAD,
                null,  // 无铜小牌
                COPPER_PIN_CHESTPLATE,
                COPPER_KNIFE
        );

        SILVER_ITEMS = new MetalItems(
                MetalType.SILVER,
                SILVER_BILLET,
                null,  // 无软化银坯料
                null,  // 无软化银条
                SILVER_BEAD,
                null,  // 无银小牌
                SILVER_PIN_CHESTPLATE,
                SILVER_KNIFE
        );

        GOLD_ITEMS = new MetalItems(
                MetalType.GOLD,
                GOLD_BILLET,
                null,  // 无软化金坯料
                null,  // 无软化金条
                GOLD_BEAD,
                null,  // 无金小牌
                GOLD_PIN_CHESTPLATE,
                GOLD_KNIFE
        );
    }

    // 刷怪蛋
    public static final RegistryObject<Item> BISON_SPAWN_EGG = ITEMS.register("bison_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.BISON, 0x5C3A1E, 0x2A1A0E, new Item.Properties().stacksTo(64)));

    // 夏朝村民刷怪蛋：生成时按权重抽一个成年变体
    public static final RegistryObject<Item> XIA_VILLAGER_SPAWN_EGG = ITEMS.register("xia_villager_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.XIA_VILLAGER, 0xB98A5F, 0x3C2E22, new Item.Properties().stacksTo(64)));

    // 夏朝儿童刷怪蛋
    public static final RegistryObject<Item> XIA_VILLAGER_CHILD_SPAWN_EGG = ITEMS.register("xia_villager_child_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.XIA_VILLAGER_CHILD, 0xC79C72, 0x3C2E22, new Item.Properties().stacksTo(64)));

    private static RegistryObject<Item> simpleItem(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(64)));
    }

    // ===== D5 夏都复原：新增礼器与作坊/墓葬装饰方块物品 =====
    public static final RegistryObject<Item> BRONZE_JUE_ITEM = createBlockItem("bronze_jue", ModBlocks.BRONZE_JUE);
    public static final RegistryObject<Item> BRONZE_DING_ITEM = createBlockItem("bronze_ding", ModBlocks.BRONZE_DING);
    public static final RegistryObject<Item> WHITE_POTTERY_DOU_ITEM = createBlockItem("white_pottery_dou", ModBlocks.WHITE_POTTERY_DOU);
    public static final RegistryObject<Item> CRUCIBLE_ITEM = createBlockItem("crucible", ModBlocks.CRUCIBLE);
    public static final RegistryObject<Item> POTTERY_MOLD_ITEM = createBlockItem("pottery_mold", ModBlocks.POTTERY_MOLD);
    public static final RegistryObject<Item> BRONZE_SLAG_PILE_ITEM = createBlockItem("bronze_slag_pile", ModBlocks.BRONZE_SLAG_PILE);
    public static final RegistryObject<Item> TURQUOISE_RAW_PILE_ITEM = createBlockItem("turquoise_raw_pile", ModBlocks.TURQUOISE_RAW_PILE);
    public static final RegistryObject<Item> TURQUOISE_BLANK_PILE_ITEM = createBlockItem("turquoise_blank_pile", ModBlocks.TURQUOISE_BLANK_PILE);
    public static final RegistryObject<Item> JADE_CONG_ITEM = createBlockItem("jade_cong", ModBlocks.JADE_CONG);
    public static final RegistryObject<Item> LACQUER_TRAY_ITEM = createBlockItem("lacquer_tray", ModBlocks.LACQUER_TRAY);
    public static final RegistryObject<Item> CINNABAR_LAYER_ITEM = createBlockItem("cinnabar_layer", ModBlocks.CINNABAR_LAYER);

    public static final RegistryObject<Item> HALL_FOOT_ITEM = createBlockItem("hall_foot", ModBlocks.HALL_FOOT);
    public static final RegistryObject<Item> HALL_POST_ITEM = createBlockItem("hall_post", ModBlocks.HALL_POST);
    public static final RegistryObject<Item> HALL_CAPITAL_ITEM = createBlockItem("hall_capital", ModBlocks.HALL_CAPITAL);
    public static final RegistryObject<Item> HALL_BEAM_ITEM = createBlockItem("hall_beam", ModBlocks.HALL_BEAM);
    public static final RegistryObject<Item> HALL_LINTEL_ITEM = createBlockItem("hall_lintel", ModBlocks.HALL_LINTEL);
    public static final RegistryObject<Item> HALL_PANEL_ITEM = createBlockItem("hall_panel", ModBlocks.HALL_PANEL);
    public static final RegistryObject<Item> HALL_WINGS_ITEM = createBlockItem("hall_wings", ModBlocks.HALL_WINGS);
    public static final RegistryObject<Item> HALL_BORDER_ITEM = createBlockItem("hall_border", ModBlocks.HALL_BORDER);
    public static final RegistryObject<Item> HALL_PLINTH_ITEM = createBlockItem("hall_plinth", ModBlocks.HALL_PLINTH);
    public static final RegistryObject<Item> HALL_COPING_ITEM = createBlockItem("hall_coping", ModBlocks.HALL_COPING);
    public static final RegistryObject<Item> HALL_SEAT_ITEM = createBlockItem("hall_seat", ModBlocks.HALL_SEAT);
    public static final RegistryObject<Item> HALL_ROYAL_MAT_ITEM = createBlockItem("hall_royal_mat", ModBlocks.HALL_ROYAL_MAT);
    public static final RegistryObject<Item> HALL_TABLE_ITEM = createBlockItem("hall_table", ModBlocks.HALL_TABLE);
    public static final RegistryObject<Item> HALL_THATCH_ITEM = createBlockItem("hall_thatch", ModBlocks.HALL_THATCH);
    public static final RegistryObject<Item> HALL_EAVE_ITEM = createBlockItem("hall_eave", ModBlocks.HALL_EAVE);
    public static final RegistryObject<Item> HALL_LIGHT_ITEM = createBlockItem("hall_light", ModBlocks.HALL_LIGHT);
    public static final RegistryObject<Item> HALL_SEAL_ITEM = createBlockItem("hall_seal", ModBlocks.HALL_SEAL);
    public static final RegistryObject<Item> HALL_DOOR_LEAF_ITEM = createBlockItem("hall_door_leaf", ModBlocks.HALL_DOOR_LEAF);
    public static final RegistryObject<Item> COURT_WELL_AXLE_ITEM = createBlockItem("court_well_axle", ModBlocks.COURT_WELL_AXLE);
    public static final RegistryObject<Item> FOUNDRY_HIDE_BELLOWS_ITEM = createBlockItem("foundry_hide_bellows", ModBlocks.FOUNDRY_HIDE_BELLOWS);
    public static final RegistryObject<Item> BONE_BLANK_TRAY_ITEM = createBlockItem("bone_blank_tray", ModBlocks.BONE_BLANK_TRAY);
    public static final RegistryObject<Item> RAMIE_REEL_ITEM = createBlockItem("ramie_reel", ModBlocks.RAMIE_REEL);
    public static final RegistryObject<Item> REED_SHUTTER_ITEM = createBlockItem("reed_shutter", ModBlocks.REED_SHUTTER);
    public static final RegistryObject<Item> PALACE_COFFER_ITEM = createBlockItem("palace_coffer", ModBlocks.PALACE_COFFER);
    public static final RegistryObject<Item> PALACE_HEADREST_ITEM = createBlockItem("palace_headrest", ModBlocks.PALACE_HEADREST);

    public static final RegistryObject<Item> THATCH_HIP_CAP_UPPER_ITEM = createBlockItem("thatch_hip_cap_upper", ModBlocks.THATCH_HIP_CAP_UPPER);
    public static final RegistryObject<Item> THATCH_EAVE_CORNER_ITEM = createBlockItem("thatch_eave_corner", ModBlocks.THATCH_EAVE_CORNER);
    public static final RegistryObject<Item> BRIDGE_POST_CAP_ITEM = createBlockItem("bridge_post_cap", ModBlocks.BRIDGE_POST_CAP);
    public static final RegistryObject<Item> HANGING_OIL_LAMP_ITEM = createBlockItem("hanging_oil_lamp", ModBlocks.HANGING_OIL_LAMP);
    private static RegistryObject<Item> createBlockItem(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static RegistryObject<Item> tooltipItem(String name, String tooltipKey) {
        return ITEMS.register(name, () -> new TooltipItem(new Item.Properties().stacksTo(64), tooltipKey));
    }

    private static RegistryObject<Item> tooltipItem(String name, String tooltipKey, int maxStack) {
        return ITEMS.register(name, () -> new TooltipItem(new Item.Properties().stacksTo(maxStack), tooltipKey));

    }
}
