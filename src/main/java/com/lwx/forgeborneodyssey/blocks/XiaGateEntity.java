package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Network the two endpoints and start time only. No block entity ticker. */
public final class XiaGateEntity extends BlockEntity implements GeoBlockEntity {
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private long start;
    private float from;
    boolean target;
    long holdUntil;

    public XiaGateEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.XIA_GATE_ENTITY.get(),pos,state);
        target=state.getValue(XiaGateBlock.OPEN);
        from=target?1:0;
    }
    public float progress(float partial) {
        if(level==null) return from;
        float elapsed=Math.max(0,level.getGameTime()-start+partial);
        return com.lwx.forgeborneodyssey.world.xia.GateLayout.progress(from,target,elapsed);
    }
    void move(boolean open) {
        from=progress(0);
        start=level.getGameTime();
        target=open;
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        level.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        if (!tag.contains("Start")) return;
        start=tag.getLong("Start");
        from=tag.getFloat("From");
        target=tag.getBoolean("Target");
        holdUntil=tag.getLong("Hold");
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Start",start);
        tag.putFloat("From",from);
        tag.putBoolean("Target",target);
        tag.putLong("Hold",holdUntil);
    }
    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(2.6,0,2.6).expandTowards(0,2,0); }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
}
