package com.lwx.forgeborneodyssey.entities;

import net.minecraft.util.RandomSource;

/**
 * 夏朝聚落村民的七个外观变体。
 *
 * <p>七个变体共用同一套 22 根骨骼与同一份动画（animations/xia_villager.animation.json），
 * 差别只在几何文件、贴图与碰撞箱，所以这里只需要记名字与抽签权重。</p>
 */
public enum XiaVillagerVariant {
    VILLAGER("xia_villager", "成年男性", 10),
    WOMAN("xia_villager_woman", "女性", 10),
    ELDER("xia_villager_elder", "老人", 6),
    POTTER("xia_villager_potter", "陶匠", 6),
    WARRIOR("xia_villager_warrior", "武士", 4),
    CHIEF("xia_villager_chief", "族长", 2),
    /** 儿童走单独的实体类型（碰撞箱更小），这里保留是为了统一取资材。 */
    CHILD("xia_villager_child", "儿童", 0);

    private final String assetName;
    private final String cnName;
    private final int spawnWeight;

    XiaVillagerVariant(String assetName, String cnName, int spawnWeight) {
        this.assetName = assetName;
        this.cnName = cnName;
        this.spawnWeight = spawnWeight;
    }

    /** 几何、贴图共同的文件名前缀，如 {@code xia_villager_woman}。 */
    public String assetName() {
        return assetName;
    }

    public String cnName() {
        return cnName;
    }

    public int spawnWeight() {
        return spawnWeight;
    }

    public static XiaVillagerVariant byOrdinal(int ordinal) {
        XiaVillagerVariant[] values = values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    /** 抽一个成年变体，族长与武士稀有。 */
    public static XiaVillagerVariant randomAdult(RandomSource random) {
        int total = 0;
        for (XiaVillagerVariant variant : values()) {
            total += variant.spawnWeight;
        }
        int roll = random.nextInt(total);
        for (XiaVillagerVariant variant : values()) {
            roll -= variant.spawnWeight;
            if (roll < 0) {
                return variant;
            }
        }
        return VILLAGER;
    }
}
