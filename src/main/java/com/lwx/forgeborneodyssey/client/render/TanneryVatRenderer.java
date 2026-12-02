package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.TanneryVatBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 制革槽里泡着的皮。
 *
 * <p>皮是干皮的贴图不变色，泡得越久沉得越深。清水的水面不走渲染器了：
 * 它是一张半透明面，进游戏常常整片不出现，改成 {@code water} 状态属性 + 四档薄片模型
 * （见 {@code blockstates/tannery_vat.json}），水位变了就换模型。
 * 调了药液之后液面归药液模型。
 */
@OnlyIn(Dist.CLIENT)
public class TanneryVatRenderer implements BlockEntityRenderer<TanneryVatBlockEntity> {

    /** 四张皮的落位：槽内四角各一张，互不重叠。 */
    private static final double[][] SLOTS = {
        {0.34D, 0.36D},
        {0.66D, 0.36D},
        {0.34D, 0.64D},
        {0.66D, 0.64D},
    };

    /** 液面高度：满水线画在 y 6/16，皮浮在它上面一点点。 */
    private static final double SURFACE_Y = 0.40D;
    /** 泡到熟最多沉这么多，免得沉进槽底看不见。 */
    private static final double SINK_DEPTH = 0.06D;
    /**
     * 四张皮占的是槽里四个角，相邻两张的贴图会叠在一起。把另一条对角线抬高一点，
     * 叠压的部分就不再共面，看着就是一张压在另一张上的千层皮。
     */
    private static final double LAYER_LIFT = 0.03D;

    private final ItemRenderer itemRenderer;

    public TanneryVatRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(TanneryVatBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        renderHides(blockEntity, level, poseStack, bufferSource, packedLight);
    }

    private void renderHides(TanneryVatBlockEntity blockEntity, Level level, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight) {
        int hides = blockEntity.hides();
        if (hides <= 0) {
            return;
        }

        float progress = Math.min(1.0F, blockEntity.soakTicks() / (float) TanneryVatBlockEntity.TAN_TICKS);
        double y = SURFACE_Y - SINK_DEPTH * progress;
        long seed = blockEntity.getBlockPos().asLong();
        ItemStack hide = new ItemStack(ModItems.DRIED_HIDE.get());

        for (int i = 0; i < hides && i < SLOTS.length; i++) {
            // 1、2 号在另一条对角线上，抬高一层，跳过与 0、3 号贴图重叠的那几像素
            double lift = (i == 1 || i == 2) ? LAYER_LIFT : 0.0D;
            poseStack.pushPose();
            poseStack.translate(SLOTS[i][0], y + lift, SLOTS[i][1]);
            // 每张歪一点，别像机器摆的四张纸
            poseStack.mulPose(Axis.YP.rotationDegrees((seed % 90) + i * 37.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            float scale = 0.62F;
            poseStack.scale(scale, scale, scale);
            itemRenderer.renderStatic(hide, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, bufferSource, level, (int) (seed + i));
            poseStack.popPose();
        }
    }
}

