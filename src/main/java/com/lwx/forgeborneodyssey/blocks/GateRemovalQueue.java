package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.HashMap;
import java.util.Map;

/** Destruction at an unloaded boundary. Persist exact addresses, never search a chunk
 * for gates, and don't invoke chunk generation from a block removal callback. */
@Mod.EventBusSubscriber(modid="forgeborneodyssey")
public final class GateRemovalQueue extends SavedData {
    private final Map<Long,Map<BlockPos,String>> byChunk=new HashMap<>();
    private static GateRemovalQueue get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(GateRemovalQueue::load,GateRemovalQueue::new,"forgeborneodyssey_gate_removals");
    }
    private static GateRemovalQueue load(CompoundTag tag) {
        GateRemovalQueue result=new GateRemovalQueue();
        for(Tag entry:tag.getList("Parts",Tag.TAG_COMPOUND)) {
            CompoundTag item=(CompoundTag)entry;
            result.put(BlockPos.of(item.getLong("Pos")),item.getString("State"));
        }
        return result;
    }
    private void put(BlockPos p,String key) {
        byChunk.computeIfAbsent(new ChunkPos(p).toLong(),k->new HashMap<>()).put(p.immutable(),key);
    }
    @Override public CompoundTag save(CompoundTag tag) {
        ListTag parts=new ListTag();
        for(var chunk:byChunk.values()) chunk.forEach((pos,key)->{
            CompoundTag entry=new CompoundTag();
            entry.putLong("Pos",pos.asLong());
            entry.putString("State",key);
            parts.add(entry);
        });
        tag.put("Parts",parts);
        return tag;
    }
    private static String key(BlockState s) {
        if(s.getBlock() instanceof XiaGateBlock)
            s=s.setValue(XiaGateBlock.POWERED,false).setValue(XiaGateBlock.OPEN,false);
        return s.toString();
    }
    static void defer(ServerLevel l,BlockPos pos,BlockState state) {
        GateRemovalQueue q=get(l);
        q.put(pos,key(state));
        q.setDirty();
    }
    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if(!(event.getLevel() instanceof ServerLevel l) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        long index=chunk.getPos().toLong();
        if(!l.getServer().isSameThread() || !get(l).byChunk.containsKey(index)) return;
        l.getServer().tell(new net.minecraft.server.TickTask(l.getServer().getTickCount(),()->{
            if(!l.hasChunk(chunk.getPos().x,chunk.getPos().z)) return;
            GateRemovalQueue queue=get(l);
            var parts=queue.byChunk.remove(index);
            if(parts==null) return;
            queue.setDirty();
            parts.forEach((p,expected)->{
                BlockState state=l.getBlockState(p);
                if(expected.equals(key(state))) XiaGateBlock.removeRemainder(l,p);
            });
        }));
    }
}
