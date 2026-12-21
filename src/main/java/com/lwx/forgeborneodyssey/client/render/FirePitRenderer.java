package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.FirePitBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PotteryVesselBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

@OnlyIn(Dist.CLIENT)
public class FirePitRenderer implements BlockEntityRenderer<FirePitBlockEntity> {

    private final ItemRenderer itemRenderer;
    private final BlockRenderDispatcher blockRenderer;

    public FirePitRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(FirePitBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        // 架进火塘的陶鬲：同格的方块模型直接渲染在 FIRE_PIT 方块实体里，
        // 不再是用物品模型悬在火塘上方一格。脚底抬 0.55px（以整格 16px 计）= 塘底石板顶高度，
        // 所以三足正好踩在石板上、腹与口沿在火塘格内，火焰从足间冒出来。
        if (blockEntity.hasLi() && blockEntity.getLevel() != null) {
            BlockState liState = ModBlocks.POTTERY_LI.get().defaultBlockState();
            RenderType liRenderType = RenderType.cutout();
            poseStack.pushPose();
            poseStack.translate(0.0D, 0.55D / 16.0D, 0.0D);
            // 用 renderBatched 而不是 renderSingleBlock：TER 里按方块所在格的实际光照 + 朝向明暗 + 环境光遮蔽重新着色，
            // 六个面才有明暗差；renderSingleBlock 只把 BE 的 packedLight 平铺到所有面、没有方向阴影，整口鬲会亮得发白。
            blockRenderer.renderBatched(liState, blockEntity.getBlockPos(), blockEntity.getLevel(), poseStack,
                    bufferSource.getBuffer(liRenderType), false, RandomSource.create(),
                    ModelData.EMPTY, liRenderType);
            poseStack.popPose();

            ItemStack inLi = blockEntity.getLiContents();
            if (!inLi.isEmpty()) {
                poseStack.pushPose();
                poseStack.translate(0.0D, 0.55D / 16.0D, 0.0D);
                PotteryVesselRenderer.renderContents(itemRenderer, PotteryVesselBlock.VesselKind.LI,
                        blockEntity.getLevel(), blockEntity.getBlockPos(), inLi,
                        poseStack, bufferSource, packedLight, packedOverlay);
                poseStack.popPose();
            }
        }

        ItemStack stack = blockEntity.getStoredItem();
        if (stack.isEmpty()) return;

        poseStack.pushPose();

        // 移动到火塘中心
        poseStack.translate(0.5D, 0.2D, 0.5D);
        
        // 根据方块朝向旋转
        Direction facing = blockEntity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(-facing.toYRot()), 0, 1, 0)));
                
        // 先放平物品（绕X轴旋转90度）
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(90), 1, 0, 0)));

        // 补偿物品模型原点偏移
        poseStack.translate(0.0D, -0.1D, 0.0D);
                
        // 使用GROUND上下文渲染
        itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND,
                packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, bufferSource, blockEntity.getLevel(),
                (int) blockEntity.getBlockPos().asLong());

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FirePitBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}