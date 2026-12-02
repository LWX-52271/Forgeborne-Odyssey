package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 躺在地上的合范。
 * <p>
 * 合好的两片陶范埋进土里（只露表面）才能浇：湿泥箍住范壁，铜水才顶不开合缝。
 * 范越凉，浇进去越容易炸——所以浇之前先在窑里或火塘上把它烤到 250 ℃ 以上。
 * 浇满之后要等它凉透，敲碎范才取得出毛坯。
 */
public class CastMoldBlockEntity extends BlockEntity {

    /** 浇满一范要等多久凉透：600 刻，正好半分钟。 */
    public static final int COOL_TICKS = 600;

    /** 范温低于这个数就浇：热铜水一激，范壁直接炸开。 */
    public static final float COLD_MOLD_LIMIT = 200.0F;

    /** 毛坯刚出范时的温度。 */
    public static final float KNOCKOUT_HEAT = 300.0F;

    private String form = "";
    private boolean coreSet;
    private float heat = 20.0F;
    private long heatAt;
    private boolean casting;
    private long readyTick;
    /** 已经敲开取过毛坯：onRemove 别再补一份废料。 */
    private boolean taken;
    /** 浇进来那一锅的配比（铜锡铅砷千分比）：毛坯和浇口废料都要带着它走。 */
    private int mixCu = AlloyMix.TOTAL;
    private int mixSn;
    private int mixPb;
    private int mixAs;
    /** 这一范里铜水的纯度（百分整数）：脱范时写给毛坯。 */
    private int castPurity;

