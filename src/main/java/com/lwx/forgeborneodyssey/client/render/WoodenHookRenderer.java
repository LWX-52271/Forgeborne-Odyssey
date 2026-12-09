package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.WoodenHookBlock;
import com.lwx.forgeborneodyssey.blocks.WoodenHookBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 把挂在钩上的那件东西画在钩尖底下：先转到方块朝向，再往外推到墙外侧，最后垂在钩下。
 */
public class WoodenHookRenderer implements BlockEntityRenderer<WoodenHookBlockEntity> {
    private final ItemRenderer itemRenderer;

    public WoodenHookRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(WoodenHookBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        // 方块状态是权威：has_item 为假就把本地那份也清掉，取下后绝不留残影
        if (!be.getBlockState().getValue(WoodenHookBlock.HAS_ITEM)) {
            if (!be.getHung().isEmpty()) {
                be.setHung(ItemStack.EMPTY);
            }
            return;
        }
        ItemStack stack = be.getHung();
        if (stack.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5D, 0.30D, 0.5D);
        // 绕 +Y 正转是逆时针（俯视），+Z 转到 +X 是 +90，所以东西要向反着给，不然挂件会跑到背面去
        float yaw = switch (be.getBlockState().getValue(WoodenHookBlock.FACING)) {
            case NORTH -> 180.0F;
            case WEST -> 270.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0.0D, 0.0D, 0.22D);
        pose.scale(0.42F, 0.42F, 0.42F);
        int lightOut = light;
        this.itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, lightOut, OverlayTexture.NO_OVERLAY,
                pose, buffer, be.getLevel(), be.getBlockPos().hashCode());
        pose.popPose();
    }
}
