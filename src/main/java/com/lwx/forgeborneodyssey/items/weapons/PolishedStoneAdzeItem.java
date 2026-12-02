package com.lwx.forgeborneodyssey.items.weapons;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 磨制石锛：刃横着卡在柄上，跟斧正好相反。
 *
 * <p>斧顺纹劈、锛横着削——木工墩上原木要剖成板，锛比斧少一下；
 * 但整根裂成柴的活它干不了，那是斧的活（见 {@code CarpentryStumpBlock#use}）。
 *
 * <p>数值上跟磨制石斧同一档耐久，攻击加成压低：锛是工具，不是兵器。
 */
public class PolishedStoneAdzeItem extends AxeItem {

    public static final Tier POLISHED_STONE_ADZE_TIER = new Tier() {
        @Override
        public int getUses() {
            return 251;
        }

        @Override
        public float getSpeed() {
            return 2.0F;
        }

        @Override
        public float getAttackDamageBonus() {
            return 2.0F;
        }

        @Override
        public int getLevel() {
            return 0;
        }

        @Override
        public int getEnchantmentValue() {
            return 5;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(ModItems.POLISHED_ADZE_HEAD.get());
        }
    };

    public PolishedStoneAdzeItem() {
        super(POLISHED_STONE_ADZE_TIER, 4.0F, -3.2F, new Item.Properties()
                .stacksTo(1)
                .durability(251));
    }
}