    public CastMoldBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CAST_MOLD_BLOCK_ENTITY.get(), pos, state);
    }

    // ---------------------------------------------------------------- 从合范物品落成方块

    public void setFromItem(ItemStack item, long gameTime) {
        this.form = BronzeCasting.formOf(item);
        if (this.form == null) this.form = "";
        this.coreSet = BronzeCasting.isCoreSet(item);
        this.heat = BronzeCasting.getMoldHeat(item, gameTime);
        this.heatAt = gameTime;
        this.casting = false;
        this.readyTick = 0L;
        sync();
    }

    /** 拆回手上时那张合范长什么样：型式、芯、当前的温度一起带走。 */
    public ItemStack toItem(long gameTime) {
        ItemStack item = new ItemStack(com.lwx.forgeborneodyssey.core.registration.ModItems.JOINED_MOLD.get());
        if (!form.isEmpty()) BronzeCasting.markForm(item, form);
        if (coreSet) BronzeCasting.markCoreSet(item);
        BronzeCasting.setMoldHeat(item, currentHeat(gameTime), gameTime);
        return item;
    }

    // ---------------------------------------------------------------- 状态

    public String form() {
        return form;
    }

    public boolean hasForm() {
        return !form.isEmpty();
    }

    public boolean isCoreSet() {
        return coreSet;
    }

    public boolean isCasting() {
        return casting;
    }

    public boolean isReady() {
        return casting && level != null && level.getGameTime() >= readyTick;
    }

    public boolean isTaken() {
        return taken;
    }

    public void markTaken() {
        this.taken = true;
    }

    /** 现在范有多少度：按上次记下的温度与过了多久算。 */
    public float currentHeat(long gameTime) {
        float cooled = heat - Math.max(0L, gameTime - heatAt) * BronzeCasting.MOLD_COOL_PER_TICK;
        return Math.max(20.0F, cooled);
    }

    /** 这件器要多少 mB 铜水。 */
    public int neededMb() {
        return BronzeCasting.volumeOf(form);
    }

    public int readyIn() {
        if (level == null || !casting) return 0;
        return (int) Math.max(0L, readyTick - level.getGameTime());
    }

    /** 浇进去了：记下开始凉的时刻。 */
    public void startCast(long gameTime) {
        this.casting = true;
        this.readyTick = gameTime + COOL_TICKS;
        this.heat = KNOCKOUT_HEAT;
        this.heatAt = gameTime;
        sync();
    }

    /**
     * 浇的时候从坩埚里抄一份配比记下。
     * 范只是个模子，不会自己改铜锡铅砷的比例；敲出来的毛坯、掉下来的浇口都是同一锅水。
     */
    public void recordMix(ItemStack crucible) {
        int[] mix = AlloyMix.fromMolten(crucible);
        mixCu = mix[0];
        mixSn = mix[1];
        mixPb = mix[2];
        mixAs = mix[3];
        // 纯度跟着同一锅水走：老埚没记过就是粗铜的水平
        int purity = AlloyMix.getPurity(crucible);
        castPurity = purity <= 0 ? MoltenMetal.REDUCED_PURITY : purity;
    }

    /** 这一范里铜水的纯度（百分整数）。 */
    public int purity() {
        return castPurity;
    }

    /** 这一范里铜水的配比（铜锡铅砷千分比）。 */
    public int[] mix() {
        return new int[] { mixCu, mixSn, mixPb, mixAs };
    }

    // ---------------------------------------------------------------- 每刻

    public static void tick(Level level, BlockPos pos, BlockState state, CastMoldBlockEntity mold) {
        if (level.isClientSide) return;
        mold.tickHeat(level, pos);
        if (!mold.casting) return;
        if (level.getGameTime() < mold.readyTick) {
            if (level.getGameTime() % 4 == 0 && level instanceof ServerLevel serverLevel) {
                // 烟从浇口杯口往上升（杯口在 13.7/16 高，不是旧的 4/16 扁槽）
                serverLevel.sendParticles(ParticleTypes.SMOKE,
                        pos.getX() + 0.5, pos.getY() + 0.88, pos.getZ() + 0.5,
                        1, 0.16, 0.02, 0.16, 0.004);
            }
            return;
        }
        // 凉透了：把 ready 状态亮出来
        if (state.hasProperty(CastMoldBlock.READY) && !state.getValue(CastMoldBlock.READY)) {
            level.setBlock(pos, state.setValue(CastMoldBlock.READY, true), 3);
        }
    }

    /**
     * 躺在火塘上就慢慢烤热：每刻 1 ℃，最多 400 ℃。
     * 浇过以后不再烤——那锅铜水自己带着热量，按冷却计时走。
     */
    private void tickHeat(Level level, BlockPos pos) {
        if (casting) return;
        long now = level.getGameTime();
        BlockState below = level.getBlockState(pos.below());
        boolean heated = below.getBlock() instanceof FirePitBlock firePit && below.getValue(FirePitBlock.LIT)
                || below.getBlock() instanceof SmeltingFurnaceBlock furnace && below.getValue(SmeltingFurnaceBlock.LIT);
        if (!heated) return;
        float heatNow = currentHeat(now);
        if (heatNow >= 400.0F) return;
        this.heat = Math.min(400.0F, heatNow + 1.0F);
        this.heatAt = now;
        if (now % 20 == 0) sync();
    }

    // ---------------------------------------------------------------- 数据

    public void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        form = tag.getString("Form");
        coreSet = tag.getBoolean("CoreSet");
        heat = tag.getFloat("Heat");
        heatAt = tag.getLong("HeatAt");
        casting = tag.getBoolean("Casting");
        readyTick = tag.getLong("ReadyTick");
        taken = tag.getBoolean("Taken");
        mixCu = tag.contains("MixCu") ? tag.getInt("MixCu") : AlloyMix.TOTAL;
        mixSn = tag.getInt("MixSn");
        mixPb = tag.getInt("MixPb");
        mixAs = tag.getInt("MixAs");
        castPurity = tag.getInt("CastPurity");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Form", form);
        tag.putBoolean("CoreSet", coreSet);
        tag.putFloat("Heat", heat);
        tag.putLong("HeatAt", heatAt);
        tag.putBoolean("Casting", casting);
        tag.putLong("ReadyTick", readyTick);
        tag.putBoolean("Taken", taken);
        tag.putInt("MixCu", mixCu);
        tag.putInt("MixSn", mixSn);
        tag.putInt("MixPb", mixPb);
        tag.putInt("MixAs", mixAs);
        tag.putInt("CastPurity", castPurity);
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
