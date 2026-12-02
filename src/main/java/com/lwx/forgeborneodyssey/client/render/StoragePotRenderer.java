package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class StoragePotRenderer implements BlockEntityRenderer<StoragePotBlockEntity> {

    private static final float[] SLOT_X = {0.32F, 0.50F, 0.68F};
    private static final float[] SLOT_Z = {0.32F, 0.50F, 0.68F};

    private final ItemRenderer itemRenderer;

    public StoragePotRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(StoragePotBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        renderWashing(blockEntity, partialTick, poseStack, bufferSource, packedLight);

        if (blockEntity.isEmpty()) return;

        long seed = blockEntity.getBlockPos().asLong();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = row * 3 + col;
                ItemStack stack = blockEntity.getContainer().getItem(slot);
                if (stack.isEmpty()) continue;

                poseStack.pushPose();

                poseStack.translate(SLOT_X[col], 0.18D, SLOT_Z[row]);

                poseStack.scale(0.25F, 0.25F, 0.25F);

                int slotSeed = (int) (seed + slot * 31);
                float angle = (slotSeed % 360) * 0.5F;
                poseStack.mulPose(Axis.YP.rotationDegrees(angle));

                itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                        packedLight, OverlayTexture.NO_OVERLAY,
                        poseStack, bufferSource, blockEntity.getLevel(),
                        slotSeed);

                poseStack.popPose();
            }
        }
    }

    /**
     * 泡在水里的那块黄土：慢慢转，水里浮沉沉，偶尔歪一下——一眼能看出罐里有东西在淘。
     */
    private void renderWashing(StoragePotBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                               MultiBufferSource bufferSource, int packedLight) {
        if (!blockEntity.isWashing()) return;

        long gameTime = blockEntity.getLevel() == null ? 0L : blockEntity.getLevel().getGameTime();
        float time = gameTime + partialTick;
        float bob = (float) Math.sin(time * 0.08D) * 0.018F;
        float spin = time * 1.2F;
        float tilt = (float) Math.sin(time * 0.05D + 1.7D) * 8.0F;

        ItemStack chunk = new ItemStack(switch (blockEntity.getWashYield()) {
            case 1 -> ModItems.LOESS_CHUNK_SMALL.get();
            case 3 -> ModItems.LOESS_CHUNK_LARGE.get();
            default -> ModItems.LOESS_CHUNK.get();
        });

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.21D + bob, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));
        poseStack.scale(0.32F, 0.32F, 0.32F);
        itemRenderer.renderStatic(chunk, ItemDisplayContext.GROUND,
                packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, bufferSource, blockEntity.getLevel(), 17);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(StoragePotBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}