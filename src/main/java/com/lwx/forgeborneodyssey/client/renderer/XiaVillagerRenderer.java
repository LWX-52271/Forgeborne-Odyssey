package com.lwx.forgeborneodyssey.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.lwx.forgeborneodyssey.client.model.XiaVillagerModel;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 几何本身就是按 1 单位 = 1/16 格做的（28 单位 ≈ 1.75 格），所以渲染时不再缩放；
 * 变体之间只换几何与贴图，模型与动画共用。
 */
public class XiaVillagerRenderer extends GeoEntityRenderer<XiaVillagerEntity> {

    public XiaVillagerRenderer(EntityRendererProvider.Context context) {
        super(context, new XiaVillagerModel());
        this.shadowRadius = 0.42F;
        // 干活时右手挂工具（石锤/骨针/石锄/刮刀）
        this.addRenderLayer(new XiaVillagerHeldToolLayer(this));
    }

    /**
     * 外观微差：每个村民按 UUID 派生高矮胖瘦（高 ±6%、宽 ±4%），绕脚底缩放，
     * 这样碰撞箱和走速只差一点，但站成一排时不再像复制粘贴。
     */
    @Override
    public void preRender(PoseStack poseStack, XiaVillagerEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        float width = animatable.getWidthScale();
        poseStack.scale(width, animatable.getHeightScale(), width);
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
