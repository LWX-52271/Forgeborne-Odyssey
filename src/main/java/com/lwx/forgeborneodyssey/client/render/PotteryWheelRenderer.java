package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;

/**
 * 陶轮的转动渲染：轮上压着泥的时候，圆盘一直在转。
 *
 * <p>方块本体自己不出静态模型（{@code getRenderShape} 是 {@code INVISIBLE}），
 * 整套木盘由这里按住方块中心绕 Y 轴转着画。注意不能走
 * {@code BlockRenderDispatcher#renderSingleBlock}——那条路开头就判
 * {@code RenderShape.INVISIBLE} 直接返回，什么都不画；所以这里直接拿
 * {@code getBlockModel(state)} + {@code tesselateBlock} 自己铺一遍几何。
 *
 * <p>转不转只看轮上有没有泥，不需要额外网络同步：泥量变化本来就会同步给客户端。
 * 泥也画在盘面上，一份一小坨、按份数涨大小，"轮上还剩几份"低头就能看见。
 */
@OnlyIn(Dist.CLIENT)
public class PotteryWheelRenderer implements BlockEntityRenderer<PotteryWheelBlockEntity> {

    /** 每刻转过的角度：约两秒一圈，比真陶轮慢，但一眼能看出在转。 */
    private static final float SPIN_DEGREES_PER_TICK = 14.0F;
    /** 盘面高度：模型里那块圆盘是 y 2..4，顶面 4/16。 */
    private static final double DISC_TOP_Y = 4.0D / 16.0D;
    /** 泥坨离盘面留一丝缝，别跟盘面共面打架。 */
    private static final double CLAY_LIFT = 0.012D;

    private final ItemRenderer itemRenderer;

    public PotteryWheelRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(PotteryWheelBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        BlockState state = blockEntity.getBlockState();
        int clayUnits = blockEntity.clayUnits();

        // 轮上有泥才转；拉成器型（泥归零）就停下，这本身就是"拉完了"的反馈
        float angle = clayUnits > 0
                ? ((level.getGameTime() + partialTick) * SPIN_DEGREES_PER_TICK) % 360.0F
                : 0.0F;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        BakedModel model = dispatcher.getBlockModel(state);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.cutout());
        dispatcher.getModelRenderer().tesselateBlock(
                level, model, state, blockEntity.getBlockPos(), poseStack, consumer,
                false, level.getRandom(), state.getSeed(blockEntity.getBlockPos()),
                packedOverlay, ModelData.EMPTY, RenderType.cutout());

        if (clayUnits > 0) {
            long seed = blockEntity.getBlockPos().asLong();
            float scale = 0.20F + 0.06F * clayUnits;
            poseStack.pushPose();
            poseStack.translate(0.5D, DISC_TOP_Y + CLAY_LIFT, 0.5D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(scale, scale, scale);
            itemRenderer.renderStatic(new ItemStack(ModItems.MOLD_CLAY.get()),
                    ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, level, (int) seed);
            poseStack.popPose();
        }

        poseStack.popPose();
    }
}
