package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModSounds;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.items.GrayCrucibleItem;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 熔炼炉（M2）：焙砂 + 木炭 + 熔剂，靠鼓风把温度推过赤热点，铜才从渣里聚出来。
 * <p>
 * 玩家看不到任何温度数字：温度只体现在火焰颜色、声音和"炉壁烫不烫手"的描述里。
 */
public class SmeltingFurnaceBlockEntity extends BlockEntity implements GeoBlockEntity {

    /** 火苗循环（点火才有）。 */
    private static final RawAnimation FIRE = RawAnimation.begin().thenLoop("animation.smelting_furnace.fire");
    /** 压一下皮囊：一次性，压完回弹。 */
    private static final RawAnimation PUMP = RawAnimation.begin().thenPlay("animation.smelting_furnace.pump");
    /** 刚建好那一次「六层泥条一层层垒起来」：2.565 秒的一次性动画。 */
    private static final RawAnimation BUILD = RawAnimation.begin().thenPlay("animation.smelting_furnace.build");
    /** 建造动画约 2.565 秒（51 刻），多留 7 刻余量，落回静止姿势后再收 BUILDING。 */
    private static final int BUILD_TICKS = 58;
    /** 建造动画还剩多少刻。 */
    private int buildTicks;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public static final int MAX_CONCENTRATE = 8;
    public static final int MAX_CHARCOAL = 4;
    public static final int MAX_FLUX = 8;

    /** 一块木炭能烧多久：与全模组同一本账（FuelTimes）。 */
    public static final int FUEL_TICKS = FuelTimes.CHARCOAL;
    /** 每一口风把温度顶高多少度（鼓风期间每 5 tick 一口）。 */
    public static final int PIPE_BREATH = 6;
    public static final int MAX_TEMPERATURE = 1400;
    /** 只靠木炭自燃能达到的温度，再往上必须鼓风。 */
    public static final int NATURAL_TEMPERATURE = 900;
    /**
     * 各金属的还原温度不一样：铜最难（熔点 1083，还得再过热一点，渣才流得动），
     * 锡石 1000 就化得开，方铅矿 900 就够。一锅混着几种料时，以最难的那份为准。
     */
    public static final int HOLD_MIN_COPPER = 1080;
    public static final int HOLD_MIN_TIN = 1000;
    public static final int HOLD_MIN_LEAD = 900;
    /** 保温多久算成一炉：底数 + 每份料。一份料从一开始就下锅也要熬上小十秒，八份料得烧上大半分钟。 */
    public static final int HOLD_BASE = 100;
    public static final int HOLD_PER_BATCH = 80;
    /** 炉膛里至少压着这么多炭，火才够还原性；再薄就是明火直烧，氧化物还原不了。 */
    public static final int REDUCING_CHARCOAL = 2;

    /** 粗铜精炼：炭床收薄还在吹，吹够这么些刻，铁硫就烧成渣了。 */
    public static final int REFINE_REQUIRED = 200;
    /** 铜水得足够热才肯把杂质吐出来。 */
    public static final int REFINE_MIN_TEMP = 1150;
    /** 一份熔剂能带走几份料：真实的造渣熔剂只占料重的一两成。 */
    public static final int ORE_PER_FLUX = 4;
    /** 炉膛里炭多（3 块以上）时火更旺：每口气多送 3 度（稳态从 1140 抬到 1260），也就有了烧裂坩埚的机会。 */
    public static final int RICH_FIRE_BONUS = 3;
    public static final int OVERHEAT_TEMPERATURE = 1250;

    /** 锡砂走的是另一条路：锡石是氧化物，不用焙烧，直接还原就能出锡。 */
    public static final int MAX_TIN = 8; // 以品位单位计：精锡砂 2 单位、粗砂/原矿碎块 1 单位，2 单位炼 1 锭
    public static final int MAX_LEAD = 4;
    /** 直接投进坩埚的粗铜锭：省了还原那一步。 */
    public static final int MAX_COPPER_INGOT = 8;
    /** 砷矿：直接熔炼出砷铜，但会冒毒烟。 */
    public static final int MAX_ARSENIC = 4;
    /** 一口坩埚装不下更多金属：一炉最多出这么多锭，多下的料只会留在渣里。 */
    public static final int MAX_INGOTS_PER_HEAT = 12;
    /** 回炉的青铜件占格：最多 8 块。 */
    public static final int MAX_SCRAP = 8;


    /** 坩埚里最多能攒多少颗铜粒。 */
    public static final int MAX_PRILL = 8;
    /** 几颗铜粒化成一整块粗铜。 */
    public static final int PRILL_PER_INGOT = 4;
    /** 铜粒在保温窗里化开、聚成一坨需要多久（刻）。 */
    public static final int PRILL_MELT_TICKS = 200;

    /** 冰铜一次最多装几份（一份 = 一份焙砂还原出来的料）。 */
    public static final int MAX_MATTE = 8;
    /**
     * 一炉料的重量上限（克）：不再给每种料单开一份名额，
     * 铜、锡、铅、冰铜、回炉件混着装，谁重谁占地方，到四公斤就压不进去了。
     */
    public static final int CHARGE_CAPACITY_G = 4000;

    /**
     * 碎铜攒料的换算：一百二十克碎铜折一份铜料（与一份焙砂同重）。
     * 碎片本来就是打碎工具的碎料，不值得单开一炉，凑够一份才下锅。
     */
    public static final int FRAGMENT_PART_G = 120;

    /**
     * 一件料的名义重量（克）。与负重那套账同一个量级，但取整数方便报数：
     * 一把矿砂、一块焙砂都是一锹的量，多半不到一百多克；一块粗铜锭八百克上下。
     */
    public static int pieceMassG(ItemStack stack) {
        if (stack.is(ModItems.COPPER_PRILL.get())) return 10;
        if (stack.is(ModItems.COPPER_MATTE.get())) return 200;
        if (stack.is(ModItems.CRUDE_LEAD_INGOT.get())) return 1000;
        if (stack.is(ModItems.CRUDE_TIN_INGOT.get())) return 650;
        if (stack.is(ModItems.CRUDE_COPPER_INGOT.get())) return 800;
        if (stack.is(ModItems.BRONZE_INGOT.get())) return 800;
        if (stack.is(ModItems.BRONZE_SCRAP.get())) return 700;
        if (stack.is(ModItems.CASSITERITE_CONCENTRATE.get())) return 120;
        if (stack.is(ModItems.ROUGH_CASSITERITE_SAND.get()) || stack.is(ModItems.RAW_CASSITERITE.get())) return 60;
        if (stack.is(net.minecraft.tags.ItemTags.SAND) || stack.is(ModItems.QUICKLIME.get())) return 60;
        if (stack.is(net.minecraft.world.item.Items.CHARCOAL)) return 40;
        // 原矿碎块、矿颗粒、焙砂、铅料、砷料：一锹一份，名义上都是这个量级
        return 120;
    }

    /** 炉里现在一共装了多少克：混着装也算，谁重谁占地方。 */
    public int chargeMassG() {
        return (concentrateCount + sulphideCount) * 120
                + leadCount * 120
                + arsenicCount * 120
                + charcoalCount * 40
                + fluxCount * 60
                + copperIngotCount * 800
                + matteCount * 200
                + prillCount * 10
                + scrapCount * 700
                + fragmentGramG + fragmentParts * FRAGMENT_PART_G
                + tinKinds[0] * 120 + tinKinds[1] * 60 + tinKinds[2] * 60 + tinKinds[3] * 650;
    }
    /** 吹炼要白热：低于这个温度，冰铜里的硫和铁烧不掉。 */
    public static final int HOLD_MIN_MATTE = 1200;
    /** 吹炼收得率：冰铜含铜只有四成上下，硫铁进渣，四份冰铜出两份粗铜。 */
    private static final int MATTE_COPPER_NUM = 2;
    private static final int MATTE_COPPER_DEN = 4;

    private int concentrateCount;
    /**
     * 生硫化矿的份数：没焙烧的料，硫还留在里头。
     * 硫是这一炉的状态——带着硫的料先造锍（两火法的第一火），硫烧净了才是氧化料、一火直接出铜。
     */
    private int sulphideCount;
    /** 生料按进炉时的样子分开记：0..4 黄铜矿/斑铜矿/辉铜矿/铜蓝/方黄铜矿，每种原矿与颗粒两档。 */
    private final int[] sulphideKinds = new int[10];
    /** 锡砂的量（和铜焙砂分开算，两条还原路线）。 */
    private int tinCount;
    private int leadCount;
    /** 坩埚里直接投的粗铜锭。 */
    private int copperIngotCount;
    /** 埚里积的冰铜：焙烧矿还原熔出来的那一坨，还得再吹一道才成铜。 */
    private int matteCount;
    /**
     * 回炉的青铜件：件数 + 四样成分之和（每件按千分比累加）。
     * 青铜只剩一种了，再按"脆的/铅的/砷的"分类记就没了意义；这里记的是成分本账，
     * 回炉时把总和除以件数就是这一堆放的平均配比——锡多锡少自己会说话。
     */
    private int scrapCount;
    private int scrapCu;
    private int scrapSn;
    private int scrapPb;
    private int scrapAs;
    /** 回炉件里最干净的那一件的纯度：回炉化回来的铜不该比原件更纯。 */
    private int scrapPurity;
    /** 炉里攒着的碎铜：克数行头 + 已凑成的铜料份数（凑不满的零头留着等下一把）。 */
    private int fragmentGramG;
    private int fragmentParts;
    /**
     * 锡料按进炉时的样子分开记：0 精锡砂 / 1 粗锡石砂 / 2 锡石原矿碎块 / 3 粗锡锭。
     * tinCount 只记"品位单位"，真要还回去还得按种类来，不然放进去的颗粒会变成砂、砂变成精矿。
     */
    private final int[] tinKinds = new int[4];
    /** 砷料同理：0 砷黝铜矿颗粒 / 1 原矿碎块。 */
    private final int[] arsenicKinds = new int[2];
    /** 投进去的砷矿（黝铜矿、砷黝铜矿碎块）。 */
    private int arsenicCount;
    private int charcoalCount;
    private int fluxCount;
    /** 坩埚里的铜粒（已经是被炭火还原出来的金属，只需要重新化开聚成锭）。 */
    private int prillCount;
    private int prillMeltTicks;

    /**
     * 埚里的金属：一炉出一锅，就在这个膛里。容量是**坩埚的**（GrayCrucibleItem.CAPACITY = 1000 mB，正好十二锭），
     * 炉子不另存容量——换埚就是换装量。出料也不再凭空吐锭，得端出来浇进锭模。
     */
    private final FluidTank molten = new FluidTank(GrayCrucibleItem.CAPACITY);
    /** 浮在金属面上的渣：不撇干净就浇，出来的锭全是脆的。 */
    private int moltenSlag;

    /**
     * 埚里那锅金属的元素成分（mB 口径，{铜, 锡, 铅, 砷}）：端埚时写进埚的物品标签，
     * 悬停提示靠它报配比。不塞进 FluidStack 的标签里——流体标签不同就不合并，
     * 同样一锅青铜会被当成异种金属而溢出成渣。
     */
    private int moltenCu;
    private int moltenSn;
    private int moltenPb;
    private int moltenAs;

    /**
     * 铜水里吸进去的氧（0~100）：铜水擞在热埚里就会一点点吃氧，
     * 浇出来就是带针眼的锭。浇前拿一根青枝捅下去，碳把氧吃了，铜水才静。
     */
    private int moltenOxide;

    /**
     * 这一锅铜的纯度（百分整数，0 = 还没记过）：铁硫氧这些不是铜的东西占了多少。
     * 焙砂一火还原只有八成多，吹炼去掉一道，精炼再往上走；配比是另一本账，不混。
     */
    private int moltenPurity;

    /** 精炼到第几刻了；铜还是粗铜的时候才会走。 */
    private int refineTicks;

    /** 放进去的是生石灰还是沙子，倒出来时按原样还。 */
    private boolean fluxIsLime = true;
    private boolean hasCrucible;

    private int temperature;
    private int fuelTicks;
    private int holdTicks;
    private boolean reachedHold;
    private boolean hintedHalf;
    private boolean hintedWeak;
    private boolean hintedAlmost;
    private int overheatTicks;
    private boolean hintedOverheat;
    /** 这一炉化开以后只吹一次「全熔了」的提示，别每帧都喊。 */
    private boolean hintedMolten;
    /** 铜粒化不进埚（满了/异种金属）时只报一次，别每 200 刻刷屏。 */
    private boolean hintedPrillNoRoom;
    /** 待吐的提示：同一刻来的几条按 20 tick 间隔排队。 */
    private final java.util.ArrayDeque<Component> hintQueue = new java.util.ArrayDeque<>();
    private int hintDelay;
    /** 这一炉被氧化性鼓风白吹了多久：累计越久，烧回去的料越多。 */
    private int oxidationTicks;
    /** 还剩多少刻的鼓风：吹管每口气续 100 刻（五秒），一停手火就往回落。 */
    private static final int BLOW_TAIL = 100;
    /** 压一下皮囊鼓出来的风：十秒一口，比嘴吹厚实得多。 */
    public static final int BELLOWS_TAIL = 200;
    /**
     * 嘴吹陶管能吹到的上限：锡（1000℃）够化，铜（1080℃）化不开。
     * 史实里的风源是皮橐，人嘴撑不出化铜要的那股风。
     */
    public static final int PIPE_TEMPERATURE_CAP = 1020;
    /** 没熔剂时铜的自熔回收率：矿自带脉石能造一点渣，但一半的铜会黏在渣里。 */
    public static final float SELF_FLUX_RECOVERY = 0.5F;
    /** 散热斜率：每 5 tick 掉 (温度-900)/40，和每口 6℃ 的鼓风一起把稳态压在 1140℃（三口炭 1260℃） */
    private static final int COOLING_DIVISOR = 40;
    private int blowTicks;
    private boolean lit;
    private long lastBlowTick = -100L;
    private long lastBlowSoundTick = -100L;
    /** 风口被陶管堵住这类提示，一秒只报一次，不然 onUseTick 会刷屏。 */
    private long lastHintTick = -100L;
    /** 炭床太薄只报一次，隔半分钟再提醒，别每一刻都喊。 */
    private long lastThinBedHint = -1000L;
    /** 压皮囊的动画 20 tick 才触发一次，免得 0.7s 的动作被反复掐断。 */
    private long lastPumpAnimTick = -100L;

