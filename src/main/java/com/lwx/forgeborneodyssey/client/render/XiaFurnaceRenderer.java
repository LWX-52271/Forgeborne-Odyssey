package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.XiaFurnaceShapes;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.client.model.XiaFurnaceModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * 竖炉渲染器。模型 1 unit = 1/16 格，按原尺寸（只缩到最宽处正好两格）渲染，
 * 炉体中心放在 2×2 底座的中心 —— 也就是主方块 (1,1) 那条竖棱上。
 */
public class XiaFurnaceRenderer extends GeoBlockRenderer<XiaFurnaceBlockEntity> {

    /** 烟的顶点 alpha（0..1）；0.55 大约是“能看透但还认得出形状”。 */
    private static final float SMOKE_ALPHA = 0.55F;

    public XiaFurnaceRenderer(BlockEntityRendererProvider.Context context) {
        super(new XiaFurnaceModel());
        this.withScale((float) XiaFurnaceShapes.SCALE);
    }

    /**
     * 模型就按 geo json 里的坐标摆，不做任何偏心补贴：图纸怎么画就怎么站。
     * 只保留一次平移，把模型原点从「主方块中心」挪到 2×2 底座的竖棱上，
     * 不然摆出来的炉子会整体偏半格（主方块在 2×2 的一个角上）。
     */
    @Override
    public void actuallyRender(PoseStack poseStack, XiaFurnaceBlockEntity animatable, BakedGeoModel model,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        if (isReRender) {
            // 第二次渲染的姿势里已经带上了下面的平移和旋转，不能再来一遍
            super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer,
                    true, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
            return;
        }
        poseStack.pushPose();
        // 父类会自己平移 (0.5, 0, 0.5) 再按朝向旋转，这里先补半格，让旋转中心落在 2×2 底座中心。
        // 但 withScale 的缩放是在 preRender 里做的，早于这两次平移：位移会被乘上 SCALE(0.9335)，
        // 补出来只有 0.9335 格而不是 1 格，模型于是朝 -X/-Z 各差 0.0665 格（约 1px），
        // 从正面看就随朝向表现为偏左/偏右。所以这里先把父亲那半格抵掉、再按缩放倒算回去。
        double offset = 1.0D / XiaFurnaceShapes.SCALE - 0.5D;
        poseStack.translate(offset, 0.0D, offset);
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer,
                false, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(XiaFurnaceBlockEntity animatable) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    /**
     * 烟骨头（smoke_0..3）只有点火那一轮才画：动画一停，它们会定在原位变成四团静止的灰块，
     * 所以不在冒烟时直接把整棵骨头分支跳掉，炉体本身不受影响。
     */
    @Override
    public void renderRecursively(PoseStack poseStack, XiaFurnaceBlockEntity animatable, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (bone.getName().startsWith("smoke_")) {
            if (!animatable.getBlockState().getValue(XiaFurnaceBlock.SMOKING)) {
                return;
            }
            // 烟半透明：把这一枝骨头的渲染类型换成 entityTranslucent（开混合、不写深度），
            // 并把顶点 alpha 压到 SMOKE_ALPHA。只对这一枝生效，炉体仍是 cutout。
            RenderType translucent = RenderType.entityTranslucent(getTextureLocation(animatable));
            VertexConsumer smokeBuffer = bufferSource.getBuffer(translucent);
            super.renderRecursively(poseStack, animatable, bone, translucent, bufferSource, smokeBuffer,
                    isReRender, partialTick, packedLight, packedOverlay, red, green, blue, SMOKE_ALPHA);
            return;
        }
        // 皮囊骨头（bellows_neck / bellows_bag）只在装上皮囊后才画
        if (bone.getName().startsWith("bellows_") && !animatable.getBlockState().getValue(XiaFurnaceBlock.BELLOWS)) {
            return;
        }
        // 火舌头（fx_flame）只在点火时才画；其余 fx 方块都藏在金门/风口/膛内的暗处，静止时看不到
        // 金门前的灰坩埚：摆上才画；铜水面按 POT_FILL 一层一层往上长；淌出来那股水只在“接着”时画
        BlockState st = animatable.getBlockState();
        boolean potPresent = st.getValue(XiaFurnaceBlock.POT);
        int potFill = st.getValue(XiaFurnaceBlock.POT_FILL);
        if (bone.getName().startsWith("crucible_body") && !potPresent) {
            return;
        }
        if (bone.getName().startsWith("crucible_copper")) {
            // 骨头名形如 crucible_copper_0 .. _5，序号小于 potFill 的才画
            int layer = 0;
            int idx = bone.getName().lastIndexOf('_');
            if (idx >= 0) {
                try {
                    layer = Integer.parseInt(bone.getName().substring(idx + 1));
                } catch (NumberFormatException ignored) {
                    layer = 0;
                }
            }
            if (!potPresent || layer >= potFill) {
                return;
            }
        }
        if (bone.getName().startsWith("fx_pour") && !st.getValue(XiaFurnaceBlock.POURING)) {
            return;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
