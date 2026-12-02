package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.blocks.BoulderBlock;
import com.lwx.forgeborneodyssey.blocks.CopperGrassFlowerBlock;
import com.lwx.forgeborneodyssey.geology.GeoDebug;
import com.lwx.forgeborneodyssey.geology.GeoEventHandler;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.geology.GeoTour;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.lwx.forgeborneodyssey.world.LandformLocator;
import com.lwx.forgeborneodyssey.world.TerrainProbe;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.Commands.argument;

@Mod.EventBusSubscriber
public class ModCommands {

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(
            literal("forgeodyssey")
                .then(literal("test")
                    .executes(ModCommands::testCommand)
                )
                .then(literal("stress")
                    .then(argument("value", FloatArgumentType.floatArg(0, 60))
                        .executes(ModCommands::setStressCommand)
                    )
                )
                .then(literal("generate")
                    .then(literal("surface_cobblestone")
                        .executes(ModCommands::generateSurfaceCobblestone)
                    )
                    .then(literal("boulder")
                        .executes(ModCommands::generateBoulder)
                    )
                )
                .then(literal("find")
                    .then(literal("nearest_copper")
                        .executes(context -> findNearestNaturalMetal((CommandContext<CommandSourceStack>) context, ModBlocks.NATURAL_COPPER_BLOCK.get()))
                    )
                    .then(literal("nearest_silver")
                        .executes(context -> findNearestNaturalMetal((CommandContext<CommandSourceStack>) context, ModBlocks.NATURAL_SILVER_BLOCK.get()))
                    )
                    .then(literal("nearest_gold")
                        .executes(context -> findNearestNaturalMetal((CommandContext<CommandSourceStack>) context, ModBlocks.NATURAL_GOLD_BLOCK.get()))
                    )
                    .then(literal("nearest_boulder")
                        .executes(ModCommands::findNearestBoulder)
                    )

                )
                .then(literal("geo")
                    .then(literal("probe")
                        .executes(context -> TerrainProbe.run(context, 1024, 64))
                        .then(argument("radius", IntegerArgumentType.integer(64, 8192))
                            .executes(context -> TerrainProbe.run(context,
                                IntegerArgumentType.getInteger(context, "radius"), 64))
                            .then(argument("step", IntegerArgumentType.integer(8, 256))
                                .executes(context -> TerrainProbe.run(context,
                                    IntegerArgumentType.getInteger(context, "radius"),
                                    IntegerArgumentType.getInteger(context, "step"))))
                        )
                    )
                    .then(literal("info")
                        .executes(ModCommands::geoInfo)
                    )
                    .then(literal("stats")
                        .executes(ModCommands::geoStats)
                    )
                    .then(literal("reveal")
                        .executes(context -> geoReveal(context, 48, 4, 0))
                        .then(argument("width", IntegerArgumentType.integer(8, 256))
                            .executes(context -> geoReveal(context,
                                IntegerArgumentType.getInteger(context, "width"), 4, 0))
                            .then(argument("depth", IntegerArgumentType.integer(1, 32))
                                .executes(context -> geoReveal(context,
                                    IntegerArgumentType.getInteger(context, "width"),
                                    IntegerArgumentType.getInteger(context, "depth"), 0))
                                .then(argument("height", IntegerArgumentType.integer(0, 384))
                                    .executes(context -> geoReveal(context,
                                        IntegerArgumentType.getInteger(context, "width"),
                                        IntegerArgumentType.getInteger(context, "depth"),
                                        IntegerArgumentType.getInteger(context, "height"))))
                            )
                        )
                    )
                    .then(literal("tp")
                        .then(literal("fault").executes(context -> geoTour(context, "fault", false)))
                        .then(literal("batholith").executes(context -> geoTour(context, "batholith", false)))
                        .then(literal("dike").executes(context -> geoTour(context, "dike", false)))
                        .then(literal("sill").executes(context -> geoTour(context, "sill", false)))
                    )
                    .then(literal("show")
                        .then(literal("fault").executes(context -> geoTour(context, "fault", true)))
                        .then(literal("batholith").executes(context -> geoTour(context, "batholith", true)))
                        .then(literal("dike").executes(context -> geoTour(context, "dike", true)))
                        .then(literal("sill").executes(context -> geoTour(context, "sill", true)))
                    )
                )
                .then(literal("coppergrass")
                    .then(literal("set")
                        .then(argument("age", IntegerArgumentType.integer(0, 4))
                            .executes(ModCommands::setCopperGrassAge)
                        )
                    )
                )
                .then(literal("strength")
                    .then(literal("set")
                        .then(argument("level", IntegerArgumentType.integer(0, 50))
                            .executes(StrengthCommands.setStrength())
                        )
                    )
                    .then(literal("get")
                        .executes(StrengthCommands.getStrength())
                    )
                    .then(literal("stats")
                        .executes(StrengthCommands.statsStrength())
                    )
                    .then(literal("max")
                        .executes(StrengthCommands.maxStrength())
                    )
                    .then(literal("progress")
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                            .executes(StrengthCommands.setProgress())
                        )
                    )
                    .then(literal("reset")
                        .executes(StrengthCommands.resetStrength())
                    )
                    .then(literal("toggle")
                        .executes(StrengthCommands.toggleStrengthSystem())
                    )
                    .then(literal("enable")
                        .executes(StrengthCommands.enableStrengthSystem())
                    )
                    .then(literal("disable")
                        .executes(StrengthCommands.disableStrengthSystem())
                    )
                )
                .then(literal("kiln")
                    .then(literal("heat")
                        .then(argument("value", FloatArgumentType.floatArg(0, 1200))
                            .executes(KilnCommands.setKilnHeat())
                        )
                    )
                    .then(literal("peaktemp")
                        .then(argument("value", FloatArgumentType.floatArg(0, 1200))
                            .executes(KilnCommands.setKilnPeakTemp())
                        )
                    )
                    .then(literal("fuel")
                        .then(argument("count", IntegerArgumentType.integer(0, 24))
                            .executes(KilnCommands.setKilnFuel())
                        )
                    )
                    .then(literal("ignite")
                        .executes(KilnCommands.igniteKiln())
                    )
                    .then(literal("cool")
                        .executes(KilnCommands.coolKiln())
                    )
                    .then(literal("done")
                        .executes(KilnCommands.doneKiln())
                    )
                    .then(literal("oxygen")
                        .then(argument("value", IntegerArgumentType.integer(-100, 100))
                            .executes(KilnCommands.setKilnOxygen())
                        )
                    )
                    .then(literal("blow")
                        .executes(KilnCommands.blowKiln())
                    )
                    .then(literal("hightemp")
                        .then(argument("ticks", IntegerArgumentType.integer(0, 10000))
                            .executes(KilnCommands.setKilnHighTemp())
                        )
                    )
                    .then(literal("info")
                        .executes(KilnCommands.infoKiln())
                    )
                )
                .then(literal("bison")
                    .then(literal("graze").executes(BisonCommands.bisonGraze()))
                    .then(literal("threaten").executes(BisonCommands.bisonThreaten()))
                    .then(literal("rest").executes(BisonCommands.bisonRest()))
                    .then(literal("wake").executes(BisonCommands.bisonWake()))
                    .then(literal("attack").executes(BisonCommands.bisonAttack()))
                    .then(literal("fight").executes(BisonCommands.bisonFight()))
                )
                .then(literal("samplenoise")
                    .executes(ModCommands::sampleNoiseAtPlayer)
                    .then(argument("x", IntegerArgumentType.integer())
                        .then(argument("z", IntegerArgumentType.integer())
                            .executes(ModCommands::sampleNoiseAtCoord)
                        )
                    )
                )
        );

        registerLocateLandform(dispatcher);
    }

    /**
     * 给原版 /locate 挂一个 landform 分支：/locate landform <type> [radius]
     * 纯噪声采样，不生成区块（和原版 /locate structure 一样快）。
     */
    private static void registerLocateLandform(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> locate = dispatcher.getRoot().getChild("locate");
        if (locate == null) {
            return;
        }

        LiteralCommandNode<CommandSourceStack> landform = literal("landform")
                .requires(source -> source.hasPermission(2))
                .executes(ModCommands::listLandforms)
                .then(argument("type", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(LandformLocator.Landform.values())
                                        .map(value -> value.id), builder))
                        .executes(context -> locateLandform(context,
                                StringArgumentType.getString(context, "type"), 4096))
                        .then(argument("radius", IntegerArgumentType.integer(256, 16384))
                                .executes(context -> locateLandform(context,
                                        StringArgumentType.getString(context, "type"),
                                        IntegerArgumentType.getInteger(context, "radius")))))
                .build();
        locate.addChild(landform);
    }

    private static int listLandforms(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal(
                "§6/locate landform <plain|hills|basin|mountain|plateau> [radius]§r"
                        + "\n§7找最近的平原 / 丘陵 / 盆地 / 山地 / 高原"
                        + "（纯噪声搜索，默认半径 4096 格）"), false);
        return 1;
    }

    private static int locateLandform(CommandContext<CommandSourceStack> context, String id, int radius) {
        CommandSourceStack source = context.getSource();
        LandformLocator.Landform type = LandformLocator.Landform.byId(id);
        if (type == null) {
            source.sendFailure(Component.literal("§c未知地形：" + id
                    + "（可用：plain / hills / basin / mountain / plateau）"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        if (!LandformLocator.isRealTerrain(level)) {
            source.sendFailure(Component.literal("§c当前维度不是「真实地形」生成器，没有地形省份可找"));
            return 0;
        }

        BlockPos from = BlockPos.containing(source.getPosition());
        long start = System.nanoTime();
        LandformLocator.Hit hit = LandformLocator.findNear(level, from, type, radius);
        double millis = (System.nanoTime() - start) / 1_000_000.0;

        if (hit == null) {
            int wider = Math.min(radius * 2, 16384);
            source.sendSuccess(() -> Component.literal(String.format(
                    "§e在 %d 格范围内没找到%s（用时 %.0f ms）§7，可以试试：/locate landform %s %d",
                    radius, type.zh, millis, type.id, wider)), false);
            return 0;
        }

        BlockPos pos = hit.pos();
        int distance = (int) Math.round(Math.sqrt(
                (double) (pos.getX() - from.getX()) * (pos.getX() - from.getX())
                        + (double) (pos.getZ() - from.getZ()) * (pos.getZ() - from.getZ())));
        String tpCommand = "/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        Component coords = Component.literal("[" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]")
                .withStyle(style -> style.withColor(ChatFormatting.YELLOW)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, tpCommand)));

        source.sendSuccess(() -> Component.literal("§a最近的" + type.zh + "：").append(coords)
                .append(Component.literal(String.format("§a，距离 §e%d§a 格，地表 y=%d（用时 %.0f ms）",
                        distance, hit.surfaceY(), millis))), false);
        return 1;
    }

    private static int testCommand(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.translatable("command.forgeborneodyssey.test.loaded"), false);
        return 1;
    }

    private static int setCopperGrassAge(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        int age = IntegerArgumentType.getInteger(context, "age");
        ServerLevel level = player.serverLevel();

        HitResult hit = player.pick(10.0D, 0.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.copper_grass.target"));
            return 0;
        }

        BlockHitResult blockHit = (BlockHitResult) hit;
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);

        if (!(state.getBlock() instanceof CopperGrassFlowerBlock)) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.copper_grass.not_target"));
            return 0;
        }

        String[] ageNames = {"幼苗期", "幼苗期", "成熟期", "盛花期", "枯萎态"};
        level.setBlock(pos, state.setValue(CopperGrassFlowerBlock.AGE, age)
                .setValue(CopperGrassFlowerBlock.FROZEN, true), 3);

        source.sendSuccess(() -> Component.literal(
                "§a已将铜草花设为 §e" + ageNames[age] + "§a（已冻结，不再自然变化）"), true);
        return 1;
    }

    /**
     * 设置应力值命令：/forgeodyssey stress <value>
     */
    private static int setStressCommand(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        float stressValue = FloatArgumentType.getFloat(context, "value");
        BlockPos targetPos = player.blockPosition().below();
        ServerLevel level = player.serverLevel();
        net.minecraft.world.level.block.entity.BlockEntity blockEntity = level.getBlockEntity(targetPos);

        if (blockEntity instanceof com.lwx.forgeborneodyssey.blocks.StressBlockEntity stressBlockEntity) {
            stressBlockEntity.setStress(stressValue);

            Block block = level.getBlockState(targetPos).getBlock();
            float maxStress = com.lwx.forgeborneodyssey.api.ForgeborneAPI.getMaxStress(block);
            int crackStage;
            if (maxStress > 0) {
                crackStage = Math.min((int)((stressValue / maxStress) * 10), 9);
            } else {
                crackStage = 0;
            }

            source.sendSuccess(() -> Component.literal(
                String.format("§a✓ 已设置应力值为 §e%.1f§a，裂纹阶段：§b%d", stressValue, crackStage)
            ), false);
        } else {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.stress.not_stress_block"));
        }

        return 1;
    }

    private static int generateSurfaceCobblestone(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        BlockPos playerPos = player.blockPosition();

        BlockPos generatePos = playerPos.above();
        level.setBlock(generatePos, ModBlocks.SURFACE_COBBLESTONE_BLOCK.get().defaultBlockState(), 2);

        source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.surface_cobblestone.generated", generatePos), false);
        return 1;
    }

    private static int generateBoulder(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        BlockPos base = player.blockPosition();
        BlockPos placePos = null;
        for (int dy = 0; dy <= 4 && placePos == null; dy++) {
            BlockPos candidate = base.above(dy);
            if (level.getBlockState(candidate).canBeReplaced() && level.getBlockState(candidate.below()).isSolid()) {
                placePos = candidate;
            }
        }

        if (placePos == null) {
            source.sendFailure(Component.literal("§c脚下四格内没有能放下砾石的空位"));
            return 0;
        }

        BlockState state = boulderStateFor(level, placePos);
        BlockPos target = placePos;
        level.setBlock(target, state, 3);

        source.sendSuccess(() -> Component.literal(String.format(
            "§a✓ 在 [%d, %d, %d] 放了一块%s §7（手持石凿右键凿四下就是石砧）",
            target.getX(), target.getY(), target.getZ(),
            state.getBlock().getName().getString())), false);
        return 1;
    }

    /** 按当前位置的地表岩类选砾石，和世界生成里 getBoulderState 的映射保持一致。 */
    private static BlockState boulderStateFor(ServerLevel level, BlockPos pos) {
        RockClass surfaceRock = GeoStrataReplacer.getSurfaceRockClass(
            pos.getX(), pos.getZ(),
            level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()),
            level.getSeed());

        Block boulder = switch (surfaceRock.category) {
            case PLUTONIC, VOLCANIC -> ModBlocks.BASALT_BOULDER.get();
            case METAMORPHIC -> ModBlocks.QUARTZITE_BOULDER.get();
            case CHEMICAL -> ModBlocks.QUARTZ_SANDSTONE_BOULDER.get();
            default -> ModBlocks.COARSE_SANDSTONE_BOULDER.get();
        };

        return boulder.defaultBlockState().setValue(BoulderBlock.FACING,
            Direction.Plane.HORIZONTAL.getRandomDirection(level.random));
    }

    private static int findNearestBoulder(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        BlockPos playerPos = player.blockPosition();
        int searchRadius = 192;

        Block[] boulders = new Block[] {
            ModBlocks.BASALT_BOULDER.get(),
            ModBlocks.QUARTZITE_BOULDER.get(),
            ModBlocks.QUARTZ_SANDSTONE_BOULDER.get(),
            ModBlocks.COARSE_SANDSTONE_BOULDER.get()
        };

        BlockPos nearest = null;
        Block nearestBlock = null;
        for (Block boulder : boulders) {
            BlockPos found = findNearestMetalBlockOptimized(level, playerPos, boulder, searchRadius, 40, 220);
            if (found != null && (nearest == null || playerPos.distSqr(found) < playerPos.distSqr(nearest))) {
                nearest = found;
                nearestBlock = boulder;
            }
        }

        if (nearest == null) {
            source.sendSuccess(() -> Component.literal(String.format(
                "§c✗ 在 %d 格范围内没找到大砾石\n§7河谷/湖岸最容易出；也可以先 §f/forgeodyssey generate boulder§7 自己放一块来试凿",
                searchRadius)), false);
            return 0;
        }

        BlockPos target = nearest;
        String name = nearestBlock.getName().getString();
        double distance = Math.sqrt(playerPos.distSqr(nearest));

        source.sendSuccess(() -> Component.literal(String.format(
            "§a✓ 最近的大砾石：§f%s §3位置：[%d, %d, %d]，距离：%.1f 格",
            name, target.getX(), target.getY(), target.getZ(), distance)), false);
        source.sendSuccess(() -> Component.literal(String.format(
            "§a导航：向 %s 方向走 %.1f 格", getDirectionText(playerPos, target), distance)), false);
        return 1;
    }

    private static int findNearestNaturalMetal(CommandContext<CommandSourceStack> context, Block targetBlock) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        BlockPos playerPos = player.blockPosition();

        int searchRadius = 128;
        int minHeight = 50;
        int maxHeight = 200;

        if (targetBlock == ModBlocks.NATURAL_GOLD_BLOCK.get()) {
            minHeight = 55;
            maxHeight = 75;
            source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.natural_gold"), true);
        } else if (targetBlock == ModBlocks.NATURAL_SILVER_BLOCK.get()) {
            minHeight = 80;
            maxHeight = 200;
            source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.natural_silver"), true);
        } else if (targetBlock == ModBlocks.NATURAL_COPPER_BLOCK.get()) {
            minHeight = 65;
            maxHeight = 180;
            source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.natural_copper"), true);
        }

        BlockPos nearestMetalPos = findNearestMetalBlockOptimized(level, playerPos, targetBlock, searchRadius, minHeight, maxHeight);

        if (nearestMetalPos != null) {
            double distance = Math.sqrt(playerPos.distSqr(nearestMetalPos));
            String metalName = targetBlock.getName().getString();

            String colorCode = targetBlock == ModBlocks.NATURAL_COPPER_BLOCK.get() ? "§c" :
                               targetBlock == ModBlocks.NATURAL_SILVER_BLOCK.get() ? "§f" :
                               targetBlock == ModBlocks.NATURAL_GOLD_BLOCK.get() ? "§e" : "§7";

            source.sendSuccess(() -> Component.literal(
                String.format("%s✓ 找到%s! §3位置：[%d, %d, %d], §3距离：%.1f 格",
                    colorCode, metalName, nearestMetalPos.getX(), nearestMetalPos.getY(), nearestMetalPos.getZ(), distance)), false);

            source.sendSuccess(() -> Component.literal(
                String.format("§a导航：从当前位置向 %s方向走 %.1f 格",
                    getDirectionText(playerPos, nearestMetalPos), distance)), false);
        } else {
            String metalName = targetBlock.getName().getString();
            source.sendSuccess(() -> Component.literal(
                String.format("§c✗ 在 %d 格范围内未找到%s\n", searchRadius, metalName)), false);

            if (targetBlock == ModBlocks.NATURAL_GOLD_BLOCK.get()) {
                source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.hint_gold"), false);
            } else if (targetBlock == ModBlocks.NATURAL_SILVER_BLOCK.get()) {
                source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.hint_silver"), false);
            } else if (targetBlock == ModBlocks.NATURAL_COPPER_BLOCK.get()) {
                source.sendSuccess(() -> Component.translatable("command.forgeborneodyssey.search.hint_copper"), false);
            }
        }

        return 1;
    }

    /**
     * 优化的搜索方法：分层螺旋搜索 + 高度优先策略
     */
    private static BlockPos findNearestMetalBlockOptimized(ServerLevel level, BlockPos center, Block targetBlock,
                                                           int maxRadius, int minHeight, int maxHeight) {
        int surfaceY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, center.getX(), center.getZ());

        int searchMinY = Math.max(minHeight, surfaceY - 10);
        int searchMaxY = Math.min(maxHeight, surfaceY + 5);

        for (int radius = 0; radius <= maxRadius; radius++) {
            for (int i = -radius; i <= radius; i++) {
                BlockPos result;

                result = checkVerticalRange(level, center.offset(i, 0, -radius), targetBlock, searchMinY, searchMaxY);
                if (result != null) return result;

                result = checkVerticalRange(level, center.offset(i, 0, radius), targetBlock, searchMinY, searchMaxY);
                if (result != null) return result;

                result = checkVerticalRange(level, center.offset(-radius, 0, i), targetBlock, searchMinY, searchMaxY);
                if (result != null) return result;

                result = checkVerticalRange(level, center.offset(radius, 0, i), targetBlock, searchMinY, searchMaxY);
                if (result != null) return result;
            }
        }

        return null;
    }

    /**
     * 检查垂直范围内的方块
     */
    private static BlockPos checkVerticalRange(ServerLevel level, BlockPos pos, Block targetBlock,
                                               int minY, int maxY) {
        for (int y = minY; y <= maxY; y++) {
            BlockPos checkPos = pos.atY(y);
            BlockState state = level.getBlockState(checkPos);

            if (state.getBlock() == targetBlock) {
                return checkPos;
            }
        }

        return null;
    }

    /**
     * 获取方向提示文本
     */
    private static String getDirectionText(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX();
        int dz = to.getZ() - from.getZ();

        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? "东" : "西";
        } else {
            return dz > 0 ? "南" : "北";
        }
    }

    private static int sampleNoiseAtPlayer(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }
        BlockPos pos = player.blockPosition();
        return sampleNoise(source, player.serverLevel(), pos.getX(), pos.getY(), pos.getZ());
    }

    private static int sampleNoiseAtCoord(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }
        int x = IntegerArgumentType.getInteger(context, "x");
        int z = IntegerArgumentType.getInteger(context, "z");
        return sampleNoise(source, player.serverLevel(), x, 64, z);
    }

    private static int sampleNoise(CommandSourceStack source, ServerLevel level, int x, int y, int z) {
        var noiseRegistry = level.registryAccess().registryOrThrow(Registries.NOISE);
        long worldSeed = level.getSeed();

        java.util.function.Function<String, NormalNoise> getNoise = noiseName -> {
            NormalNoise.NoiseParameters params = noiseRegistry.get(
                    new ResourceLocation("forgeborneodyssey", noiseName));
            if (params == null) return null;
            WorldgenRandom rand = new WorldgenRandom(
                    new XoroshiroRandomSource(worldSeed + noiseName.hashCode()));
            return NormalNoise.create(rand, params);
        };

        NormalNoise plateANoise = getNoise.apply("tectonic_plate_a");
        NormalNoise plateBNoise = getNoise.apply("tectonic_plate_b");
        NormalNoise continentCoreNoise = getNoise.apply("continent_core");
        NormalNoise interiorNoise = getNoise.apply("interior_relief");
        NormalNoise oceanFloorNoise = getNoise.apply("ocean_floor");
        NormalNoise shelfNoise = getNoise.apply("shelf_transition");
        NormalNoise ridgesNoise = getNoise.apply("mountain_ridges");

        double plateA = plateANoise == null ? 0 : plateANoise.getValue(x * 0.1, y * 0.0, z * 0.1);
        double plateB = plateBNoise == null ? 0 : plateBNoise.getValue(x * 0.1, y * 0.0, z * 0.1);
        double continentality = continentCoreNoise == null ? 0 :
                continentCoreNoise.getValue(x * 0.15, y * 0.0, z * 0.15);
        double interior = interiorNoise == null ? 0 :
                interiorNoise.getValue(x * 0.3, y * 0.0, z * 0.3);
        double oceanFloor = oceanFloorNoise == null ? 0 :
                oceanFloorNoise.getValue(x * 0.25, y * 0.0, z * 0.25);
        double shelf = shelfNoise == null ? 0 :
                shelfNoise.getValue(x * 0.1, y * 0.0, z * 0.1);
        double ridges = ridgesNoise == null ? 0 :
                ridgesNoise.getValue(x * 0.15, y * 0.0, z * 0.15);

        double plateBoundary = Math.abs(plateA - plateB);
        double finalContinents = continentality + 0.5 * plateBoundary + 0.15 * interior;
        double finalErosion = 0.6 * plateBoundary;

        StringBuilder sb = new StringBuilder("§6=== Noise Sample @ [" + x + ", " + y + ", " + z + "] ===\n");
        sb.append(String.format("§etectonic_plate_a      §f: %+.4f\n", plateA));
        sb.append(String.format("§etectonic_plate_b      §f: %+.4f\n", plateB));
        sb.append(String.format("§eplate_boundary        §f: %+.4f\n", plateBoundary));
        sb.append(String.format("§econtinentality        §f: %+.4f\n", continentality));
        sb.append(String.format("§einterior_relief       §f: %+.4f\n", interior));
        sb.append(String.format("§eocean_floor           §f: %+.4f\n", oceanFloor));
        sb.append(String.format("§econtinental_shelf     §f: %+.4f\n", shelf));
        sb.append(String.format("§emountain_ridges       §f: %+.4f\n", ridges));
        sb.append(String.format("§6--- Composite ---\n"));
        sb.append(String.format("§efinal_continents      §f: %+.4f\n", finalContinents));
        sb.append(String.format("§efinal_erosion         §f: %+.4f", finalErosion));
        source.sendSuccess(() -> Component.literal(sb.toString().trim()), false);
        return 1;
    }

    private static int geoStats(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                "[geo] " + GeoEventHandler.stats()), false);
        return 1;
    }

    private static int geoInfo(CommandContext<CommandSourceStack> context) {        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        String text = GeoDebug.describe(level, pos);
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    // ------------------------------------------------------------------
    // 地质导览：传送 + 一键切剖面（GeoTour）
    // ------------------------------------------------------------------

    private static int geoReveal(CommandContext<CommandSourceStack> context,
                                 int width, int depth, int height) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        int removed = GeoTour.reveal(level, player, width, depth, height);
        source.sendSuccess(() -> Component.literal(
            "[geo] 剖面 " + width + "×" + (height > 0 ? String.valueOf(height) : "基岩")
                + "×" + depth + "，移除 " + removed + " 格"), false);
        return 1;
    }

    private static int geoTour(CommandContext<CommandSourceStack> context, String feature, boolean revealAfter) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("command.forgeborneodyssey.player_only"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        BlockPos from = player.blockPosition();

        GeoTour.Site site = switch (feature) {
            case "fault" -> GeoTour.nearestFault(level, from);
            case "batholith" -> GeoTour.nearestBatholith(level, player);
            case "dike" -> GeoTour.nearestIntrusion(level, player, true);
            case "sill" -> GeoTour.nearestIntrusion(level, player, false);
            default -> null;
        };

        if (site == null) {
            source.sendFailure(Component.literal("[geo] 附近没找到 " + feature + "，换个方向或走远一点再试"));
            return 0;
        }

        GeoTour.teleport(level, player, site);
        source.sendSuccess(() -> Component.literal("[geo] " + site.label()
            + " @ " + site.pos().getX() + ", " + site.pos().getY() + ", " + site.pos().getZ()), false);

        if (revealAfter) {
            int width = switch (feature) {
                case "fault" -> 96;
                case "dike" -> 24;
                default -> 64;
            };
            int depth = "dike".equals(feature) ? 14 : 5;
            int removed = GeoTour.reveal(level, player, width, depth, 0);
            source.sendSuccess(() -> Component.literal("[geo] 已切出剖面，移除 " + removed + " 格"), false);
        }
        return 1;
    }
}