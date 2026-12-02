package com.lwx.forgeborneodyssey.loot;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 树叶掉「有韧性的树枝」。
 *
 * <p>只往原版树叶表里加一个独立池，原表一个字节都不动：柑橘树叶、樱花树叶、
 * 红树林树叶这些 1.20.1 新增的树叶表都会命中，靠表名后缀 {@code _leaves} 判定。</p>
 *
 * <p>不带精准采集/剪刀——拿剪刀修树叶只该掉树叶。
 * 爆炸炸掉的树叶不赔树枝（{@code survives_explosion}）。</p>
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LeafBranchLootInjector {

    /** 掉落概率：木棍现在只从树枝削出来，所以给得比原版木棍的 2% 大方得多（约每 7 块树叶一根）。 */
    private static final float CHANCE = 0.15F;

    private LeafBranchLootInjector() {
    }

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        if (!"minecraft".equals(name.getNamespace()) || !name.getPath().startsWith("blocks/")
                || !name.getPath().endsWith("_leaves")) {
            return;
        }

        event.getTable().addPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(LootItemRandomChanceCondition.randomChance(CHANCE))
                .when(MatchTool.toolMatches(ItemPredicate.Builder.item().of(Items.SHEARS)).invert())
                .when(ExplosionCondition.survivesExplosion())
                .add(LootItem.lootTableItem(ModItems.FLEXIBLE_BRANCH.get()))
                .build());

        ForgeborneOdyssey.LOGGER.debug("[树枝] 已给 {} 挂上树叶掉落池", name);
    }
}
