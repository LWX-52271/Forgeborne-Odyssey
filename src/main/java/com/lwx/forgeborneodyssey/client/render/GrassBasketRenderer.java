package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.GrassBasketBlockEntity;
import com.lwx.forgeborneodyssey.items.GrassBasketItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Arrays;

/**
 * 放在地上的草编篮：把篮子里那 9 格东西按 3x3 摆进篮口，一眼能看见装了什么。
 * 内容物不在方块实体里，而是篮子 ItemStack 自己的 "Items" 标签，所以这里直接读它。
 */
@OnlyIn(Dist.CLIENT)
public class GrassBasketRenderer implements BlockEntityRenderer<GrassBasketBlockEntity> {

    private static final float[] SLOT_X = {0.33F, 0.50F, 0.67F};
    private static final float[] SLOT_Z = {0.33F, 0.50F, 0.67F};
    private static final float ITEM_SCALE = 0.22F;
    private static final double ITEM_Y = 0.17D;

    private final ItemRenderer itemRenderer;

    public GrassBasketRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(GrassBasketBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack basket = blockEntity.getBasket();
        if (basket.isEmpty()) {
            return;
        }

        ItemStack[] contents = readContents(basket);
        long seed = blockEntity.getBlockPos().asLong();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = row * 3 + col;
                ItemStack stack = contents[slot];
                if (stack.isEmpty()) {
                    continue;
                }

                poseStack.pushPose();
                poseStack.translate(SLOT_X[col], ITEM_Y, SLOT_Z[row]);
                poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);

                int slotSeed = (int) (seed + slot * 31L);
                poseStack.mulPose(Axis.YP.rotationDegrees((slotSeed % 360) * 0.5F));

                itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                        packedLight, OverlayTexture.NO_OVERLAY,
                        poseStack, bufferSource, blockEntity.getLevel(), slotSeed);

                poseStack.popPose();
            }
        }
    }

    private static ItemStack[] readContents(ItemStack basket) {
        ItemStack[] contents = new ItemStack[GrassBasketItem.SLOTS];
        Arrays.fill(contents, ItemStack.EMPTY);

        ListTag items = GrassBasketItem.getItemsList(basket);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag itemTag = items.getCompound(i);
            int slot = itemTag.getInt("Slot");
            if (slot >= 0 && slot < contents.length) {
                contents[slot] = ItemStack.of(itemTag);
            }
        }
        return contents;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
