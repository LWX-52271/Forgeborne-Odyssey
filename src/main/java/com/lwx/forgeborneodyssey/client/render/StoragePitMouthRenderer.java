package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.StoragePitMouthBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * 窖穴口的木盖：合盖时平靠在口沿木框上（4.6px 高），掀盖时绕北缘铰链向后翻起，
 * 露出下面的黑洞。盖子本身不画进方块模型，由这里按 OPEN 状态插值渲染。
 */
@OnlyIn(Dist.CLIENT)
public class StoragePitMouthRenderer implements BlockEntityRenderer<StoragePitMouthBlockEntity> {

    private static final ResourceLocation LID_MODEL = new ResourceLocation(ForgeborneOdyssey.MOD_ID, "item/pit_lid");
    /** 铰链在木框北缘上沿：x 居中，y=4.6px，z=2.6px。 */
    private static final float HINGE_Y = 4.6F / 16.0F;
    private static final float HINGE_Z = 2.6F / 16.0F;
    /** 掀到 84°：盖子立起来略向后仰，正好不挡住窖口。 */
    private static final float MAX_OPEN_DEGREES = 84.0F;

    public StoragePitMouthRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static float[] getShadeForDirection(Direction dir) {
        return switch (dir) {
            case DOWN -> new float[]{0.5F, 0.5F, 0.5F};
            case UP -> new float[]{1.0F, 1.0F, 1.0F};
            case NORTH, SOUTH -> new float[]{0.8F, 0.8F, 0.8F};
            case EAST, WEST -> new float[]{0.6F, 0.6F, 0.6F};
        };
    }

    @Override
    public void render(StoragePitMouthBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        float open = blockEntity.getLidOpen(partialTick);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(LID_MODEL);
        RandomSource random = RandomSource.create();
        BlockState state = Blocks.AIR.defaultBlockState();

        poseStack.pushPose();
        poseStack.translate(0.5, HINGE_Y, HINGE_Z);
        // 绕 X 轴负向旋转 = 盖子南缘向上抬起
        poseStack.mulPose(Axis.XP.rotationDegrees(-MAX_OPEN_DEGREES * open));
        poseStack.translate(-0.5, -HINGE_Y, -HINGE_Z);

        for (RenderType renderType : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            VertexConsumer consumer = bufferSource.getBuffer(renderType);

            List<BakedQuad> generalQuads = model.getQuads(state, null, random, ModelData.EMPTY, renderType);
            for (BakedQuad quad : generalQuads) {
                float[] s = getShadeForDirection(quad.getDirection());
                consumer.putBulkData(poseStack.last(), quad, s[0], s[1], s[2], packedLight, packedOverlay);
            }

            for (Direction dir : Direction.values()) {
                float[] s = getShadeForDirection(dir);
                List<BakedQuad> faceQuads = model.getQuads(state, dir, random, ModelData.EMPTY, renderType);
                for (BakedQuad quad : faceQuads) {
                    consumer.putBulkData(poseStack.last(), quad, s[0], s[1], s[2], packedLight, packedOverlay);
                }
            }
        }

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(StoragePitMouthBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
