package com.lwx.forgeborneodyssey.client.model;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 七个变体共用一份动画，几何与贴图按变体的资产名切换。
 */
public class XiaVillagerModel extends GeoModel<XiaVillagerEntity> {

    private static final ResourceLocation ANIMATION =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "animations/xia_villager.animation.json");

    @Override
    public ResourceLocation getModelResource(XiaVillagerEntity villager) {
        return new ResourceLocation(ForgeborneOdyssey.MOD_ID,
                "geo/" + villager.getVariant().assetName() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(XiaVillagerEntity villager) {
        return new ResourceLocation(ForgeborneOdyssey.MOD_ID,
                "textures/entity/" + villager.getVariant().assetName() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(XiaVillagerEntity villager) {
        return ANIMATION;
    }
}
