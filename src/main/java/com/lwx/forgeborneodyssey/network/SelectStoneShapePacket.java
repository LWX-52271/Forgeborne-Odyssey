package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.blocks.anvils.AnvilBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 石作面板里定下要整的样子（客户端 -> 服务端）。
 *
 * <p>只带石砧的位置和一个 kind（0 半砖 / 1 楼梯 / 2 墙）；选得对不对、砧上是不是还放着那块石头，
 * 全在服务端核一遍——客户端说了不算，面板只是选择器。选定本身不算动手：料不动、耐久不掉，
 * 真正的凿击还是得拿工具到砧上右键。</p>
 */
public class SelectStoneShapePacket {

    private final BlockPos pos;
    private final int kind;

    public SelectStoneShapePacket(BlockPos pos, int kind) {
        this.pos = pos;
        this.kind = kind;
    }

    public SelectStoneShapePacket(FriendlyByteBuf buffer) {
        this.pos = buffer.readBlockPos();
        this.kind = buffer.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(pos);
        buffer.writeVarInt(kind);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            // 隔着半个地图选样子不算数（也防着点错方块）
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
                return;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof AnvilBlockEntity anvil)) {
                return;
            }
            ItemStack stored = anvil.getStoredItem();
            if (stored.isEmpty() || !AnvilBlockEntity.isShapeable(stored)
                    || AnvilBlockEntity.shapeResultOf(stored, kind).isEmpty()) {
                return;
            }

            anvil.selectShapeKind(kind);
            int[] hits = AnvilBlockEntity.shapeHitsAll(kind);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.anvil.shape_selected",
                    AnvilBlockEntity.shapeName(kind), hits[0], hits[1], hits[2]),
                true
            );
        });
        context.setPacketHandled(true);
    }
}
