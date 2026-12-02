package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 绷皮架的加工进度：刮了几刀、揉了几遍油、缝了几针、舌阀有没有先缝上去。
 * 皮子本身属于哪一步记在 blockstate 的 {@code stage} 上（要换模型），这里只存细碎的次数。
 */
public class HideFrameBlockEntity extends BlockEntity {

    /** 刮两刀：第一刀去肉，第二刀去脂。 */
    public static final int SCRAPES_NEEDED = 2;
    /** 揉三遍油，皮子才软得能当风囊。 */
    public static final int OIL_RUBBINGS = 3;
    /** 缝四针，一针一根筋线。 */
    public static final int STITCHES_NEEDED = 4;

    private int scrapes;
    private int oil;
    private int stitches;
    private boolean valve;
    private boolean sealed;

    public HideFrameBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HIDE_FRAME_BLOCK_ENTITY.get(), pos, state);
    }

    public int scrapes() {
        return scrapes;
    }

    /** 刮一刀，返回已经刮了几刀。 */
    public int scrape() {
        scrapes++;
        setChanged();
        return scrapes;
    }

    public int oil() {
        return oil;
    }

    /** 揉一遍油，返回已经揉了几遍。 */
    public int rubOil() {
        oil++;
        setChanged();
        return oil;
    }

    public int stitches() {
        return stitches;
    }

    /** 缝一针，返回已经缝了几针。 */
    public int stitch() {
        stitches++;
        setChanged();
        return stitches;
    }

    public boolean hasValve() {
        return valve;
    }

    public void sewValve() {
        valve = true;
        setChanged();
    }

    /** 拿桦树焦油把缝口抹一遍，针脚不透气（对应「血调油脂或树胶抹缝」）。 */
    public boolean isSealed() {
        return sealed;
    }

    public void sealSeams() {
        sealed = true;
        setChanged();
    }

    /** 皮子取下/换一张时把进度清零，免得残留的针数带到下一张皮上。 */
    public void resetWork() {
        scrapes = 0;
        oil = 0;
        stitches = 0;
        valve = false;
        sealed = false;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Scrapes", scrapes);
        tag.putInt("Oil", oil);
        tag.putInt("Stitches", stitches);
        tag.putBoolean("Valve", valve);
        tag.putBoolean("Sealed", sealed);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        scrapes = tag.getInt("Scrapes");
        oil = tag.getInt("Oil");
        stitches = tag.getInt("Stitches");
        valve = tag.getBoolean("Valve");
        sealed = tag.getBoolean("Sealed");
    }
}
