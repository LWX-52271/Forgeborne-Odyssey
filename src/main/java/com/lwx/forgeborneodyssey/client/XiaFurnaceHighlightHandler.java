package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBellowsBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnacePartBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceShapes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 竖炉的指示框：对着它十二格（装了皮囊再加四格）中的任意一格，都画整座炉子的轮廓，
 * 而不是只框住脚下那一格。皮囊只有装上时才算进轮廓，没装就还是炉体那四段。
 * <p>
 * 原版只会给准星命中的那一个方块画框，多方块的其余部分永远框不到，这里接手整件事：
 * 取消原版那一格，自己按 {@link XiaFurnaceShapes#outline(BlockPos)} 画四段高度的粗框。
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", value = Dist.CLIENT)
public final class XiaFurnaceHighlightHandler {

    private static final float RED = 0.0F;
    private static final float GREEN = 0.0F;
    private static final float BLUE = 0.0F;
    private static final float ALPHA = 0.4F;

    private XiaFurnaceHighlightHandler() {
    }

    @SubscribeEvent
    public static void onBlockHighlight(RenderHighlightEvent.Block event) {
        BlockHitResult target = event.getTarget();
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        BlockPos hitPos = target.getBlockPos();
        BlockState state = level.getBlockState(hitPos);
        BlockPos mainPos;
        if (state.is(ModBlocks.XIA_FURNACE.get())) {
            mainPos = hitPos;
        } else if (state.is(ModBlocks.XIA_FURNACE_PART.get())) {
            mainPos = XiaFurnacePartBlock.mainPos(state, hitPos);
        } else if (state.is(ModBlocks.XIA_FURNACE_BELLOWS.get())) {
            mainPos = XiaFurnaceBellowsBlock.mainPos(hitPos,
                    state.getValue(XiaFurnaceBellowsBlock.FACING),
                    state.getValue(XiaFurnaceBellowsBlock.PART));
        } else {
            return;
        }

        BlockState mainState = level.getBlockState(mainPos);
        if (!mainState.is(ModBlocks.XIA_FURNACE.get())) {
            return;
        }

        event.setCanceled(true);

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (AABB box : outlineBoxes(level, mainPos, mainState)) {
            LevelRenderer.renderLineBox(pose, lines,
                    box.move(-camera.x, -camera.y, -camera.z), RED, GREEN, BLUE, ALPHA);
        }
    }

    /**
     * 整座竖炉的指示框：炉体四段轮廓，装了皮囊再把四格皮囊的盒子一起框上。
     * 不管准星对着哪一格（炉体 12 格或皮囊 4 格）都画同一套，所以看起来总是「整座」。
     */
    private static List<AABB> outlineBoxes(Level level, BlockPos mainPos, BlockState mainState) {
        List<AABB> boxes = new ArrayList<>(XiaFurnaceShapes.outline(mainPos));
        if (!mainState.getValue(XiaFurnaceBlock.BELLOWS)) {
            return boxes;
        }
        Direction facing = mainState.getValue(XiaFurnaceBlock.FACING);
        boolean added = false;
        for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
            BlockPos cell = XiaFurnaceBellowsBlock.bellowsPos(mainPos, facing, part);
            BlockState cellState = level.getBlockState(cell);
            // getShape 现在返回整具皮囊的外接盒（四格返回的是同一个盒子），只取一块就够
            if (!added && cellState.is(ModBlocks.XIA_FURNACE_BELLOWS.get())) {
                for (AABB piece : cellState.getShape(level, cell).toAabbs()) {
                    boxes.add(piece.move(cell));
                }
                added = true;
            }
        }
        return boxes;
    }
}
