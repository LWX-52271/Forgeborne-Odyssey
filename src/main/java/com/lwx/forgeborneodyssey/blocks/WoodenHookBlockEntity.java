package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** 木钩子上挂的那一件东西。 */
public class WoodenHookBlockEntity extends BlockEntity {
    private ItemStack hung = ItemStack.EMPTY;

    public WoodenHookBlockEntity(BlockPos pos, BlockState state) {
        super(com.lwx.forgeborneodyssey.core.registration.ModBlocks.WOODEN_HOOK_BLOCK_ENTITY.get(), pos, state);
    }

    public ItemStack getHung() {
        return this.hung;
    }

    public void setHung(ItemStack stack) {
        this.hung = stack;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            BlockState updated = state.setValue(WoodenHookBlock.HAS_ITEM, !stack.isEmpty());
            // 先把方块状态改掉：has_item 变了，客户端一定会收到方块更新，挂在钩上的东西才会跟着消失/出现
            this.level.setBlock(this.worldPosition, updated, Block.UPDATE_CLIENTS);
            this.level.sendBlockUpdated(this.worldPosition, state, updated, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // 空的也写：否则同步包里根本没有这个键，客户端可能收不到「清空」这件事
        tag.put("Hung", this.hung.save(new CompoundTag()));
        tag.putBoolean("HasHung", !this.hung.isEmpty());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.hung = tag.contains("Hung") ? ItemStack.of(tag.getCompound("Hung")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        this.load(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) {
            this.load(packet.getTag());
        }
    }
}
