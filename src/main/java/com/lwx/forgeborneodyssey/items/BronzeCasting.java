package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;

/**
 * 范铸工艺：器型在范上就定死了，不在铸后。
 * <p>
 * 史实上夏商作坊的做法是——拿现成的骨器、石器当模子翻出泥范（以器翻范），范面刻出型腔，
 * 烧成红陶范；两片同型式的范合起来、中间插一支泥芯，铸件的外壁与内腔就都在范里了。
 * 铜水浇进去，器型是范给的，冷锻只做修整。
 * <p>
 * 型式记在 NBT 里，跟着物品走：绿陶范压型后带着它进窑，红陶范带着它上炉，毛坯带着它上砧。
 */
public final class BronzeCasting {

    /** 型式标签：母模、陶芯、青铜毛坯共用同一个键。 */
    public static final String TAG_FORM = "CastingForm";
    /** 母模在窑里烤过一遍的标记：湿泥模上炉口就炸，得先烧成陶模。 */
    public static final String TAG_FIRED = "MoldFired";
    /** M3.1 早期毛坯用的旧键，读档时兼容一下。 */
    private static final String TAG_FORM_LEGACY = "BlankForm";
    /** 块号：外范片沿中线切成两半，一半是第 1 块，另一半是第 2 块。 */
    public static final String TAG_PART = "MoldPart";
    /** 榫卯修过没有：半干时用凿子修边，两片才咬得住。 */
    public static final String TAG_FITTED = "MoldFitted";
    /** 合范里插没插芯：斧这类有銎器必须插，插完再挂炉口。 */
    public static final String TAG_CORE_SET = "CoreInMold";

    /** 范自身的温度，以及记温度时的时间戳——放进窑里或火塘上才变热，拿出来就开始凉。 */
    public static final String TAG_MOLD_HEAT = "MoldHeat";
    public static final String TAG_MOLD_HEAT_AT = "MoldHeatAt";

    /** 凉下来的速度：一秒 0.4 ℃。陶范是厚泥片，烤透了能续很久，从 400 降到 250 要六分多钟。 */
    public static final float MOLD_COOL_PER_TICK = 0.02F;

    public static final String FORM_CHISEL = "chisel";
    public static final String FORM_KNIFE = "knife";
    public static final String FORM_ARROWHEAD = "arrowhead";
    public static final String FORM_AWL = "awl";
    /** 斧：唯一的有銎器。头上一道銎口用来装柄，不装芯就浇不出来。 */
    public static final String FORM_AXE = "axe";

    private BronzeCasting() {
    }

    /** 手里这件东西能当哪一种样子；不能当样子就返回 null。 */
    public static String formOfPattern(ItemStack pattern) {
        if (pattern.isEmpty()) return null;
        if (pattern.is(ModItems.STONE_CHISEL.get())) return FORM_CHISEL;
        if (pattern.is(ModItems.FLINT_KNIFE.get()) || pattern.is(ModItems.CRUDE_FLINT_KNIFE.get())) {
            return FORM_KNIFE;
        }
        if (pattern.is(ModItems.FLINT_ARROWHEAD.get())) return FORM_ARROWHEAD;
        if (pattern.is(ModItems.BONE_NEEDLE.get())) return FORM_AWL;
        if (pattern.is(ModItems.WROUGHT_COPPER_AXE.get())) return FORM_AXE;
        return null;
    }

    /**
     * 这种器有没有内腔（銎）。
     * <p>
     * 凿、刀、镞、锥都是实心浇的，用不上芯；斧头要装木柄，头上必须留出銎口，
     * 那是芯占出来的——所以范里不装芯，浇出来就是一坨实心废件。
     */
    public static boolean needsCore(String form) {
        return FORM_AXE.equals(form);
    }


    /** 一副外范要几块：沿中线切，两半正好合起来。 */
    public static int piecesFor(String form) {
        return form == null ? 0 : 2;
    }

