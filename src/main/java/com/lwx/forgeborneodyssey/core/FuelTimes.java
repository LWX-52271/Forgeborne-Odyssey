package com.lwx.forgeborneodyssey.core;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 全模组唯一的燃料账本。
 *
 * <p>以前每口炉子自己记一套：同一块木炭在原版熔炉里烧 1600 刻，在熔炼炉与地炉里只烧 800，
 * 在夏炉里 900；同一捆木柴在地炉里 500、在竖穴窑里折四个单元（7200）、在焙烧堆里当半炉。
 * 玩家问"能不能统一一下"，于是把秒数收到这一张表里：一块木炭 80 秒，一捆木柴与它同热，
 * 别处只许读这里，不许再各写一个数。
 *
 * <p>表以木炭为准（原版 1600 刻 = 80 秒）。一批木柴/枝条按"同样烧多久"排下来，
 * 脂与油按含热量给，纤维类只够引火。
 */
public final class FuelTimes {

    private FuelTimes() {
    }

    // ---------------------------------------------------------------- 基础量

    /** 一块木炭：全模组的基准，80 秒。 */
    public static final int CHARCOAL = 1600;
    /** 一块煤：与木炭同热。 */
    public static final int COAL = 1600;
    /** 一捆木柴：劈柴烧起来比炭快，但一捆顶一块炭。 */
    public static final int FIREWOOD = 1600;
    /** 一块煤层：整块煤。 */
    public static final int COAL_SEAM = 8000;

    // ---------------------------------------------------------------- 炭与渣

    /** 稻壳炭：压得松，比木炭轻，60 秒。 */
    public static final int RICE_HUSK_CHAR = 1200;
    /** 一坨泥炭炭块：50 秒。 */
    public static final int CHARCOAL_CLUMP = 600;
    /** 一把稻壳：只够引火，20 秒。 */
    public static final int RICE_HUSK = 400;
    /** 一捆稻草：40 秒。 */
    public static final int STRAW_BALE = 800;

    // ---------------------------------------------------------------- 引火物

    /** 一把草茎：5 秒。 */
    public static final int GRASS_FIBER = 100;
    /** 一根树枝：10 秒。 */
    public static final int FLEXIBLE_BRANCH = 200;
    /** 一段纤维绳：12 秒。 */
    public static final int FIBER_ROPE = 240;
    /** 一个草编篮：15 秒。 */
    public static final int GRASS_BASKET = 300;
    /** 一把树叶：3 秒，噼啪一下就没了。 */
    public static final int LEAVES = 60;
    /** 一根木棍：5 秒。 */
    public static final int STICK = 100;
    /** 一捆干草：20 秒。 */
    public static final int HAY_BLOCK = 400;

    // ---------------------------------------------------------------- 木器

    /** 一张简弓：20 秒。 */
    public static final int SIMPLE_BOW = 400;
    /** 简易鱼竿 / 铜鱼竿：15 秒。 */
    public static final int FISHING_ROD = 300;
    /** 一根木夹钳：15 秒。 */
    public static final int WOODEN_CLAMP = 300;

    // ---------------------------------------------------------------- 脂与油

    /** 一块生脂：20 秒，油烟大。 */
    public static final int ANIMAL_FAT = 400;
    /** 一块炼好的脂：60 秒，几乎纯油。 */
    public static final int RENDERED_FAT = 1200;
    /** 一罐页岩油：120 秒。 */
    public static final int SHALE_OIL = 2400;
    /** 一根烈焰棒：120 秒。 */
    public static final int BLAZE_ROD = 2400;

    // ---------------------------------------------------------------- 窑的一份

    /**
     * 竖穴窑"一份燃料"的刻度：一块木炭。
     * 窑里的柴草按 {@link #kilnUnits(ItemStack)} 折成这么一份一份地烧。
     */
    public static final int KILN_UNIT = CHARCOAL;

    /**
     * 焙烧堆一次能压几捆柴。堆子要烧透得 6000 刻，一捆 1600，四捆刚好够一炉；
     * 以前卡死两捆，照统一后的账只能烧 3200 刻，永远烧不透。
     */
    public static final int ROAST_PILE_FIREWOOD = 4;

