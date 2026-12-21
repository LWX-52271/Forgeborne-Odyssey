package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 木槽：掏空的长木槽里放的一份草料/谷料，最多 16 份。渲染器据此画出料堆。
 * <p>这一包只做「槽 + 放料/取料」；动物来吃、消耗速度留给后面的畜圈逻辑，
 * 到时候直接调 {@link #takeOne()} / {@link #isFeed} 就行。</p>
 */
public class WoodTroughBlockEntity extends BlockEntity {

    public static final int CAPACITY = 16;
    private static final String TAG_FEED = "Feed";

    private net.minecraft.world.item.ItemStack feed = net.minecraft.world.item.ItemStack.EMPTY;

    public WoodTroughBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WOOD_TROUGH_BLOCK_ENTITY.get(), pos, state);
    }

    /** 木槽收什么：谷、麦、种子、割来的草。 */
    public static boolean isFeed(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(net.minecraft.world.item.Items.WHEAT)
                || stack.is(ModItems.HULLED_GRAIN.get())
                || stack.is(ModItems.MILLET_GRAIN.get())
                || stack.is(ModItems.BROOMCORN_MILLET_GRAIN.get())
                || stack.is(ModItems.PADDY.get())
                || stack.is(ModItems.SOYBEAN.get())
                || stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)
                || stack.is(net.minecraft.world.item.Items.BEETROOT_SEEDS)
                || stack.is(ModItems.MILLET_SEEDS.get())
                || stack.is(ModItems.BROOMCORN_MILLET_SEEDS.get())
                || stack.is(ModItems.RICE_SEEDS.get())
                || stack.is(ModItems.SOYBEAN_SEEDS.get())
                || stack.is(net.minecraft.world.item.Items.GRASS)
                || stack.is(net.minecraft.world.item.Items.FERN);
    }

    public boolean isEmpty() {
        return this.feed.isEmpty();
    }

    public int getFeedCount() {
        return this.feed.getCount();
    }

    /** 渲染与后续逻辑读取用；别改它。 */
    public net.minecraft.world.item.ItemStack getFeed() {
        return this.feed;
    }

    /**
     * 把 source 里的料放进槽里（会消耗 source），返回实际放入的份数。
     * 槽里已有别的料或槽已满时不收，返回 0。
     */
    public int insert(net.minecraft.world.item.ItemStack source) {
        if (!isFeed(source) || source.isEmpty()) {
            return 0;
        }
        int room = CAPACITY - this.feed.getCount();
        if (room <= 0) {
            return 0;
        }
        if (!this.feed.isEmpty() && !net.minecraft.world.item.ItemStack.isSameItemSameTags(this.feed, source)) {
            return 0;
        }
        int move = Math.min(room, source.getCount());
        if (this.feed.isEmpty()) {
            net.minecraft.world.item.ItemStack copy = source.copy();
            copy.setCount(move);
            this.feed = copy;
        } else {
            this.feed.grow(move);
        }
        source.shrink(move);
        this.sync();
        return move;
    }

    /** 动物吃料 / 空手取一件：从槽里拿 1 份。 */
    public net.minecraft.world.item.ItemStack takeOne() {
        if (this.feed.isEmpty()) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        net.minecraft.world.item.ItemStack out = this.feed.copy();
        out.setCount(1);
        this.feed.shrink(1);
        if (this.feed.isEmpty()) {
            this.feed = net.minecraft.world.item.ItemStack.EMPTY;
        }
        this.sync();
        return out;
    }

    /** 空手蹲下：把槽里的料整摞拿走。 */
    public net.minecraft.world.item.ItemStack takeAll() {
        if (this.feed.isEmpty()) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        net.minecraft.world.item.ItemStack out = this.feed.copy();
        this.feed = net.minecraft.world.item.ItemStack.EMPTY;
        this.sync();
        return out;
    }

    public void dropContents(Level level) {
        if (!this.feed.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(level, this.worldPosition.getX() + 0.5D,
                    this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D, this.feed.copy());
            this.feed = net.minecraft.world.item.ItemStack.EMPTY;
            this.setChanged();
        }
    }

    private void sync() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!this.feed.isEmpty()) {
            tag.put(TAG_FEED, this.feed.save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.feed = tag.contains(TAG_FEED)
                ? net.minecraft.world.item.ItemStack.of(tag.getCompound(TAG_FEED))
                : net.minecraft.world.item.ItemStack.EMPTY;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (!this.feed.isEmpty()) {
            tag.put(TAG_FEED, this.feed.save(new CompoundTag()));
        }
        return tag;
    }
}
