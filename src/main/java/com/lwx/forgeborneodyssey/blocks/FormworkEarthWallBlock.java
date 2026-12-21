package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 版筑夯土墙：两侧立木模板、分层填土夯打出来的墙，拆模后在墙面留下横向夯层、
 * 竖向板缝与两端夹棍的对拉孔。和 {@link RammedEarthBlock} 是同一类土墙的两个阶段：
 * 后者是夯土本体，这里专指带模板痕迹的宫墙 / 作坊垣 / 台基用块。
 * <p>整块立方体，无额外状态；区分全靠贴图，属性与夯土一致略硬。
 */
public class FormworkEarthWallBlock extends Block {

    public FormworkEarthWallBlock(Properties properties) {
        super(properties);
    }

    public static Properties props() {
        return Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(1.5F, 5.0F)
                .sound(SoundType.GRAVEL)
                .requiresCorrectToolForDrops();
    }
}
