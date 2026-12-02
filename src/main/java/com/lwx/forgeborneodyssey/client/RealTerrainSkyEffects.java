package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 真实地形维度的天空效果：只改云的高度。
 *
 * <p>1.20.1 的原版云固定在 y=192（{@link DimensionSpecialEffects#getCloudHeight()}），
 * 在 768 格高、山峰 430+ 的世界里云会埋进山体，从山顶看是"云在下巴底下"。
 * 这里继承原版主世界效果，只把云抬高到 {@link #CLOUD_Y}。</p>
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RealTerrainSkyEffects extends DimensionSpecialEffects.OverworldEffects {

    /** 云层高度（格）。比最高峰（约 470）再高 90 格，山顶能看到云在脚下而不是穿过身体。 */
    public static final float CLOUD_Y = 560.0F;

    @SubscribeEvent
    public static void onRegisterDimensionSpecialEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "real_terrain"), new RealTerrainSkyEffects());
    }

    @Override
    public float getCloudHeight() {
        return CLOUD_Y;
    }
}