    /** 这块范片的块号（1 或 2）；没切过的整片返回 -1。 */
    public static int partOf(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains(TAG_PART)) return -1;
        return stack.getTag().getInt(TAG_PART);
    }

    public static void markPart(ItemStack stack, int part) {
        stack.getOrCreateTag().putInt(TAG_PART, part);
    }

    /** 榫卯修过没有。 */
    public static boolean isFitted(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_FITTED);
    }

    public static void markFitted(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(TAG_FITTED, true);
    }

    /** 合范里插好芯了没有。 */
    public static boolean isCoreSet(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_CORE_SET);
    }

    public static void markCoreSet(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(TAG_CORE_SET, true);
    }

    /** 给范记一个温度；时间戳一起记，读取时按过了多久自动凉。 */
    public static void setMoldHeat(ItemStack stack, float heat, long gameTime) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putFloat(TAG_MOLD_HEAT, heat);
        tag.putLong(TAG_MOLD_HEAT_AT, gameTime);
    }

    /** 现在这件范有多热；没烤过的算室温 20 ℃。 */
    public static float getMoldHeat(ItemStack stack, long gameTime) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_MOLD_HEAT)) return 20.0F;
        float heat = tag.getFloat(TAG_MOLD_HEAT);
        long at = tag.contains(TAG_MOLD_HEAT_AT) ? tag.getLong(TAG_MOLD_HEAT_AT) : gameTime;
        float cooled = heat - Math.max(0L, gameTime - at) * MOLD_COOL_PER_TICK;
        return Math.max(20.0F, cooled);
    }

    /** 雕一块母模要吃几份范料：器形越大越费料。 */
    public static int carveCost(String form) {
        if (form == null) return 0;
        return switch (form) {
            case FORM_ARROWHEAD -> 2;
            case FORM_AWL -> 3;
            case FORM_CHISEL -> 4;
            case FORM_KNIFE -> 5;
            case FORM_AXE -> 8;
            default -> 4;
        };
    }

    /** 这件东西上定的型式；没定过就是 null。 */
    public static String formOf(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return null;
        if (tag.contains(TAG_FORM)) {
            String form = tag.getString(TAG_FORM);
            return form.isEmpty() ? null : form;
        }
        if (tag.contains(TAG_FORM_LEGACY)) {
            String form = tag.getString(TAG_FORM_LEGACY);
            return form.isEmpty() ? null : form;
        }
        return null;
    }

    /** 在范上压出型腔，或者把型式随毛坯一起带走。 */
    public static void markForm(ItemStack stack, String form) {
        if (form == null || form.isEmpty()) return;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(TAG_FORM, form);
        tag.putInt("CustomModelData", modelVariant(form) + (isFired(stack) ? FIRED_MODEL_OFFSET : 0));
        tag.remove(TAG_FORM_LEGACY);
    }

    /** 烧过的母模换一套贴图：变体号往后错五位，互不撞。 */
    public static final int FIRED_MODEL_OFFSET = 5;

    public static boolean isFired(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_FIRED);
    }

    /** 出窑：打上烤过的标记，贴图与名字都跟着换。 */
    public static void markFired(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean(TAG_FIRED, true);
        String form = formOf(stack);
        if (form != null) {
            tag.putInt("CustomModelData", modelVariant(form) + FIRED_MODEL_OFFSET);
        }
    }

    /** 型式对应的贴图变体号（0 = 还没定型，用本来的模型）。 */
    public static int modelVariant(String form) {
        if (form == null) return 0;
        return switch (form) {
            case FORM_CHISEL -> 1;
            case FORM_KNIFE -> 2;
            case FORM_ARROWHEAD -> 3;
            case FORM_AWL -> 4;
            case FORM_AXE -> 5;
            default -> 0;
        };
    }

    /**
     * 名随型式走：带型腔的范叫「凿红陶范」，空范叫本名。
     * <p>
     * 一柜子长得一模一样的陶范，光靠说明栏那一行金字是分不出来的——名字得先说话。
     */
    @Nullable
    public static Component named(ItemStack stack, String nameKey) {
        String form = formOf(stack);
        if (form == null) return null;
        return Component.translatable(nameKey, Component.translatable(nameKey(form)));
    }

    /** 型式对应的成品。 */
    public static ItemStack productOf(String form) {
        if (form == null) return ItemStack.EMPTY;
        return switch (form) {
            case FORM_CHISEL -> new ItemStack(ModItems.BRONZE_CHISEL.get());
            case FORM_KNIFE -> new ItemStack(ModItems.BRONZE_KNIFE.get());
            case FORM_ARROWHEAD -> new ItemStack(ModItems.BRONZE_ARROWHEAD.get());
            case FORM_AWL -> new ItemStack(ModItems.BRONZE_AWL.get());
            case FORM_AXE -> new ItemStack(ModItems.BRONZE_AXE.get());
            default -> ItemStack.EMPTY;
        };
    }

    /** 型式的中文/英文名字（走 lang）。 */
    public static String nameKey(String form) {
        return "item.forgeborneodyssey.bronze_blank.form." + form;
    }

    // ---------------------------------------------------------------- 毛坯的温度

    /** 毛坯出范时的温度，以及记温度时的时间戳——刚敲出来的毛坯还烫着，得晾凉了才敢冷锻。 */
    public static final String TAG_BLANK_HEAT = "BlankHeat";
    public static final String TAG_BLANK_HEAT_AT = "BlankHeatAt";

    /** 毛坯比陶范凉得快些：一秒 5 ℃，从出范的 300 ℃ 到能上砧的 60 ℃ 约四十八秒。 */
    public static final float BLANK_COOL_PER_TICK = 0.25F;

    /** 铸一件器要用多少 mB 铜水：实心小件一锭，刀两锭，斧三锭。 */
    public static int volumeOf(String form) {
        if (form == null) return 0;
        return switch (form) {
            case FORM_ARROWHEAD -> 40;
            case FORM_AWL, FORM_CHISEL -> 80;
            case FORM_KNIFE -> 160;
            case FORM_AXE -> 240;
            default -> 80;
        };
    }

    /** 一件毛坯要在砧上敲几下才成形：器越大越费锤。 */
    public static int hitsFor(String form) {
        if (form == null) return 8;
        return switch (form) {
            case FORM_ARROWHEAD -> 5;
            case FORM_AWL -> 6;
            case FORM_CHISEL -> 7;
            case FORM_KNIFE -> 8;
            case FORM_AXE -> 10;
            default -> 8;
        };
    }

    /** 给毛坯记一个温度；时间戳一起记，读取时按过了多久自动凉。 */
    public static void setBlankHeat(ItemStack stack, float heat, long gameTime) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putFloat(TAG_BLANK_HEAT, heat);
        tag.putLong(TAG_BLANK_HEAT_AT, gameTime);
    }

    /** 现在这件毛坯有多热；没热过的算室温 20 ℃。 */
    public static float getBlankHeat(ItemStack stack, long gameTime) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_BLANK_HEAT)) return 20.0F;
        float heat = tag.getFloat(TAG_BLANK_HEAT);
        long at = tag.contains(TAG_BLANK_HEAT_AT) ? tag.getLong(TAG_BLANK_HEAT_AT) : gameTime;
        float cooled = heat - Math.max(0L, gameTime - at) * BLANK_COOL_PER_TICK;
        return Math.max(20.0F, cooled);
    }
}
