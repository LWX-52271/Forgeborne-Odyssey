package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.XiaGateBlock;
import com.lwx.forgeborneodyssey.blocks.XiaGateEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class XiaGateRenderer extends GeoBlockRenderer<XiaGateEntity> {
    public XiaGateRenderer(BlockEntityRendererProvider.Context ctx) { super(new Model()); }

    @Override protected Direction getFacing(XiaGateEntity e) { return e.getBlockState().getValue(XiaGateBlock.FACING); }
    @Override protected void rotateBlock(Direction d,PoseStack pose) {
        pose.mulPose(Axis.YP.rotationDegrees(switch(d){case EAST->-90;case SOUTH->180;case WEST->90;default->0;}));
    }
    private static final class Model extends GeoModel<XiaGateEntity> {
        private static ResourceLocation id(String path) { return new ResourceLocation("forgeborneodyssey",path); }
        private static final ResourceLocation[] MODELS={id("geo/xia_gate.geo.json"),
                id("geo/xia_house_gate.geo.json"),id("geo/xia_store_gate.geo.json")};
        private static final ResourceLocation TEXTURE=id("textures/block/xia_gate.png");
        private static final ResourceLocation ANIM=id("animations/xia_gate.animation.json");
        @Override public ResourceLocation getModelResource(XiaGateEntity e) { return MODELS[XiaGateBlock.base(e.getBlockState())/3]; }
        @Override public ResourceLocation getTextureResource(XiaGateEntity e) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(XiaGateEntity e) { return ANIM; }
        @Override public void setCustomAnimations(XiaGateEntity e,long instance,AnimationState<XiaGateEntity> state) {
            float t=e.progress(state.getPartialTick());
            float angle=com.lwx.forgeborneodyssey.world.xia.GateLayout.angle(t);
            // Bedrock X is mirrored by GeckoLib. Model faces north before rotateBlock.
            float yaw=e.getBlockState().getValue(XiaGateBlock.HINGE)==DoorHingeSide.LEFT?-angle:angle;
            getBone("left_leaf").orElseThrow().setRotY(yaw);
            getBone("right_leaf").orElseThrow().setRotY(-yaw);
        }
    }
}
