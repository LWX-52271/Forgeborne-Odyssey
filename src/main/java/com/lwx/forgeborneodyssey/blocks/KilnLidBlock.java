package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.HotItemState;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import com.lwx.forgeborneodyssey.util.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class KilnLidBlock extends Block implements EntityBlock {
    public static final IntegerProperty SMOKE_HOLE = IntegerProperty.create("smoke_hole", 0, 2);
    /** 窑门（窑顶盖朝火门那一侧的前沿）：0=扣着 1=掀开 */
    public static final IntegerProperty BRICK = IntegerProperty.create("brick", 0, 1);
    /** 盖子的朝向：与下方窑坑的 FACING 一致，窑门就在这一侧 */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** 按模型阶梯收缩的碰撞/指示框：底座 16 → 次层 14 → 盖面 12 → 气孔罩 5~11 */
    protected static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.0D, 16.0D),
            Block.box(1.0D, 3.0D, 1.0D, 15.0D, 6.0D, 15.0D),
            Block.box(2.0D, 6.0D, 2.0D, 14.0D, 8.0D, 14.0D),
            Block.box(5.0D, 8.0D, 5.0D, 11.0D, 12.0D, 11.0D));

    public KilnLidBlock() {
        super(Properties.of()
                .mapColor(MapColor.TERRACOTTA_BROWN)
                .strength(0.6F, 1.0F)
                .sound(SoundType.GRAVEL)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SMOKE_HOLE, 0)
                .setValue(BRICK, 0)
                .setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        Direction facing = below.is(ModBlocks.PIT_KILN.get())
                ? below.getValue(PitKilnBlock.FACING)
                : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SMOKE_HOLE, BRICK, FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KilnLidBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);

        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        boolean canWaterCool = belowState.is(ModBlocks.PIT_KILN.get()) && belowState.getValue(PitKilnBlock.STAGE) >= 2 && belowState.getValue(PitKilnBlock.STAGE) <= 4;

        if (level.isClientSide) {
            // 客户端只对有效交互返回 SUCCESS
            if (held.isEmpty()) return InteractionResult.SUCCESS;
            if (FluidHelper.isWaterContainer(held) && canWaterCool) return InteractionResult.SUCCESS;
            if (held.is(ModItems.GREENWARE_BRICK.get()) && belowState.is(ModBlocks.PIT_KILN.get())) return InteractionResult.SUCCESS;
            if (held.is(ModItems.FIRED_BRICK.get()) && belowState.is(ModBlocks.PIT_KILN.get())) return InteractionResult.SUCCESS;
            if (WoodenTongsItem.isTongs(held) && belowState.is(ModBlocks.PIT_KILN.get())) return InteractionResult.SUCCESS;
            if (player.isShiftKeyDown() && held.isEmpty() && belowState.is(ModBlocks.PIT_KILN.get())) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        }

        // ========== 泼水加速冷却 ==========
        if (FluidHelper.isWaterContainer(held) && canWaterCool) {
            PitKilnBlockEntity kiln = level.getBlockEntity(below) instanceof PitKilnBlockEntity k ? k : null;
            if (kiln == null) return InteractionResult.PASS;

            float temp = kiln.temperature;
            float explosionChance;
            if (temp > 800) {
                explosionChance = 0.40F;
            } else if (temp > 500) {
                explosionChance = 0.20F;
            } else {
                explosionChance = 0.0F;
            }

            if (level.getRandom().nextFloat() < explosionChance) {
                // 炸窑：热冲击导致窑体炸裂
                PitKilnBlockEntity.explodeKiln(level, below, kiln);
                level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1.0F, 1.0F);
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.explosion"));
            } else {
                // 安全浇水：熄火、温度骤降，留在当前阶段等玩家开窑门取件（不再有单独的冷却阶段）
                kiln.temperature = 40.0F;
                kiln.fuelStack = 0;
                kiln.fuelBurnTicks = 0;
                kiln.ignited = false;

                // 大量蒸汽粒子
                if (level instanceof ServerLevel serverLevel) {
                    double x = pos.getX() + 0.5;
                    double y = pos.getY() + 0.5;
                    double z = pos.getZ() + 0.5;
                    serverLevel.sendParticles(ParticleTypes.CLOUD,
                            x, y, z, 20, 0.5, 0.3, 0.5, 0.1);
                    serverLevel.sendParticles(ParticleTypes.BUBBLE_POP,
                            x, y, z, 10, 0.5, 0.3, 0.5, 0.1);
                }

                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.water_cool"));
            }

            FluidHelper.drainWaterAndReturnContainer(held, player, hand);

            return InteractionResult.SUCCESS;
        }

        // ========== 潜行 + 空手：看下方窑坑的窑况 ==========
        if (player.isShiftKeyDown() && held.isEmpty() && belowState.is(ModBlocks.PIT_KILN.get())) {
            if (level.getBlockEntity(below) instanceof PitKilnBlockEntity kiln) {
                PitKilnBlockEntity.showStatus(level, below, belowState, kiln, player);
                return InteractionResult.SUCCESS;
            }
        }

        // ========== 砖塞窑门（窑顶盖前沿方洞里塞一块耐火砖生坯）==========
        // 用生坯而不是成品耐火砖：生坯只靠泥料合成、不靠窑，否则前置里会出现
        // 「要耐火砖才能关门、要关门才能烧出耐火砖」的循环。
        // 砖是物品：拿着生坯右击就塞进去=关门；空手/拿夹钳点门区=把生坯收回背包=开门。
        // 门开着才能把夹钳伸进去夹坯；砖塞着就夹不出东西。
        // 窑门开在盖子的 FACING 一侧。塞砖不设瞄准限制——砖在盖子上没有别的用途，
        // 点盖子的任意面、任意位置都能塞进去；取砖仍限门区，避免和「空手点盖子
        // 切换通风格子」抢同一个动作。
        if (belowState.is(ModBlocks.PIT_KILN.get())) {
            Direction lidFacing = state.getValue(FACING);
            boolean doorSide = hit.getDirection() == lidFacing;
            double lx = hit.getLocation().x - pos.getX();
            double lz = hit.getLocation().z - pos.getZ();
            boolean brickIn = state.getValue(BRICK) == 1;
            boolean doorArea = doorSide || isDoorArea(lidFacing, lx, lz);
            int belowStage = belowState.getValue(PitKilnBlock.STAGE);

            // 塞砖：把窑门堵上（生坯或已烧成的耐火砖都行，成品砖塞进去不用再烤）
            if (!brickIn && isAnyBrick(held)) {
                return plugBrick(level, pos, state, player, held);
            }
            // 取砖：空手或拿夹钳点门区，砖回背包，门洞口露出来
            if (brickIn && doorArea && (held.isEmpty() || WoodenTongsItem.isTongs(held))) {
                return pullBrick(level, pos, state, player);
            }
            // 门开着：夹钳能伸进去夹成品
            if (!brickIn && WoodenTongsItem.isTongs(held) && belowStage >= 2 && belowStage <= 3) {
                PitKilnBlockEntity kiln = level.getBlockEntity(below) instanceof PitKilnBlockEntity k ? k : null;
                if (kiln == null) return InteractionResult.PASS;
                return takeFiredFromDoor(level, pos, kiln, player, lx, lz);
            }
            if (brickIn && doorArea && WoodenTongsItem.isTongs(held)) {
                ActionBarGate.notify(player, Component.translatable(
                        "message.forgeborneodyssey.kiln.brick_in_way"));
                return InteractionResult.FAIL;
            }
        }

        if (held.isEmpty() && !player.isShiftKeyDown()) {
            // 检查下方窑坑是否在升温/高温期（冷却期换通风口没意义）
            if (!belowState.is(ModBlocks.PIT_KILN.get())) return InteractionResult.PASS;
            int belowStage = belowState.getValue(PitKilnBlock.STAGE);
            if (belowStage != 2 && belowStage != 3) {
                return InteractionResult.PASS;
            }

            int current = state.getValue(SMOKE_HOLE);
            int next = (current + 1) % 3;
            level.setBlock(pos, state.setValue(SMOKE_HOLE, next), 3);
            level.playSound(null, pos, SoundEvents.STONE_STEP, SoundSource.BLOCKS, 0.6F, 1.0F);

            // 同步下方窑坑的 VENT 状态
            PitKilnBlock.VentState newVent = switch (next) {
                case 0 -> PitKilnBlock.VentState.OPEN;
                case 1 -> PitKilnBlock.VentState.HALF;
                case 2 -> PitKilnBlock.VentState.CLOSED;
                default -> PitKilnBlock.VentState.OPEN;
            };
            level.setBlock(below, belowState.setValue(PitKilnBlock.VENT, newVent), 3);
            String ventKey = switch (newVent) {
                case OPEN -> "message.forgeborneodyssey.kiln.vent_open";
                case HALF -> "message.forgeborneodyssey.kiln.vent_half";
                case CLOSED -> "message.forgeborneodyssey.kiln.vent_closed";
            };
            ActionBarGate.notify(player, Component.translatable(ventKey));

            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    /**
     * 窑门区域：窑顶盖朝火门（FACING）那一侧、靠外沿的 1/4 宽条。
     * 门区在四个面里的位置跟窑坑的 FACING 走，所以无论窑朝哪边，门都在玩家能站在火门前够到的一侧。
     */
    private static boolean isDoorArea(Direction facing, double lx, double lz) {
        return switch (facing) {
            case NORTH -> lz <= 0.5D;
            case SOUTH -> lz >= 0.5D;
            case WEST -> lx <= 0.5D;
            case EAST -> lx >= 0.5D;
            default -> false;
        };
    }

    /**
     * 窑门那一侧对应哪一格窑位。
     * 窑位编号沿用窑顶四象限（0=西北、1=东北、2=西南、3=东南），门开在 FACING 一侧，
     * 所以取该侧那一排里、按门缝横向位置偏左/偏右的那一格。
     */
    public static int doorSlot(Direction facing, double lx, double lz) {
        boolean east = lx >= 0.5D;
        boolean south = lz >= 0.5D;
        return switch (facing) {
            case NORTH -> east ? 1 : 0;
            case SOUTH -> east ? 3 : 2;
            case WEST -> south ? 2 : 0;
            case EAST -> south ? 3 : 1;
            default -> PitKilnBlock.getHitSlot(lx, lz);
        };
    }

    /** 能塞进窑门洞的两种砖：耐火砖生坯、已烧成的耐火砖 */
    public static boolean isAnyBrick(ItemStack stack) {
        return stack.is(ModItems.GREENWARE_BRICK.get()) || stack.is(ModItems.FIRED_BRICK.get());
    }

    /** 把一块砖塞进窑门洞：消耗手里的砖，窑门变成关着 */
    /** 把砖塞进窑门（窑体自身被点中也复用这里，见 PitKilnBlock.use） */
    static InteractionResult plugBrick(Level level, BlockPos pos, BlockState state, Player player, ItemStack held) {
        boolean alreadyFired = held.is(ModItems.FIRED_BRICK.get());
        level.setBlock(pos, state.setValue(BRICK, 1), 3);
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        // 新塞进去的是另一块砖：生坯从头烤，成品砖不用再烤
        if (level.getBlockEntity(pos.below()) instanceof PitKilnBlockEntity kiln) {
            if (alreadyFired) {
                kiln.markDoorBrickFired();
            } else {
                kiln.resetDoorBrick();
            }
        }
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        ActionBarGate.notify(player, Component.translatable(
                "message.forgeborneodyssey.kiln.brick_placed"));
        return InteractionResult.SUCCESS;
    }

    /**
     * 把窑门洞里的砖拿回背包：窑门开着，可以伸夹钳进去。
     * 这块砖跟着窑一起烧——烤透了回背包的是成品耐火砖（还烫），没烤透还是生坯。
     */
    private InteractionResult pullBrick(Level level, BlockPos pos, BlockState state, Player player) {
        PitKilnBlockEntity kiln = level.getBlockEntity(pos.below()) instanceof PitKilnBlockEntity k ? k : null;
        boolean fired = kiln != null && kiln.isDoorBrickFired();
        // 窑还热着才算「烫手」：冷窑里塞的成品砖拿回来就是常温的
        boolean hot = fired && kiln.temperature >= 100.0F;

        level.setBlock(pos, state.setValue(BRICK, 0), 3);
        ItemStack back = new ItemStack(fired ? ModItems.FIRED_BRICK.get() : ModItems.GREENWARE_BRICK.get());
        if (hot) {
            HotItemState.markHot(back, level.getGameTime(), HotItemState.DEFAULT_SECONDS);
        }
        player.getInventory().placeItemBackInInventory(back);
        if (kiln != null) {
            kiln.resetDoorBrick();
        }
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
        ActionBarGate.notify(player, hot
                ? Component.translatable("message.forgeborneodyssey.kiln.brick_taken_fired",
                        HotItemState.DEFAULT_SECONDS)
                : Component.translatable("message.forgeborneodyssey.kiln.brick_taken"));
        return InteractionResult.SUCCESS;
    }

    /**
     * 从窑门夹出一件成品：取的是点中那一格，当场结算（与窑内自然冷却出窑走同一个 fireOne）。
     * 夹出来的东西是烫的，30 秒后自然凉。
     */
    static InteractionResult takeFiredFromDoor(Level level, BlockPos pos,
                                                PitKilnBlockEntity kiln, Player player,
                                                double lx, double lz) {
        if (kiln.peakTemperature < 600.0F) {
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.kiln.not_fired_yet", (int) kiln.peakTemperature));
            return InteractionResult.FAIL;
        }
        BlockState lidState = level.getBlockState(pos);
        int slot = lidState.is(ModBlocks.KILN_LID.get())
                ? doorSlot(lidState.getValue(FACING), lx, lz)
                : PitKilnBlock.getHitSlot(lx, lz);
        ItemStack result = kiln.takeOutFiredOne(slot, level.getRandom());
        // 窑门只是个口子，通的是同一间窑室：点中那格恰好空着时，顺手把窑里剩下的夹出来，
        // 别让玩家对着门缝反复试「哪一格才有东西」。
        if (result.isEmpty()) {
            for (int i = 0; i < 4 && result.isEmpty(); i++) {
                if (i != slot) {
                    result = kiln.takeOutFiredOne(i, level.getRandom());
                }
            }
        }
        if (result.isEmpty()) {
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.slot_empty"));
            return InteractionResult.SUCCESS;
        }
        // 名字得在交出去之前取好：placeItemBackInInventory 一样会 split 到 count→0，
        // 事后再 getHoverName() 就只剩「空气」
        Component firedName = result.getHoverName();
        player.getInventory().placeItemBackInInventory(result);
        InteractionHand tongsHand = WoodenTongsItem.isTongs(player.getMainHandItem())
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        player.getItemInHand(tongsHand).hurtAndBreak(1, player, p -> p.broadcastBreakEvent(tongsHand));
        level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.take_fired",
                firedName, HotItemState.DEFAULT_SECONDS));
        return InteractionResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, builder));

        Level dropLevel = builder.getLevel();
        PitKilnBlockEntity dropKiln = null;
        if (dropLevel != null) {
            LootParams dropParams = builder.create(LootContextParamSets.BLOCK);
            Vec3 dropOrigin = dropParams.getParamOrNull(LootContextParams.ORIGIN);
            if (dropOrigin != null) {
                BlockPos dropPos = new BlockPos((int) dropOrigin.x, (int) dropOrigin.y, (int) dropOrigin.z);
                if (dropLevel.getBlockEntity(dropPos.below()) instanceof PitKilnBlockEntity k) {
                    dropKiln = k;
                }
            }
        }
        // 塞在窑门洞里那块砖也要掉回来（烤透了就是成品）
        if (state.getValue(BRICK) == 1) {
            boolean fired = dropKiln != null && dropKiln.isDoorBrickFired();
            drops.add(new ItemStack(fired ? ModItems.FIRED_BRICK.get() : ModItems.GREENWARE_BRICK.get()));
        }

        Level level = builder.getLevel();
        if (level == null) return drops;

        LootParams params = builder.create(LootContextParamSets.BLOCK);
        Vec3 origin = params.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return drops;

        BlockPos pos = new BlockPos((int) origin.x, (int) origin.y, (int) origin.z);
        BlockState belowState = level.getBlockState(pos.below());

        if (belowState.is(ModBlocks.PIT_KILN.get()) && belowState.getValue(PitKilnBlock.STAGE) >= 2) {
            // 窑还热着：盖子碎成土（砖已经单独加进 drops 里了）
            List<ItemStack> hot = new ArrayList<>();
            hot.add(new ItemStack(Items.DIRT, 2));
            if (state.getValue(BRICK) == 1) {
                boolean hotFired = dropKiln != null && dropKiln.isDoorBrickFired();
                hot.add(new ItemStack(hotFired ? ModItems.FIRED_BRICK.get() : ModItems.GREENWARE_BRICK.get()));
            }
            return hot;
        }
        return drops;
    }

    /**
     * 窑盖靠窑体支撑：窑体没了就自己掉下来（带掉落物）。
     * 不再连带销毁窑体与窑门——一座窑不该「破坏一处、整座一起消失」。
     */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide && !level.getBlockState(pos.below()).is(ModBlocks.PIT_KILN.get())) {
            level.destroyBlock(pos, true);
        }
    }
}