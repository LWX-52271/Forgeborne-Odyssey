package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 浸灰池的水里泡着几张皮：只记泡了多久，泡够时间就能捞出来。
 * 泡着的时候隔一阵冒个气泡，让人知道这池子还在干活。
 */
public class LimePitBlockEntity extends BlockEntity {

    /** 生皮在石灰水里泡一阵，毛根才松得下来。 */
    public static final int SOAK_TICKS = 1200;

    /** 一池最多能调八份灰浆，再多池子就盛不下了。 */
    public static final int MAX_MORTAR = 8;

    private int soakTicks;

    /** 池里已有的水，毫桶：一池要 1000，皮水袋只有 250，得倒四次。 */
    private int water;

    /** 池里已经调好的灰浆份数：一份熟石灰配一份砂。 */
    private int mortar;

    /** 客户端渲染用的液面比例 0..1；-1 表示这一帧还没画过，渲染器会直接落到目标值。 */
    public float renderWater = -1.0F;

    public LimePitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LIME_PIT_BLOCK_ENTITY.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LimePitBlockEntity entity) {
        if (level.isClientSide) return;

        if (state.getValue(LimePitBlock.STAGE) != LimePitBlock.STAGE_SOAKING) {
            if (entity.soakTicks != 0) {
                entity.soakTicks = 0;
                entity.setChanged();
            }
            return;
        }

        if (entity.soakTicks >= SOAK_TICKS) return;

        entity.soakTicks++;
        if (entity.soakTicks % 40 == 0) {
            entity.setChanged();
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.BUBBLE_POP,
                        pos.getX() + 0.5D, pos.getY() + 0.35D, pos.getZ() + 0.5D,
                        1, 0.25D, 0.05D, 0.25D, 0.0D);
            }
        }
    }

    /** 池里已经有多少水。 */
    public int water() {
        return water;
    }

    /** 还差多少水才够一池。 */
    public int waterNeeded() {
        return Math.max(0, LimePitBlock.WATER_NEEDED - water);
    }

    /** 往池里兑水，返回到底接住了多少毫桶（多出来的算洒了）。 */
    public int addWater(int mb) {
        int accepted = Math.max(0, Math.min(mb, waterNeeded()));
        if (accepted > 0) {
            water += accepted;
            setChanged();
            // 水面高度画在客户端，得把水量同步过去
            sync();
        }
        return accepted;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int mortar() {
        return mortar;
    }

    /**
     * 加减灰浆份数。
     *
     * @return 真正加上去的量（加满或减到零时可能小于请求值）
     */
    public int addMortar(int delta) {
        int before = mortar;
        mortar = Math.max(0, Math.min(MAX_MORTAR, mortar + delta));
        int applied = mortar - before;
        if (applied != 0) {
            setChanged();
            sync();
        }
        return applied;
    }

    public int soakTicks() {
        return soakTicks;
    }

    public boolean isReady() {
        return soakTicks >= SOAK_TICKS;
    }

    public void startSoak() {
        soakTicks = 0;
        setChanged();
    }

    public void clearSoak() {
        soakTicks = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Soak", soakTicks);
        tag.putInt("Water", water);
        tag.putInt("Mortar", mortar);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        soakTicks = tag.getInt("Soak");
        water = tag.getInt("Water");
        mortar = tag.getInt("Mortar");
        // 老存档里可能只存了阶段、没有水量：已经进了水的池子按满水算，否则水面画不出来
        if (water <= 0 && getBlockState().getValue(LimePitBlock.STAGE) >= LimePitBlock.STAGE_WATER) {
            water = LimePitBlock.WATER_NEEDED;
        }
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
