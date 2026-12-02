package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 进世界时把「这个存档到底用的是哪套地形」写进日志。
 *
 * <p>排查“洞穴/高度不对”时，最先要排除的就是“世界类型没选真实地形”——
 * 那种情况下生成器设置是 {@code minecraft:overworld}，洞穴、山高全是原版，
 * 和我们的 JSON 一点关系都没有。以前只能靠让玩家跑 probe 命令确认，
 * 现在日志里一行就能看出来。
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TerrainWorldAudit {

    private static final Logger LOGGER = LoggerFactory.getLogger("forgeborneodyssey/terrain");

    private TerrainWorldAudit() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }
        String dimensionType = overworld.dimensionTypeId().location().toString();
        ChunkGenerator generator = overworld.getChunkSource().getGenerator();
        String settings = "n/a";
        if (generator instanceof NoiseBasedChunkGenerator noise) {
            settings = noise.generatorSettings().unwrapKey()
                    .map(key -> key.location().toString())
                    .orElse("<inline>");
        }
        boolean ours = LandformLocator.isOurTerrain(overworld);
        boolean province = LandformLocator.isRealTerrain(overworld);
        String verdict = province
                ? "是（真实地形·省份海拔）"
                : ours ? "是（模组地形预设，但不是省份系统）"
                : "否（这是原版地形，洞穴/高度都是原版的）";
        LOGGER.info("[真实地形] 存档={} dimension_type={} generator_settings={} 真实地形={}",
                overworld.getServer().getWorldData().getLevelName(),
                dimensionType,
                settings,
                verdict);
    }
}
