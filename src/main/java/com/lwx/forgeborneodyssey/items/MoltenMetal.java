package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.core.registration.ModFluids;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

/**
 * 熔融金属的统一口径：几号金属、一锭占多少 mB、熔点多少、凝了没有。
 * <p>
 * 金属种类靠流体的注册名分辨，青铜与精铜这类“走到哪一步”的记号放在 FluidStack 的 {@code Alloy} 标签里，
 * 这样四种流体就够用，不必为了成色再开一串注册。至于铜锡铅砷各占多少，那是配比（见 AlloyMix），
 * 不是“第几号青铜”：一锅料从炉里到锭里再到器上都是同一份配比，变的只是纯度与工艺。
 */
public final class MoltenMetal {

    /**
     * 一锭占的体积。坩埚能装多少归坩埚自己（GrayCrucibleItem.CAPACITY），锭模收多少归锭模，
     * 熔炼炉本身不设容量——炉里那口埚装多少，就是多少。
     */
    public static final int INGOT_MB = 80;

    public static final String COPPER = "copper";
    public static final String TIN = "tin";
    public static final String LEAD = "lead";
    public static final String BRONZE = "bronze";

    public static final String ALLOY_BRONZE = "bronze";
    /** 粗铜吹炼过一遍的纯铜：铁硫烧成渣撇掉，浇出来不再带脆性。 */
    public static final String ALLOY_REFINED = "refined";

    /** 坩埚/锭模上记熔融金属的 NBT 键。跟流体槽用的 "Fluid" 分开，互不干扰。 */
    public static final String TAG_MOLTEN = "Molten";
    public static final String TAG_TEMP = "MoltenTemp";
    public static final String TAG_SLAG = "MoltenSlag";
    public static final String TAG_SOLID = "MoltenSolid";
    public static final String TAG_ALLOY = "Alloy";
    /** 埚里的冰铜（mB）：比铜轻、比渣重，压在两层中间。 */
    public static final String TAG_MATTE = "MatteMb";
    /** 一份冰铜占多少 mB：跟一锭同体积，倒出来就是一块。 */
    public static final int MATTE_MB = 80;

    // ------------------------------------------------------------ 纯度账
    // 配比只管铜锡铅砷；铁、硫、氧这些“不是铜”的东西另记一笔纯度。
    // 焙砂直接还原出来的铜里有矿脉石和没烧完的硫，吹炼去掉一道，精炼再往上走。

    /** 铜焙砂一火还原（炭床够厚）出来的粗铜。 */
    public static final int REDUCED_PURITY = 88;
    /** 冰铜吹炼出来的粗铜：硫去了大半，铁进了渣。 */
    public static final int BLOWN_PURITY = 94;
    /** 精炼过的铜：再吹一道，剩下的只有百不存一的氧。 */
    public static final int REFINED_PURITY = 99;
    /** 铜钙锡铅一起化成的合金：几种料混在一起，夹着的东西多些。 */
    public static final int ALLOY_PURITY = 90;
    /** 锡石还原出来的锡。 */
    public static final int TIN_PURITY = 95;
    /** 方铅矿焙砂还原出来的铅。 */
    public static final int LEAD_PURITY = 95;
    /** 旧器物回炉化回来的料。 */
    public static final int SCRAP_PURITY = 92;

    private MoltenMetal() {
    }

    // ---------------------------------------------------------------- 金属 ↔ 流体

    public static Fluid fluidOf(String metal) {
        return switch (metal) {
            case TIN -> ModFluids.MOLTEN_TIN.get();
            case LEAD -> ModFluids.MOLTEN_LEAD.get();
            case BRONZE -> ModFluids.MOLTEN_BRONZE.get();
            default -> ModFluids.MOLTEN_COPPER.get();
        };
    }

    /** 从注册名反推金属：molten_bronze → bronze。认不出的一律当铜。 */
    public static String metalOf(FluidStack stack) {
        if (stack.isEmpty()) return COPPER;
        String path = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(stack.getFluid()).getPath();
        if (path.contains("bronze")) return BRONZE;
        if (path.contains("tin")) return TIN;
        if (path.contains("lead")) return LEAD;
        return COPPER;
    }

    public static String alloyOf(FluidStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? "" : tag.getString(TAG_ALLOY);
    }

    /** 液态金属按金属+成色造一份 FluidStack。 */
    public static FluidStack molten(String metal, String alloy, int mb) {
        FluidStack stack = new FluidStack(fluidOf(metal), mb);
        if (alloy != null && !alloy.isEmpty()) {
            stack.getOrCreateTag().putString(TAG_ALLOY, alloy);
        }
        return stack;
    }

    public static FluidStack molten(String metal, int ingots) {
        return molten(metal, "", ingots * INGOT_MB);
    }

    /** 这一埚铜是不是已经精炼过（粗铜不算）。 */
    public static boolean isRefined(FluidStack stack) {
        return ALLOY_REFINED.equals(alloyOf(stack));
    }

