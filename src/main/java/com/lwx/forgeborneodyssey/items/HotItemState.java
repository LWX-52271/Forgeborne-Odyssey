package com.lwx.forgeborneodyssey.items;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * 刚出窑的成品：在背包里"烫"一段时间（默认 30 秒）。
 * <p>
 * 纯表现用：只写一个 NBT 时间戳，tooltip 显示剩余秒数，到点自动清掉。
 * 不拦合成、不拦入炉、不改任何烧炼判定——要拦的话得逐个产物物品重写 use，得不偿失。
 */
public final class HotItemState {
    public static final String TAG_HOT_UNTIL = "FboHotUntil";
    public static final int DEFAULT_SECONDS = 30;

    private HotItemState() {
    }

    public static void markHot(ItemStack stack, long gameTime, int seconds) {
        if (stack.isEmpty()) return;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putLong(TAG_HOT_UNTIL, gameTime + seconds * 20L);
    }

    public static boolean isHot(ItemStack stack) {
        return !stack.isEmpty() && stack.hasTag() && stack.getTag().getLong(TAG_HOT_UNTIL) > 0L;
    }

    /** 还剩几秒，向上取整；已经凉了返回 0。 */
    public static int remainingSeconds(ItemStack stack, long gameTime) {
        if (!isHot(stack)) return 0;
        long left = stack.getTag().getLong(TAG_HOT_UNTIL) - gameTime;
        return left <= 0L ? 0 : (int) ((left + 19L) / 20L);
    }

    public static void clearHot(ItemStack stack) {
        if (stack.hasTag()) {
            stack.getTag().remove(TAG_HOT_UNTIL);
        }
    }
}
