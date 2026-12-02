package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.util.Knapping;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 敲石面板里按下"确认开敲"（客户端 -> 服务端）。
 *
 * <p>只带一个 toolId（0 刀 / 1 铲 / 2 镰 / 3 矛）；扣料与成败判定全在服务端做，
 * 客户端说了不算，面板只是选择器。</p>
 */
public class KnapRequestPacket {

    private final int toolId;

    public KnapRequestPacket(int toolId) {
        this.toolId = toolId;
    }

    public KnapRequestPacket(FriendlyByteBuf buffer) {
        this.toolId = buffer.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(toolId);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                Knapping.perform(player, toolId);
            }
        });
        context.setPacketHandled(true);
    }
}
