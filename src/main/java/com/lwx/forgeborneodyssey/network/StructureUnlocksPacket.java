package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.world.structure.StructureUnlocks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 服务端 -> 客户端：告诉营造图面板哪些结构已经解锁了。 */
public class StructureUnlocksPacket {

    /** 结构就那么几个，回执里最多带这么多条，防手滑。 */
    private static final int MAX_IDS = 256;

    private final List<String> unlockedIds;

    public StructureUnlocksPacket(List<String> unlockedIds) {
        this.unlockedIds = unlockedIds;
    }

    public StructureUnlocksPacket(FriendlyByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), MAX_IDS);
        List<String> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(buffer.readUtf(64));
        }
        this.unlockedIds = ids;
    }

    public void toBytes(FriendlyByteBuf buffer) {
        int count = Math.min(unlockedIds.size(), MAX_IDS);
        buffer.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            buffer.writeUtf(unlockedIds.get(i), 64);
        }
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> StructureUnlocks.acceptClient(unlockedIds));
        context.setPacketHandled(true);
    }
}
