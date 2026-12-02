package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import com.lwx.forgeborneodyssey.quality.PurityTier;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/**
 * 锭模里的金属：浇进来是烫的，每刻掉一点温，凉到熔点以下才脱模。
 * <p>
 * 没撇渣就浇、模子没烘热就浇、铜水里的气没捅出来就浇，都只让这一锭的成色降一档（纯度档）；
 * 铜锡铅砷的配比照旧照浇进来那一锅记——渣、冷隔、针眼都不是掺进去的东西，不能拿它抵配比。
 */
public class IngotMoldBlockEntity extends BlockEntity {

    /**
     * 浇下去到能空手脱模，大约这么多刻（十五秒）。锡铅这类低熔点的也走同样时长，
     * 否则一炉锡浇进模子转眼就捞出来，跟没凉一样。
     */
    public static final int COOL_TICKS = 300;

    /** 比熔点再低这么多度才算脱得了模：刚凝的那一下还烫手。 */
    public static final int TAKE_MARGIN = 180;

    /**
     * 模子得先烘热：陶范凉着浇，铜水一挨模壁就结壳，说是“冷隔”。
     * 熔炼炉旁边的模子会被慢慢烘着，离开火又凉回去。
     */
    public static final int WARM_MOLD_HEAT = 400;
    /** 冷模只吃得下七成：剩下那点没铺到模底就凝了，锭就缺一块。 */
    public static final int COLD_MOLD_FILL_NUM = 7;
    public static final int COLD_MOLD_FILL_DEN = 10;
    /** 铜水里吸的气到这个账就算看得出来了：锭上冒针眼。 */
    public static final int GASSY_OXIDE = 40;

    /** 一模一穴，只收一锭。 */
    public static final int CAPACITY = MoltenMetal.INGOT_MB;

    private final FluidTank tank = new FluidTank(CAPACITY);
    private int temperature;
    private int slag;
    /** 每刻掉多少度：浇的时候按浇注温度算好，保证十几秒才凉透。 */
    private int coolStep = 1;
    /** 模子本身的温度：烘热的模子铜水才铺得开。 */
    private int moldHeat;
    /** 这一锭是冷模浇的：没浇满，出了冷隔。 */
    private boolean shortPour;
    /** 浇进来时铜水里带着的氧：没拿青枝捅过就会出针眼。 */
    private int oxide;
    /** 浇进来那一锅的配比（铜锡铅砷，千分比）：锭上要记的账。 */
    private int mixCu = AlloyMix.TOTAL;
    private int mixSn;
    private int mixPb;
    private int mixAs;
    /** 浇进来那一锅的纯度（百分整数）：铁硫氧这些夹带的东西。 */
    private int moldPurity;

