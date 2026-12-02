package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * 摆在地上的草编篮。
 *
 * 它本身不存内容物，只把「那只篮子」整件 ItemStack 存下来——篮子的 9 格内容物仍然写在
 * 这个 ItemStack 的 "Items" 标签里。好处是手持与被放置的两种形态共用同一套存档结构，
 * 破坏方块时把这只 ItemStack 原样吐出来即可，不会丢东西。
 */
public class GrassBasketBlockEntity extends BlockEntity {

    public static final String TAG_BASKET = "Basket";

    private ItemStack basket = ItemStack.EMPTY;

    public GrassBasketBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GRASS_BASKET_BLOCK_ENTITY.get(), pos, state);
    }

    public ItemStack getBasket() {
        return basket;
    }

    public void setBasket(ItemStack stack) {
        this.basket = stack;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /**
     * 篮子里的东西变了（比如玩家关上界面）：标脏并把这只篮子重新推给周围客户端，
     * 否则方块实体渲染器拿到的还是旧内容物。
     */
    public void contentChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!basket.isEmpty()) {
            CompoundTag basketTag = new CompoundTag();
            basket.save(basketTag);
            tag.put(TAG_BASKET, basketTag);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        basket = tag.contains(TAG_BASKET) ? ItemStack.of(tag.getCompound(TAG_BASKET)) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (!basket.isEmpty()) {
            CompoundTag basketTag = new CompoundTag();
            basket.save(basketTag);
            tag.put(TAG_BASKET, basketTag);
        }
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