    /**
     * 这东西烧多久（tick）。不认得就返回 0，由调用方决定要不要再问原版。
     */
    public static int of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(Items.CHARCOAL)) return CHARCOAL;
        if (stack.is(Items.COAL)) return COAL;
        if (stack.is(Items.BLAZE_ROD)) return BLAZE_ROD;
        if (stack.is(Items.STICK)) return STICK;

        if (stack.is(ModItems.FIREWOOD.get())) return FIREWOOD;
        if (stack.is(ModItems.STRAW_BALE.get())) return STRAW_BALE;
        if (stack.is(ModItems.RICE_HUSK_CHAR.get())) return RICE_HUSK_CHAR;
        if (stack.is(ModItems.CHARCOAL_CLUMP.get())) return CHARCOAL_CLUMP;
        if (stack.is(ModItems.RICE_HUSK.get())) return RICE_HUSK;
        if (stack.is(ModItems.GRASS_FIBER.get())) return GRASS_FIBER;
        if (stack.is(ModItems.FLEXIBLE_BRANCH.get())) return FLEXIBLE_BRANCH;
        if (stack.is(ModItems.FIBER_ROPE.get())) return FIBER_ROPE;
        if (stack.is(ModItems.GRASS_BASKET.get())) return GRASS_BASKET;
        if (stack.is(ModItems.SIMPLE_BOW.get())) return SIMPLE_BOW;
        if (stack.is(ModItems.SIMPLE_FISHING_ROD.get())) return FISHING_ROD;
        if (stack.is(ModItems.COPPER_FISHING_ROD.get())) return FISHING_ROD;
        if (stack.is(ModItems.WOODEN_CLAMP.get())) return WOODEN_CLAMP;
        if (stack.is(ModItems.ANIMAL_FAT.get())) return ANIMAL_FAT;
        if (stack.is(ModItems.RENDERED_FAT.get())) return RENDERED_FAT;
        if (stack.is(ModItems.SHALE_OIL.get())) return SHALE_OIL;
        if (stack.is(ModItems.COAL_SEAM_ITEM.get())) return COAL_SEAM;
        if (stack.is(ItemTags.LEAVES)) return LEAVES;
        return 0;
    }

    /**
     * 竖穴窑的火口收不收这一件、收几份（一份 = {@link #KILN_UNIT} 刻）。
     * 只收能塞进窑膛的柴草木器，煤与油不收——窑是闷烧，不是炉膛。
     */
    public static int kilnUnits(ItemStack stack) {
        int ticks = kilnTicksOf(stack);
        if (ticks <= 0) return 0;
        return Math.max(1, Math.round(ticks / (float) KILN_UNIT));
    }

    /** 竖穴窑认的燃料能烧多久；不认返回 0。 */
    private static int kilnTicksOf(ItemStack stack) {
        if (stack.is(ModItems.FIREWOOD.get())) return FIREWOOD;
        if (stack.is(ModItems.STRAW_BALE.get())) return STRAW_BALE;
        if (stack.is(ModItems.RICE_HUSK_CHAR.get())) return RICE_HUSK_CHAR;
        if (stack.is(ModItems.CHARCOAL_CLUMP.get())) return CHARCOAL_CLUMP;
        if (stack.is(ModItems.RICE_HUSK.get())) return RICE_HUSK;
        if (stack.is(ModItems.GRASS_FIBER.get())) return GRASS_FIBER;
        if (stack.is(ModItems.FIBER_ROPE.get())) return FIBER_ROPE;
        if (stack.is(ModItems.GRASS_BASKET.get())) return GRASS_BASKET;
        if (stack.is(ModItems.WOODEN_CLAMP.get())) return WOODEN_CLAMP;
        if (stack.is(ModItems.SIMPLE_BOW.get())) return SIMPLE_BOW;
        if (stack.is(ModItems.SIMPLE_FISHING_ROD.get())) return FISHING_ROD;
        if (stack.is(ModItems.COPPER_FISHING_ROD.get())) return FISHING_ROD;
        return 0;
    }
}
