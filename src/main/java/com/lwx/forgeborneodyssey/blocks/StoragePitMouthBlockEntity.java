package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * 窖穴口：口小肚大的地下粮窖露出地面的那口。木盖由 {@code StoragePitMouthRenderer} 绕北缘铰链翻起，
 * 这里只管 9 格粮柜与翻盖角度（纯视觉，客户端插值）。
 */
public class StoragePitMouthBlockEntity extends BlockEntity {

    public static final int SLOTS = 9;

    private final SimpleContainer container = new SimpleContainer(SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            StoragePitMouthBlockEntity.this.setChanged();
        }
    };

    /** 翻盖动画：lidPrev → lidOpen（0 合、1 开）；client only。 */
    private float lidOpen = 0.0F;
    private float lidPrev = 0.0F;

    public StoragePitMouthBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.STORAGE_PIT_MOUTH_BLOCK_ENTITY.get(), pos, state);
    }

    /**
     * 窖里收粮食、种子、能过冬的块根，以及聚落自己产得出来的加工物（面粉、草布、柴、板条、木棍、
     * 原木、韧枝、草纤维、陶泥）。村民的取料和回仓都只走这一张清单。
     */
    public static boolean isStorable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.WHEAT_SEEDS) || stack.is(Items.BEETROOT_SEEDS)
                || stack.is(Items.PUMPKIN_SEEDS) || stack.is(Items.MELON_SEEDS)
                || stack.is(Items.WHEAT) || stack.is(ModItems.HULLED_GRAIN.get())
                || stack.is(ModItems.MILLET_GRAIN.get()) || stack.is(ModItems.BROOMCORN_MILLET_GRAIN.get())
                || stack.is(ModItems.PADDY.get()) || stack.is(ModItems.SOYBEAN.get())
                || stack.is(ModItems.RICE_HUSK.get())
                || stack.is(ModItems.MILLET_SEEDS.get()) || stack.is(ModItems.BROOMCORN_MILLET_SEEDS.get())
                || stack.is(ModItems.RICE_SEEDS.get()) || stack.is(ModItems.SOYBEAN_SEEDS.get())
                || stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT)) {
            return true;
        }
        return stack.is(ModItems.FLOUR.get()) || stack.is(ModItems.STRAW_CLOTH.get())
                || stack.is(ModItems.FIREWOOD.get()) || stack.is(Items.STICK)
                || stack.is(ItemTags.LOGS) || stack.is(ModItems.FLEXIBLE_BRANCH.get())
                || stack.is(ModItems.GRASS_FIBER.get()) || stack.is(ModItems.MOLD_CLAY.get())
                || isPlankStrip(stack);
    }

    /** 木工墩劈出来的十种木板条。 */
    public static boolean isPlankStrip(ItemStack stack) {
        return stack.is(ModItems.PLANK_STRIP_OAK.get()) || stack.is(ModItems.PLANK_STRIP_SPRUCE.get())
                || stack.is(ModItems.PLANK_STRIP_BIRCH.get()) || stack.is(ModItems.PLANK_STRIP_JUNGLE.get())
                || stack.is(ModItems.PLANK_STRIP_ACACIA.get()) || stack.is(ModItems.PLANK_STRIP_DARK_OAK.get())
                || stack.is(ModItems.PLANK_STRIP_MANGROVE.get()) || stack.is(ModItems.PLANK_STRIP_CHERRY.get())
                || stack.is(ModItems.PLANK_STRIP_CRIMSON.get()) || stack.is(ModItems.PLANK_STRIP_WARPED.get());
    }

    /** 窖里有多少件符合 filter 的存粮（同种才合并计，不分类目）。 */
    public int countMatching(Predicate<ItemStack> filter) {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack slot = container.getItem(i);
            if (!slot.isEmpty() && filter.test(slot)) n += slot.getCount();
        }
        return n;
    }

    /** 窖里是否还塞得下一件 like（只判断可存性 + 空位/同种堆余量）。 */
    public boolean hasRoomFor(ItemStack like) {
        if (!isStorable(like)) return false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) return true;
            if (ItemStack.isSameItemSameTags(slot, like) && slot.getCount() < slot.getMaxStackSize()) return true;
        }
        return false;
    }

    /**
     * 村民来取料：取出最多 max 件符合 filter 的同种存粮（会从窖里扣掉）。
     * 返回取到的整摞；没取到返回空栈。
     */
    public ItemStack extract(Predicate<ItemStack> filter, int max) {
        if (max <= 0) return ItemStack.EMPTY;
        ItemStack sample = ItemStack.EMPTY;
        int available = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty() || !filter.test(slot)) continue;
            if (sample.isEmpty()) sample = slot.copyWithCount(1);
            if (ItemStack.isSameItemSameTags(sample, slot)) available += slot.getCount();
        }
        int take = Math.min(max, available);
        if (take <= 0) return ItemStack.EMPTY;
        int left = take;
        for (int i = SLOTS - 1; i >= 0 && left > 0; i--) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty() || !ItemStack.isSameItemSameTags(sample, slot)) continue;
            int move = Math.min(left, slot.getCount());
            slot.shrink(move);
            left -= move;
        }
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (container.getItem(i).isEmpty()) container.setItem(i, ItemStack.EMPTY);
        }
        setChanged();
        sync();
        return sample.copyWithCount(take);
    }

    public boolean isEmpty() {
        for (int i = 0; i < SLOTS; i++) {
            if (!container.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    public int countNonEmpty() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (!container.getItem(i).isEmpty()) n++;
        }
        return n;
    }

    /**
     * 把 source 里的粮食尽量塞进窖里（会消耗 source），返回实际存入的数量。
     * 先并进已有的同种堆，再占空格。
     */
    public int insert(ItemStack source) {
        if (!isStorable(source)) return 0;
        int inserted = 0;
        for (int i = 0; i < SLOTS && !source.isEmpty(); i++) {
            ItemStack slot = container.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, source)) {
                int room = slot.getMaxStackSize() - slot.getCount();
                if (room > 0) {
                    int move = Math.min(room, source.getCount());
                    slot.grow(move);
                    source.shrink(move);
                    inserted += move;
                }
            }
        }
        for (int i = 0; i < SLOTS && !source.isEmpty(); i++) {
            if (container.getItem(i).isEmpty()) {
                int move = Math.min(source.getCount(), source.getMaxStackSize());
                ItemStack copy = source.copy();
                copy.setCount(move);
                container.setItem(i, copy);
                source.shrink(move);
                inserted += move;
            }
        }
        if (inserted > 0) sync();
        return inserted;
    }

    /** 蹲下空手：从最后存进去的那一格整摞取出。 */
    public ItemStack takeOneStack() {
        for (int i = SLOTS - 1; i >= 0; i--) {
            ItemStack slot = container.getItem(i);
            if (!slot.isEmpty()) {
                ItemStack out = slot.copy();
                container.setItem(i, ItemStack.EMPTY);
                sync();
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 拆掉窖口时把存粮全吐出来，不能跟着方块一起消失。 */
    public void dropContents(Level level) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, stack);
                container.setItem(i, ItemStack.EMPTY);
            }
        }
        setChanged();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public float getLidOpen(float partialTick) {
        return Mth.lerp(partialTick, lidPrev, lidOpen);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, StoragePitMouthBlockEntity pit) {
        if (!level.isClientSide) return;
        pit.lidPrev = pit.lidOpen;
        float target = state.getValue(StoragePitMouthBlock.OPEN) ? 1.0F : 0.0F;
        pit.lidOpen += (target - pit.lidOpen) * 0.35F;
        if (Math.abs(target - pit.lidOpen) < 0.002F) pit.lidOpen = target;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", writeItems());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        container.clearContent();
        if (tag.contains("Items")) {
            ListTag items = tag.getList("Items", CompoundTag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag itemTag = items.getCompound(i);
                int slot = itemTag.getInt("Slot");
                if (slot >= 0 && slot < SLOTS) {
                    container.setItem(slot, ItemStack.of(itemTag));
                }
            }
        }
    }

    private ListTag writeItems() {
        ListTag items = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag itemTag = stack.save(new CompoundTag());
                itemTag.putInt("Slot", i);
                items.add(itemTag);
            }
        }
        return items;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.put("Items", writeItems());
        return tag;
    }
}
