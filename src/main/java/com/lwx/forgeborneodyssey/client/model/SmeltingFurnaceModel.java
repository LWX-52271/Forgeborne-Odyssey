package com.lwx.forgeborneodyssey.client.model;

import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 熔炼炉的 GeckoLib 模型：两块外范合成的泥条炉身、炉膛里的火、风口陶管与皮囊、坩埚、各种物料。
 * 贴图是一张 128×128 图集，geo 里每个面单独指到图集上的一块砖。
 */
public class SmeltingFurnaceModel extends GeoModel<SmeltingFurnaceBlockEntity> {

    private static final ResourceLocation MODEL =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "geo/smelting_furnace.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "textures/block/smelting_furnace.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "animations/smelting_furnace.animation.json");

    @Override
    public ResourceLocation getModelResource(SmeltingFurnaceBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(SmeltingFurnaceBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(SmeltingFurnaceBlockEntity animatable) {
        return ANIMATION;
    }
}
