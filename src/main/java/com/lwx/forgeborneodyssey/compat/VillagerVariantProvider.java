package com.lwx.forgeborneodyssey.compat;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * 给夏朝村民加一行身份。空心手/小孩也照实写，免得看起来都一个样。
 */
public enum VillagerVariantProvider implements IEntityComponentProvider {
    INSTANCE;

    private static final ResourceLocation UID =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "villager_variant");

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (accessor.getEntity() instanceof XiaVillagerEntity villager) {
            tooltip.add(Component.translatable("jade." + ForgeborneOdyssey.MOD_ID + ".variant",
                    villager.getVariant().cnName()));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