    public IngotMoldBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INGOT_MOLD_BLOCK_ENTITY.get(), pos, state);
    }

    // ---------------------------------------------------------------- 浇注

    public boolean isEmpty() {
        return tank.isEmpty();
    }

    public boolean isCoolingDown() {
        return !tank.isEmpty();
    }

    /** 凝了没：温度落到熔点以下才算成了一块。 */
    public boolean isSolid() {
        return !tank.isEmpty() && temperature <= meltPoint();
    }

    /** 能不能脱模：凝住了还得多凉一阵，刚凝的那会儿还是烫的。 */
    public boolean isTakeReady() {
        return !tank.isEmpty() && temperature <= meltPoint() - TAKE_MARGIN;
    }

    /** 脱模取锭：没凝好就不给。成功返回锭，失败返回空。 */
    public ItemStack takeOut() {
        if (!isTakeReady()) return ItemStack.EMPTY;
        FluidStack fluid = tank.getFluid().copy();
        ItemStack out = new ItemStack(slag > 0
                ? MoltenMetal.slaggedIngotOf(fluid)
                : MoltenMetal.ingotOf(fluid), 1);
        // 精炼过的铜浇出来是精铜：纯度往上抬一档，别让铜水里除掉的铁硫又白干了
        PurityTier tier = MoltenMetal.isRefined(fluid) ? PurityTier.PURE : PurityTier.NORMAL;
        // 冷模没浇满、铜水里的气没捅出来：锭上留了冷隔和针眼，成色都往下走一档
        if (shortPour) tier = tier.downgrade();
        if (oxide >= GASSY_OXIDE) tier = tier.downgrade();
        QualityHelper.setPurityTier(out, tier);
        // 配比是另一本账：纯度能降档，铜锡铅砷各占多少不会因为浇得糙就变
        if (isCopperFamily(fluid)) {
            AlloyMix.set(out, mixCu, mixSn, mixPb, mixAs);
            AlloyMix.setPurity(out, purityOfIngot());
        }
        tank.drain(Integer.MAX_VALUE, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        temperature = 0;
        slag = 0;
        coolStep = 1;
        shortPour = false;
        oxide = 0;
        resetMix();
        setFilled(false);
        sync();
        return out;
    }

    /** 铜与青铜是一家的水（都要记配比）；锡、铅单独一锅，记配比没意义。 */
    private static boolean isCopperFamily(FluidStack fluid) {
        String metal = MoltenMetal.metalOf(fluid);
        return MoltenMetal.COPPER.equals(metal) || MoltenMetal.BRONZE.equals(metal);
    }

    /** 这一模的熔点：铜合金按身上记的配比现算（锡多熔点低），锡铅按金属。 */
    private int meltPoint() {
        if (tank.isEmpty()) return MoltenMetal.meltingPoint(MoltenMetal.COPPER);
        if (!isCopperFamily(tank.getFluid())) return MoltenMetal.meltingPoint(tank.getFluid());
        return AlloyMix.meltingPoint(new int[]{mixCu, mixSn, mixPb, mixAs});
    }

    private void resetMix() {
        mixCu = AlloyMix.TOTAL;
        mixSn = 0;
        mixPb = 0;
        mixAs = 0;
        moldPurity = 0;
    }

    /**
     * 这一锭的纯度：铜水本身的纯度，冷模少浇与气孔各扣一截——冷隔是把渣裹进去了，
     * 气孔是铜水里的氧没撑出来，两种都不是铜。纯度不往上涨，只往下扣。
     */
    private int purityOfIngot() {
        int purity = moldPurity <= 0 ? MoltenMetal.REDUCED_PURITY : moldPurity;
        if (shortPour) purity -= 5;
        if (oxide >= GASSY_OXIDE) purity -= 5;
        return Math.max(1, purity);
    }

    /**
     * 浇一锭进来；模子里已经有东西（哪怕凉透了没取）就拒绝。
     * 返回实际吃进去的 mB：冷模只吃得下七成，剩下那截还在埚里。
     *
     * @param mix 这一埚铜水的配比（铜锡铅砷千分比），模子自己存一份，脱模时写给锭
     * @param purity 这一埚铜水的纯度（百分整数）
     */
    public int pour(FluidStack fluid, int temp, int slagCount, int oxide, int[] mix, int purity) {
        if (!tank.isEmpty() || fluid.isEmpty()) return 0;
        int accepted = tank.fill(fluid, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        if (accepted <= 0) return 0;
        // 配比先把记下来：冷凝快慢、吃不吃得满都要看它
        int[] m = mix == null ? AlloyMix.DEFAULT_COPPER : AlloyMix.normalize(mix[0], mix[1], mix[2], mix[3]);
        mixCu = m[0];
        mixSn = m[1];
        mixPb = m[2];
        mixAs = m[3];
        // 冷模：铜水碰到模壁就结壳，铺不满一格。能铺多少还看铜水走不走得动：
        // 铅多的稀、铺得开；锡多砷多发滞，薄处当场凉住
        boolean cold = moldHeat < WARM_MOLD_HEAT;
        float runny = 0.60F + 0.25F * AlloyMix.castability(m);
        int limit = cold ? Math.round(CAPACITY * runny) : CAPACITY;
        if (accepted > limit) {
            tank.drain(accepted - limit, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            accepted = limit;
        }
        int melt = meltPoint();
        temperature = Math.max(temp, melt + 20);
        // 从浇注温度一路凉到熔点以下 TAKE_MARGIN，用 COOL_TICKS 刻走完
        int target = Math.max(0, melt - TAKE_MARGIN);
        coolStep = Math.max(1, (temperature - target + COOL_TICKS - 1) / COOL_TICKS);
        slag = Math.max(0, slagCount);
        this.moldPurity = purity;
        this.shortPour = cold;
        this.oxide = Math.max(0, oxide);
        setFilled(true);
        sync();
        return accepted;
    }

    public FluidStack getFluid() {
        return tank.getFluid();
    }

    public int getTemperature() {
        return temperature;
    }

    /** "还烫手 / 温的 / 凉了"，给右键时的提示用。 */
    public String getHeatWord() {
        int melt = meltPoint();
        if (temperature >= melt + 120) return "message.forgeborneodyssey.ingot_mold.heat_white";
        if (temperature >= melt) return "message.forgeborneodyssey.ingot_mold.heat_red";
        return "message.forgeborneodyssey.ingot_mold.heat_cold";
    }

    // ---------------------------------------------------------------- 每刻

    public static void tick(Level level, BlockPos pos, BlockState state, IngotMoldBlockEntity mold) {
        if (level.isClientSide) return;
        mold.updateMoldHeat(level, pos);
        if (mold.tank.isEmpty()) return;

        mold.temperature -= Math.max(1, mold.coolStep);
        // 降到熔点以下要当场换模型（一直汪着水的外观会让玩家以为还没凝）
        mold.setAppearance();
        if (mold.temperature > 400 && level.getGameTime() % 4 == 0
                && level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                    1, 0.15, 0.02, 0.15, 0.004);
        }
        // 凉透了也不自己弹出来：得有人过来脱模（模子凉着摆那就是一块锭在里面）
    }

    private void setFilled(boolean filled) {
        setAppearance();
    }

    /**
     * 模子烘着还是凉着：旁边三格内要有烧着、烧到三百度以上的熔炼炉。
     * 陶范浇铜前得先烘，凉模子一浇就冷隔。
     */
    private void updateMoldHeat(Level level, BlockPos pos) {
        if (level.getGameTime() % 20 != 0) return;
        boolean fired = false;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 2, 3))) {
            if (level.getBlockEntity(near) instanceof SmeltingFurnaceBlockEntity furnace
                    && furnace.isLit() && furnace.getTemperature() >= 300) {
                fired = true;
                break;
            }
        }
        if (fired) {
            moldHeat = Math.min(WARM_MOLD_HEAT * 2, moldHeat + 10);
        } else {
            moldHeat = Math.max(0, moldHeat - 5);
        }
    }

    public int getMoldHeat() {
        return moldHeat;
    }

    /** 模子烘够了没有：没烘透浇下去就是冷隔。 */
    public boolean isMoldWarm() {
        return moldHeat >= WARM_MOLD_HEAT;
    }

    /** 按「里面有没有金属 / 凝住没」切换外观：空模 / 还汪着水 / 凝成一块。 */
    private void setAppearance() {
        BlockState state = getBlockState();
        if (!state.hasProperty(IngotMoldBlock.FILLED)) return;
        boolean filled = !tank.isEmpty();
        boolean solid = filled && isSolid();
        if (state.getValue(IngotMoldBlock.FILLED) != filled
                || state.getValue(IngotMoldBlock.SOLID) != solid) {
            level.setBlock(worldPosition,
                    state.setValue(IngotMoldBlock.FILLED, filled).setValue(IngotMoldBlock.SOLID, solid), 3);
        }
    }

    public void dropContents() {
        if (level == null || level.isClientSide) return;
        if (tank.isEmpty()) return;
        FluidStack fluid = tank.getFluid().copy();
        ItemStack out = new ItemStack(slag > 0 ? MoltenMetal.slaggedIngotOf(fluid) : MoltenMetal.ingotOf(fluid),
                Math.max(1, fluid.getAmount() / MoltenMetal.INGOT_MB));
        if (MoltenMetal.isRefined(fluid)) {
            QualityHelper.setPurityTier(out, PurityTier.PURE);
        }
        if (isCopperFamily(fluid)) {
            AlloyMix.set(out, mixCu, mixSn, mixPb, mixAs);
            AlloyMix.setPurity(out, purityOfIngot());
        }
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, out);
        tank.drain(Integer.MAX_VALUE, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        slag = 0;
        temperature = 0;
        shortPour = false;
        oxide = 0;
        resetMix();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    // ---------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        tag.putInt("Temperature", temperature);
        tag.putInt("Slag", slag);
        tag.putInt("CoolStep", coolStep);
        tag.putInt("MoldHeat", moldHeat);
        tag.putBoolean("ShortPour", shortPour);
        tag.putInt("Oxide", oxide);
        tag.putInt("MixCu", mixCu);
        tag.putInt("MixSn", mixSn);
        tag.putInt("MixPb", mixPb);
        tag.putInt("MixAs", mixAs);
        tag.putInt("MoldPurity", moldPurity);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag.getCompound("Tank"));
        temperature = tag.getInt("Temperature");
        slag = tag.getInt("Slag");
        coolStep = Math.max(1, tag.getInt("CoolStep"));
        moldHeat = tag.getInt("MoldHeat");
        shortPour = tag.getBoolean("ShortPour");
        oxide = tag.getInt("Oxide");
        mixCu = tag.contains("MixCu") ? tag.getInt("MixCu") : AlloyMix.TOTAL;
        mixSn = tag.getInt("MixSn");
        mixPb = tag.getInt("MixPb");
        mixAs = tag.getInt("MixAs");
        moldPurity = tag.getInt("MoldPurity");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
