package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.PotteryVesselBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryVesselBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 陶鬲 / 陶豆 / 陶盆的容器内物品展示。
 * <p>把方块实体里 held 那一格的东西按器形摆出来：陶鬲摆在口沿上（生食 → 煮熟后换成熟食模型，
 * 一眼看出有没有熟）、陶豆摆在浅盘内、陶盆摆在盆底。件数多时绕中心摆一圈，最多画 3 / 4 / 6 件，
 * 后续件数只影响交互不影响画面。</p>
 */
@OnlyIn(Dist.CLIENT)
public class PotteryVesselRenderer implements BlockEntityRenderer<PotteryVesselBlockEntity> {

    private final ItemRenderer itemRenderer;

    public PotteryVesselRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(PotteryVesselBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack held = blockEntity.getHeld();
        if (held.isEmpty() || !(blockEntity.getBlockState().getBlock() instanceof PotteryVesselBlock vessel)) {
            return;
        }
        PotteryVesselBlock.VesselKind kind = vessel.getKind();
        renderContents(itemRenderer, kind, blockEntity.getLevel(), blockEntity.getBlockPos(),
                blockEntity.getHeld(), poseStack, bufferSource, packedLight, packedOverlay);
    }

    /**
     * 把「盛在某种陶器里的一份内容物」按器形摆出来。陶豆 / 陶盆自己的方块实体用它，
     * 架在火塘里的陶鬲（内容物存在火塘方块实体里）也复用同一套摆法。
     */
    public static void renderContents(ItemRenderer itemRenderer, PotteryVesselBlock.VesselKind kind,
                                      net.minecraft.world.level.Level level, BlockPos pos, ItemStack held,
                                      PoseStack poseStack, MultiBufferSource bufferSource,
                                      int packedLight, int packedOverlay) {
        if (held.isEmpty()) {
            return;
        }

        // 摆放面高度 / 摆开半径 / 单件缩放 / 最多画几件（模型尺寸：LI 口沿顶 14.6，DOU 碗内面 9.62~9.68，BASIN 盆底面 4.46~4.52）
        float surfaceY;
        float radius;
        float scale;
        int maxShown;
        if (kind == PotteryVesselBlock.VesselKind.LI) {
            surfaceY = 0.925F;
            radius = 0.10F;
            scale = 0.30F;
            maxShown = 3;
        } else if (kind == PotteryVesselBlock.VesselKind.DOU) {
            surfaceY = 0.63F;
            radius = 0.095F;
            scale = 0.26F;
            maxShown = 4;
        } else {
            surfaceY = 0.30F;
            radius = 0.17F;
            scale = 0.30F;
            maxShown = 6;
        }

        int shown = Math.min(held.getCount(), maxShown);
        long seed = pos.asLong();
        for (int i = 0; i < shown; i++) {
            poseStack.pushPose();
            double x = 0.5D;
            double z = 0.5D;
            if (shown > 1) {
                double base = (seed & 255L) / 255.0D * Math.PI * 2.0D;
                double angle = base + Math.PI * 2.0D * i / shown;
                x += Math.cos(angle) * radius;
                z += Math.sin(angle) * radius;
            }
            poseStack.translate(x, surfaceY, z);
            poseStack.mulPose(Axis.YP.rotationDegrees(((seed >>> (i * 5)) & 7L) * 45.0F));
            // 放进器皿里的东西是「搁在里面」的，不是竖着插在盘里当牌位：绕 X 轴放倒 90°，让物品平躺
            // （XY 平面的贴图倒成 XZ 平面的水平面，正面朝上），再按上面的 Y 轴随机角度转圈。
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(scale, scale, scale);
            itemRenderer.renderStatic(held, ItemDisplayContext.GROUND, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, level, (int) (seed & 0xFFFFL) + i * 31);
            poseStack.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(PotteryVesselBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
