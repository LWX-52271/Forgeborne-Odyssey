package com.lwx.forgeborneodyssey.blocks;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 草席：织草布拼缝而成的一领薄席，铺在地上能躺下过夜。
 *
 * <p>二里头贵族墓里棺底铺的就是苇席——席是石器时代唯一能把「家」带到野外的卧具，
 * 所以它在这里兼具两件事：铺地（薄到几乎不挡路）与睡觉（替掉原版床）。
 *
 * <p>为什么继承 {@link BedBlock}：原版睡觉链路整条都挂在床方块上——躺下前的
 * {@code BlockState#isBed} 判定、睡姿朝向（{@code BedBlock.getBedOrientation}）、
 * 重生点写入、叫醒时的 {@code findStandUpPosition}。从 {@code Block} 起写等于把这些全部重做。
 *
 * <p>席是**两格**（头 + 脚）——史蒂夫躺下要占两格，一格席躺不下一个人。placement 与配对拆除
 * 全部交给父类：点下去那格是脚，{@code setPlacedBy} 往 {@code pos.relative(FACING)} 再铺头那一半，
 * 拆任一半时 {@link #updateShape} 把另一半拆掉。
 *
 * <p>另有三处必须自己改回：原版床是**方块实体渲染**（{@link #getRenderShape} 给
 * {@code ENTITYBLOCK_ANIMATED}，由 {@code BedRenderer} 画木头与被褥），而且落在床上会被弹起来。
 * 草席走普通方块模型、不要方块实体、不弹人。
 */
public class StrawMatBlock extends BedBlock {

    /** 席面只有 2 像素厚，铺在地上不挡路，也看得出是「铺的」而不是「摆的」。 */
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D);

    public StrawMatBlock() {
        // BedBlock 的构造要一个染料色，它只喂给原版 BedRenderer 画床；
        // 草席自己走方块模型（见 getRenderShape），这个色不影响外观
        super(DyeColor.YELLOW, Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(0.4F)
                .sound(SoundType.GRASS)
                .noOcclusion()
                .ignitedByLava());
        // 状态里的头/脚沿用父类的默认值（PART=FOOT、OCCUPIED=false、FACING=NORTH）：
        // 原版也是把「脚下那格」当放置基准，头那一格由 setPlacedBy 往外铺
    }

    /**
     * 席只能铺在地面或方块顶面上，不能糊在墙上；而且要两格都放得下——
     * 头那一格没地面就直接不给放，免得好不容易放下去再因为无支撑被拆掉（那正是以前「一领当两领」的刷法）。
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getClickedFace() != Direction.UP) {
            return null;
        }
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        BlockPos headPos = pos.relative(facing);
        Level level = context.getLevel();
        if (!level.getBlockState(headPos).canBeReplaced(context)) {
            return null;
        }
        if (!hasFloor(level, pos) || !hasFloor(level, headPos)) {
            return null;
        }
        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(PART, BedPart.FOOT)
                .setValue(OCCUPIED, Boolean.FALSE);
    }

    /** 脚下有没有能承住的顶面。 */
    private static boolean hasFloor(LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        // Legacy settlement blueprints also placed mats directly on packed road soil.
        return floor.getBlock() instanceof RoadSoilBlock || floor.isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return hasFloor(level, pos);
    }

    /**
     * 底下的方块被挖走时席跟着掉，别留一片浮空。
     *
     * <p>掉东西一律从**头那一半**走：两半同时失去支撑（比如一次爆炸）时，如果各自
     * {@code destroyBlock(pos, true)}，一领席会掉两件。让它去拆头，另一半由
     * {@link #updateShape} 静默变空气，任何情况下都只掉一件。
     */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        if (level.isClientSide || state.canSurvive(level, pos)) {
            return;
        }
        BlockPos headPos = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(FACING));
        if (level.getBlockState(headPos).is(this)) {
            level.destroyBlock(headPos, true);
        } else {
            level.destroyBlock(pos, true);
        }
    }

    /** 头/脚互相盯着：一半没了，另一半跟着变空气——否则就是「拆一半留一半」。 */
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                 LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // 父类只在创造模式下顺手清掉另一半（免得留一格拆不掉的残席），配对的生存拆除走 updateShape
        super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * 交给父类再铺一格头——但只有 {@link #getStateForPlacement} 已经确认过两格都有地面时才会走到这里。
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    /** 右键躺下：夜间或雷雨才行，白天走原版的提示。 */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.CONSUME;
        }
        // 点脚那一格也行：原版床是把位置挪到头再躺，睡姿朝向与重生点都记在头上
        if (state.getValue(PART) != BedPart.HEAD) {
            BlockPos headPos = pos.relative(state.getValue(FACING));
            BlockState headState = level.getBlockState(headPos);
            if (!headState.is(this)) {
                return InteractionResult.CONSUME;
            }
            pos = headPos;
            state = headState;
        }
        if (state.getValue(OCCUPIED)) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.straw_mat.occupied"), true);
            return InteractionResult.CONSUME;
        }
        if (!level.dimensionType().natural()) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.straw_mat.cannot_sleep"), true);
            return InteractionResult.CONSUME;
        }
        if (!(level.isNight() || level.isThundering())) {
            player.displayClientMessage(
                    Component.translatable("block.minecraft.bed.no_sleep"), true);
            return InteractionResult.CONSUME;
        }

        // 必须走 startSleepInBed 而不是直接 startSleeping：
        // 只有前者会在成功后调 ServerLevel#updateSleepingPlayerList()，
        // 把「有人在睡」记进 SleepStatus；少这一步，夜里永远跳不到天亮，
        // 人也一直躺着——就是「睡不醒」。
        Either<Player.BedSleepingProblem, Unit> result = player.startSleepInBed(pos);
        if (result.left().isPresent()) {
            player.displayClientMessage(bedProblemMessage(result.left().get()), true);
            return InteractionResult.CONSUME;
        }

        level.setBlock(pos, state.setValue(OCCUPIED, Boolean.TRUE), 3);
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6F, 0.9F);
        return InteractionResult.SUCCESS;
    }

    /** 原版那套「为什么睡不下去」翻成人话，别静默失败。 */
    private static Component bedProblemMessage(Player.BedSleepingProblem problem) {
        return switch (problem) {
            case NOT_SAFE -> Component.translatable("block.minecraft.bed.not_safe");
            case OBSTRUCTED -> Component.translatable("block.minecraft.bed.obstructed");
            case TOO_FAR_AWAY -> Component.translatable("block.minecraft.bed.too_far_away");
            case NOT_POSSIBLE_NOW -> Component.translatable("block.minecraft.bed.no_sleep");
            case NOT_POSSIBLE_HERE, OTHER_PROBLEM ->
                    Component.translatable("message.forgeborneodyssey.straw_mat.cannot_sleep");
        };
    }

    /** 席被拆时把躺在上面的玩家叫醒，不然人会停在睡姿对着空气。 */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            AABB area = new AABB(pos).inflate(3.0D);
            BlockPos otherHalf = pos.relative(getConnectedDirection(state));
            for (Player sleeper : level.getEntitiesOfClass(Player.class, area)) {
                boolean onThisMat = sleeper.getSleepingPos()
                        .map(sleepPos -> sleepPos.equals(pos) || sleepPos.equals(otherHalf))
                        .orElse(false);
                if (sleeper.isSleeping() && onThisMat) {
                    sleeper.stopSleeping();
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** 薄薄一片，碰撞箱只用 2 像素高，走过去不用跳。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /**
     * 原版床是「方块实体渲染」的——BedBlock 固定返回 ENTITYBLOCK_ANIMATED，
     * 而 BedRenderer 只认床的木头+被褥模型。草席要的是普通方块模型，所以改回 MODEL。
     */
    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * 不要床的方块实体：它只存床单颜色喂给 BedRenderer。
     * 这里给 null，原版就不会在席上叠一整张床的模型。
     * （1.20.1 的 Block / BlockBehaviour 没有 hasBlockEntity() 可覆，
     * 所以只能靠 newBlockEntity 返回 null 来断掉创建。）
     */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    /** 落在席上按实地摔，不享受床那套减伤。 */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.causeFallDamage(fallDistance, 1.0F, level.damageSources().fall());
    }

    /** 床会把人弹起来（原版床能当蹦床），草席不弹。 */
    @Override
    public void updateEntityAfterFallOn(BlockGetter level, Entity entity) {
    }

    /**
     * 寻路直接当障碍：草席是躺的地方、草编篮是装东西的、细木柱是根杆子，
     * 现实里没人踩上去。返回 false 之后 mob 会绕开，不会站上去原地蹦。
     */
    @Override
    public boolean isPathfindable(BlockState state, net.minecraft.world.level.BlockGetter level,
                                  net.minecraft.core.BlockPos pos,
                                  net.minecraft.world.level.pathfinder.PathComputationType type) {
        return false;
    }
}
