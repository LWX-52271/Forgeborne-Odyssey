package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 木工墩上卡着的那根料：原木立着，韧枝躺平。
 *
 * <p>为什么要画出来：料卡在墩上是个"状态"，墩子模型本身不会变。看不到的话，
 * 玩家没法判断墩上到底有没有料、是原木还是树枝；而放料取料都藏在潜行右键里，
 * 这层渲染是唯一的视觉反馈。
 *
 * <p>两种料用的是两套变换，原因在显示上下文（ItemDisplayContext）：
 * <ul>
 *   <li>原木是方块物品，GROUND 把它缩成 0.25、底面离原点抬 1/16（0.0625，原版
 *       让掉落物略微离地的量）。要它"站"在墩面上，缩放之后把这笔抬高按缩放倍率
 *       抵掉，再往下压一点点，避免底面和墩面共面闪烁。</li>
 *   <li>韧枝是平面贴图物品，FIXED 的尺寸是 0.5、并在 y 上抬 2/16；绕 X 转 -90°
 *       才躺平——和晾晒架同一套摆法。它自带的那点抬高躺平后会变成 z 向偏移，
 *       肉眼看不出来，不再单独补偿。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public class CarpentryStumpRenderer implements BlockEntityRenderer<CarpentryStumpBlockEntity> {

    /** 墩面高度：模型第二截（2..14, 13..14）的顶面，14/16。 */
    private static final double TOP_Y = 14.0D / 16.0D;
    /** GROUND 上下文给方块物品的贴地抬高（1/16），缩放后要抵掉。 */
    private static final float GROUND_LIFT = 1.0F / 16.0F;
    /** 原木：宽 0.25×2.2≈0.55 格（9 像素），高 0.25×2.8=0.7 格（11 像素）。 */
    private static final float LOG_WIDTH_SCALE = 2.2F;
    private static final float LOG_HEIGHT_SCALE = 2.8F;
    /** 原木往下压一点，免得底面与墩面共面打架。 */
    private static final double LOG_SINK = 0.01D;
    /** 韧枝躺平后的尺寸：0.5×0.6≈0.3 格宽，横在墩面上不超出边沿。 */
    private static final float BRANCH_SCALE = 0.6F;
    /** 韧枝离墩面留一丝缝，同样为了不共面。 */
    private static final double BRANCH_LIFT = 0.005D;

    private final ItemRenderer itemRenderer;

    public CarpentryStumpRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(CarpentryStumpBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        // 闸门在方块状态上：状态说空了就一律不画，哪怕客户端手里的方块实体数据还是旧的
        if (!blockEntity.getBlockState().getValue(CarpentryStumpBlock.FILLED)) return;

        ItemStack stack = blockEntity.storedItem();
        if (stack.isEmpty()) return;

        long seed = blockEntity.getBlockPos().asLong();

        poseStack.pushPose();

        if (blockEntity.holdsBranch()) {
            // 韧枝横在墩面上，按位置定个方向，免得一排墩子躺得一模一样
            float yaw = Math.floorMod(seed * 37L, 90L);
            poseStack.translate(0.5D, TOP_Y + BRANCH_LIFT, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(BRANCH_SCALE, BRANCH_SCALE, BRANCH_SCALE);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, blockEntity.getLevel(),
                    (int) seed);
        } else {
            // 原木立在墩面上：底面对齐墩面，略微下沉
            float yaw = Math.floorMod(seed * 37L, 360L);
            poseStack.translate(0.5D,
                    TOP_Y - GROUND_LIFT * LOG_HEIGHT_SCALE - LOG_SINK,
                    0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.scale(LOG_WIDTH_SCALE, LOG_HEIGHT_SCALE, LOG_WIDTH_SCALE);
            itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND,
                    packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, blockEntity.getLevel(),
                    (int) seed);
        }

        poseStack.popPose();
    }
}
