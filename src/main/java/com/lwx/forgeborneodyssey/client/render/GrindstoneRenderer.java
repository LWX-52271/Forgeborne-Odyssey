package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.GrindstoneBlockEntity;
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
 * 磨石上摊着的那块料：骨料、石斧坯平放在磨面正中。
 *
 * <p>为什么要画出来：料放没放上去是个"看不见的状态"——磨石没有 GUI，放料与取料
 * 都是右键，磨的进度只报在动作条上。不画的话，玩家蹲下来面对面看半天也说不清
 * 磨面上到底有没有东西，容易把料重复往上压（第二次放什么就换成什么）。
 *
 * <p>两个料都是平面贴图物品（{@code item/generated}），所以一律走 FIXED + 绕 X
 * 转 -90° 躺平，和晾晒架、木工墩上的韧枝同一套摆法。FIXED 给平面物品的尺寸是
 * 0.5，再乘 0.6 约 0.3 格，摊在 0.75 格宽的磨面里还留着一圈边。
 */
@OnlyIn(Dist.CLIENT)
public class GrindstoneRenderer implements BlockEntityRenderer<GrindstoneBlockEntity> {

    /** 磨面高度：模型上那块内缩的砂板是 y 4..5，顶面 5/16。 */
    private static final double TOP_Y = 5.0D / 16.0D;
    /** 料躺平后离磨面留一丝缝，别和砂板顶面共面打架。 */
    private static final double ITEM_LIFT = 0.004D;
    /** 0.5 × 0.62 ≈ 0.31 格宽。 */
    private static final float ITEM_SCALE = 0.62F;

    private final ItemRenderer itemRenderer;

    public GrindstoneRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(GrindstoneBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        ItemStack stack = blockEntity.storedItem();
        if (stack.isEmpty()) {
            return;
        }

        long seed = blockEntity.getBlockPos().asLong();

        poseStack.pushPose();
        poseStack.translate(0.5D, TOP_Y + ITEM_LIFT, 0.5D);
        // 按位置定个朝向，免得一排磨石上的料躺得一模一样；只转 0/90/180/270，看着像人摆的
        poseStack.mulPose(Axis.YP.rotationDegrees(Math.floorMod(seed * 37L, 4L) * 90.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, bufferSource, blockEntity.getLevel(),
                (int) seed);
        poseStack.popPose();
    }
}
