package com.lwx.forgeborneodyssey.events;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 植被燃烧：弓钻点着树叶后，火顺着树冠与树干烧过去；
 * 每烧掉一格树叶/木头，就在原位置留下草木灰（{@link ModItems#PLANT_ASH}）。
 *
 * <p>原版火把可燃方块烧掉时不会掉任何东西，这里在点火时用广度优先把整棵树的
 * 树叶与木头记下来，之后每 10 刻扫一遍：记下的方块一旦不是原来那一格了，
 * 就说明它已经被火烧掉，按格补上草木灰。</p>
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey")
public final class VegetationBurningHandler {

    private static final int SCAN_INTERVAL = 10;
    private static final int MAX_TRACKED = 512;
    private static final int TRACK_TIMEOUT = 3600;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Tracked>> TRACKED = new ConcurrentHashMap<>();

    private VegetationBurningHandler() {
    }

    /**
     * 从被点着的树叶出发，把连着它的树叶、原木、木板一路记下来。
     * 只要不超过 {@link #MAX_TRACKED} 格，整棵树的树干也会包含在内。
     */
    public static void trackVegetation(Level level, BlockPos origin) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!isBurnableVegetation(serverLevel.getBlockState(origin))) return;

        Map<BlockPos, Tracked> tracked = TRACKED.computeIfAbsent(
                level.dimension(), key -> new ConcurrentHashMap<>());
        long expireAt = serverLevel.getGameTime() + TRACK_TIMEOUT;

        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        queue.add(origin.immutable());

        while (!queue.isEmpty() && seen.size() < MAX_TRACKED) {
            BlockPos pos = queue.poll();
            if (!seen.add(pos)) continue;
            if (!serverLevel.isLoaded(pos)) continue;

            BlockState state = serverLevel.getBlockState(pos);
            if (!isBurnableVegetation(state)) continue;

            int ashCount = state.is(BlockTags.LEAVES)
                    ? 1
                    : 1 + serverLevel.random.nextInt(2);
            tracked.put(pos.immutable(), new Tracked(state.getBlock(), ashCount, expireAt));

            for (Direction direction : Direction.values()) {
                queue.add(pos.relative(direction));
            }
        }
    }

    private static boolean isBurnableVegetation(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS_THAT_BURN)
                || state.is(BlockTags.PLANKS);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level)) return;

        long gameTime = level.getGameTime();
        if (gameTime % SCAN_INTERVAL != 0) return;

        Map<BlockPos, Tracked> tracked = TRACKED.get(level.dimension());
        if (tracked == null || tracked.isEmpty()) return;

        Iterator<Map.Entry<BlockPos, Tracked>> iterator = tracked.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Tracked> entry = iterator.next();
            BlockPos pos = entry.getKey();
            Tracked record = entry.getValue();

            if (!level.isLoaded(pos)) continue;
            if (gameTime > record.expireAt) {
                iterator.remove();
                continue;
            }

            BlockState current = level.getBlockState(pos);
            if (current.getBlock() == record.block) continue;

            iterator.remove();
            dropAsh(level, pos, record.ashCount);
        }

        if (tracked.isEmpty()) {
            TRACKED.remove(level.dimension());
        }
    }

    private static void dropAsh(ServerLevel level, BlockPos pos, int count) {
        // 烧空的方块位置有时还压着一朵火；先把这格火掐掉，让灰落得干净。
        // 灰本身已注册为 fireResistant（ModItems.PLANT_ASH），落在火里也不会被烧掉，这里只是顺手清场。
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) {
            level.removeBlock(pos, false);
        }
        ItemStack ash = new ItemStack(ModItems.PLANT_ASH.get(), count);
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ash);
    }

    private static final class Tracked {
        private final Block block;
        private final int ashCount;
        private final long expireAt;

        private Tracked(Block block, int ashCount, long expireAt) {
            this.block = block;
            this.ashCount = ashCount;
            this.expireAt = expireAt;
        }
    }
}
