package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.world.structure.StructureDef;
import com.lwx.forgeborneodyssey.world.structure.StructureUnlocks;
import com.lwx.forgeborneodyssey.world.structure.Structures;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 客户端 -> 服务端：营造图面板开了，问一下哪些结构能建。 */
public class RequestStructureUnlocksPacket {

    public RequestStructureUnlocksPacket() {
    }

    public RequestStructureUnlocksPacket(FriendlyByteBuf buffer) {
    }

    public void toBytes(FriendlyByteBuf buffer) {
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            List<String> ids = new ArrayList<>();
            for (StructureDef def : Structures.all()) {
                if (StructureUnlocks.isDone(player, def)) {
                    ids.add(def.id);
                }
            }
            ModMessages.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new StructureUnlocksPacket(ids));
        });
        context.setPacketHandled(true);
    }
}