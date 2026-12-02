package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.world.structure.StructureDef;
import com.lwx.forgeborneodyssey.world.structure.StructurePlacement;
import com.lwx.forgeborneodyssey.world.structure.StructureUnlocks;
import com.lwx.forgeborneodyssey.world.structure.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端选中了位置：请求服务端把结构建起来（服务端会重新校验位置和材料）。 */
public class PlaceStructurePacket {

    private final String structureId;
    private final BlockPos origin;
    private final int steps;

    public PlaceStructurePacket(String structureId, BlockPos origin, int steps) {
        this.structureId = structureId;
        this.origin = origin;
        this.steps = steps & 3;
    }

    public PlaceStructurePacket(FriendlyByteBuf buffer) {
        this.structureId = buffer.readUtf(64);
        this.origin = buffer.readBlockPos();
        this.steps = buffer.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(structureId, 64);
        buffer.writeBlockPos(origin);
        buffer.writeVarInt(steps);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            StructureDef def = Structures.byId(structureId);
            if (def == null) {
                return;
            }
            // 面板灰显只是界面效果，这里才是真的权威校验
            if (!StructureUnlocks.isDone(player, def)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.structure.locked"), true);
                return;
            }
            if (!StructurePlacement.build(player.level(), player, def, origin, steps)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.structure.failed"), true);
            } else {
                awardStructureAdvancement(player, def);
            }
        });
        context.setPacketHandled(true);
    }

    /**
     * 结构建造完成没法用 JSON 触发器表达（没有「这个结构建好了」的原版触发器），
     * 所以这里按 <code>build_&lt;结构id&gt;</code> 的命名约定补发成就，没有对应成就不做事。
     */
    private static void awardStructureAdvancement(ServerPlayer player, StructureDef def) {
        if (player.getServer() == null) {
            return;
        }
        var advancement = player.getServer().getAdvancements()
                .getAdvancement(new ResourceLocation("forgeborneodyssey", "build_" + def.id));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "build");
        }
    }
}
