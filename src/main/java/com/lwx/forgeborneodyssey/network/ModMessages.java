package com.lwx.forgeborneodyssey.network;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 网络通道注册
 */
public class ModMessages {
    
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ForgeborneOdyssey.MOD_ID, "main"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );
    
    private static int messageID = 0;
    
    /**
     * 注册网络消息
     */
    public static void register() {
        // 锻造敲击（客户端 -> 服务端）
        CHANNEL.messageBuilder(ForgingHitPacket.class, messageID++)
            .encoder(ForgingHitPacket::toBytes)
            .decoder(ForgingHitPacket::new)
            .consumerMainThread(ForgingHitPacket::handle)
            .add();
        
        // 更新光标位置（服务端 -> 客户端）
        CHANNEL.messageBuilder(UpdateCursorPacket.class, messageID++)
            .encoder(UpdateCursorPacket::toBytes)
            .decoder(UpdateCursorPacket::new)
            .consumerMainThread(UpdateCursorPacket::handle)
            .add();
        
        // 更新锻造数据（服务端 -> 客户端）
        CHANNEL.messageBuilder(UpdateForgingDataPacket.class, messageID++)
            .encoder(UpdateForgingDataPacket::toBytes)
            .decoder(UpdateForgingDataPacket::new)
            .consumerMainThread(UpdateForgingDataPacket::handle)
            .add();
        
        // 同步石砧金属选择 GUI 数据（服务端 -> 客户端）
        CHANNEL.messageBuilder(SyncMetalSelectionDataPacket.class, messageID++)
            .encoder(SyncMetalSelectionDataPacket::toBytes)
            .decoder(SyncMetalSelectionDataPacket::new)
            .consumerMainThread(SyncMetalSelectionDataPacket::handle)
            .add();
        
        // 金属选择确认（客户端 -> 服务端）
        CHANNEL.messageBuilder(ConfirmMetalSelectionPacket.class, messageID++)
            .encoder(ConfirmMetalSelectionPacket::toBytes)
            .decoder(ConfirmMetalSelectionPacket::new)
            .consumerMainThread(ConfirmMetalSelectionPacket::handle)
            .add();
        
        // 锻造火花粒子效果（服务端 -> 客户端）
        CHANNEL.messageBuilder(ForgingSparkPacket.class, messageID++)
            .encoder(ForgingSparkPacket::toBytes)
            .decoder(ForgingSparkPacket::new)
            .consumerMainThread(ForgingSparkPacket::handle)
            .add();
        
        // 挖掘动作同步（服务端 -> 所有客户端）
        CHANNEL.messageBuilder(MiningActionPacket.class, messageID++)
            .encoder(MiningActionPacket::toBytes)
            .decoder(MiningActionPacket::new)
            .consumerMainThread(MiningActionPacket::handle)
            .add();
        
        // 应力值同步（服务端 -> 所有客户端）
        CHANNEL.messageBuilder(SyncStressPacket.class, messageID++)
            .encoder(SyncStressPacket::toBytes)
            .decoder(SyncStressPacket::new)
            .consumerMainThread(SyncStressPacket::handle)
            .add();

        // 火裂采矿热量同步（服务端 -> 所有客户端）
        CHANNEL.messageBuilder(FireCrackSyncPacket.class, messageID++)
            .encoder(FireCrackSyncPacket::toBytes)
            .decoder(FireCrackSyncPacket::new)
            .consumerMainThread(FireCrackSyncPacket::handle)
            .add();

        // 火裂采矿热量批量同步（服务端 -> 所有客户端）
        CHANNEL.messageBuilder(FireCrackBatchSyncPacket.class, messageID++)
            .encoder(FireCrackBatchSyncPacket::toBytes)
            .decoder(FireCrackBatchSyncPacket::new)
            .consumerMainThread(FireCrackBatchSyncPacket::handle)
            .add();

        // 爬行状态同步（服务端 -> 客户端）
        CHANNEL.messageBuilder(SyncCrawlStatePacket.class, messageID++)
            .encoder(SyncCrawlStatePacket::toBytes)
            .decoder(SyncCrawlStatePacket::new)
            .consumerMainThread(SyncCrawlStatePacket::handle)
            .add();

        // 吹管吹气粒子效果（服务端 -> 客户端）
        CHANNEL.messageBuilder(BlowpipeBurstPacket.class, messageID++)
            .encoder(BlowpipeBurstPacket::toBytes)
            .decoder(BlowpipeBurstPacket::new)
            .consumerMainThread(BlowpipeBurstPacket::handle)
            .add();

        // 力气数据同步（服务端 -> 客户端）
        CHANNEL.messageBuilder(SyncStrengthPacket.class, messageID++)
            .encoder(SyncStrengthPacket::toBytes)
            .decoder(SyncStrengthPacket::new)
            .consumerMainThread(SyncStrengthPacket::handle)
            .add();

        // 挖空土坑持续输入（客户端 -> 服务端）
        CHANNEL.messageBuilder(PitDiggingInputPacket.class, messageID++)
            .encoder(PitDiggingInputPacket::toBytes)
            .decoder(PitDiggingInputPacket::new)
            .consumerMainThread(PitDiggingInputPacket::handle)
            .add();

        // 白灰面同步（服务端 -> 客户端）
        CHANNEL.messageBuilder(LimePlasterSyncPacket.class, messageID++)
            .encoder(LimePlasterSyncPacket::toBytes)
            .decoder(LimePlasterSyncPacket::new)
            .consumerMainThread(LimePlasterSyncPacket::handle)
            .add();

        // 教程任务同步（服务端 -> 客户端）
        CHANNEL.messageBuilder(SyncTutorialTasksPacket.class, messageID++)
            .encoder(SyncTutorialTasksPacket::toBytes)
            .decoder(SyncTutorialTasksPacket::new)
            .consumerMainThread(SyncTutorialTasksPacket::handle)
            .add();

        // 口渴值同步（服务端 -> 客户端）
        CHANNEL.messageBuilder(SyncThirstPacket.class, messageID++)
            .encoder(SyncThirstPacket::toBytes)
            .decoder(SyncThirstPacket::new)
            .consumerMainThread(SyncThirstPacket::handle)
            .add();

        // 营造图：请求建造多方块结构（客户端 -> 服务端）
        CHANNEL.messageBuilder(PlaceStructurePacket.class, messageID++)
            .encoder(PlaceStructurePacket::toBytes)
            .decoder(PlaceStructurePacket::new)
            .consumerMainThread(PlaceStructurePacket::handle)
            .add();

        // 营造图：面板开了，问一下哪些结构解锁了（客户端 -> 服务端）
        CHANNEL.messageBuilder(RequestStructureUnlocksPacket.class, messageID++)
            .encoder(RequestStructureUnlocksPacket::toBytes)
            .decoder(RequestStructureUnlocksPacket::new)
            .consumerMainThread(RequestStructureUnlocksPacket::handle)
            .add();

        // 敲石面板：确认开敲（客户端 -> 服务端）
        CHANNEL.messageBuilder(KnapRequestPacket.class, messageID++)
            .encoder(KnapRequestPacket::toBytes)
            .decoder(KnapRequestPacket::new)
            .consumerMainThread(KnapRequestPacket::handle)
            .add();

        // 营造图：回传结构解锁表（服务端 -> 客户端）
        CHANNEL.messageBuilder(StructureUnlocksPacket.class, messageID++)
            .encoder(StructureUnlocksPacket::toBytes)
            .decoder(StructureUnlocksPacket::new)
            .consumerMainThread(StructureUnlocksPacket::handle)
            .add();

        // 徒手面板：一样活干完了（客户端 -> 服务端）
        CHANNEL.messageBuilder(HandcraftRequestPacket.class, messageID++)
            .encoder(HandcraftRequestPacket::toBytes)
            .decoder(HandcraftRequestPacket::new)
            .consumerMainThread(HandcraftRequestPacket::handle)
            .add();

        // 石作面板：定下这块石头要整成什么（客户端 -> 服务端）
        CHANNEL.messageBuilder(SelectStoneShapePacket.class, messageID++)
            .encoder(SelectStoneShapePacket::toBytes)
            .decoder(SelectStoneShapePacket::new)
            .consumerMainThread(SelectStoneShapePacket::handle)
            .add();
    }
}