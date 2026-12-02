package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.util.Handcrafting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 徒手面板里一样活干完了（客户端 -> 服务端）。
 *
 * <p>只带配方 id：够不够料、扣哪几格、出什么，全在服务端重算。
 * 面板只是选择器与进度条，它说"做完了"不作数。</p>
 */
public class HandcraftRequestPacket {

    private final ResourceLocation recipeId;

    public HandcraftRequestPacket(ResourceLocation recipeId) {
        this.recipeId = recipeId;
    }

    public HandcraftRequestPacket(FriendlyByteBuf buffer) {
        this.recipeId = buffer.readResourceLocation();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(recipeId);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                Handcrafting.perform(player, recipeId);
            }
        });
        context.setPacketHandled(true);
    }
}