    // ---------------------------------------------------------------- 熔点

    public static int meltingPoint(FluidStack stack) {
        return meltingPoint(metalOf(stack));
    }

    public static int meltingPoint(String metal) {
        return switch (metal) {
            case TIN -> 232;
            case LEAD -> 327;
            case BRONZE -> 950;
            default -> 1085;
        };
    }

    /** 铜与青铜是一家的水（都要看配比）；锡、铅各按各的金属算。 */
    public static boolean isCopperFamily(FluidStack stack) {
        String metal = metalOf(stack);
        return COPPER.equals(metal) || BRONZE.equals(metal);
    }

    /**
     * 埚里这一锅的熔点：铜合金按配比现算——锡多熔点低，二十个锡的青铜水八百多度就化，
     * 火弱些也浇得动；锡、铅按金属算。
     */
    public static int meltingPoint(ItemStack stack) {
        FluidStack fluid = getMolten(stack);
        if (fluid.isEmpty()) return meltingPoint(COPPER);
        if (!isCopperFamily(fluid)) return meltingPoint(fluid);
        return AlloyMix.meltingPoint(getComposition(stack));
    }

    /** 这一锅叫什么：铜水按配比分低锡/常锡/高锡/铅青铜/砷青铜。 */
    public static String nameKey(ItemStack stack) {
        return nameKey(getMolten(stack), getComposition(stack));
    }

    /** 同上，但用炉子里存的那份配比（没有坩埚物品可拿时）。 */
    public static String nameKey(FluidStack fluid, int[] mix) {
        if (fluid.isEmpty()) return "item.forgeborneodyssey.molten_metal.copper";
        if (!isCopperFamily(fluid)) return "item.forgeborneodyssey.molten_metal." + metalOf(fluid);
        return AlloyMix.fluidTierKey(mix);
    }

    // ---------------------------------------------------------------- 熔融金属 → 锭

    /**
     * 凉透了以后该出哪一种锭。铜合金只剩一种青铜锭：配比记在锭身上，
     * 不再是“脆青铜锭 / 铅青铜锭 / 砷铜锭”三样分开的东西。
     */
    public static Item ingotOf(FluidStack stack) {
        return switch (metalOf(stack)) {
            case TIN -> ModItems.CRUDE_TIN_INGOT.get();
            case LEAD -> ModItems.CRUDE_LEAD_INGOT.get();
            case BRONZE -> ModItems.BRONZE_INGOT.get();
            default -> ModItems.CRUDE_COPPER_INGOT.get();
        };
    }

    /**
     * 渣没撇干净就浇：出的还是这一种锭。成色差改由纯度档承担（锭模会把它往下压一档），
     * 配比不动——渣撇没撇干净，不改变铜锡铅砷各占多少。
     */
    public static Item slaggedIngotOf(FluidStack stack) {
        return ingotOf(stack);
    }

    // ---------------------------------------------------------------- 坩埚物品上的熔融金属

