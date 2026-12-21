package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.WoodTroughBlock;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 木槽里料堆的展示：槽体本身是方块模型，这里只画槽里的料。
 * 1–16 份每一份都画出来：底层最多 4×2 共 8 件，再多了叠第二层 4×2，
 * 共 16 个槽位，料被吃掉/取走一份就少画一件，数量变化肉眼可见。
 */
@OnlyIn(Dist.CLIENT)
public class WoodTroughRenderer implements BlockEntityRenderer<WoodTroughBlockEntity> {

    private static final int SLOTS_PER_LAYER = 8;
    private static final int COLUMNS = 4;
    /** 单份料的大小（方块单位），摆满 4 列也不超出槽内壁 */
    private static final double ITEM_SCALE = 0.17D;
    /** 沿槽长轴相邻两件的中心距 */
    private static final double ALONG_STEP = 0.165D;
    /** 沿槽短轴两排之间的中心距（内宽只有 5px，两排各贴一侧） */
    private static final double ACROSS_STEP = 0.13D;
    /** 底层料贴槽底的高度（槽底板上表面在 6.5px = 0.406） */
    private static final double BASE_Y = 0.435D;
    private static final double LAYER_STEP_Y = 0.035D;

    private final ItemRenderer itemRenderer;

    public WoodTroughRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(WoodTroughBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack feed = blockEntity.getFeed();
        if (feed.isEmpty()) {
            return;
        }
        Direction.Axis axis = Direction.Axis.X;
        if (blockEntity.getBlockState().hasProperty(WoodTroughBlock.FACING)) {
            axis = blockEntity.getBlockState().getValue(WoodTroughBlock.FACING).getAxis();
        }
        int count = Math.min(feed.getCount(), WoodTroughBlockEntity.CAPACITY);
        long seed = blockEntity.getBlockPos().asLong();
        int bottom = Math.min(count, SLOTS_PER_LAYER);
        this.renderLayer(blockEntity, poseStack, bufferSource, feed, axis, seed, packedLight, 0, bottom);
        if (count > SLOTS_PER_LAYER) {
            this.renderLayer(blockEntity, poseStack, bufferSource, feed, axis, seed, packedLight, 1, count - SLOTS_PER_LAYER);
        }
    }

    private void renderLayer(WoodTroughBlockEntity blockEntity, PoseStack poseStack, MultiBufferSource bufferSource,
                             ItemStack feed, Direction.Axis axis, long seed, int packedLight, int layer, int n) {
        if (n <= 0) {
            return;
        }
        double y = BASE_Y + layer * LAYER_STEP_Y;
        if (n <= COLUMNS) {
            // 4 件以内只摆一排，居中（1 件就落在槽正中）
            this.renderRow(blockEntity, poseStack, bufferSource, feed, axis, seed, packedLight, layer, y, 0, n, 0.0D);
        } else {
            double half = ACROSS_STEP * 0.5D;
            this.renderRow(blockEntity, poseStack, bufferSource, feed, axis, seed, packedLight, layer, y, 0, COLUMNS, -half);
            this.renderRow(blockEntity, poseStack, bufferSource, feed, axis, seed, packedLight, layer, y, COLUMNS,
                    n - COLUMNS, half);
        }
    }

    /** 画一排：cols 件沿槽长轴居中摆开，整体位于槽短轴的 across 处。 */
    private void renderRow(WoodTroughBlockEntity blockEntity, PoseStack poseStack, MultiBufferSource bufferSource,
                           ItemStack feed, Direction.Axis axis, long seed, int packedLight, int layer, double y,
                           int startIndex, int cols, double across) {
        for (int j = 0; j < cols; j++) {
            double along = (j - (cols - 1) / 2.0D) * ALONG_STEP;
            // 每件的朝向只由所在位置决定，数量变化时没被吃掉的件不会跟着转
            long slotSeed = seed
                    ^ ((long) Math.round(along * 1000.0D) * 31L)
                    ^ ((long) Math.round(across * 1000.0D) * 17L)
                    ^ (layer * 131L);
            poseStack.pushPose();
            if (axis == Direction.Axis.X) {
                poseStack.translate(0.5D + along, y, 0.5D + across);
            } else {
                poseStack.translate(0.5D + across, y, 0.5D + along);
            }
            poseStack.mulPose(Axis.YP.rotationDegrees((float) (((slotSeed >>> 5) & 7L) * 45L)));
            // 平躺在槽里（正面朝上），像搁在槽里的料，不是竖着插的
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            float scale = (float) ITEM_SCALE;
            poseStack.scale(scale, scale, scale);
            int renderId = (int) (seed & 0xFFFFL) + startIndex + j + layer * 37;
            this.itemRenderer.renderStatic(feed, ItemDisplayContext.GROUND, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, blockEntity.getLevel(), renderId);
            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
