package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 制革槽：一槽清水加上四块树皮，泡出单宁液，把干皮泡成鞣革。
 *
 * <p>池子跟浸灰池一样是「一次性调液 - 泡 - 取」的节奏，但这里要记两笔账：药液还能泡几张皮、
 * 眼下正泡着几张。四块桦树皮出一槽单宁液，一槽够泡六张皮，一次最多泡四张；
 * 泡满 {@link #TAN_TICKS} 刻才熟。
 *
 * <p>药液见底就退回清水状态，得重新投皮——这跟老匠人「一槽料泡几批、淡了就换」是一个道理。
 */
public class TanneryVatBlockEntity extends BlockEntity {

    /** 泡熟一槽皮要多少刻：两分钟，比浸灰慢，鞣质渗进皮子本来就是个慢活。 */
    public static final int TAN_TICKS = 2400;
    /** 一槽单宁液要几块树皮。 */
    public static final int BARK_PER_BATH = 4;
    /** 一次最多同时泡几张。 */
    public static final int MAX_HIDES = 4;
    /** 一槽药液总共能泡几张皮（泡淡了就得换）。 */
    public static final int HIDES_PER_BATH = 6;
    /** 一张鞣革的克重，跟皮料那一档对齐。 */
    public static final double TANNED_LEATHER_G = 30.0;

    private int liquor = 0;
    private int hides = 0;
    private int soakTicks = 0;
    /** 槽里的清水，毫桶：一整桶 1000，皮水袋一次只有 250，得分次兑。 */
    private int water = 0;

    /** 客户端渲染用的液面比例 0..1；-1 表示这一帧还没画过，渲染器会直接落到目标值。 */
    public float renderWater = -1.0F;

    public TanneryVatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.TANNERY_VAT_BLOCK_ENTITY.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TanneryVatBlockEntity vat) {
        // 老存档/刚放下时方块状态里的水位可能对不上水量：在 tick 里补，不在 load 里改方块，
        // 免得区块还在加载时 setBlock 出问题
        if (state.hasProperty(TanneryVatBlock.WATER)
                && state.getValue(TanneryVatBlock.WATER) != TanneryVatBlock.levelOf(vat.water)) {
            vat.updateWaterState();
            state = vat.getBlockState();
        }
        if (state.getValue(TanneryVatBlock.STAGE) != TanneryVatBlock.STAGE_SOAKING) {
            if (vat.soakTicks != 0) {
                vat.soakTicks = 0;
                vat.setChanged();
            }
            return;
        }
        if (vat.soakTicks >= TAN_TICKS) {
            return;
        }
        vat.soakTicks++;
        if (vat.soakTicks % 40 == 0 && level instanceof ServerLevel serverLevel) {
            // 泡着的皮会冒气泡：一眼看出这槽是活的，不是摆设
            serverLevel.sendParticles(ParticleTypes.BUBBLE_POP,
                pos.getX() + 0.5D, pos.getY() + 0.42D, pos.getZ() + 0.5D,
                2, 0.28D, 0.02D, 0.28D, 0.004D);
        }
        if (vat.soakTicks % 100 == 0) {
            vat.setChanged();
            vat.sync();
        }
        if (vat.soakTicks == TAN_TICKS) {
            vat.setChanged();
            vat.sync();
        }
    }

    /** 槽里已经有多少水。 */
    public int water() {
        return water;
    }

    /** 还差多少水才满一槽。 */
    public int waterNeeded() {
        return Math.max(0, TanneryVatBlock.WATER_NEEDED - water);
    }

    /** 往槽里兑水，返回到底接住了多少毫桶（多出来的算洒了）。 */
    public int addWater(int mb) {
        int accepted = Math.max(0, Math.min(mb, waterNeeded()));
        if (accepted > 0) {
            water += accepted;
            setChanged();
            sync();
            updateWaterState();
        }
        return accepted;
    }

    /**
     * 把水量换算成方块状态里的水位，水面靠换模型抬高。
     *
     * <p>只在服务端改状态：客户端拿到的是 {@code setBlock} 同步过来的那份，
     * 免得两边各算一次打架。</p>
     */
    private void updateWaterState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.hasProperty(TanneryVatBlock.WATER)) {
            return;
        }
        int levelOfWater = TanneryVatBlock.levelOf(water);
        if (state.getValue(TanneryVatBlock.WATER) != levelOfWater) {
            level.setBlock(worldPosition, state.setValue(TanneryVatBlock.WATER, levelOfWater), 3);
        }
    }

    /** 药液还能泡几张。 */
    public int liquor() {
        return liquor;
    }

    /** 正泡着几张。 */
    public int hides() {
        return hides;
    }

    public int soakTicks() {
        return soakTicks;
    }

    public boolean isReady() {
        return hides > 0 && soakTicks >= TAN_TICKS;
    }

    /** 还差几秒，取整上取，别报「还差 0 秒」让人干等。 */
    public int remainingSeconds() {
        int left = Math.max(0, TAN_TICKS - soakTicks);
        return (left + 19) / 20;
    }

    /** 四块树皮下去，调成一槽单宁液。 */
    public void fillBath() {
        this.liquor = HIDES_PER_BATH;
        this.hides = 0;
        this.soakTicks = 0;
        setChanged();
        sync();
    }

    /** 还能再放几张皮：受同时在泡的上限与药液余量两头卡；泡着的时候也能续塞。 */
    public int room() {
        if (liquor <= 0) {
            return 0;
        }
        // 两个上限分开算：同时在泡的不超过 MAX_HIDES 张，余下药液还够泡几张才是另一个限制。
        // 不能写成 min(MAX_HIDES, liquor) - hides，那样每放一张 liquor 也跟着减，三张就卡死。
        return Math.max(0, Math.min(MAX_HIDES - hides, liquor));
    }

    /**
     * 放皮进去，药液额度跟着扣（泡完不还，鞣质是真被吃掉了）。
     *
     * <p>一次可以只塞一张，并且泡着的时候还能续塞；计时按整批算，续塞不重新计时，
     * 免得先塞的那几张白等一轮。返回实际塞进去几张。
     */
    public int addHides(int count) {
        int n = Math.max(0, Math.min(count, room()));
        if (n <= 0) {
            return 0;
        }
        if (hides == 0) {
            this.soakTicks = 0;
        }
        this.hides += n;
        this.liquor = Math.max(0, this.liquor - n);
        setChanged();
        sync();
        return n;
    }

    /** 泡好的皮起出来，交回一叠鞣革。 */
    public ItemStack takeHides() {
        if (hides <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack out = new ItemStack(ModItems.TANNED_LEATHER.get(), hides);
        QualityHelper.setWeightGrams(out, TANNED_LEATHER_G * hides);
        this.hides = 0;
        this.soakTicks = 0;
        setChanged();
        sync();
        return out;
    }

    /** 药液淡了就退回清水，等着重新投树皮。 */
    public boolean bathSpent() {
        return liquor <= 0 && hides == 0;
    }

    /** 潜行空手：一口气把池子的账报清楚。 */
    public void reportState(Player player) {
        player.displayClientMessage(
            Component.translatable("message.forgeborneodyssey.tannery_vat.state",
                water, TanneryVatBlock.WATER_NEEDED,
                liquor, HIDES_PER_BATH, hides, MAX_HIDES, remainingSeconds()),
            true
        );
    }

    /** 拆方块时把泡着的皮退回干皮，别让皮料凭空没了。 */
    public void dropContents() {
        if (level == null) {
            return;
        }
        if (hides > 0) {
            ItemStack back = new ItemStack(ModItems.DRIED_HIDE.get(), hides);
            Containers.dropItemStack(level,
                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.6D, worldPosition.getZ() + 0.5D, back);
            hides = 0;
            soakTicks = 0;
            setChanged();
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Water", water);
        tag.putInt("Liquor", liquor);
        tag.putInt("Hides", hides);
        tag.putInt("Soak", soakTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        water = tag.getInt("Water");
        // 老存档里可能只存了阶段、没有水量：已经进清水/药液阶段的槽子按满水算，
        // 否则水面渲染器看 water == 0 就不画，槽子看着是空的
        if (water <= 0 && getBlockState().getValue(TanneryVatBlock.STAGE) >= TanneryVatBlock.STAGE_WATER) {
            water = TanneryVatBlock.WATER_NEEDED;
        }
        liquor = tag.getInt("Liquor");
        hides = tag.getInt("Hides");
        soakTicks = tag.getInt("Soak");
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