    private final List<ItemStack> products = new ArrayList<>();

    /** 挂在炉口的外范：两片同型式的红陶范合在一起，浇完必碎（史实：陶质外范多为一次范）。 */
    /** 范里插着的陶芯：撑出器物内腔，浇完多半取不出来。 */
    /** 已插进范里的垄；芯与范必须同型式，否则壁厚对不上 */

    /** 挂在炉口的外范被炉火焐到多少度：不到 700 ℃ 就浇，铜水凝在半道。 */
    /** 浇进范里的这一件还没开范取出：先存着，等它冷。 */
    /** 能开范的时刻（游戏刻）；废料不用等，成器要等。 */
    /** 这一炉浇成什么样。 */

    public SmeltingFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SMELTING_FURNACE_BLOCK_ENTITY.get(), pos, state);
    }

    // ---------------------------------------------------------------- 装料

    public boolean isCopperConcentrate(ItemStack stack) {
        return stack.is(ModItems.ROASTED_COPPER_CONCENTRATE.get());
    }

    /**
     * 锡石是氧化物，精矿、粗砂、原矿碎块都能直接还原，只是品位不同。
     * 已经炼出来的粗锡锭也能回炉——炼错了不至于砸在手里。
     */
    public boolean isTinOre(ItemStack stack) {
        return stack.is(ModItems.CASSITERITE_CONCENTRATE.get())
                || stack.is(ModItems.ROUGH_CASSITERITE_SAND.get())
                || stack.is(ModItems.RAW_CASSITERITE.get())
                || stack.is(ModItems.CRUDE_TIN_INGOT.get());
    }

    private static int tinUnitsOf(ItemStack stack) {
        // 粗锡锭就是两单位锡化出来的，回炉按原值算
        if (stack.is(ModItems.CRUDE_TIN_INGOT.get())) return 2;
        return stack.is(ModItems.CASSITERITE_CONCENTRATE.get()) ? 2 : 1;
    }

    /** 锡料进炉时记下是哪一种，倒料/端埚时才好原样还回去。 */
    private static int tinKindOf(ItemStack stack) {
        if (stack.is(ModItems.CASSITERITE_CONCENTRATE.get())) return 0;
        if (stack.is(ModItems.ROUGH_CASSITERITE_SAND.get())) return 1;
        if (stack.is(ModItems.CRUDE_TIN_INGOT.get())) return 3;
        return 2;
    }

    private static int arsenicKindOf(ItemStack stack) {
        return stack.is(ModItems.RAW_TENNANTITE.get()) ? 1 : 0;
    }

    /** 铅焙砂与粗铅锭都能进炉：锭回炉只当一份铅，不额外占便宜。 */
    public boolean isLeadConcentrate(ItemStack stack) {
        return stack.is(ModItems.ROASTED_LEAD_CONCENTRATE.get())
                || stack.is(ModItems.CRUDE_LEAD_INGOT.get());
    }

    /** 已经炼出来的铜，可以直接回炉配合金。 */
    public boolean isCopperMetal(ItemStack stack) {
        return stack.is(ModItems.CRUDE_COPPER_INGOT.get());
    }

    /** 青铜类锭：回炉只算碎铜料。 */
    public boolean isBronzeScrap(ItemStack stack) {
        return scrapTypeOf(stack) >= 0;
    }

    private static int scrapTypeOf(ItemStack stack) {
        if (stack.is(ModItems.BRONZE_INGOT.get())) return 0;
        // 浇不足或敲塌的废料也归青铜一类：一炉化下来十块出七块，正是回炉的损耗
        if (stack.is(ModItems.BRONZE_SCRAP.get())) return 0;
        return -1;
    }

    public boolean addScrap(ItemStack stack) {
        if (scrapTypeOf(stack) < 0) return false;
        if (chargeMassG() + pieceMassG(stack) > CHARGE_CAPACITY_G) return false;
        // 记的是这一件的成分，不是它的名字：同一个物件里掺几成锡，回炉后就该还是几成
        int[] mix = AlloyMix.get(stack);
        scrapCount++;
        scrapCu += mix[0];
        scrapSn += mix[1];
        scrapPb += mix[2];
        scrapAs += mix[3];
        scrapPurity = Math.max(scrapPurity, AlloyMix.getPurity(stack));
        setChanged();
        syncVisual();
        return true;
    }

    /**
     * 这一堆回炉件的平均配比（千分比）。一件没有时按青铜的底子算，免得除零。
     */
    private int[] scrapMix() {
        if (scrapCount <= 0) return AlloyMix.DEFAULT_BRONZE;
        return AlloyMix.normalize(scrapCu / scrapCount, scrapSn / scrapCount,
                scrapPb / scrapCount, scrapAs / scrapCount);
    }

    /** 清空回炉件的账（件数与四样成分一起）。 */
    private void clearScrap() {
        scrapCount = 0;
        scrapCu = 0;
        scrapSn = 0;
        scrapPb = 0;
        scrapAs = 0;
        scrapPurity = 0;
    }

    /** 把炉里回炉的青铜件还原成物品，并清空计数。配比跟着件走，不留在炉里。 */
    public List<ItemStack> takeScrapStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        if (scrapCount <= 0) return stacks;
        int[] mix = scrapMix();
        int left = scrapCount;
        while (left > 0) {
            int n = Math.min(64, left);
            ItemStack stack = new ItemStack(ModItems.BRONZE_SCRAP.get(), n);
            AlloyMix.set(stack, mix);
            stacks.add(stack);
            left -= n;
        }
        clearScrap();
        return stacks;
    }

    public int scrapTotal() {
        return scrapCount;
    }

    /**
     * 铜碎片：一片按它自己的实际克重攒着，凑满一百二十克折一份铜料。
     * 石砧上砸出来的碎片带着原物四到五成的重量（NBT），珠子崩出来的小渣则只有默认的几克，
     * 所以不能按“片”数记账——同一片可能差十倍。
     */
    public boolean isCopperFragment(ItemStack stack) {
        return stack.is(ModItems.COPPER_FRAGMENT.get());
    }

    public boolean addFragment(ItemStack stack) {
        if (!isCopperFragment(stack)) return false;
        if (!hasCrucible) return false;
        int mass = fragmentMassG(stack);
        if (chargeMassG() + mass > CHARGE_CAPACITY_G) return false;
        fragmentGramG += mass;
        while (fragmentGramG >= FRAGMENT_PART_G) {
            fragmentGramG -= FRAGMENT_PART_G;
            fragmentParts++;
        }
        syncVisual();
        setChanged();
        sync();
        return true;
    }

    /** 一片碎铜的实际克数：砧上掉下来的按 NBT 记重，没记重的按四克算。 */
    public static int fragmentMassG(ItemStack stack) {
        double grams = QualityHelper.getWeightGrams(stack);
        if (grams >= 1.0D) return (int) Math.round(grams);
        return 4;
    }

    /** 还没凑成一份的碎铜（克）。 */
    public int fragmentGramG() {
        return fragmentGramG;
    }

    /** 已经凑成的铜料份数。 */
    public int fragmentParts() {
        return fragmentParts;
    }

    /** 把还没凑成一份的碎铜原样还回去（一片四克）。 */
    public List<ItemStack> takeFragmentStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        int pieces = fragmentGramG / 4;
        if (pieces > 0) stacks.add(new ItemStack(ModItems.COPPER_FRAGMENT.get(), pieces));
        fragmentGramG = 0;
        return stacks;
    }

    /** 回炉的碎铜料能折出多少铜：十块出七块，剩下进渣。 */
    private int scrapUsefulCopper() {
        return scrapTotal() * 7 / 10;
    }

    public boolean isArsenicOre(ItemStack stack) {
        return stack.is(ModItems.RAW_TENNANTITE.get()) || stack.is(ModItems.TENNANTITE_GRAIN.get());
    }

    public boolean addCopperIngot() {
        if (chargeMassG() + 800 > CHARGE_CAPACITY_G) return false;
        copperIngotCount++;
        setChanged();
        syncVisual();
        sync();
        return true;
    }

    public boolean addArsenic(ItemStack stack) {
        if (chargeMassG() + pieceMassG(stack) > CHARGE_CAPACITY_G) return false;
        int kind = arsenicKindOf(stack);
        if (kind >= 0 && kind < arsenicKinds.length) arsenicKinds[kind]++;
        arsenicCount++;
        setChanged();
        syncVisual();
        sync();
        return true;
    }

    public boolean isFlux(ItemStack stack) {
        return stack.is(ModItems.QUICKLIME.get()) || stack.is(ItemTags.SAND);
    }

    public boolean addConcentrate() {
        if (chargeMassG() + 120 > CHARGE_CAPACITY_G) return false;
        concentrateCount++;
        setChanged();
        sync();
        return true;
    }

    /**
     * 生硫化铜矿：带着硫，不焙烧也能直接造锍。
     * 砷矿不在此列——那些得先焙烧，砷随烟跑掉，不然炼出来是砷铜。
     */
    public boolean isSulphideOre(ItemStack stack) {
        return sulphideKindOf(stack) >= 0;
    }

    private static int sulphideKindOf(ItemStack stack) {
        if (stack.is(ModItems.RAW_CHALCOPYRITE.get())) return 0;
        if (stack.is(ModItems.CHALCOPYRITE_GRAIN.get())) return 1;
        if (stack.is(ModItems.RAW_BORNITE.get())) return 2;
        if (stack.is(ModItems.BORNITE_GRAIN.get())) return 3;
        if (stack.is(ModItems.RAW_CHALCOCITE.get())) return 4;
        if (stack.is(ModItems.CHALCOCITE_GRAIN.get())) return 5;
        if (stack.is(ModItems.RAW_COVELLITE.get())) return 6;
        if (stack.is(ModItems.COVELLITE_GRAIN.get())) return 7;
        if (stack.is(ModItems.RAW_CUBANITE.get())) return 8;
        if (stack.is(ModItems.CUBANITE_GRAIN.get())) return 9;
        return -1;
    }

    /** 生料和焙砂共用锅底那八个位置：埚就那么大。 */
    public boolean addSulphide(ItemStack stack) {
        int kind = sulphideKindOf(stack);
        if (kind < 0) return false;
        if (chargeMassG() + pieceMassG(stack) > CHARGE_CAPACITY_G) return false;
        sulphideKinds[kind]++;
        sulphideCount++;
        setChanged();
        syncVisual();
        sync();
        return true;
    }

    public int getSulphideCount() {
        return sulphideCount;
    }

    /** 一锅料的份数：焙砂与生料都算。 */
    public int oreBatches() {
        return concentrateCount + sulphideCount;
    }

    /** 把生料按进炉时的样子还回去，不在"份数"上做文章。 */
    public List<ItemStack> drainSulphideStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        Item[] byKind = {ModItems.RAW_CHALCOPYRITE.get(), ModItems.CHALCOPYRITE_GRAIN.get(),
                ModItems.RAW_BORNITE.get(), ModItems.BORNITE_GRAIN.get(),
                ModItems.RAW_CHALCOCITE.get(), ModItems.CHALCOCITE_GRAIN.get(),
                ModItems.RAW_COVELLITE.get(), ModItems.COVELLITE_GRAIN.get(),
                ModItems.RAW_CUBANITE.get(), ModItems.CUBANITE_GRAIN.get()};
        for (int i = 0; i < sulphideKinds.length; i++) {
            if (sulphideKinds[i] > 0) {
                stacks.add(new ItemStack(byKind[i], sulphideKinds[i]));
                sulphideKinds[i] = 0;
            }
        }
        return stacks;
    }

    public boolean addTin(ItemStack stack) {
        int units = tinUnitsOf(stack);
        if (chargeMassG() + pieceMassG(stack) > CHARGE_CAPACITY_G) return false;
        int kind = tinKindOf(stack);
        if (kind >= 0 && kind < tinKinds.length) tinKinds[kind]++;
        tinCount += units;
        setChanged();
        sync();
        return true;
    }

    public boolean addLead() {
        if (chargeMassG() + 120 > CHARGE_CAPACITY_G) return false;
        leadCount++;
        setChanged();
        sync();
        return true;
    }

    public boolean addCharcoal() {
        if (charcoalCount >= MAX_CHARCOAL) return false;
        charcoalCount++;
        setChanged();
        sync();
        return true;
    }

    public boolean addFlux() {
        return addFlux(true);
    }

    public boolean addFlux(boolean lime) {
        if (chargeMassG() + 60 > CHARGE_CAPACITY_G) return false;
        if (fluxCount == 0) {
            fluxIsLime = lime;
        }
        fluxCount++;
        setChanged();
        sync();
        return true;
    }

    public boolean isFluxLime() {
        return fluxIsLime;
    }

    /** 铜粒只能放进坩埚里化（直接铺在炉底会被炭灰盖住、也聚不起来）。 */
    public boolean addPrill() {
        if (!hasCrucible || chargeMassG() + 10 > CHARGE_CAPACITY_G) return false;
        prillCount++;
        syncVisual();
        setChanged();
        sync();
        return true;
    }

    public int getPrillCount() {
        return prillCount;
    }

    /** 往埚里放冰铜：没有坩埚、或者埚里已经满了就放不进去。 */
    public boolean addMatte() {
        if (!hasCrucible || chargeMassG() + 200 > CHARGE_CAPACITY_G) return false;
        matteCount++;
        syncVisual();
        setChanged();
        sync();
        return true;
    }

    public int getMatteCount() {
        return matteCount;
    }

    /** 炉里还有没有没烧的料。 */
    public boolean hasCharge() {
        return concentrateCount > 0 || sulphideCount > 0 || tinCount > 0 || leadCount > 0
                || charcoalCount > 0 || fluxCount > 0 || prillCount > 0
                || copperIngotCount > 0 || matteCount > 0 || arsenicCount > 0 || scrapTotal() > 0
                || fragmentParts > 0 || fragmentGramG > 0;
    }

    /**
     * 火还有东西可炼吗：决定续不续炭、保温进不进度。
     * 铜粒单独走"重熔"那条路，所以不算在内；铜锭只有配上锡/铅/砷才值得开火。
     */
    private boolean hasSmeltableCharge() {
        // 只剩 1 单位锡也让它炼：够不上锭就出渣，但别让玩家看着它干烧不掉
        return concentrateCount > 0 || sulphideCount > 0 || matteCount > 0 || tinCount > 0 || leadCount > 0
                || scrapTotal() > 0 || fragmentParts > 0
                || (copperIngotCount > 0 && (tinCount > 0 || leadCount > 0 || arsenicCount > 0));
    }

    /**
     * 反悔了：把没点火之前放进去的料原样倒出来。
     * 返回的都是原物——放进什么就还什么，不会把颗粒折成碎块、把精锡砂折成粗砂。
     */
    public List<ItemStack> removeAllCharge() {
        List<ItemStack> spilled = new ArrayList<>();
        if (concentrateCount > 0) {
            spilled.add(new ItemStack(ModItems.ROASTED_COPPER_CONCENTRATE.get(), concentrateCount));
        }
        spilled.addAll(drainSulphideStacks());
        if (charcoalCount > 0) spilled.add(new ItemStack(Items.CHARCOAL, charcoalCount));
        if (fluxCount > 0) {
            spilled.add(fluxIsLime
                    ? new ItemStack(ModItems.QUICKLIME.get(), fluxCount)
                    : new ItemStack(Items.SAND, fluxCount));
        }
        if (prillCount > 0) spilled.add(new ItemStack(ModItems.COPPER_PRILL.get(), prillCount));
        if (matteCount > 0) spilled.add(new ItemStack(ModItems.COPPER_MATTE.get(), matteCount));
        spilled.addAll(drainTinStacks());
        if (leadCount > 0) {
            spilled.add(new ItemStack(ModItems.ROASTED_LEAD_CONCENTRATE.get(), leadCount));
        }
        if (copperIngotCount > 0) {
            spilled.add(new ItemStack(ModItems.CRUDE_COPPER_INGOT.get(), copperIngotCount));
        }
        spilled.addAll(drainArsenicStacks());
        spilled.addAll(takeScrapStacks());
        spilled.addAll(takeFragmentStacks());
        fragmentParts = 0;
        clearScrap();
        concentrateCount = 0;
        sulphideCount = 0;
        leadCount = 0;
        copperIngotCount = 0;
        charcoalCount = 0;
        fluxCount = 0;
        prillCount = 0;
        matteCount = 0;
        prillMeltTicks = 0;
        syncVisual();
        setChanged();
        sync();
        return spilled;
    }

    public boolean addCrucible() {
        if (hasCrucible) return false;
        setCrucible(true);
        return true;
    }

    /** 端出坩埚：坩埚里还压着的焙砂会被倒出来，返回倒出的份数（-1 表示本来就没有坩埚）。铜粒直接散落在地上。 */
    public int[] removeCrucible() {
        if (!hasCrucible) return null;
        int spilled = concentrateCount;
        int fluxSpilled = fluxCount;
        concentrateCount = 0;
        fluxCount = 0;
        if (sulphideCount > 0) {
            // 生料还没反应过，原样散在地上
            if (level != null && !level.isClientSide) {
                for (ItemStack stack : drainSulphideStacks()) {
                    Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                        worldPosition.getZ() + 0.5, stack);
                }
            } else {
                drainSulphideStacks();
            }
            sulphideCount = 0;
        }
        if (prillCount > 0 && level != null && !level.isClientSide) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                worldPosition.getZ() + 0.5, new ItemStack(ModItems.COPPER_PRILL.get(), prillCount));
        }
        prillCount = 0;
        prillMeltTicks = 0;
        if (matteCount > 0 && level != null && !level.isClientSide) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                worldPosition.getZ() + 0.5, new ItemStack(ModItems.COPPER_MATTE.get(), matteCount));
        }
        matteCount = 0;
        if (leadCount > 0 && level != null && !level.isClientSide) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                worldPosition.getZ() + 0.5, new ItemStack(ModItems.ROASTED_LEAD_CONCENTRATE.get(), leadCount));
        }
        leadCount = 0;
        if (tinCount > 0 && level != null && !level.isClientSide) {
            // 锡料按进炉时的种类还回去，不在"单位"上做文章
            for (ItemStack stack : drainTinStacks()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                    worldPosition.getZ() + 0.5, stack);
            }
        } else if (tinCount > 0) {
            drainTinStacks();
        }
        if (copperIngotCount > 0 && level != null && !level.isClientSide) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                worldPosition.getZ() + 0.5, new ItemStack(ModItems.CRUDE_COPPER_INGOT.get(), copperIngotCount));
        }
        copperIngotCount = 0;
        if (level != null && !level.isClientSide) {
            for (ItemStack stack : takeScrapStacks()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                    worldPosition.getZ() + 0.5, stack);
            }
        }
        if (arsenicCount > 0) {
            for (ItemStack stack : drainArsenicStacks()) {
                if (level != null && !level.isClientSide) {
                    Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                        worldPosition.getZ() + 0.5, stack);
                }
            }
        }
        setCrucible(false);
        return new int[]{spilled, fluxSpilled};
    }

    /** 坩埚的增减同时反映到方块外观上（炉口里能看见/看不见）。 */
    private void setCrucible(boolean value) {
        hasCrucible = value;
        syncVisual();
        setChanged();
        sync();
    }

    /** 把炉内的焙砂/木炭/熔剂/坩埚映射成方块状态（只留语义属性），料量走 BE 同步。 */
    public void syncVisual() {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(SmeltingFurnaceBlock.CRUCIBLE)) return;
        BlockState want = state
                .setValue(SmeltingFurnaceBlock.LIT, lit)
                .setValue(SmeltingFurnaceBlock.HEAT, heatLevel())
                .setValue(SmeltingFurnaceBlock.CRUCIBLE, hasCrucible);
        if (want != state) {
            level.setBlock(worldPosition, want, 3);
        }
        // 料量不进 blockstate，靠 BE 数据包告诉客户端；渲染器从 BE 读
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** 渲染器用的料量档位（0-4 / 0-2），跟 syncVisual 以前写进 blockstate 的算法一致。 */
    public int visualOreLevel() {
        return level4(concentrateCount + sulphideCount + copperIngotCount + arsenicCount
                + (tinCount + 1) / 2 + leadCount + fragmentParts + scrapTotal());
    }

    public int visualCharcoalLevel() {
        return level4(charcoalCount);
    }

    public int visualFluxLevel() {
        return level2(fluxCount);
    }

    public int visualPrillLevel() {
        return level2(prillCount);
    }

    public int visualMatteLevel() {
        return level2(matteCount);
    }

    /** 火色档位：只跟温度走。 */
    public int heatLevel() {
        if (!lit) return 0;
        // 阈值必须和 SmeltingFurnaceBlock.describeTemperature 一致，否则会出现"文字说暗红、模型还是大火"
        int level = temperature >= 1150 ? 3 : temperature >= 950 ? 2 : temperature >= 700 ? 1 : 0;
        // 炭快烧完了：火先暗下去，别等灭炉才换模型
        if (fuelTicks <= 100 && level > 0) {
            level--;
        }
        return level;
    }

    /** 1–8 份压成 0–4 级台阶。 */
    private static int level4(int count) {
        if (count <= 0) return 0;
        return Math.min(4, (count + 1) / 2);
    }

    private static int level2(int count) {
        if (count <= 0) return 0;
        return Math.min(2, (count + 3) / 4);
    }

    public long getLastBlowTick() {
        return lastBlowTick;
    }

    public boolean hasCrucible() {
        return hasCrucible;
    }

    public int getConcentrateCount() {
        return concentrateCount;
    }

    public int getCharcoalCount() {
        return charcoalCount;
    }

    public int getFluxCount() {
        return fluxCount;
    }

    public int getTinCount() {
        return tinCount;
    }

    public int getLeadCount() {
        return leadCount;
    }

    public int getArsenicCount() {
        return arsenicCount;
    }

    public int getCopperIngotCount() {
        return copperIngotCount;
    }

    public int getTemperature() {
        return temperature;
    }

    public boolean isLit() {
        return lit;
    }

    public boolean isWorking() {
        return lit && (concentrateCount > 0 || sulphideCount > 0 || copperIngotCount > 0 || arsenicCount > 0
                || tinCount > 0 || leadCount > 0 || prillCount >= PRILL_PER_INGOT
                || scrapTotal() > 0 || !molten.isEmpty() || matteCount > 0);
    }

    public boolean canLight() {
        return !lit && charcoalCount > 0
                && (concentrateCount > 0 || sulphideCount > 0 || copperIngotCount > 0 || arsenicCount > 0
                || tinCount > 0 || leadCount > 0 || prillCount >= PRILL_PER_INGOT || scrapTotal() > 0
                // 埚里已经有铜水或冰铜时也得能再点着：不然铲土压火以后就再也烧不热了
                || !molten.isEmpty() || matteCount > 0);
    }

    public void light() {
        if (!canLight()) return;
        lit = true;
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        hintedHalf = false;
        hintedWeak = false;
        hintedAlmost = false;
        hintedOverheat = false;
        syncVisual();
        // 点火声由调用方（SmeltingFurnaceBlock.ignite）放一次就够，这里不再重复
        hintNearby(level, worldPosition, "message.forgeborneodyssey.smelting.lit_hint");
        setChanged();
        sync();
    }

    /**
     * 铲土压火：把炭床摊开、压一层湿土，火就压住了。
     * 料和炉温都留着——这不是爆炉，也不是烧完，只是把火停了，回头添炭再点就能接着干。
     */
    public void douseWithShovel() {
        if (!lit) return;
        lit = false;
        fuelTicks = 0;
        syncVisual();
        setChanged();
        sync();
    }

    // ---------------------------------------------------------------- 鼓风

    /** 风口里接了鼓风皮囊没有。 */
    public boolean hasBellows() {
        BlockState state = getBlockState();
        return state.hasProperty(SmeltingFurnaceBlock.BELLOWS) && state.getValue(SmeltingFurnaceBlock.BELLOWS);
    }

    /**
     * 压一下皮囊：一口气顶十秒的风。史实里的风源就是皮橐，
     * 一压一放把风送进陶管——手停了，火就塌。
     */
    public void pumpBellows(Player player) {
        if (level == null || !lit) return;
        blowTicks = Math.max(blowTicks, BELLOWS_TAIL);
        if (level.getGameTime() - lastPumpAnimTick >= 20L) {
            lastPumpAnimTick = level.getGameTime();
            triggerAnim("fx", "pump");
        }
        if (level.getGameTime() - lastBlowTick >= 3L) {
            lastBlowTick = level.getGameTime();
            Direction vent = Direction.EAST;
            BlockState state = getBlockState();
            if (state.hasProperty(SmeltingFurnaceBlock.FACING)) {
                vent = state.getValue(SmeltingFurnaceBlock.FACING).getClockWise();
            }
            level.playSound(null, worldPosition, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS,
                    0.45F, 0.9F + level.random.nextFloat() * 0.15F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SMALL_FLAME,
                        worldPosition.getX() + 0.5D + vent.getStepX() * 0.42D,
                        worldPosition.getY() + 0.7D,
                        worldPosition.getZ() + 0.5D + vent.getStepZ() * 0.42D,
                        4, 0.1, 0.05, 0.1, 0.01);
            }
            player.causeFoodExhaustion(0.05F);
            setChanged();
        }
    }

    /** 这一炉按现有的熔剂能回收几成铜（自熔 0.5 → 熔剂足 1.0）。 */
    public float fluxRecovery(int batches) {
        int need = (Math.max(0, batches) + ORE_PER_FLUX - 1) / ORE_PER_FLUX;
        if (need <= 0) return 1F;
        if (fluxCount >= need) return 1F;
        return SELF_FLUX_RECOVERY + (1F - SELF_FLUX_RECOVERY) * (fluxCount / (float) need);
    }

    /**
     * 把可还原的份数拆成「聚得成锭的」和「黏在渣里只能扫成铜粒的」。
     * 熔剂不是门槛，只决定回收率：没熔剂也能出铜，只是损耗大。
     */
    public int[] splitYield(int reducible, int batches) {
        if (reducible <= 0) return new int[]{0, 0};
        int ingots = Math.min(reducible, Math.max(1, Math.round(reducible * fluxRecovery(batches))));
        return new int[]{ingots, reducible - ingots};
    }

    /** 吹管对着炉子吹一次：续一小阵鼓风，由 tick 每 5 tick 加一口温度。 */
    public void pumpBlow(Player player) {
        if (player.getCooldowns().isOnCooldown(ModItems.CERAMIC_BLOWPIPE.get())) {
            return;
        }
        if (level == null || !lit) return;
        // 一口气只顶五秒：风一停，火就塌回自燃那一档
        blowTicks = Math.max(blowTicks, BLOW_TAIL);
        if (level.getGameTime() - lastBlowTick >= 4L) {
            lastBlowTick = level.getGameTime();
            // 从鼓风口往炉膛里灌的那一股气（鼓风口在模型 +X 侧，面朝炉口时在玩家左手边）
            Direction vent = Direction.EAST;
            BlockState state = getBlockState();
            if (state.hasProperty(SmeltingFurnaceBlock.FACING)) {
                vent = state.getValue(SmeltingFurnaceBlock.FACING).getClockWise();
            }
            net.minecraft.world.phys.Vec3 gust = new net.minecraft.world.phys.Vec3(
                    -vent.getStepX(), 0.15D, -vent.getStepZ());
            com.lwx.forgeborneodyssey.network.ModMessages.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor.TRACKING_CHUNK.with(
                            () -> level.getChunkAt(worldPosition)),
                    new com.lwx.forgeborneodyssey.network.BlowpipeBurstPacket(
                            worldPosition.getX() + 0.5D + vent.getStepX() * 0.55D,
                            worldPosition.getY() + 0.45D,
                            worldPosition.getZ() + 0.5D + vent.getStepZ() * 0.55D, gust));
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SMALL_FLAME,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5,
                        3, 0.15, 0.05, 0.15, 0.01);
            }
            if (level.getGameTime() - lastBlowSoundTick >= 20L) {
                lastBlowSoundTick = level.getGameTime();
                level.playSound(null, worldPosition, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS,
                        0.28F, 1.75F + level.random.nextFloat() * 0.1F);
            }
            player.causeFoodExhaustion(0.1F);
            setChanged();
        }
    }

    /** 吹管吹进鼓风口的一口气（每 5 tick 一口，由 CeramicBlowpipeItem 驱动）。 */
    public boolean blowFromPipe(Player player) {
        if (level == null || !lit) return false;
        if (level.getGameTime() - lastBlowTick < 4L) return false;
        // 吹管对准鼓风口：续一阵几秒的风，由 tick 每 5 刻自己升温
        pumpBlow(player);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SMALL_FLAME,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.75, worldPosition.getZ() + 0.5,
                    2, 0.15, 0.05, 0.15, 0.01);
        }
        setChanged();
        sync();
        return true;
    }

    // ---------------------------------------------------------------- 火候与气氛

    /** 这一炉的还原温度：以埚里最难还原的那份料为准，铜最难。 */
    private int holdMin() {
        // 生料造锍要白热：硫和铁才肯跟铜抱成一坨沉下去
        if (sulphideCount > 0) return HOLD_MIN_MATTE;
        if (concentrateCount > 0 || copperIngotCount > 0 || arsenicCount > 0 || scrapTotal() > 0) {
            return HOLD_MIN_COPPER;
        }
        // 冰铜要吹炼，得先到白热
        if (matteCount > 0) return HOLD_MIN_MATTE;
        if (tinCount > 0) return HOLD_MIN_TIN;
        if (leadCount > 0) return HOLD_MIN_LEAD;
        return HOLD_MIN_COPPER;
    }

    /** 这一炉要保温多久：料越多，熬得越久；锡按单位算，一单位锡也是一份料。 */
    private int holdRequired() {
        return HOLD_BASE + HOLD_PER_BATCH * Math.max(1, chargeBatches());
    }

    /** 这一炉有几份料：铜焙砂、锡（按品位单位）、铅、回炉件各算一份。 */
    public int chargeBatches() {
        return concentrateCount + sulphideCount + matteCount + tinCount + leadCount + scrapTotal();
    }

    /** 这一炉预计要保温多少秒，给点火时的提示用。 */
    public int holdSeconds() {
        return Math.round(holdRequired() / 20F);
    }

    /** 炉子还烫：料一下去就已经在温度窗里，火候会走得很快，别照冷炉的节奏算。 */
    public boolean isAlreadyHot() {
        return temperature >= holdMin();
    }

    /** 锡料能出几块粗锡：两单位一块。 */
    public int tinIngotEstimate() {
        return tinCount / 2;
    }

    /**
     * 炭床薄了还在猛吹，鼓进去的气就是偏氧化的。
     * 火里没有足够的炭先把氧吃成 CO，埚口的氧化物就还原不了，已经化开的金属也会被烧回渣里。
     */
    public boolean oxidizingBlast() {
        return lit && blowTicks > 0 && charcoalCount < REDUCING_CHARCOAL;
    }

    /** 埚里是没精炼过的粗铜、火够热、炭床薄到还在还原（1~2 份）——这时候吹风是在除杂，不是在烧料。 */
    public boolean canRefineRoughCopper() {
        if (!lit || blowTicks <= 0 || !hasCrucible) return false;
        if (temperature < REFINE_MIN_TEMP) return false;
        if (charcoalCount < 1 || charcoalCount > REDUCING_CHARCOAL) return false;
        if (molten.isEmpty()) return false;
        if (!MoltenMetal.COPPER.equals(MoltenMetal.metalOf(molten.getFluid()))) return false;
        return MoltenMetal.alloyOf(molten.getFluid()).isEmpty();
    }

    /** 吹够时辰：铜里的铁硫成了渣，铜水更亮，但渣得撇，金属也有损耗。 */
    private void finishRefining(Level level, BlockPos pos) {
        int ingots = moltenIngots();
        if (ingots <= 0) {
            refineTicks = 0;
            return;
        }
        int keep = Math.max(1, ingots - Math.max(1, ingots / 8));
        molten.drain(Integer.MAX_VALUE, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        molten.fill(MoltenMetal.molten(MoltenMetal.COPPER, MoltenMetal.ALLOY_REFINED, keep * MoltenMetal.INGOT_MB),
                net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        // 吹炼从粗铜里撇走的只有铁硫，剩下这锅还是纯铜
        moltenCu = keep * MoltenMetal.INGOT_MB;
        moltenSn = 0;
        moltenPb = 0;
        moltenAs = 0;
        moltenPurity = MoltenMetal.REFINED_PURITY;
        moltenSlag += 2;
        refineTicks = 0;
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.refined");
        setChanged();
    }

    /** 白吹的代价：氧化性鼓风每累计 1000 刻，料就被烧回去一整成。 */
    private float oxidationLoss() {
        return Math.min(1F, oxidationTicks / 1000F);
    }

    /** 按比例算这一炉有几份料被氧化性鼓风烧掉了。 */
    private int oxidizedBatches(int batches) {
        return batches <= 0 ? 0 : Math.round(batches * oxidationLoss());
    }

    /** 保温窗口的总时长与归一化进度，给"火候到了几成"这类判断用。 */
    private float holdProgress() {
        int required = holdRequired();
        return required <= 0 ? 0F : Math.min(1F, holdTicks / (float) required);
    }

    // ---------------------------------------------------------------- GeckoLib

    /** 刚用营造图建好：启动一次建造动画，靠 BUILDING 让客户端跟着播。 */
    public void startBuild() {
        this.buildTicks = BUILD_TICKS;
        if (this.level != null && !this.level.isClientSide) {
            BlockState now = this.level.getBlockState(this.worldPosition);
            if (now.hasProperty(SmeltingFurnaceBlock.BUILDING) && !now.getValue(SmeltingFurnaceBlock.BUILDING)) {
                this.level.setBlock(this.worldPosition, now.setValue(SmeltingFurnaceBlock.BUILDING, true), 3);
            }
        }
        this.setChanged();
    }

    /**
     * 建造动画的配音：每 4 刻抹一下泥，每 12 刻把一层泥条按实一下。
     * 六层泥条不可能一层一声，按这个节奏铺就够了。
     */
    private void buildPhaseSounds(Level level, BlockPos pos) {
        int elapsed = BUILD_TICKS - buildTicks;
        if (elapsed <= 0) {
            return;
        }
        if (elapsed % 4 == 0) {
            // 越往上垒手抬得越高，音调跟着亮一点
            float pitch = 0.85F + 0.3F * (elapsed / (float) BUILD_TICKS)
                    + level.getRandom().nextFloat() * 0.06F;
            level.playSound(null, pos, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.45F, pitch);
        }
        if (elapsed % 12 == 0) {
            level.playSound(null, pos, SoundEvents.MUD_STEP, SoundSource.BLOCKS, 0.35F,
                    0.78F + level.getRandom().nextFloat() * 0.08F);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 建造动画：BUILDING 为真时从头播一次，播完停在静止姿势（末帧就是静姿）
        controllers.add(new AnimationController<>(this, "build", 0, state -> {
            BlockState st = getBlockState();
            if (st.hasProperty(SmeltingFurnaceBlock.BUILDING) && st.getValue(SmeltingFurnaceBlock.BUILDING)) {
                return state.setAndContinue(BUILD);
            }
            return PlayState.STOP;
        }));
        // 点火就循环烧：火苗骨头自己往上冒、收、再冒；熄火就停
        controllers.add(new AnimationController<>(this, "fire", 0, state -> {
            BlockState st = getBlockState();
            if (st.hasProperty(SmeltingFurnaceBlock.LIT) && st.getValue(SmeltingFurnaceBlock.LIT)) {
                return state.setAndContinue(FIRE);
            }
            return PlayState.STOP;
        }));
        // 压囊走触发式：服务端 triggerAnim 会发包给跟踪区块的客户端
        controllers.add(new AnimationController<>(this, "fx", 0, state -> PlayState.STOP)
                .triggerableAnim("pump", PUMP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---------------------------------------------------------------- tick

    public static void tick(Level level, BlockPos pos, BlockState state, SmeltingFurnaceBlockEntity furnace) {
        if (level.isClientSide) return;

        // 刚垒起来的这两秒多只走建造节奏：泥条一层层长出来，别的东西先不动
        if (furnace.buildTicks > 0) {
            furnace.buildPhaseSounds(level, pos);
            furnace.buildTicks--;
            if (furnace.buildTicks == 0) {
                BlockState now = level.getBlockState(pos);
                if (now.hasProperty(SmeltingFurnaceBlock.BUILDING) && now.getValue(SmeltingFurnaceBlock.BUILDING)) {
                    level.setBlock(pos, now.setValue(SmeltingFurnaceBlock.BUILDING, false), 3);
                }
                level.playSound(null, pos, SoundEvents.MUD_STEP, SoundSource.BLOCKS, 0.7F, 0.72F);
            }
        } else if (state.hasProperty(SmeltingFurnaceBlock.BUILDING) && state.getValue(SmeltingFurnaceBlock.BUILDING)) {
            // 读档/重上线把计数丢了：BUILDING 不能一直挂着，否则动画控制器永远以为在建
            level.setBlock(pos, state.setValue(SmeltingFurnaceBlock.BUILDING, false), 3);
        }

        // 读档/状态回填时把坩埚、炉内物料的外观补上
        furnace.syncVisual();

        if (!furnace.lit) {
            // 火一停，炉膛靠炉壁和炭床余烬慢慢凉：壁是湿泥抹的，热得像块砖，越到高温掉得越慢
            // 白热以上 0.5℃/秒（端埚有两分钟工夫），掉到 1000 以下 1℃/秒，冷透了才回到 2℃/秒
            int period = furnace.temperature > 1000 ? 40 : furnace.temperature > 500 ? 20 : 10;
            if (level.getGameTime() % period == 0 && furnace.temperature > 20) {
                furnace.temperature--;
            }
            furnace.syncVisual();
            return;
        }

        // 火苗交给粒子：炉膛里往上飘的小火、炭床爆火星，热起来以后口沿冒烟
        if (level instanceof ServerLevel serverLevel) {
            furnace.spawnFireParticles(serverLevel, pos);
        }
        furnace.flushHints(level, pos);

        if (furnace.fuelTicks <= 0) {
            // 炭床里还有炭就一直烧：什么时候停火是玩家拿铲子压的事，不再“炉里没料就自己灭”
            if (furnace.charcoalCount > 0) {
                furnace.charcoalCount--;
                furnace.fuelTicks = FUEL_TICKS;
            } else {
                furnace.burnOut(level, pos);
                return;
            }
        }
        furnace.fuelTicks--;

        // 鼓风：每 5 tick 把风带进烤炉（一口气只顶五秒）；炭多火更旺，能顶到会烧裂坩埚的白热
        if (furnace.blowTicks > 0) {
            if (level.getGameTime() % 5 == 0) {
                // 有没有皮囊，决定了能不能吹过铜的还原温度：嘴吹只能到锡的份上
                boolean bellows = furnace.hasBellows();
                int breath = (bellows ? PIPE_BREATH + 2 : PIPE_BREATH)
                        + (furnace.charcoalCount >= 3 ? RICH_FIRE_BONUS : 0);
                int cap = bellows ? MAX_TEMPERATURE : PIPE_TEMPERATURE_CAP;
                furnace.temperature = Math.min(cap, furnace.temperature + breath);
            }
            furnace.blowTicks--;
        }

        // 散热跟温差走：火越热散得越快，一直吹会稳在「橙黄」附近，不会一路冲过头把埚烧裂
        if (level.getGameTime() % 5 == 0 && furnace.temperature > NATURAL_TEMPERATURE) {
            int cool = Math.max(1, (furnace.temperature - NATURAL_TEMPERATURE) / COOLING_DIVISOR);
            furnace.temperature = Math.max(NATURAL_TEMPERATURE, furnace.temperature - cool);
        }

        // 白热只剩"别贪"的提醒：温度冲过 1250 会越攒越容易把坩埚烧裂（见 maybeCrackCrucible）
        if (furnace.temperature >= OVERHEAT_TEMPERATURE) {
            if (!furnace.hintedOverheat) {
                furnace.hintedOverheat = true;
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.overheat_warning");
            }
            furnace.overheatTicks = Math.min(2000, furnace.overheatTicks + 1);
        } else if (furnace.overheatTicks > 0) {
            furnace.overheatTicks--;
            if (furnace.temperature < OVERHEAT_TEMPERATURE - 80) {
                furnace.hintedOverheat = false;
            }
        }

        // 气氛：炭床薄了还在猛吹，火就是氧化的——氧化物还原不了，化开的金属也会被烧回渣里
        if (furnace.oxidizingBlast() && furnace.temperature >= furnace.holdMin()) {
            if (furnace.oxidationTicks == 0) {
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.oxidizing");
            }
            furnace.oxidationTicks++;
        } else if (furnace.oxidationTicks > 0 && level.getGameTime() % 20 == 0) {
            // 补上炭、收住风，还原气氛回来了，被氧化掉的那部分也慢慢回得来
            furnace.oxidationTicks--;
        }

        // 吸气：铜水擞在白热里，氧一点点吃进去（浇前得拿青枝捅一下）；火落了就慢慢静回去
        if (!furnace.molten.isEmpty() && furnace.temperature >= furnace.holdMin()) {
            if (level.getGameTime() % 20 == 0) {
                furnace.moltenOxide = Math.min(100, furnace.moltenOxide + 2);
            }
        } else if (furnace.moltenOxide > 0 && level.getGameTime() % 40 == 0) {
            furnace.moltenOxide--;
        }

        // 精炼：埚里是没吹过的粗铜时，把炭床收薄一点继续吹，铁硫被烧成渣浮上来。
        // 这是史料里的第 6 道工序——粗铜不能直接浇，得先吹干净
        if (furnace.canRefineRoughCopper()) {
            if (furnace.refineTicks == 0) {
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.refining");
            }
            furnace.refineTicks++;
            if (furnace.refineTicks >= REFINE_REQUIRED) {
                furnace.finishRefining(level, pos);
            }
        } else if (furnace.refineTicks > 0 && level.getGameTime() % 10 == 0) {
            furnace.refineTicks--;
        }

        boolean holding = furnace.hasSmeltableCharge();
        int holdMin = furnace.holdMin();
        int holdRequired = furnace.holdRequired();
        // 只要够热就算进了保温，没有上界：白热只是更容易把坩埚烧裂，不该把这一炉判死
        if (holding && furnace.temperature >= holdMin) {
            furnace.holdTicks++;
            if (furnace.holdTicks >= holdRequired) {
                furnace.smelt(level, pos);
                return;
            }
        } else if (furnace.holdTicks > 0 && level.getGameTime() % 10 == 0) {
            // 火掉下去不白干：保温进度只是慢慢退，歇口气再吹还能接上
            furnace.holdTicks--;
        }

        // 铜粒重熔：保温够了就化成铜水落进埚底——化的是水，不是凭空凹出一块固态锭
        if (furnace.prillCount >= PRILL_PER_INGOT && furnace.hasCrucible
                && furnace.temperature >= HOLD_MIN_COPPER) {
            furnace.prillMeltTicks++;
            if (furnace.prillMeltTicks >= PRILL_MELT_TICKS) {
                furnace.prillMeltTicks = 0;
                if (furnace.pourOrKeep(ModItems.CRUDE_COPPER_INGOT.get(), 1)) {
                    furnace.prillCount -= PRILL_PER_INGOT;
                    furnace.hintedPrillNoRoom = false;
                    level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS,
                            0.5F, 1.3F + level.random.nextFloat() * 0.2F);
                    furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.prills_pooled");
                    furnace.syncVisual();
                    furnace.setChanged();
                    furnace.sync();
                } else if (!furnace.hintedPrillNoRoom) {
                    // 埚里是别的金属、或者已经满了：铜粒化不进去，留在炉里，等玩家先浇掉一炉再说
                    furnace.hintedPrillNoRoom = true;
                    furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.prills_no_room");
                }
            }
        } else if (furnace.prillMeltTicks > 0) {
            furnace.prillMeltTicks = 0;
            if (furnace.prillCount < PRILL_PER_INGOT) furnace.hintedPrillNoRoom = false;
        }

        // 提示对铜、锡、铅、砷、回炉都一视同仁，否则锡铅炉子从头到尾一声不吭
        if (furnace.hasSmeltableCharge()) {
            if (furnace.temperature >= holdMin && !furnace.reachedHold) {
                furnace.reachedHold = true;
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.hold");
            } else if (furnace.temperature < holdMin - 120) {
                furnace.reachedHold = false;
            }
            if (!furnace.hintedHalf && furnace.holdTicks > holdRequired / 2) {
                furnace.hintedHalf = true;
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.pooling");
                // 报个准数：还差几秒，玩家才好决定要不要再加一块炭
                int left = Math.max(0, holdRequired - furnace.holdTicks);
                furnace.hintNearby(level, pos,
                        "message.forgeborneodyssey.smelting.hold_remaining", Math.round(left / 20F));
            }
            if (!furnace.hintedAlmost && furnace.holdTicks > holdRequired * 3 / 4) {
                furnace.hintedAlmost = true;
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.almost");
            }
            if (!furnace.hintedWeak && furnace.fuelTicks < FUEL_TICKS / 4
                    && furnace.temperature < holdMin) {
                furnace.hintedWeak = true;
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.weak");
            }
            // 炭床薄到还原气氛都没了：等到真要出料才说就晚了，火还烧着的时候就得讲
            if (furnace.hasCrucible && furnace.concentrateCount > 0
                    && furnace.charcoalCount < REDUCING_CHARCOAL
                    && level.getGameTime() - furnace.lastThinBedHint > 600L) {
                furnace.lastThinBedHint = level.getGameTime();
                furnace.hintNearby(level, pos, "message.forgeborneodyssey.smelting.thin_bed");
            }
        }

        if (level.getGameTime() % 40 == 0) {
            level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
                    0.4F, 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (level.getGameTime() % 20 == 0) {
            furnace.setChanged();
        }
        furnace.syncVisual();
    }

    /**
     * 炉膛里的火苗用粒子做：小火苗往上飘、炭床偶尔爆一颗火星，热到橙黄以后口沿冒烟。
     * 位置按炉膛内胆（5/16～11/16）取，别飘到炉壁外头去。
     */
    private void spawnFireParticles(ServerLevel level, BlockPos pos) {
        int heat = heatLevel();
        if (heat <= 0) return;
        long t = level.getGameTime();
        RandomSource rnd = level.random;
        int rate = heat >= 3 ? 1 : heat == 2 ? 2 : 4;
        if (t % rate == 0) {
            double x = pos.getX() + 0.34 + rnd.nextDouble() * 0.32;
            double z = pos.getZ() + 0.34 + rnd.nextDouble() * 0.32;
            double y = pos.getY() + 0.20 + rnd.nextDouble() * 0.42;
            int count = heat >= 3 ? 2 : 1;
            level.sendParticles(ParticleTypes.FLAME, x, y, z, count, 0.04, 0.07, 0.04, 0.008);
        }
        if (heat >= 2 && t % 23 == 0) {
            double x = pos.getX() + 0.38 + rnd.nextDouble() * 0.24;
            double z = pos.getZ() + 0.38 + rnd.nextDouble() * 0.24;
            level.sendParticles(ParticleTypes.LAVA, x, pos.getY() + 0.25, z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        if (heat >= 2 && t % 9 == 0) {
            level.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.76, pos.getZ() + 0.5, 1, 0.09, 0.02, 0.09, 0.003);
        }
        // 烧得最旺的时候，炉口上带一点飞灰
        if (heat >= 3 && t % 17 == 0) {
            level.sendParticles(ParticleTypes.ASH,
                    pos.getX() + 0.5, pos.getY() + 0.78, pos.getZ() + 0.5, 1, 0.12, 0.02, 0.12, 0.01);
        }
    }

    // ---------------------------------------------------------------- 结果

    /**
     * 配合金：配比自由，不判档。
     * 锡八成到一成二最韧，再多就发脆；铅让铜水好流但软；砷提硬度，代价是毒烟。
     * 这里只把投进去的料折成四样份数，成色好坏留给锭上的配比自己说。
     */
    /** 一炉产出上限：超出部分化不开，留在渣里。 */
    private int capIngots(Level level, BlockPos pos, int wanted) {
        if (wanted <= MAX_INGOTS_PER_HEAT) {
            return wanted;
        }
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_overfull");
        return MAX_INGOTS_PER_HEAT;
    }

    private void smeltAlloy(Level level, BlockPos pos) {
        // 纯回炉（埚里只有青铜件）：成分不变，只是回炉要烧掉一部分
        if (concentrateCount == 0 && copperIngotCount == 0 && tinCount == 0
                && leadCount == 0 && arsenicCount == 0) {
            remeltScrap(level, pos);
            return;
        }

        if (!hasCrucible) {
            // 没坩埚：料化不开，各自被灰吃掉；但回炉件本身就是金属，原样退回
            if (scrapTotal() > 0) {
                for (ItemStack stack : takeScrapStacks()) {
                    mergeInto(products, stack);
                }
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.scrap_returned");
            }
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_no_crucible");
            consumeAlloyCharge();
            finish(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.8F, 0.9F);
            return;
        }

        // 还原：被氧化性鼓风白吹掉的那几份焙砂还原不了，只能留在渣里
        int oreBurnt = oxidizedBatches(concentrateCount);
        int oreCopper = Math.max(0, concentrateCount - oreBurnt) + copperIngotCount + fragmentParts;

        // 回炉件按自己的配比折成四样份数：十块出七块，那七块里原先掺的锡铅砷也还在。
        // 新料与旧件就这么掺成一锅——一边投料一边搭回炉件，成色自然会往中间走。
        int[] oldMix = scrapMix();
        int oldMetal = scrapUsefulCopper();
        int copper = oreCopper + Math.round(oldMetal * oldMix[0] / 1000.0F);
        int tin = tinCount / 2 + Math.round(oldMetal * oldMix[1] / 1000.0F);
        int lead = leadCount + Math.round(oldMetal * oldMix[2] / 1000.0F);
        int arsenic = arsenicCount + Math.round(oldMetal * oldMix[3] / 1000.0F);
        int metal = copper + tin + lead + arsenic;

        // 砷过铜的一成五：这一锅只能烧成灰，只落一层渣（真实上限，古人也是整锅废掉）
        float arsenicShare = metal <= 0 ? 0F : arsenic / (float) metal;
        if (arsenicShare > 0.15F) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), Math.max(1, metal / 2)));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_arsenic_dead");
            maybeCrackCrucible(level, pos);
            consumeAlloyCharge();
            finish(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.8F, 0.7F);
            return;
        }

        // 砷下锅会冒毒烟：凑在炉边闻到蒜味的人，脑袋先发昏（真事，古人管这叫"砷烟"）
        if (arsenic > 0 && arsenicShare >= 0.02F) {
            for (Player near : level.getEntitiesOfClass(Player.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(5.0D))) {
                near.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.CONFUSION, 120, 0));
            }
        }

        // 有锡或有铅就是青铜，一样是这一种锭；没有就是红铜。
        // 早先按锡一成二、铅一成二分的三种锭取消了——配比是连续的一段，不是三只抽屉。
        boolean bronze = tin + lead > 0;
        net.minecraft.world.item.Item result = bronze
                ? ModItems.BRONZE_INGOT.get() : ModItems.CRUDE_COPPER_INGOT.get();

        // 产量按投入的金属份数走（锡和铅也出锭，不再白送）。
        // 熔剂只决定铜的回收率：自熔能回一半，熔剂补足了才是十成
        int[] spread = splitYield(copper, concentrateCount + copperIngotCount + fragmentParts + scrapTotal());
        int unfluxed = spread[1];
        int ingots = capIngots(level, pos, Math.max(0, metal - unfluxed));
        // 配比折成千分比：addMolten 只按份数之和归一，所以直接传份数就行
        int[] mix = AlloyMix.normalize(copper, tin, lead, arsenic);
        if (ingots > 0) {
            addMolten(result, ingots, 0, mix[0], mix[1], mix[2], mix[3]);
            raisePurity(MoltenMetal.ALLOY_PURITY);
        }
        hintMix(level, pos, mix);
        if (tinCount % 2 != 0) {
            // 单数品位凑不满一锭，剩下那半份进了渣——说清楚，别让人以为被吞了
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_remainder");
        }
        if (unfluxed > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), unfluxed));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_short_flux");
        }
        if (oreBurnt > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.oxidized_loss");
        }

        applyRemeltLoss(level, pos);
        maybeCrackCrucible(level, pos);
        consumeAlloyCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.15F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    12, 0.25, 0.1, 0.25, 0.0);
        }
    }

    /**
     * 纯回炉：青铜件重新化开，配比原样带过去，只是回炉有损耗——每十块烧掉三块（氧化、裹渣、粘埚壁）。
     * 混着新料一起炼时，才按"碎铜料"折成铜算，那时候锡铅砷跟着新料一起进成分本账。
     */
    private void remeltScrap(Level level, BlockPos pos) {
        if (!hasCrucible) {
            // 没坩埚：件本身没坏，只是化不开也聚不起来——原样退回，别白吞
            for (ItemStack stack : takeScrapStacks()) {
                mergeInto(products, stack);
            }
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_no_crucible");
            consumeAlloyCharge();
            finish(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.8F, 0.9F);
            return;
        }
        // 这一堆件化出来是什么金属，看它自己的配比：有锡有铅就是青铜，只剩铜的就是红铜
        int[] mix = scrapMix();
        net.minecraft.world.item.Item result = mix[1] + mix[2] > 0
                ? ModItems.BRONZE_INGOT.get() : ModItems.CRUDE_COPPER_INGOT.get();
        float keep = 0.7F * (1F - oxidationLoss());
        int kept = Math.round(scrapTotal() * keep);
        if (kept > 0) {
            // 回炉也是化成水，不是凭空变回几块锭：能进埚就进埚，进不得（型号不同/装不下）就原样留给玩家
            if (pourOrKeep(result, kept)) {
                // 灌成水的量按件数算，配比按千分比摊：锅里的成分就这样一炉一炉接下去
                addComposition(kept * MoltenMetal.INGOT_MB, mix[0], mix[1], mix[2], mix[3]);
            } else {
                ItemStack left = new ItemStack(ModItems.BRONZE_SCRAP.get(), kept);
                AlloyMix.set(left, mix);
                mergeInto(products, left);
            }
        }
        int lost = scrapTotal() - kept;
        if (lost > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), lost));
        }
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.scrap_remelted");
        applyRemeltLoss(level, pos);
        maybeCrackCrucible(level, pos);
        consumeAlloyCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.1F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    10, 0.25, 0.1, 0.25, 0.0);
        }
    }

    /**
     * 每过一道火，锅里就少一点东西：砷最爱跑（挥发掉两成）、铅氧化进渣（一成）、锡只带走一点（两分），
     * 铜基本不损。所以砷铜越熔越"干净"，也就是越熔越软——这是真事，不是配平的借口。
     */
    private void applyRemeltLoss(Level level, BlockPos pos) {
        if (moltenCu + moltenSn + moltenPb + moltenAs <= 0) return;
        boolean tookSomething = moltenAs > 0 || moltenPb > 0;
        moltenSn = Math.round(moltenSn * 0.98F);
        moltenPb = Math.round(moltenPb * 0.90F);
        moltenAs = Math.round(moltenAs * 0.80F);
        if (tookSomething) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.remelt_loss");
        }
    }

    /**
     * 一句成分叙述：只报百分比，不报"这算哪一档"——配比是连续的一段，没有档可报。
     */
    private void hintMix(Level level, BlockPos pos, int[] mix) {
        int total = Math.max(1, mix[0] + mix[1] + mix[2] + mix[3]);
        int tinPct = Math.round(mix[1] * 100.0F / total);
        int leadPct = Math.round(mix[2] * 100.0F / total);
        int asPct = Math.round(mix[3] * 100.0F / total);
        if (tinPct > 0 && leadPct > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_mix_tin_lead", tinPct, leadPct);
        } else if (tinPct > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_mix_tin", tinPct);
        } else if (leadPct > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_mix_lead", leadPct);
        } else {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_mix_copper");
        }
        // 有砷就把话挑明：这锅铜的烟里有蒜味，不是一句"杂质"能带过去的
        if (asPct >= 1) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_mix_arsenic", asPct);
        }
    }

    /** 炼锡：锡石是氧化物，木炭直接还原，不需要熔剂。 */
    private void smeltTin(Level level, BlockPos pos) {
        int units = tinCount;
        int ingots = units / 2;
        // 氧化性鼓风会把锡重新烧成锡石：白吹越久，出来的锡越少，剩下的进渣
        int burnt = oxidizedBatches(ingots);
        ingots -= burnt;
        int scoria = Math.max(1, units / 4 + burnt);
        if (hasCrucible) {
            if (ingots > 0) {
                addMolten(ModItems.CRUDE_TIN_INGOT.get(), ingots, 0, 0, ingots, 0, 0);
                raisePurity(MoltenMetal.TIN_PURITY);
                mergeInto(products, new ItemStack(ModItems.TIN_OXIDE_SCORIA.get(), scoria));
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_pooled");
                if (units % 2 != 0) {
                    // 单数品位凑不满一锭，剩下的那半份进了渣里，得说清楚
                    hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_remainder");
                }
            } else {
                // 料太少，只够烧出一层锡渣
                mergeInto(products, new ItemStack(ModItems.TIN_OXIDE_SCORIA.get(), 1));
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_too_little");
            }
        } else {
            // 没坩埚：锡被灰和炭末吃掉，只剩一层锡渣
            mergeInto(products, new ItemStack(ModItems.TIN_OXIDE_SCORIA.get(), Math.max(1, units / 2)));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_no_crucible");
        }
        if (burnt > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.oxidized_loss");
        }
        maybeCrackCrucible(level, pos);
        consumeTinCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.8F, 1.1F);
    }

    /** 炼铅：方铅矿焙砂熔点低，木炭一还原就沉在坩埚底。 */
    private void smeltLead(Level level, BlockPos pos) {
        int batches = leadCount;
        // 铅最容易还原，也最容易被吹回去：氧化性鼓风把一部分铅烧成铅烟飞掉
        int burnt = oxidizedBatches(batches);
        int ingots = batches - burnt;
        if (hasCrucible && ingots > 0) {
            addMolten(ModItems.CRUDE_LEAD_INGOT.get(), ingots, 0, 0, 0, ingots, 0);
            raisePurity(MoltenMetal.LEAD_PURITY);
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.lead_pooled");
        } else if (hasCrucible) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.oxidized_loss");
        } else {
            // 没坩埚：铅整个渗进炉底的灰里，什么也刮不出来
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.lead_no_crucible");
        }
        maybeCrackCrucible(level, pos);
        consumeLeadCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 0.9F);
    }

    /**
     * 吹炼：冰铜里是 Cu2S 和硫化铁，得靠氧化性鼓风把硫和铁烧掉，铜才落出来。
     * 三条缺一条都吹不成：炭床薄（氧化性气氛）、风猛、火到白热（{@link #HOLD_MIN_MATTE}）。
     */
    private void smeltMatte(Level level, BlockPos pos) {
        int matte = matteCount;
        if (matte <= 0) return;
        if (!oxidizingBlast()) {
            // 炭还厚、火是还原气氛：硫吹不掉，只会把冰铜继续烤着
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_need_blow");
            holdTicks = Math.max(0, holdTicks - holdRequired() / 4);
            return;
        }
        // 火太旺也不行：一千二百五以上铜水吸气、锌铅挥发，越吹越亏——等火落下来
        if (temperature > OVERHEAT_TEMPERATURE) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_too_hot");
            holdTicks = Math.max(0, holdTicks - holdRequired() / 4);
            return;
        }
        // 石英砂把氧化出来的铁造成硅酸铁渣：每两份冰铜要一份砂。砂不够（或只备了石灰），
        // 渣黏得扒不下来，铜夹在渣里收不回——这一吹就不算
        int sandNeed = (matte + 1) / 2;
        if (isFluxLime() || fluxCount < sandNeed) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_need_sand");
            holdTicks = Math.max(0, holdTicks - holdRequired() / 4);
            return;
        }
        fluxCount -= sandNeed;
        matteCount = 0;
        int copperOut = Math.max(1, matte * MATTE_COPPER_NUM / MATTE_COPPER_DEN);
        addMolten(ModItems.CRUDE_COPPER_INGOT.get(), copperOut, 0, copperOut, 0, 0, 0);
        raisePurity(MoltenMetal.BLOWN_PURITY);
        // 烧掉的硫铁和砂一起进渣：渣比原来那一坨冰铜还多
        int slagOut = matte + sandNeed;
        if (molten.isEmpty()) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), slagOut));
        } else {
            moltenSlag += slagOut;
        }
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_blown");
        if (maybeCrackCrucible(level, pos) && prillCount > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), prillCount));
            prillCount = 0;
            prillMeltTicks = 0;
        }
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.0F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    10, 0.25, 0.1, 0.25, 0.0);
        }
    }

    /**
     * 造锍：生硫化矿不焙烧直接进埚，硫把铜和铁抱在一起沉成冰铜——两火法的第一火。
     * 混进去的氧化料会被锍浴吞掉，所以这一炉不出铜，铜要等吹炼才落出来。
     */
    private void smeltSulphide(Level level, BlockPos pos) {
        int batches = concentrateCount + sulphideCount;
        if (tinCount > 0 || leadCount > 0) {
            // 锡铅在这一炉里没位置站：硫先把它们卷进渣了，直说不藏着
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.tin_lost_to_matte");
        }
        // 氧化性鼓风会先把矿里的硫烧掉一片：硫变成烟跑了，锍就少一截
        int burnt = oxidizedBatches(concentrateCount);
        int reducible = Math.max(0, batches - burnt);
        if (oxidizingBlast()) {
            reducible = Math.max(0, reducible - Math.min(sulphideCount, (sulphideCount + 2) / 3));
        }
        if (!hasCrucible) {
            // 没埚：锍散在渣里，扫出来只是铜粒
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), reducible));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_no_crucible");
            consumeCharge();
            finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.0F);
            return;
        }
        if (charcoalCount < 1) {
            // 炭见底：锍聚不起来，硫自己烧了
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), reducible));
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), batches));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_no_charcoal");
            consumeCharge();
            finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.0F);
            return;
        }
        // 熔剂决定这一炉能收多少进锍：自熔只回一半，熔剂补足才是十成
        int[] spread = splitYield(reducible, batches);
        int room = Math.max(0, MAX_MATTE - matteCount);
        int toMatte = Math.min(room, spread[0]);
        matteCount += toMatte;
        int leftover = spread[1] + (spread[0] - toMatte);
        if (spread[1] > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.flux_poor");
        }
        if (leftover > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), leftover));
        }
        if (molten.isEmpty()) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), batches));
        } else {
            moltenSlag += batches;
        }
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.matte_made");
        consumeCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.05F);
    }

    /** 炼成：坩埚里有铜，渣浮在上面。 */
    private void smelt(Level level, BlockPos pos) {
        // 埚里压着冰铜：这一炉先吹炼，把冰铜变成粗铜再说别的
        if (matteCount > 0) {
            smeltMatte(level, pos);
            return;
        }
        // 锅里压着生硫化矿：硫还在料里，这一火只到冰铜
        if (sulphideCount > 0) {
            smeltSulphide(level, pos);
            return;
        }
        // 铜和锡/铅/砷同锅 → 这是配合金，不是炼单质
        if ((tinCount > 0 || leadCount > 0 || arsenicCount > 0 || scrapTotal() > 0)
                && (concentrateCount > 0 || copperIngotCount > 0 || scrapTotal() > 0)) {
            smeltAlloy(level, pos);
            return;
        }
        if (tinCount > 0) {
            smeltTin(level, pos);
            return;
        }
        if (leadCount > 0) {
            smeltLead(level, pos);
            return;
        }
        int batches = concentrateCount;
        int ingots = 0;
        int prills = 0;
        // 被氧化性鼓风白吹掉的那几份：氧化物没还原，铜留在渣里，捞不回来
        int burnt = oxidizedBatches(batches);
        int reducible = Math.max(0, batches - burnt);

        // 炭床太薄，火就是明火直烧：氧化物还原不了，铜只能黏在渣里扫成粒
        if (hasCrucible && charcoalCount < REDUCING_CHARCOAL) {
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), reducible));
            if (molten.isEmpty()) {
                mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), batches));
            } else {
                moltenSlag += batches;
            }
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.not_reducing");
            consumeCharge();
            finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.05F);
            return;
        }

        if (!hasCrucible) {
            // 没坩埚，铜根本聚不起来，只能扫出铜粒
            prills = batches;
        } else {
            // 熔剂是提高回收率的，不是硬门槛：矿自带的脉石能自熔一点，
            // 熔剂补足了才十成；没被带走的铜黏在渣里，扫出来是铜粒，攒够还能回锅
            int[] spread = splitYield(reducible, batches);
            ingots = spread[0];
            prills = spread[1];
            if (prills > 0) {
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.flux_poor");
            }
        }

        int slag = batches;
        int fluxFull = (batches + ORE_PER_FLUX - 1) / ORE_PER_FLUX;
        if (fluxFull > 0 && fluxCount >= fluxFull * 2) {
            // 熔剂过量：渣多得像泥浆
            slag *= 2;
        }
        if (burnt > 0) {
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.oxidized_loss");
        }

        // 出料口里的东西不清空：之前化开的铜还在埚里，得让玩家一起端走
        if (ingots > 0) {
            addMolten(ModItems.CRUDE_COPPER_INGOT.get(), ingots, 0, ingots, 0, 0, 0);
            raisePurity(MoltenMetal.REDUCED_PURITY);
        }
        if (prills > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), prills));
        }
        // 渣浮在金属面上，得靠浇勺撇——没埚时根本聚不起金属，渣才直接进托盘
        if (molten.isEmpty()) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), slag));
        } else {
            moltenSlag += slag;
        }

        if (maybeCrackCrucible(level, pos) && prillCount > 0) {
            // 坩埚裂了，里面还没化开的铜粒跟着溅出来，不能凭空消失
            mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), prillCount));
            prillCount = 0;
            prillMeltTicks = 0;
        }

        consumeCharge();
        finish(level, pos, SoundEvents.LAVA_POP, 0.7F, 1.05F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    10, 0.25, 0.1, 0.25, 0.0);
        }
    }

    /** 木炭烧完了还没到温度：只出铜粒。 */
    private void burnOut(Level level, BlockPos pos) {
        // 配到一半火灭了：已经炼好的铜锭还能捞回来，但合金没成
        if ((tinCount > 0 || leadCount > 0 || arsenicCount > 0)
                && (concentrateCount > 0 || copperIngotCount > 0)) {
            int keep = copperIngotCount;
            if (keep > 0) {
                addMolten(ModItems.CRUDE_COPPER_INGOT.get(), keep, 0, keep, 0, 0, 0);
                raisePurity(scrapPurity > 0 ? scrapPurity : MoltenMetal.SCRAP_PURITY);
            }
            // 砷矿还没下锅，原样还回去
            for (ItemStack stack : drainArsenicStacks()) {
                mergeInto(products, stack);
            }
            // 回炉件也没化开：原样退回，别让火灭了就连件一起吞了
            if (scrapTotal() > 0) {
                for (ItemStack stack : takeScrapStacks()) {
                    mergeInto(products, stack);
                }
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.scrap_returned");
            }
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_went_out");
            consumeAlloyCharge();
            finish(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.9F, 0.8F);
            return;
        }
        if (tinCount > 0) {
            mergeInto(products, new ItemStack(ModItems.TIN_OXIDE_SCORIA.get(), Math.max(1, tinCount / 4)));
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.went_out");
            consumeTinCharge();
        }
        if (leadCount > 0) {
            float leadProgress = holdProgress();
            if (hasCrucible && leadProgress >= 0.6F) {
                // 炭尽火灭：铅已经凝在埚底了，不是凭空掉出一块铅锭，得连埚端出来浇
                addMolten(ModItems.CRUDE_LEAD_INGOT.get(), leadCount, 0, 0, 0, leadCount, 0);
                raisePurity(MoltenMetal.LEAD_PURITY);
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.lead_barely_pooled");
            } else if (hasCrucible) {
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.lead_went_out");
            } else {
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.lead_no_crucible");
            }
            consumeLeadCharge();
        }
        if (sulphideCount > 0) {
            // 火灭在造锍半道上：硫没烧尽、锍没聚起来——料还在，原样还你
            for (ItemStack stack : drainSulphideStacks()) {
                mergeInto(products, stack);
            }
            sulphideCount = 0;
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.sulphide_returned");
        }
        if (concentrateCount > 0) {
            float progress = holdProgress();
            // 渣量按料份数算：熔剂放得过量，渣会多得像泥浆（与正常出铜那条路同一本账）
            int slag = concentrateCount;
            int fluxFull = (concentrateCount + ORE_PER_FLUX - 1) / ORE_PER_FLUX;
            if (fluxFull > 0 && fluxCount >= fluxFull * 2) {
                slag *= 2;
            }
            if (hasCrucible && progress >= 0.6F) {
                // 炭烧完了，但已经烧到七七八八：这一炉勉强算成，只是铜的回收率照样看熔剂。
                // 铜是凝在埚里的，不能凭空变成一块锭掉出来——要端埚倒进锭模、等凉了再脱。
                int[] spread = splitYield(concentrateCount, concentrateCount);
                int ingots = spread[0];
                int prills = spread[1];
                addMolten(ModItems.CRUDE_COPPER_INGOT.get(), ingots, 0, ingots, 0, 0, 0);
                raisePurity(MoltenMetal.REDUCED_PURITY);
                if (prills > 0) {
                    mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), prills));
                }
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.barely_pooled");
            } else if (hasCrucible) {
                // 没烧到火候：铜还散在渣里，只能扫出铜粒
                mergeInto(products, new ItemStack(ModItems.COPPER_PRILL.get(), concentrateCount));
                hintNearby(level, pos, "message.forgeborneodyssey.smelting.went_out");
            }
            // 渣浮在金属面上：埚里有铜水就并进埚里的渣层，等端埚撇；没埚才直接进托盘
            if (molten.isEmpty()) {
                mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), slag));
            } else {
                moltenSlag += slag;
            }
            consumeCharge();
        }
        // 只有砷矿、没有铜：烧不出砷铜，原样退回去，别让它烂在炉里
        if (arsenicCount > 0) {
            for (ItemStack stack : drainArsenicStacks()) {
                mergeInto(products, stack);
            }
            hintNearby(level, pos, "message.forgeborneodyssey.smelting.alloy_went_out");
        }
        finish(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.9F, 0.8F);
    }

    /**
     * 埚裂：不看运气，只看这一炉在白热里熬了多久。平时不裂，熬得越久越容易裂。
     * 裂了以后一部分金属糊在炉底，凿下来就是炉瘤（砸开还能回收铜粒）。
     */
    private boolean maybeCrackCrucible(Level level, BlockPos pos) {
        if (!hasCrucible) return false;
        float chance = Math.min(0.35F, overheatTicks / 2000F);
        if (chance <= 0F || level.random.nextFloat() >= chance) return false;
        setCrucible(false);
        level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.8F, 0.7F);
        mergeInto(products, new ItemStack(ModItems.FURNACE_MASS.get(), 1));
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.crucible_cracked");
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    8, 0.25, 0.1, 0.25, 0.01);
        }
        return true;
    }

    /**
     * 锡料按进炉时的样子还回去：精锡砂还是精锡砂、粗砂还是粗砂、颗粒还是颗粒。
     * 边还边把账清掉，避免同一批料被还两次。
     */
    private List<ItemStack> drainTinStacks() {
        net.minecraft.world.item.Item[] byKind = {ModItems.CASSITERITE_CONCENTRATE.get(),
            ModItems.ROUGH_CASSITERITE_SAND.get(), ModItems.RAW_CASSITERITE.get(),
            ModItems.CRUDE_TIN_INGOT.get()};
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < tinKinds.length; i++) {
            if (tinKinds[i] > 0) {
                out.add(new ItemStack(byKind[i], tinKinds[i]));
                tinKinds[i] = 0;
            }
        }
        tinCount = 0;
        return out;
    }

    /** 砷料同理：颗粒还颗粒，碎块还碎块。 */
    private List<ItemStack> drainArsenicStacks() {
        net.minecraft.world.item.Item[] byKind = {ModItems.TENNANTITE_GRAIN.get(),
            ModItems.RAW_TENNANTITE.get()};
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < arsenicKinds.length; i++) {
            if (arsenicKinds[i] > 0) {
                out.add(new ItemStack(byKind[i], arsenicKinds[i]));
                arsenicKinds[i] = 0;
            }
        }
        arsenicCount = 0;
        return out;
    }

    /** 锡料按单位扣：先扣单单位的粗砂/碎块凑奇数，再扣两单位的精锡砂和粗锡锭。 */
    private void consumeTinUnits(int units) {
        int[] per = {2, 1, 1, 2};
        int left = Math.min(units, tinCount);
        while (left > 0) {
            int pick = -1;
            if (left % 2 == 1) {
                for (int i = 0; i < tinKinds.length; i++) {
                    if (per[i] == 1 && tinKinds[i] > 0) {
                        pick = i;
                        break;
                    }
                }
            }
            if (pick < 0) {
                for (int i = 0; i < tinKinds.length; i++) {
                    if (tinKinds[i] > 0 && per[i] <= left) {
                        pick = i;
                        break;
                    }
                }
            }
            if (pick < 0) break;
            tinKinds[pick]--;
            left -= per[pick];
        }
        recalcTinUnits();
    }

    private void recalcTinUnits() {
        int[] per = {2, 1, 1, 2};
        tinCount = 0;
        for (int i = 0; i < tinKinds.length; i++) {
            tinCount += tinKinds[i] * per[i];
        }
    }

    private void hintNearby(Level level, BlockPos pos, String key, Object... args) {
        // 一炉结算时往往几条提示同时到（氧化、熔剂不够、合金成色、化开），排队一秒一条地吐
        Component line = Component.translatable(key, args);
        if (!hintQueue.isEmpty() && hintQueue.peekLast().getString().equals(line.getString())) return;
        hintQueue.addLast(line);
        while (hintQueue.size() > 6) hintQueue.pollFirst();
    }

    /** 排队里的提示每秒吐一条，玩家来得及看完。 */
    private void flushHints(Level level, BlockPos pos) {
        if (hintQueue.isEmpty()) return;
        if (hintDelay > 0) {
            hintDelay--;
            return;
        }
        Component line = hintQueue.pollFirst();
        hintDelay = 20;
        for (Player player : level.getEntitiesOfClass(Player.class,
                new net.minecraft.world.phys.AABB(pos).inflate(8.0))) {
            // 走聊天框而不是物品栏上方的小字：熔炼的反馈都在几秒之后，小字一闪就错过
            player.displayClientMessage(line, false);
        }
    }

    /** 合金烧成：铜、锡、铅、砷一起走掉。 */
    private void consumeAlloyCharge() {
        // 合金化也要吃熔剂：按四份铜一份算，剩下的留在炉里（别再白白清空）
        int copperUsed = concentrateCount + copperIngotCount;
        int fluxUsed = (copperUsed + ORE_PER_FLUX - 1) / ORE_PER_FLUX;
        fluxCount = Math.max(0, fluxCount - Math.min(fluxCount, fluxUsed));
        concentrateCount = 0;
        copperIngotCount = 0;
        fragmentParts = 0;
        fragmentGramG = 0;
        clearScrap();
        // 锡按两单位一锭算，单出来的那一单位留在炉里，不白吃
        consumeTinUnits(tinCount - tinCount % 2);
        leadCount = 0;
        java.util.Arrays.fill(arsenicKinds, 0);
        arsenicCount = 0;
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        hintedHalf = false;
        hintedWeak = false;
        hintedAlmost = false;
        hintedOverheat = false;
        syncVisual();
        setChanged();
        sync();
    }

    /** 炼完一炉锡：只清锡砂和保温进度，坩埚里剩下的铜焙砂、熔剂和木炭都留着。 */
    private void consumeTinCharge() {
        drainTinStacks();
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        hintedHalf = false;
        hintedWeak = false;
        hintedAlmost = false;
        hintedOverheat = false;
    }

    /** 炼完一炉铅：只清铅焙砂和保温进度。 */
    private void consumeLeadCharge() {
        leadCount = 0;
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        hintedHalf = false;
        hintedWeak = false;
        hintedAlmost = false;
        hintedOverheat = false;
    }

    private void consumeCharge() {
        concentrateCount = 0;
        sulphideCount = 0;
        java.util.Arrays.fill(sulphideKinds, 0);
        drainTinStacks();
        leadCount = 0;
        java.util.Arrays.fill(arsenicKinds, 0);
        arsenicCount = 0;
        clearScrap();
        // 熔剂跟着渣一起走掉了，不能留在炉里
        fluxCount = 0;
        holdTicks = 0;
        overheatTicks = 0;
        oxidationTicks = 0;
        reachedHold = false;
        hintedHalf = false;
        hintedWeak = false;
        hintedAlmost = false;
        hintedOverheat = false;
    }

    private void finish(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        // 一炉炼成不等于该熄火：炉膛里还压着炭，火就接着烧下去——
        // 想让它停下来，是玩家拿铲子往火口压土（douseWithShovel），不是烧完一炉自己灭
        if (charcoalCount > 0) {
            lit = true;
            fuelTicks = Math.max(fuelTicks, FUEL_TICKS);
        } else {
            lit = false;
            fuelTicks = 0;
        }
        hintedMolten = false;
        temperature = Math.min(temperature, NATURAL_TEMPERATURE);
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
        syncVisual();
        setChanged();
        sync();
    }

    private static void mergeInto(List<ItemStack> list, ItemStack stack) {
        for (ItemStack existing : list) {
            if (ItemStack.isSameItemSameTags(existing, stack) && existing.getCount() + stack.getCount() <= 64) {
                existing.grow(stack.getCount());
                return;
            }
        }
        list.add(stack);
    }

    // ---------------------------------------------------------------- 出料

    public List<ItemStack> takeProducts() {
        List<ItemStack> result = new ArrayList<>(products);
        products.clear();
        setChanged();
        return result;
    }

    public boolean hasProducts() {
        return !products.isEmpty();
    }

    // ---------------------------------------------------------------- 埚里的熔融金属

    public boolean hasMolten() {
        return !molten.isEmpty();
    }

    public FluidStack getMoltenFluid() {
        return molten.getFluid();
    }

    public int getMoltenSlag() {
        return moltenSlag;
    }

    /** 埚里能浇出几锭。 */
    public int moltenIngots() {
        return molten.getFluidAmount() / MoltenMetal.INGOT_MB;
    }

    /**
     * 出炉的金属灌进埚里（真流体），装不下的部分才算进渣里。
     */
    private void addMolten(Item result, int ingots, int slag) {
        addMolten(result, ingots, slag, 0, 0, 0, 0);
    }

    /**
     * 同上，并记下这一锅的成分：cu/sn/pb/as 按这一炉投入的金属份数给，
     * 悬停提示靠它算百分比（成色名分不出铜锡铅各占几成）。
     */
    private void addMolten(Item result, int ingots, int slag, int cu, int sn, int pb, int as) {
        if (ingots <= 0) return;
        String[] metalAlloy = metalAndAlloyOf(result);
        FluidStack stack = MoltenMetal.molten(metalAlloy[0], metalAlloy[1], ingots * MoltenMetal.INGOT_MB);
        int filled = molten.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (filled > 0) addComposition(filled, cu, sn, pb, as);
        int left = stack.getAmount() - filled;
        if (left > 0) {
            mergeInto(products, new ItemStack(ModItems.COPPER_SLAG.get(), Math.max(1, left / MoltenMetal.INGOT_MB)));
        }
        if (slag > 0) moltenSlag += slag;
        // 料刚化成水的这一刻才提示一次：金属在埚里，得连埚端出去浇，而不是等它自己变成锭
        // 一滴没灌进去（埚里是别的金属或已满）就别报「全化了」，否则玩家端出空埚还以为被骗了
        if (filled > 0 && !hintedMolten && level != null) {
            hintedMolten = true;
            hintNearby(level, worldPosition, "message.forgeborneodyssey.smelting.molten_ready");
        }
        setChanged();
    }

    /** 按「这一次真灌进去多少 mB」把投入的金属份数折算成成分，累进埚里那锅。 */
    private void addComposition(int filledMb, int cu, int sn, int pb, int as) {
        int total = cu + sn + pb + as;
        if (total <= 0) return;
        moltenCu += cu * filledMb / total;
        moltenSn += sn * filledMb / total;
        moltenPb += pb * filledMb / total;
        moltenAs += as * filledMb / total;
    }

    /**
     * 纯度只往上抬，不往下压：一炉料分几次灌进来，取最干净的一路作数。
     * 焙砂还原的八成多，吹炼过的九成四，精炼过的九成九——先后顺序反过来也一样。
     */
    private void raisePurity(int purity) {
        if (purity > moltenPurity) moltenPurity = purity;
    }

    /**
     * 回炉用：能进埚就化成水（同一种金属、装得下），进不得就返回 false 让调用方原样留着。
     */
    private boolean pourOrKeep(Item result, int ingots) {
        if (ingots <= 0) return true;
        String[] metalAlloy = metalAndAlloyOf(result);
        FluidStack want = MoltenMetal.molten(metalAlloy[0], metalAlloy[1], ingots * MoltenMetal.INGOT_MB);
        if (!molten.isEmpty() && !molten.getFluid().getFluid().isSame(want.getFluid())) return false;
        if (molten.getFluidAmount() + want.getAmount() > molten.getCapacity()) return false;
        molten.fill(want, IFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return true;
    }

    /** 锭种 → {金属, 成色}。成色空串表示不是合金。 */
    private static String[] metalAndAlloyOf(Item result) {
        if (result == ModItems.BRONZE_INGOT.get()) {
            return new String[]{MoltenMetal.BRONZE, MoltenMetal.ALLOY_BRONZE};
        }
        if (result == ModItems.CRUDE_TIN_INGOT.get()) {
            return new String[]{MoltenMetal.TIN, ""};
        }
        if (result == ModItems.CRUDE_LEAD_INGOT.get()) {
            return new String[]{MoltenMetal.LEAD, ""};
        }
        return new String[]{MoltenMetal.COPPER, ""};
    }

    /** 撇一勺渣出去，返回撇到了没有。 */
    public boolean skimSlag() {
        if (molten.isEmpty() || moltenSlag <= 0) return false;
        moltenSlag--;
        setChanged();
        return true;
    }

    /**
     * 把埚端出来：一只带着满埚金属的埚。没有金属时就是空埚。
     */
    public ItemStack takeMoltenCrucible() {
        ItemStack stack = new ItemStack(ModItems.GRAY_CRUCIBLE.get());
        if (molten.isEmpty() && matteCount <= 0 && moltenSlag <= 0) return stack;
        FluidStack fluid = molten.getFluid().copy();
        boolean hadMetal = !molten.isEmpty();
        if (hadMetal) {
            MoltenMetal.setMolten(stack, fluid);
            // 成分跟着埚一起走：悬停提示要报「铜多少、锡多少」
            MoltenMetal.setComposition(stack, moltenCu, moltenSn, moltenPb, moltenAs);
            MoltenMetal.setOxide(stack, moltenOxide);
            AlloyMix.setPurity(stack, moltenPurity);
            molten.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            moltenOxide = 0;
            moltenPurity = 0;
        }
        // 三层一起端走：倒的时候靠密度自己分层下来（渣→冰铜→铜）
        MoltenMetal.setMatte(stack, matteCount * MoltenMetal.MATTE_MB);
        MoltenMetal.setSlag(stack, moltenSlag);
        MoltenMetal.setTemp(stack, Math.max(temperature,
                hadMetal ? moltenMeltingPoint() + 20 : 1200));
        moltenSlag = 0;
        moltenCu = 0;
        moltenSn = 0;
        moltenPb = 0;
        moltenAs = 0;
        matteCount = 0;
        setChanged();
        return stack;
    }

    /**
     * 青枝捅铜水（poling）：枝里的碳把铜水吸进去的氧还原掉，翻一阵白烟，气孔就没那么多了。
     * 返回：0 捅成，1 埚里没铜水，2 火不够、铜水已经凝了，3 这锅本来就静。
     */
    public int pollMolten(Level level, BlockPos pos) {
        if (!hasCrucible || molten.isEmpty()) return 1;
        if (temperature < moltenMeltingPoint() + 20) return 2;
        if (moltenOxide <= 0) return 3;
        moltenOxide = 0;
        hintNearby(level, pos, "message.forgeborneodyssey.smelting.polled");
        setChanged();
        return 0;
    }

    /** 铜水里吸的气多重：给提示与浇注看。 */
    public int getMoltenOxide() {
        return moltenOxide;
    }

    /** 埚里这一锅的熔点：铜合金按配比算（锡多熔点低），锡铅按金属。 */
    public int moltenMeltingPoint() {
        if (molten.isEmpty()) return MoltenMetal.meltingPoint(MoltenMetal.COPPER);
        if (!MoltenMetal.isCopperFamily(molten.getFluid())) return MoltenMetal.meltingPoint(molten.getFluid());
        return AlloyMix.meltingPoint(new int[]{moltenCu, moltenSn, moltenPb, moltenAs});
    }

    /** 埚里那锅的配比（铜锡铅砷，炉子自己的账）。 */
    public int[] getMoltenComposition() {
        return new int[]{moltenCu, moltenSn, moltenPb, moltenAs};
    }

    /** 埚里那锅的纯度。 */
    public int getMoltenPurity() {
        return moltenPurity;
    }

    /** 只把埚取走，炉里别的原样留着：热埚里只有金属液体，未化开的料与成品不跟着出来。 */
    public void detachCrucible() {
        if (hasCrucible) setCrucible(false);
    }

    /** 把一只带着凉金属的坩埚放回炉里重新化开。 */
    public boolean absorbMolten(ItemStack crucible) {
        FluidStack fluid = MoltenMetal.getMolten(crucible);
        int matteMb = MoltenMetal.getMatte(crucible);
        if (fluid.isEmpty() && matteMb <= 0) return false;
        boolean took = false;
        if (!fluid.isEmpty()) {
            int filled = molten.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                // 成分按真吸进去的那一截折算（埚里有异种金属或装不下时只收一部分）
                int[] parts = MoltenMetal.getComposition(crucible);
                int ratio = Math.max(1, fluid.getAmount());
                moltenCu += parts[0] * filled / ratio;
                moltenSn += parts[1] * filled / ratio;
                moltenPb += parts[2] * filled / ratio;
                moltenAs += parts[3] * filled / ratio;
                MoltenMetal.drainMolten(crucible, filled);
                // 吸气账跟着铜水一起回来
                moltenOxide = Math.max(moltenOxide, MoltenMetal.getOxide(crucible));
                // 纯度账跟着铜水一起回来
                moltenPurity = Math.max(moltenPurity, AlloyMix.getPurity(crucible));
                took = true;
            }
        }
        // 冰铜整份收回去：一份 80 mB，不够一份的零头留在埚里
        if (matteMb > 0) {
            int units = matteMb / MoltenMetal.MATTE_MB;
            if (units > 0) {
                matteCount = Math.min(MAX_MATTE, matteCount + units);
                MoltenMetal.setMatte(crucible, matteMb - units * MoltenMetal.MATTE_MB);
                took = true;
            }
        }
        if (!took) return false;
        moltenSlag += MoltenMetal.getSlag(crucible);
        MoltenMetal.setSlag(crucible, 0);
        temperature = Math.max(temperature, MoltenMetal.getTemp(crucible));
        setChanged();
        sync();
        return true;
    }

    /** 埚里还有没有能浇的青铜（真流体，只看埚里那锅金属）。 */
    public boolean hasCastableBronze() {
        if (molten.isEmpty()) return false;
        String metal = MoltenMetal.metalOf(molten.getFluid());
        return MoltenMetal.BRONZE.equals(metal) || MoltenMetal.COPPER.equals(metal);
    }














    /** 是不是该提醒玩家"别再吹了"。 */
    public boolean isOverheating() {
        return lit && temperature >= OVERHEAT_TEMPERATURE;
    }

    public void dropContents() {
        if (level == null || level.isClientSide) return;
        List<ItemStack> drops = new ArrayList<>(products);
        products.clear();
        if (concentrateCount > 0) {
            drops.add(new ItemStack(ModItems.ROASTED_COPPER_CONCENTRATE.get(), concentrateCount));
            concentrateCount = 0;
        }
        drops.addAll(drainSulphideStacks());
        sulphideCount = 0;
        if (charcoalCount > 0) {
            drops.add(new ItemStack(Items.CHARCOAL, charcoalCount));
            charcoalCount = 0;
        }
        if (fluxCount > 0) {
            // 放进去的是沙子就还沙子，别一律变成生石灰
            drops.add(fluxIsLime
                    ? new ItemStack(ModItems.QUICKLIME.get(), fluxCount)
                    : new ItemStack(Items.SAND, fluxCount));
            fluxCount = 0;
        }
        if (prillCount > 0) {
            drops.add(new ItemStack(ModItems.COPPER_PRILL.get(), prillCount));
            prillCount = 0;
        }
        drops.addAll(drainTinStacks());
        if (leadCount > 0) {
            drops.add(new ItemStack(ModItems.ROASTED_LEAD_CONCENTRATE.get(), leadCount));
            leadCount = 0;
        }
        drops.addAll(takeScrapStacks());
        drops.addAll(takeFragmentStacks());
        fragmentParts = 0;
        if (copperIngotCount > 0) {
            drops.add(new ItemStack(ModItems.CRUDE_COPPER_INGOT.get(), copperIngotCount));
            copperIngotCount = 0;
        }
        drops.addAll(drainArsenicStacks());
        if (hasCrucible) {
            // 埚里还有金属的话，掉的得是装着满埚金属的那一只
            drops.add(takeMoltenCrucible());
            hasCrucible = false;
        }
        for (ItemStack stack : drops) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.4, worldPosition.getZ() + 0.5, stack);
        }
    }

    // ---------------------------------------------------------------- 同步/NBT

    private void sync() {
        if (level == null) return;
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 3);
        setChanged();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Concentrate", concentrateCount);
        tag.putInt("Sulphide", sulphideCount);
        tag.putIntArray("SulphideKinds", sulphideKinds);
        tag.putInt("Tin", tinCount);
        tag.putInt("Lead", leadCount);
        tag.putInt("CopperIngot", copperIngotCount);
        tag.putInt("FragmentG", fragmentGramG);
        tag.putInt("FragmentParts", fragmentParts);
        tag.putInt("Arsenic", arsenicCount);
        tag.putIntArray("TinKinds", tinKinds);
        tag.putIntArray("ArsenicKinds", arsenicKinds);
        tag.putInt("ScrapCount", scrapCount);
        tag.putInt("ScrapCu", scrapCu);
        tag.putInt("ScrapSn", scrapSn);
        tag.putInt("ScrapPb", scrapPb);
        tag.putInt("ScrapAs", scrapAs);
        tag.putInt("ScrapPurity", scrapPurity);
        tag.putInt("Charcoal", charcoalCount);
        tag.putInt("Flux", fluxCount);
        tag.putInt("Prill", prillCount);
        tag.putInt("Matte", matteCount);
        tag.putInt("PrillMeltTicks", prillMeltTicks);
        tag.putBoolean("FluxLime", fluxIsLime);
        tag.putBoolean("Crucible", hasCrucible);
        tag.putInt("Temperature", temperature);
        tag.putInt("FuelTicks", fuelTicks);
        tag.putInt("HoldTicks", holdTicks);
        tag.putInt("OverheatTicks", overheatTicks);
        tag.putInt("OxidationTicks", oxidationTicks);
        tag.putInt("RefineTicks", refineTicks);
        tag.putInt("BlowTicks", blowTicks);
        tag.putBoolean("Lit", lit);
        tag.put("Molten", molten.writeToNBT(new CompoundTag()));
        tag.putInt("MoltenSlag", moltenSlag);
        tag.putInt("MoltenCu", moltenCu);
        tag.putInt("MoltenSn", moltenSn);
        tag.putInt("MoltenPb", moltenPb);
        tag.putInt("MoltenAs", moltenAs);
        tag.putInt("MoltenOxide", moltenOxide);
        tag.putInt("MoltenPurity", moltenPurity);
        ListTag list = new ListTag();
        for (ItemStack stack : products) {
            list.add(stack.save(new CompoundTag()));
        }
        tag.put("Products", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        concentrateCount = tag.getInt("Concentrate");
        sulphideCount = tag.getInt("Sulphide");
        int[] sulphideSaved = tag.getIntArray("SulphideKinds");
        java.util.Arrays.fill(sulphideKinds, 0);
        if (sulphideSaved.length == sulphideKinds.length) {
            System.arraycopy(sulphideSaved, 0, sulphideKinds, 0, sulphideKinds.length);
        }
        tinCount = tag.getInt("Tin");
        leadCount = tag.getInt("Lead");
        copperIngotCount = tag.getInt("CopperIngot");
        fragmentGramG = tag.getInt("FragmentG");
        fragmentParts = tag.getInt("FragmentParts");
        matteCount = tag.getInt("Matte");
        arsenicCount = tag.getInt("Arsenic");
        clearScrap();
        if (tag.contains("ScrapCount")) {
            scrapCount = tag.getInt("ScrapCount");
            scrapCu = tag.getInt("ScrapCu");
            scrapSn = tag.getInt("ScrapSn");
            scrapPb = tag.getInt("ScrapPb");
            scrapAs = tag.getInt("ScrapAs");
            scrapPurity = tag.getInt("ScrapPurity");
        } else {
            int[] scrap = tag.getIntArray("Scrap");
            // 老存档记的是"脆青铜/铅青铜/砷铜各几块"：按那三种锭当年的典型配比折成成分本账。
            // 块头还是块头，只是不再分名字，一律当青铜废料回炉。
            int[][] legacyMix = {{900, 100, 0, 0}, {850, 150, 0, 0}, {800, 0, 200, 0}, {960, 0, 0, 40}};
            for (int i = 0; i < Math.min(scrap.length, legacyMix.length); i++) {
                int n = Math.max(0, scrap[i]);
                if (n <= 0) continue;
                scrapCount += n;
                scrapCu += legacyMix[i][0] * n;
                scrapSn += legacyMix[i][1] * n;
                scrapPb += legacyMix[i][2] * n;
                scrapAs += legacyMix[i][3] * n;
            }
        }
        java.util.Arrays.fill(tinKinds, 0);
        int[] tinSaved = tag.getIntArray("TinKinds");
        if (tinSaved.length > 0) {
            for (int i = 0; i < Math.min(tinSaved.length, tinKinds.length); i++) {
                tinKinds[i] = Math.max(0, tinSaved[i]);
            }
        } else if (tinCount > 0) {
            // 老存档没记种类：按旧规矩"两单位一块精锡砂、零头粗砂"补回来
            tinKinds[0] = tinCount / 2;
            tinKinds[1] = tinCount % 2;
        }
        if (tinSaved.length > 0) {
            // 以种类明细为准重算品位单位，避免明细和总数各说各话
            recalcTinUnits();
        }
        java.util.Arrays.fill(arsenicKinds, 0);
        int[] arsenicSaved = tag.getIntArray("ArsenicKinds");
        if (arsenicSaved.length > 0) {
            for (int i = 0; i < Math.min(arsenicSaved.length, arsenicKinds.length); i++) {
                arsenicKinds[i] = Math.max(0, arsenicSaved[i]);
            }
        } else if (arsenicCount > 0) {
            // 老存档只记了一个布尔：true 当颗粒、false 当碎块
            if (tag.contains("ArsenicGrain") && !tag.getBoolean("ArsenicGrain")) {
                arsenicKinds[1] = arsenicCount;
            } else {
                arsenicKinds[0] = arsenicCount;
            }
        }
        charcoalCount = tag.getInt("Charcoal");
        fluxCount = tag.getInt("Flux");
        prillCount = tag.getInt("Prill");
        prillMeltTicks = tag.getInt("PrillMeltTicks");
        fluxIsLime = !tag.contains("FluxLime") || tag.getBoolean("FluxLime");
        hasCrucible = tag.getBoolean("Crucible");
        temperature = tag.getInt("Temperature");
        fuelTicks = tag.getInt("FuelTicks");
        blowTicks = tag.getInt("BlowTicks");
        holdTicks = tag.getInt("HoldTicks");
        overheatTicks = tag.getInt("OverheatTicks");
        oxidationTicks = tag.getInt("OxidationTicks");
        lit = tag.getBoolean("Lit");
        // 提示标记不落盘：读档后按当前进度重新判断，别把已经念过的提示再念一遍
        reachedHold = holdTicks > 0;
        hintedHalf = holdTicks > holdRequired() / 2;
        hintedWeak = false;
        hintedAlmost = holdTicks > holdRequired() * 3 / 4;
        hintedOverheat = overheatTicks > 0;
        products.clear();
        ListTag list = tag.getList("Products", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            products.add(ItemStack.of(list.getCompound(i)));
        }
        molten.readFromNBT(tag.getCompound("Molten"));
        moltenSlag = tag.getInt("MoltenSlag");
        moltenCu = tag.getInt("MoltenCu");
        moltenSn = tag.getInt("MoltenSn");
        moltenPb = tag.getInt("MoltenPb");
        moltenAs = tag.getInt("MoltenAs");
        moltenOxide = tag.getInt("MoltenOxide");
        moltenPurity = tag.getInt("MoltenPurity");
        refineTicks = tag.getInt("RefineTicks");
    }
}
