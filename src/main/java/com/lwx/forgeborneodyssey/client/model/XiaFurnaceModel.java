package com.lwx.forgeborneodyssey.client.model;

import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 竖炉的 GeckoLib 模型：一个 furnace_body 骨骼 + 四团烟。
 */
public class XiaFurnaceModel extends GeoModel<XiaFurnaceBlockEntity> {

    private static final ResourceLocation MODEL =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "geo/xia_furnace.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "textures/block/xia_furnace.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "animations/xia_furnace.animation.json");

    @Override
    public ResourceLocation getModelResource(XiaFurnaceBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(XiaFurnaceBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(XiaFurnaceBlockEntity animatable) {
        return ANIMATION;
    }
}
