package com.lwx.forgeborneodyssey.loot;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.advancements.critereon.EnchantmentPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 土与沙不再掉方块，改掉散料（泥土块 / 沙堆 / 红沙堆）。
 *
 * <p>之前用 GlobalLootModifier 做，判方块靠 LootContext 里的 BLOCK_STATE，
 * 实测在某些挖掘路径上取不到，于是干脆直接改写原版方块表：把 main 池换掉，
 * 精准采集仍然还方块，普通挖掘给散料。表被改写时打一行日志，方便对着日志确认。</p>
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LootTableInjector {

    /** 一张表对应的一组替换：原方块、常见散料、小块、大块。 */
    private record Replacement(Block block, Item chunk, Item small, Item large) {
    }

    private static final Map<String, Replacement> TARGETS = new HashMap<>();

    private static boolean built;

    /** 第一次用到时才填表：物品是延迟注册的，静态初始化里取会取早。 */
    private static void buildTargets() {
        if (built) {
            return;
        }
        built = true;
        // 土类
        add(Blocks.DIRT, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.GRASS_BLOCK, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.COARSE_DIRT, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.ROOTED_DIRT, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.PODZOL, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.MYCELIUM, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        add(Blocks.MUD, ModItems.DIRT_CHUNK.get(), ModItems.DIRT_CHUNK_SMALL.get(), ModItems.DIRT_CHUNK_LARGE.get());
        // 沙类
        add(Blocks.SAND, ModItems.SAND_CHUNK.get(), ModItems.SAND_CHUNK_SMALL.get(), ModItems.SAND_CHUNK_LARGE.get());
        add(Blocks.RED_SAND, ModItems.RED_SAND_CHUNK.get(), ModItems.RED_SAND_CHUNK_SMALL.get(),
                ModItems.RED_SAND_CHUNK_LARGE.get());
    }

    private LootTableInjector() {
    }

    private static void add(Block block, Item chunk, Item small, Item large) {
        TARGETS.put(block.getLootTable().toString(), new Replacement(block, chunk, small, large));
    }

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        buildTargets();
        Replacement replacement = TARGETS.get(event.getName().toString());
        if (replacement == null) {
            return;
        }

        LootTable table = event.getTable();

        // 原表只有一个 main 池（精准采集与普通挖掘在里面分两支），整池换掉才不会双掉
        table.removePool("main");

        LootItemCondition.Builder silkTouch = MatchTool.toolMatches(ItemPredicate.Builder.item()
                .hasEnchantment(new EnchantmentPredicate(Enchantments.SILK_TOUCH, MinMaxBounds.Ints.atLeast(1))));

        // 精准采集：还是给方块本身
        table.addPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(silkTouch)
                .add(LootItem.lootTableItem(replacement.block()))
                .build());

        // 普通挖掘：一个中块必给，另有几率多给一块小的或大的
        table.addPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(silkTouch.invert())
                .add(LootItem.lootTableItem(replacement.chunk()))
                .build());
        table.addPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(silkTouch.invert())
                .when(LootItemRandomChanceCondition.randomChance(0.5F))
                .add(LootItem.lootTableItem(replacement.small()))
                .build());
        table.addPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(silkTouch.invert())
                .when(LootItemRandomChanceCondition.randomChance(0.15F))
                .add(LootItem.lootTableItem(replacement.large()))
                .build());

        ForgeborneOdyssey.LOGGER.info("[散料] 已改写掉落表 {}：{} → 散料", event.getName(),
                replacement.block().getName().getString());
    }
}
