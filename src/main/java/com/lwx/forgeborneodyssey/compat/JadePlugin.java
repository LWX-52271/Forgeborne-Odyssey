package com.lwx.forgeborneodyssey.compat;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * 玉（Jade）适配：看夏朝村民时，标题下面多一行「陶工」「长老」「小孩」这样的身份。
 * 玉没装也不会崩，这个类只在自己被扫到时注册。
 */
@WailaPlugin(ForgeborneOdyssey.MOD_ID)
public class JadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(VillagerVariantProvider.INSTANCE, XiaVillagerEntity.class);
    }
}