    public static FluidStack getMolten(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_MOLTEN)) return FluidStack.EMPTY;
        return FluidStack.loadFluidStackFromNBT(tag.getCompound(TAG_MOLTEN));
    }

    public static boolean hasMolten(ItemStack stack) {
        return !getMolten(stack).isEmpty();
    }

    public static void setMolten(ItemStack stack, FluidStack fluid) {
        CompoundTag tag = stack.getOrCreateTag();
        if (fluid.isEmpty()) {
            tag.remove(TAG_MOLTEN);
        } else {
            tag.put(TAG_MOLTEN, fluid.writeToNBT(new CompoundTag()));
        }
    }

    public static int getTemp(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_TEMP);
    }

    public static void setTemp(ItemStack stack, int temp) {
        stack.getOrCreateTag().putInt(TAG_TEMP, Math.max(0, temp));
    }

    public static int getSlag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_SLAG);
    }

    public static void setSlag(ItemStack stack, int slag) {
        CompoundTag tag = stack.getOrCreateTag();
        if (slag <= 0) {
            tag.remove(TAG_SLAG);
        } else {
            tag.putInt(TAG_SLAG, slag);
        }
    }

    public static int getMatte(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_MATTE);
    }

    public static void setMatte(ItemStack stack, int mb) {
        CompoundTag tag = stack.getOrCreateTag();
        if (mb <= 0) {
            tag.remove(TAG_MATTE);
        } else {
            tag.putInt(TAG_MATTE, mb);
        }
    }

    public static boolean isSolid(ItemStack stack) {        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_SOLID);
    }

    public static void setSolid(ItemStack stack, boolean solid) {
        CompoundTag tag = stack.getOrCreateTag();
        if (solid) {
            tag.putBoolean(TAG_SOLID, true);
        } else {
            tag.remove(TAG_SOLID);
        }
    }

    /** 埚里已经投了几 mB 锡：青铜的配比要靠它算，全熔成一锅以后就分不出来了。 */
    public static final String TAG_TIN_MB = "TinMb";
    /** 铜/铅/砷在埚里的份数（mB 口径）：悬停提示要报配比，光有成色名（Alloy）说不出百分比。 */
    public static final String TAG_CU_MB = "CuMb";
    public static final String TAG_PB_MB = "PbMb";
    public static final String TAG_AS_MB = "AsMb";
    /** 铜水里吸进去的氧（气孔账）：0~100。浇进模子会变成针眼，得拿青枝捅一下还原掉。 */
    public static final String TAG_OXIDE = "OxideMb";

    /** 这锅水吸了多少气。 */
    public static int getOxide(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_OXIDE);
    }

    public static void setOxide(ItemStack stack, int oxide) {
        CompoundTag tag = stack.getOrCreateTag();
        if (oxide <= 0) {
            tag.remove(TAG_OXIDE);
        } else {
            tag.putInt(TAG_OXIDE, Math.min(100, oxide));
        }
    }

    /** 记下这一埚的成分：{铜, 锡, 铅, 砷} 按 mB 口径给，悬停提示自己折算成百分比。 */
    public static void setComposition(ItemStack stack, int cu, int sn, int pb, int as) {
        CompoundTag tag = stack.getOrCreateTag();
        putPart(tag, TAG_CU_MB, cu);
        putPart(tag, TAG_TIN_MB, sn);
        putPart(tag, TAG_PB_MB, pb);
        putPart(tag, TAG_AS_MB, as);
    }

    private static void putPart(CompoundTag tag, String key, int mb) {
        if (mb <= 0) tag.remove(key);
        else tag.putInt(key, mb);
    }

    /** 读成分：{铜, 锡, 铅, 砷}（mB 口径）。没记过成分的埚按液体种类整锅算。 */
    public static int[] getComposition(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return new int[4];
        int cu = tag.getInt(TAG_CU_MB);
        int sn = tag.getInt(TAG_TIN_MB);
        int pb = tag.getInt(TAG_PB_MB);
        int as = tag.getInt(TAG_AS_MB);
        if (cu + sn + pb + as > 0) return new int[]{cu, sn, pb, as};
        // 旧存档与别的炉子（坑炼、夏炉）只写液体不写成分：整锅算作那一种金属，
        // 至少悬停能报「什么金属占多少」，不至于一片空白。
        FluidStack fluid = getMolten(stack);
        if (fluid.isEmpty()) return new int[4];
        int[] out = new int[4];
        String metal = metalOf(fluid);
        if (COPPER.equals(metal) || BRONZE.equals(metal)) {
            out[0] = fluid.getAmount();
        } else if (TIN.equals(metal)) {
            out[1] = fluid.getAmount();
        } else if (LEAD.equals(metal)) {
            out[2] = fluid.getAmount();
        }
        return out;
    }

    /** 埚空了：熔融金属连带温度、渣、凝固标记、成分一起抹掉。 */
    public static void clear(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        tag.remove(TAG_MOLTEN);
        tag.remove(TAG_TEMP);
        tag.remove(TAG_SLAG);
        tag.remove(TAG_MATTE);
        tag.remove(TAG_SOLID);
        tag.remove(TAG_TIN_MB);
        tag.remove(TAG_CU_MB);
        tag.remove(TAG_PB_MB);
        tag.remove(TAG_AS_MB);
        tag.remove(TAG_OXIDE);
    }

    /** 从坩埚里舀掉（或浇掉）若干 mB，舀空了就把标签清干净。 */
    public static void drainMolten(ItemStack stack, int mb) {
        FluidStack fluid = getMolten(stack);
        if (fluid.isEmpty()) return;
        int total = fluid.getAmount();
        int[] parts = getComposition(stack);
        fluid.shrink(mb);
        if (fluid.isEmpty()) {
            clear(stack);
        } else {
            setMolten(stack, fluid);
            // 成分按倒掉的比例一起减，剩下的那一截还是原来的配比
            int ratio = Math.max(1, total);
            setComposition(stack,
                    Math.round(parts[0] * (float) fluid.getAmount() / ratio),
                    Math.round(parts[1] * (float) fluid.getAmount() / ratio),
                    Math.round(parts[2] * (float) fluid.getAmount() / ratio),
                    Math.round(parts[3] * (float) fluid.getAmount() / ratio));
        }
    }

    /** 过冷多少度才凝住：跌到熔点以下还没硬，这二十度是端起埚、走到模子前面的余量。 */
    public static final int FREEZE_MARGIN = 20;

    /** 现在这锅还热不热得动：温度过了凝固线（熔点减过冷量）才算能倒。 */
    public static boolean isPourable(ItemStack stack) {
        FluidStack fluid = getMolten(stack);
        if (fluid.isEmpty() || isSolid(stack)) return false;
        return getTemp(stack) >= meltingPoint(stack) - FREEZE_MARGIN;
    }
}
