package com.lwx.forgeborneodyssey.quality;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/**
 * 铜合金的"配比"：铜、锡、铅、砷各占千分之几，四样加起来正好一千。
 * <p>
 * 为什么用千分比而不是百分比：百分比只有一百格，一锅铜里多抓一把锡、少抓一把锡常常落在同一格里，
 * 配比就被抹平了；千分比能留住"这一把"的差别，而掺砷这种细活本来就在一两厘之内见效果。
 * <p>
 * 为什么写在物品 NBT 上而不是另立一种锭：青铜只有一种锭，配比跟着这一块金属走——锭、毛坯、器物、
 * 回炉的废料，谁经手谁带着这个记号，一炉料出了问题，顺着记号就能追回是哪一炉、怎么配的。
 * <p>
 * 派生出来的硬度、韧性、铸性都是连续量，只给"手感"用（断面、颜色、铜水活不活），
 * 不给玩家看数字——古代匠人不报数值，只报"这铜发脆"。
 */
public final class AlloyMix {

    /** 四样成分的 NBT 键。跟熔融金属的 mB 口径（CuMb 等）分开记，免得把重量和比例混为一谈。 */
    public static final String TAG_CU = "MixCu";
    public static final String TAG_SN = "MixSn";
    public static final String TAG_PB = "MixPb";
    public static final String TAG_AS = "MixAs";

    /** 纯度：这一块金属里真正是铜锡铅砷的占比（百分整数，1–100）。和配比是两本账。 */
    public static final String TAG_PURITY = "MetalPurity";

    /** 千分比的分母。 */
    public static final int TOTAL = 1000;

    /** 老存档里的青铜锭身上没有记号：按最常见的一炉（九铜一锡）补上。 */
    public static final int[] DEFAULT_BRONZE = {900, 100, 0, 0};
    /** 粗铜、红铜件：不掺别的。 */
    public static final int[] DEFAULT_COPPER = {1000, 0, 0, 0};

    /** 韧性低于这条线，就是"一敲就裂"的那种铜。 */
    public static final float BRITTLE_LINE = 0.30F;
    /** 脆器每用成一次，多崩掉一点口子的概率。 */
    public static final float CHIP_CHANCE = 0.08F;

    private static final String[] ELEMENT_KEYS = {
            "tooltip.forgeborneodyssey.element.copper",
            "tooltip.forgeborneodyssey.element.tin",
            "tooltip.forgeborneodyssey.element.lead",
            "tooltip.forgeborneodyssey.element.arsenic"
    };

    private AlloyMix() {
    }

    // ---------------------------------------------------------------- 读写

