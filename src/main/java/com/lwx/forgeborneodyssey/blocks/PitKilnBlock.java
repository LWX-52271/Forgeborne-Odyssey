package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import com.lwx.forgeborneodyssey.util.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class PitKilnBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 5);
    public static final BooleanProperty HAS_GRATE = BooleanProperty.create("has_grate");
    public static final EnumProperty<VentState> VENT = EnumProperty.create("vent", VentState.class);

    public enum VentState implements StringRepresentable {
        OPEN("open"),
        HALF("half"),
        CLOSED("closed");

        private final String name;

        VentState(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    protected static final VoxelShape SHAPE_U = Shapes.or(
        Block.box(0, 0, 0, 2, 16, 16),   // 左侧壁
        Block.box(14, 0, 0, 16, 16, 16), // 右侧壁
        Block.box(2, 0, 14, 14, 16, 16), // 后壁
        Block.box(2, 8, 0, 14, 16, 2),   // 前上沿
        Block.box(2, 0, 0, 4, 8, 2),     // 前左柱
        Block.box(12, 0, 0, 14, 8, 2)    // 前右柱
    );

    protected static final VoxelShape SHAPE_GRATE = Block.box(2, 10, 2, 14, 12, 14);

    protected static final VoxelShape SHAPE_FULL = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public PitKilnBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(STAGE, 0)
                .setValue(HAS_GRATE, false)
                .setValue(VENT, VentState.OPEN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE, HAS_GRATE, VENT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = getRotatedShape(state.getValue(FACING));
        if (state.getValue(HAS_GRATE)) {
            shape = Shapes.or(shape, SHAPE_GRATE);
        }
        return shape;
    }

    @Override
    public VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPE_FULL;
    }

    private static VoxelShape getRotatedShape(Direction facing) {
        return switch (facing) {
            case NORTH -> SHAPE_U;
            case SOUTH -> Shapes.or(
                Block.box(0, 0, 0, 2, 16, 16),
                Block.box(14, 0, 0, 16, 16, 16),
                Block.box(2, 0, 0, 14, 16, 2),
                Block.box(2, 8, 14, 14, 16, 16),
                Block.box(2, 0, 14, 4, 8, 16),
                Block.box(12, 0, 14, 14, 8, 16)
            );
            case EAST -> Shapes.or(
                Block.box(0, 0, 0, 16, 16, 2),
                Block.box(0, 0, 14, 16, 16, 16),
                Block.box(0, 0, 2, 2, 16, 14),
                Block.box(14, 8, 2, 16, 16, 14),
                Block.box(14, 0, 2, 16, 8, 4),
                Block.box(14, 0, 12, 16, 8, 14)
            );
            case WEST -> Shapes.or(
                Block.box(0, 0, 14, 16, 16, 16),
                Block.box(0, 0, 0, 16, 16, 2),
                Block.box(14, 0, 2, 16, 16, 14),
                Block.box(0, 8, 2, 2, 16, 14),
                Block.box(0, 0, 2, 2, 8, 4),
                Block.box(0, 0, 12, 2, 8, 14)
            );
            default -> SHAPE_U;
        };
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public boolean hidesNeighborFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighborState, Direction dir) {
        // 窑坑是开放结构，所有面都不应被相邻方块隐藏
        return false;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        // 火光只由 STAGE 决定：BE 里的 temperature/ignited 要靠数据包同步到客户端，
        // 中途丢了就会出现「服务端在烧、客户端不亮」；方块状态两边一致，最稳。
        return switch (state.getValue(STAGE)) {
            case 2 -> 7;   // 已点火、升温中
            case 3 -> 13;  // 高温期，火门和窑口透出橙光
            case 4 -> 3;   // 浇水/自然冷却，只剩余烬
            default -> 0;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PitKilnBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type == ModBlocks.PIT_KILN_BLOCK_ENTITY.get()) {
            return (lvl, pos, st, blockEntity) -> PitKilnBlockEntity.tick(lvl, pos, st, (PitKilnBlockEntity) blockEntity);
        }
        return null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        PitKilnBlockEntity kiln = level.getBlockEntity(pos) instanceof PitKilnBlockEntity k ? k : null;
        if (kiln == null) return InteractionResult.PASS;

        int stage = state.getValue(STAGE);
        boolean hasGrate = state.getValue(HAS_GRATE);
        VentState vent = state.getValue(VENT);
        Direction face = hit.getDirection();
        boolean isTop = face == Direction.UP;

        if (level.isClientSide) {
            // 客户端只对有效交互返回 SUCCESS
            boolean valid = false;
            if (stage == 0 && !hasGrate) {
                // Stage 0: 只允许安装窑箅
                if (isTop && held.is(ModItems.GRATE_BLOCK_ITEM.get())) valid = true;
                return valid ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            if (stage >= 2 && stage <= 3 && FluidHelper.isWaterContainer(held)) valid = true;
            if (stage == 1 && hasGrate && isTop && kiln.isKilnLoadable(held)) valid = true;
            if (stage == 1 && hasGrate && isTop && held.isEmpty() && !player.isShiftKeyDown() && kiln.getGreenwareCount() > 0) valid = true;
            if (stage == 1 && hasGrate && isTop && held.is(ModItems.KILN_LID_ITEM.get())) valid = true;
            if (stage == 1 && !hasGrate && isTop && held.is(ModItems.GRATE_BLOCK_ITEM.get())) valid = true;
            if (stage == 3 && isTop && held.isEmpty() && !player.isShiftKeyDown()) valid = true;
            if (isTop && player.isShiftKeyDown() && held.isEmpty() && stage >= 1) valid = true;
            BlockState lidAbove = level.getBlockState(pos.above());
            if (KilnLidBlock.isAnyBrick(held) && lidAbove.is(ModBlocks.KILN_LID.get())
                    && lidAbove.getValue(KilnLidBlock.BRICK) == 0) valid = true;
            if (WoodenTongsItem.isTongs(held) && lidAbove.is(ModBlocks.KILN_LID.get())
                    && lidAbove.getValue(KilnLidBlock.BRICK) == 0
                    && stage >= 2 && stage <= 3) valid = true;
            return valid ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }

        // ========== 手持砖点窑体：等价于点盖子塞窑门 ==========
        // 窑门那条窄沿不好瞄准，直接点窑侧壁/正面更顺手。
        if (KilnLidBlock.isAnyBrick(held)) {
            BlockPos lidPos = pos.above();
            BlockState lidState = level.getBlockState(lidPos);
            if (lidState.is(ModBlocks.KILN_LID.get()) && lidState.getValue(KilnLidBlock.BRICK) == 0) {
                return KilnLidBlock.plugBrick(level, lidPos, lidState, player, held);
            }
        }

        // ========== 手持夹钳点窑体：等价于点窑门夹成品 ==========
        // 窑门在盖子前沿，命中面太小；夹钳直接点窑体就能伸进去夹。
        if (WoodenTongsItem.isTongs(held) && stage >= 2 && stage <= 3) {
            BlockPos lidPos = pos.above();
            BlockState lidState = level.getBlockState(lidPos);
            if (lidState.is(ModBlocks.KILN_LID.get()) && lidState.getValue(KilnLidBlock.BRICK) == 0) {
                return KilnLidBlock.takeFiredFromDoor(level, lidPos, kiln, player,
                        hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ());
            }
        }

        // ========== 浇水灭火/降温（窑顶或火门都行）==========
        if (canQuench(state, kiln) && FluidHelper.isWaterContainer(held)) {
            return quench(level, pos, state, kiln, player, held, hand) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }

        // ========== 潜行 + 空手：只看窑况（不发任何命令）==========
        if (isTop && player.isShiftKeyDown() && held.isEmpty() && stage >= 1) {
            PitKilnBlockEntity.showStatus(level, pos, state, kiln, player);
            return InteractionResult.SUCCESS;
        }

        // ========== Stage 0 (无窑箅): 只允许安装窑箅 ==========
        if (stage == 0 && !hasGrate) {
            if (isTop && held.is(ModItems.GRATE_BLOCK_ITEM.get())) {
                // 允许安装窑箅，继续执行下方逻辑
            } else {
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_required"));
                return InteractionResult.FAIL;
            }
        }

        // ========== Stage 0: 安装窑箅 → Stage 1 ==========
        if (stage == 0 && !hasGrate && isTop && held.is(ModItems.GRATE_BLOCK_ITEM.get())) {
            level.setBlock(pos, state.setValue(HAS_GRATE, true).setValue(STAGE, 1), 3);
            held.shrink(1);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_installed"));
            return InteractionResult.SUCCESS;
        }

        // ========== Stage 1: 安装窑箅（如果尚未安装） ==========
        if (stage == 1 && !hasGrate && isTop && held.is(ModItems.GRATE_BLOCK_ITEM.get())) {
            level.setBlock(pos, state.setValue(HAS_GRATE, true), 3);
            held.shrink(1);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_installed"));
            return InteractionResult.SUCCESS;
        }

        // ========== Stage 1: 装填陶坯/石灰岩（一次点满空槽，Shift 只放 1 个） ==========
        if (stage == 1 && isTop && kiln.isKilnLoadable(held)) {
            if (!hasGrate) {
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_required"));
                return InteractionResult.FAIL;
            }
            int target = getHitSlot(hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ());
            if (!kiln.getInventory().getStackInSlot(target).isEmpty()) {
                target = kiln.getEmptySlot();
            }
            int limit = player.isShiftKeyDown() ? 1 : 4;
            int placed = 0;
            while (placed < limit && !held.isEmpty()) {
                if (target < 0 || !kiln.getInventory().getStackInSlot(target).isEmpty()) {
                    target = kiln.getEmptySlot();
                }
                if (target < 0) break;
                kiln.getInventory().setStackInSlot(target, held.split(1));
                placed++;
                target = -1;
            }
            if (placed > 0) {
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.greenware_placed", kiln.getGreenwareCount()));
            } else {
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.kiln_full"));
            }
            return InteractionResult.SUCCESS;
        }

        // ========== Stage 1: 取出陶坯 ==========
        if (stage == 1 && isTop && held.isEmpty() && !player.isShiftKeyDown() && kiln.getGreenwareCount() > 0) {
            if (!hasGrate) {
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_required"));
                return InteractionResult.FAIL;
            }
            int slot = getHitSlot(hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ());
            ItemStack removed = kiln.getInventory().extractItem(slot, 1, false);
            if (!removed.isEmpty()) {
                player.getInventory().placeItemBackInInventory(removed);
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.greenware_removed", kiln.getGreenwareCount()));
                return InteractionResult.SUCCESS;
            }
        }

        // ========== Stage 1: 封顶 ==========
        if (stage == 1 && isTop && held.is(ModItems.KILN_LID_ITEM.get())) {
            if (!hasGrate) {
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.grate_required"));
                return InteractionResult.FAIL;
            }
            level.setBlock(pos, state.setValue(STAGE, 2), 3);
            held.shrink(1);
            BlockPos above = pos.above();
            // 封顶时窑门是开着的；另一只手/主手还揿着耐火砖生坯就顺手把门塞上
            BlockState lidState = ModBlocks.KILN_LID.get().defaultBlockState()
                    .setValue(KilnLidBlock.FACING, state.getValue(FACING));
            ItemStack doorBrick = KilnLidBlock.isAnyBrick(player.getOffhandItem())
                    ? player.getOffhandItem()
                    : (KilnLidBlock.isAnyBrick(player.getMainHandItem()) ? player.getMainHandItem() : ItemStack.EMPTY);
            boolean doorBrickFired = doorBrick.is(ModItems.FIRED_BRICK.get());
            if (!doorBrick.isEmpty()) {
                if (!player.getAbilities().instabuild) {
                    doorBrick.shrink(1);
                }
                lidState = lidState.setValue(KilnLidBlock.BRICK, 1);
            }
            level.setBlock(above, lidState, 3);
            if (doorBrickFired && level.getBlockEntity(pos) instanceof PitKilnBlockEntity lidEntity) {
                lidEntity.markDoorBrickFired();
            }
            level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
            ActionBarGate.notify(player, Component.translatable(doorBrick.isEmpty()
                    ? "message.forgeborneodyssey.kiln.sealed_door_open"
                    : "message.forgeborneodyssey.kiln.sealed"));
            return InteractionResult.SUCCESS;
        }

        // ========== Stage 3: 切换排烟孔（同步窑顶盖） ==========
        if (stage == 3 && isTop && held.isEmpty() && !player.isShiftKeyDown()) {
            VentState next = switch (vent) {
                case OPEN -> VentState.HALF;
                case HALF -> VentState.CLOSED;
                case CLOSED -> VentState.OPEN;
            };
            level.setBlock(pos, state.setValue(VENT, next), 3);
            // 同步上方窑顶盖的 SMOKE_HOLE
            BlockPos above = pos.above();
            BlockState aboveState = level.getBlockState(above);
            if (aboveState.is(ModBlocks.KILN_LID.get())) {
                int newHole = switch (next) {
                    case OPEN -> 0;
                    case HALF -> 1;
                    case CLOSED -> 2;
                };
                level.setBlock(above, aboveState.setValue(KilnLidBlock.SMOKE_HOLE, newHole), 3);
            }
            level.playSound(null, pos, SoundEvents.STONE_STEP, SoundSource.BLOCKS, 0.6F, 1.0F);
            String ventKey = switch (next) {
                case OPEN -> "message.forgeborneodyssey.kiln.vent_full_open";
                case HALF -> "message.forgeborneodyssey.kiln.vent_half_closed";
                case CLOSED -> "message.forgeborneodyssey.kiln.vent_fully_closed";
            };
            ActionBarGate.notify(player, Component.translatable(ventKey));
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    /**
     * 高温期取件已改到窑顶盖的窑门上（KilnLidBlock），这里不再处理。
     */

    /**
     * 根据点击位置计算槽位索引（与渲染器 GREENWARE_POSITIONS 布局一致）
     */
    public static int getHitSlot(double hitX, double hitZ) {
        boolean right = hitX >= 0.5D;
        boolean back = hitZ >= 0.5D;
        if (right && back) return 3;
        if (right) return 1;
        if (back) return 2;
        return 0;
    }

    /**
     * 能不能沏：窑已封顶（STAGE2/3）且还有火或还热着。
     * 允许「火已灭但窑还烫」时沏，这样中途反悔、想赶紧降温取件也有路。
     */
    public static boolean canQuench(BlockState state, PitKilnBlockEntity kiln) {
        if (kiln == null) return false;
        int stage = state.getValue(STAGE);
        if (stage != 2 && stage != 3) return false;
        return kiln.ignited || kiln.temperature > 150.0F;
    }

    /**
     * 沏水灭火：燃料清零、火头熄掉、温度降 300℃（不低于室温）。
     * 窑顶和火门共用这一个入口，免得两处各写一套。
     * @return 是否真的沏了（手里不是水容器时返回 false，不消耗物品）
     */
    public static boolean quench(Level level, BlockPos pos, BlockState state, PitKilnBlockEntity kiln,
                                 Player player, ItemStack held, InteractionHand hand) {
        if (kiln == null || !FluidHelper.isWaterContainer(held)) return false;
        kiln.fuelStack = 0;
        kiln.fuelBurnTicks = 0;
        kiln.ignited = false;
        kiln.temperature = Math.max(PitKilnBlockEntity.ROOM_TEMPERATURE, kiln.temperature - 300);
        kiln.setChanged();
        FluidHelper.drainWaterAndReturnContainer(held, player, hand);
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.2F);
        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.kiln.water_cooled"));
        return true;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        return Collections.singletonList(new ItemStack(Items.DIRT, 2));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!isMoving && !newState.is(this)) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof PitKilnBlockEntity kiln) {
                for (int i = 0; i < 4; i++) {
                    ItemStack stack = kiln.getInventory().getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                        kiln.getInventory().setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
            // 窑体被拆时不再连带销毁窑门与窑盖：它们各自检查支撑、自己掉落成物品
            // （以前是 destroyBlock(..., false)，整座窑一起消失、一样东西都不掉）。
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}