    public static boolean has(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_CU);
    }

    public static void clear(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        tag.remove(TAG_CU);
        tag.remove(TAG_SN);
        tag.remove(TAG_PB);
        tag.remove(TAG_AS);
        tag.remove(TAG_PURITY);
    }

    // ---------------------------------------------------------------- 纯度

    /** 记下这一块金属的纯度（百分整数）。焙砂一火还原的粗铜只有八成多，吹炼、精炼一道一道往上走。 */
    public static void setPurity(ItemStack stack, int percent) {
        if (stack.isEmpty()) return;
        int v = Mth.clamp(percent, 1, 100);
        stack.getOrCreateTag().putInt(TAG_PURITY, v);
    }

    /** 读纯度；没记过（老存档、从没经过熔炼的东西）返回 -1。 */
    public static int getPurity(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_PURITY) ? tag.getInt(TAG_PURITY) : -1;
    }

    public static boolean hasPurity(ItemStack stack) {
        return getPurity(stack) > 0;
    }

    /** 成器时把纯度顺下去；没有就不写，不凭空给一个数。 */
    public static void copyPurity(ItemStack source, ItemStack target) {
        int p = getPurity(source);
        if (p > 0) setPurity(target, p);
    }

    /** 纯度对耐久的折损：杂质越多，铜越“不听话”，用不了几下就软。 */
    public static float purityFactor(ItemStack stack) {
        int p = getPurity(stack);
        if (p <= 0) return 1.0F;
        return 0.65F + 0.35F * (p / 100.0F);
    }

    /**
     * 纯度对韧性的拖累：夹在铜里的铁硫渣像墙里的碎砾，一用力就从那儿裂。
     * 粗糙铜（八五成上下）崩口机会比精铜多一成，不是翻倍。
     */
    public static float purityChipFactor(ItemStack stack) {
        int p = getPurity(stack);
        if (p <= 0) return 1.0F;
        return 1.0F + (100 - p) / 100.0F;
    }

    /** 记一份配比：先归一到一千再写，写进去的永远是一份能直接读的整账。 */
    public static void set(ItemStack stack, int cu, int sn, int pb, int as) {
        if (stack.isEmpty()) return;
        int[] mix = normalize(cu, sn, pb, as);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG_CU, mix[0]);
        tag.putInt(TAG_SN, mix[1]);
        tag.putInt(TAG_PB, mix[2]);
        tag.putInt(TAG_AS, mix[3]);
    }

    public static void set(ItemStack stack, int[] mix) {
        if (mix == null || mix.length < 4) return;
        set(stack, mix[0], mix[1], mix[2], mix[3]);
    }

    /**
     * 读配比。身上没有记号的老物件按品类给个最合理的默认：
     * 青铜锭/青铜废料按九铜一锡，其余（粗铜、红铜件）按纯铜。
     */
    public static int[] get(ItemStack stack) {
        if (!has(stack)) return fallback(stack);
        CompoundTag tag = stack.getTag();
        return normalize(tag.getInt(TAG_CU), tag.getInt(TAG_SN), tag.getInt(TAG_PB), tag.getInt(TAG_AS));
    }

    private static int[] fallback(ItemStack stack) {
        // 青铜锭和青铜废料是"本来就有锡"的东西，按九铜一锡补；别的都当纯铜
        if (!stack.isEmpty()
                && (stack.is(ModItems.BRONZE_INGOT.get()) || stack.is(ModItems.BRONZE_SCRAP.get()))) {
            return DEFAULT_BRONZE.clone();
        }
        return DEFAULT_COPPER.clone();
    }

    /**
     * 从坩埚里那一锅熔体折出配比：熔体按 mB 记成分，mB 的比例就是千分比的比例。
     * 青铜熔体要是没记成分（老存档、别的炉子倒进来的），按九铜一锡算，总比当成纯铜强。
     */
    public static int[] fromMolten(ItemStack crucible) {
        int[] mb = MoltenMetal.getComposition(crucible);
        int sum = mb[0] + mb[1] + mb[2] + mb[3];
        if (sum <= 0) return DEFAULT_COPPER.clone();
        FluidStack fluid = MoltenMetal.getMolten(crucible);
        if (MoltenMetal.BRONZE.equals(MoltenMetal.metalOf(fluid)) && mb[1] + mb[2] + mb[3] <= 0) {
            return DEFAULT_BRONZE.clone();
        }
        return normalize(mb[0], mb[1], mb[2], mb[3]);
    }

    /** 归一到一千：四舍五入到千分比，零头归铜（铜是底子，多一厘少一厘无所谓）。 */
    public static int[] normalize(int cu, int sn, int pb, int as) {
        int[] v = {Math.max(0, cu), Math.max(0, sn), Math.max(0, pb), Math.max(0, as)};
        int sum = v[0] + v[1] + v[2] + v[3];
        if (sum <= 0) return DEFAULT_COPPER.clone();
        if (sum == TOTAL) return v;
        int[] out = new int[4];
        int got = 0;
        for (int i = 0; i < 4; i++) {
            out[i] = Math.round(v[i] * (float) TOTAL / sum);
            got += out[i];
        }
        int diff = TOTAL - got;
        out[0] += diff;
        if (out[0] < 0) {
            // 极端配比下零头可能比铜本身还大：从份数最多的那一味里扣，别让铜变成负数
            int borrow = -out[0];
            out[0] = 0;
            for (int i = 1; i < 4 && borrow > 0; i++) {
                int take = Math.min(borrow, out[i]);
                out[i] -= take;
                borrow -= take;
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- 派生手感

    /** 千分比 → 百分数（公式都按百分数写，跟配方直觉对得上）。 */
    private static float pct(int perMille) {
        return perMille / 10.0F;
    }

    /**
     * 硬度：锡上去就硬，砷更狠但一点点就够，铅一多就软塌塌。
     * 锡过一成二以后硬度还在涨，只是韧性已经开始往下掉了——硬而脆，正是青铜的老毛病。
     */
    public static float hardness(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        float h = 0.45F + 0.045F * Math.min(sn, 12.0F) + 0.020F * Math.min(as, 3.0F) - 0.012F * pb;
        return Mth.clamp(h, 0.25F, 1.0F);
    }

    /**
     * 韧性：以九锡为峰的一条钟形曲线——锡少了像纯铜一样软趴趴地"延"，锡多了晶界上长脆相就"断"。
     * 砷在百分之一二时也能提韧性（砷铜本来就以韧性见长），过头就成毒脆。
     */
    public static float toughness(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        double peak = 0.30 * Math.exp(-((sn - 9.0) * (sn - 9.0)) / (2.0 * 3.5 * 3.5));
        double arsenic = 0.10 * Math.exp(-((as - 1.5) * (as - 1.5)) / 2.0);
        double t = 0.55 + peak + arsenic
                - 0.060 * Math.max(0.0, sn - 13.0)
                - 0.020 * pb
                - 0.080 * Math.max(0.0, as - 3.0);
        return Mth.clamp((float) t, 0.0F, 1.0F);
    }

    /**
     * 铸性：铅是"活的"——铜水稀、走得满，范上细纹都能印出来；锡多了铜水发滞，
     * 砷多了更滞，薄处当场冷隔。
     */
    public static float castability(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        float c = 0.50F + 0.035F * pb - 0.030F * Math.max(0.0F, sn - 12.0F) - 0.060F * Math.max(0.0F, as - 3.0F);
        return Mth.clamp(c, 0.0F, 1.0F);
    }

    /**
     * 熔点：铜的 1085 被锡、铅、砷一层层往下拉。锡一成掉百来度，铅用得少但更狠，
     * 砷一点点就够。压到 850 就不再降了——再低就不是青铜该有的脾气。
     */
    public static int meltingPoint(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        int m = Math.round(1085.0F
                - 11.5F * Math.min(sn, 20.0F)
                - 1.2F * Math.min(pb, 15.0F)
                - 2.0F * Math.min(as, 5.0F));
        return Math.max(850, m);
    }

    /** 这一锅铜水叫什么：低锡、常锡、高锡、铅青铜、砷青铜——端在手里闻得出区别。 */
    public static String fluidTierKey(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        if (as >= 1.0F) return "item.forgeborneodyssey.molten_metal.bronze_arsenical";
        if (pb >= 3.0F) return "item.forgeborneodyssey.molten_metal.bronze_leaded";
        if (sn >= 15.0F) return "item.forgeborneodyssey.molten_metal.bronze_high";
        if (sn > 0.0F && sn < 6.0F) return "item.forgeborneodyssey.molten_metal.bronze_low";
        return "item.forgeborneodyssey.molten_metal.bronze";
    }

    public static boolean isBrittle(int[] mix) {
        return toughness(mix) < BRITTLE_LINE;
    }

    // ---------------------------------------------------------------- 感官描述（只给白话，不给数字）

    /** 颜色：铜红 → 赤黄 → 金黄 → 发白。砷和锡都会把铜往白里带。 */
    public static String colourKey(int[] mix) {
        float sn = pct(mix[1]);
        float as = pct(mix[3]);
        if (as >= 3.0F || sn >= 20.0F) return "tooltip.forgeborneodyssey.mix.colour.pale";
        if (sn >= 11.0F) return "tooltip.forgeborneodyssey.mix.colour.golden";
        if (sn >= 3.5F) return "tooltip.forgeborneodyssey.mix.colour.straw";
        return "tooltip.forgeborneodyssey.mix.colour.red";
    }

    /** 只说金属的名字（不含毛坯二字），拼「红铜凿毛坯」时用。 */
    public static String blankMetalKey(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        if (mix[0] <= 0 && as <= 0) {
            if (sn > 0) return "item.forgeborneodyssey.bronze_blank.metal.tinpure";
            if (pb > 0) return "item.forgeborneodyssey.bronze_blank.metal.leadpure";
        }
        if (as >= 0.5F) return "item.forgeborneodyssey.bronze_blank.metal.arsenical";
        if (pb >= 3.0F) return "item.forgeborneodyssey.bronze_blank.metal.leaded";
        if (sn >= 1.0F) return "item.forgeborneodyssey.bronze_blank.metal.tin";
        return "item.forgeborneodyssey.bronze_blank.metal.red";
    }

    public static String blankNameKey(int[] mix) {
        float sn = pct(mix[1]);
        float pb = pct(mix[2]);
        float as = pct(mix[3]);
        // 埚里一点铜都没有的时候（拿锡水、铅水浇范），别再叫铜器
        if (mix[0] <= 0 && as <= 0) {
            if (sn > 0) return "item.forgeborneodyssey.bronze_blank.tinpure";
            if (pb > 0) return "item.forgeborneodyssey.bronze_blank.leadpure";
        }
        if (as >= 0.5F) return "item.forgeborneodyssey.bronze_blank.arsenical";
        if (pb >= 3.0F) return "item.forgeborneodyssey.bronze_blank.leaded";
        if (sn >= 1.0F) return "item.forgeborneodyssey.bronze_blank.tin";
        return "item.forgeborneodyssey.bronze_blank.red";
    }

    /**
     * 器成之后的叫法：红铜凿、青铜刀、高锡青铜斧——跟毛坯一套词，不再一律叫“青铜”。
     * 老档或自然金属没记配比的，调用方自己退回注册名。
     */
    public static Component toolName(ItemStack stack, String form) {
        return Component.translatable("item.forgeborneodyssey.bronze_tool.named",
                Component.translatable(blankMetalKey(get(stack))),
                Component.translatable(com.lwx.forgeborneodyssey.items.BronzeCasting.nameKey(form)));
    }

    /** 锋口：硬度高的青铜磨出来发亮、咬得动硬木；铅多了发软，一使就打滑。 */
    public static String edgeKey(int[] mix) {
        float h = hardness(mix);
        if (h >= 0.75F) return "tooltip.forgeborneodyssey.mix.edge.keen";
        if (h >= 0.55F) return "tooltip.forgeborneodyssey.mix.edge.solid";
        return "tooltip.forgeborneodyssey.mix.edge.dull";
    }

    /** 断口：韧性好的是细密的一色，韧性差的能看见晶粒，再差的断面发白发粉、一敲就断。 */
    public static String fractureKey(int[] mix) {
        float t = toughness(mix);
        if (t >= 0.72F) return "tooltip.forgeborneodyssey.mix.fracture.fine";
        if (t >= 0.45F) return "tooltip.forgeborneodyssey.mix.fracture.grainy";
        return "tooltip.forgeborneodyssey.mix.fracture.chalky";
    }

    /** 铜水活不活：铸范的时候看的就是这一手。 */
    public static String castKey(int[] mix) {
        float c = castability(mix);
        if (c >= 0.75F) return "tooltip.forgeborneodyssey.mix.cast.free";
        if (c >= 0.55F) return "tooltip.forgeborneodyssey.mix.cast.workable";
        return "tooltip.forgeborneodyssey.mix.cast.stiff";
    }

    /** 砷过两分就有蒜味：这是砷铜最老实的一处报信，闻着不对就别多吸。 */
    public static String fumeKey(int[] mix) {
        return pct(mix[3]) >= 2.0F ? "tooltip.forgeborneodyssey.mix.fume.garlic" : null;
    }

    // ---------------------------------------------------------------- 器物属性

    /** 耐久倍率：韧性越高越耐使。九锡的青铜约是纯铜的一又四分之一，韧性掉到底则只剩一半。 */
    public static float durabilityFactor(int[] mix) {
        return 0.55F + 0.90F * toughness(mix);
    }

    /** 锋口与挖掘倍率：硬度越高越咬得动。 */
    public static float powerFactor(int[] mix) {
        return 0.90F + 0.20F * hardness(mix);
    }

    /** 器物上的耐久倍率：只有带记号的青铜件才按配比算，金焊银件、老物件都不动。 */
    public static float durabilityFactor(ItemStack stack) {
        return has(stack) ? durabilityFactor(get(stack)) : 1.0F;
    }

    public static float powerFactor(ItemStack stack) {
        return has(stack) ? powerFactor(get(stack)) : 1.0F;
    }

    public static int maxDamage(ItemStack stack, int baseDurability) {
        return Math.max(1, Math.round(baseDurability * durabilityFactor(stack) * purityFactor(stack)));
    }

    /**
     * 脆器每用成一次，有没有崩掉一块：韧性不到三成的铜，敲一下就可能多掉一点耐久。
     * 这是"这一件本来就不该拿来做器"的实感，不是惩罚玩家。
     */
    public static boolean rollChip(ItemStack stack, RandomSource random) {
        if (!has(stack)) return false;
        if (!isBrittle(get(stack))) return false;
        return random.nextFloat() < CHIP_CHANCE * purityChipFactor(stack);
    }

    /**
     * 使一下这件器物：赶上一敲就裂的成色，额外再崩掉一点耐久；真崩断了给一声脆响。
     * 只在服务端掉耐久（客户端各自算会掉两份）。
     */
    public static void chipOnUse(ItemStack stack, LivingEntity user) {
        if (stack.isEmpty() || user.level().isClientSide) return;
        if (!rollChip(stack, user.level().random)) return;
        stack.hurtAndBreak(1, user, holder -> holder.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        if (stack.isEmpty()) {
            // 脆器的下场不是磨秃，是崩断：一声脆响，听着就知道这铜不能做器
            user.level().playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
    }

    // ---------------------------------------------------------------- 悬停提示用

    /** 配比本体的文字：铜 91% · 锡 9%（不到百分之一的也写"1%"，别写成零）。 */
    public static Component ratioText(int[] mix) {
        MutableComponent body = Component.empty();
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            if (mix[i] <= 0) continue;
            int percent = Math.max(1, Math.round(mix[i] / 10.0F));
            if (any) body.append(Component.literal(" · "));
            body.append(Component.translatable(ELEMENT_KEYS[i])).append(Component.literal(" " + percent + "%"));
            any = true;
        }
        if (!any) body.append(Component.translatable(ELEMENT_KEYS[0]));
        return body;
    }

    /** 带"配比："前缀的整行（§8 灰字），锭与器物悬停都用这一行。 */
    public static Component composition(int[] mix) {
        return Component.translatable("tooltip.forgeborneodyssey.crucible.ratio", ratioText(mix));
    }

    /**
     * 纯度那一行：配比管铜锡铅砷，纯度管“剩下那些不是铜的东西”。
     * 没记过纯度（老存档、自然金属）返回 null，不凭空添一行。
     */
    public static Component purityText(ItemStack stack) {
        int p = getPurity(stack);
        if (p <= 0) return null;
        return Component.translatable("tooltip.forgeborneodyssey.mix.purity", p);
    }
}
