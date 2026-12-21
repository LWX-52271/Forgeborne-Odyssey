package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 有朝向、模型按格拼的方块：夯土墙、草屋顶的几段都用这个，
 * 免得每种形状写一个类。形状按 facing=north 给，其余三向在构造时转出来。
 */
public class DirectionalShapeBlock extends HorizontalDirectionalBlock {
    private final VoxelShape shapeNorth;
    private final VoxelShape shapeEast;
    private final VoxelShape shapeSouth;
    private final VoxelShape shapeWest;
    /** true = 放置时 facing 取玩家水平朝向（造型落在玩家对侧）；false = 取反（造型落在玩家近侧）。 */
    private final boolean facingByLook;

    public DirectionalShapeBlock(VoxelShape shape, MapColor color, SoundType sound) {
        this(shape, color, sound, false);
    }

    /**
     * @param facingByLook 放置时 facing 是否直接取玩家水平朝向。
     *                     茅草檐口用 true：玩家面朝哪边，檐口就挂到那一侧（对边），顺手。
     */
    public DirectionalShapeBlock(VoxelShape shape, MapColor color, SoundType sound, boolean facingByLook) {
        this(shape, color, sound, facingByLook, 1.2F, 4.0F);
    }

    /**
     * 同上，另带硬度/抗爆：茅草脊帽（0.7）比檐口更松脆，直棂木格栅（1.5）比夯土墙更好拆。
     */
    public DirectionalShapeBlock(VoxelShape shape, MapColor color, SoundType sound, boolean facingByLook,
                                 float strength, float resistance) {
        this(shape, color, sound, facingByLook, strength, resistance, 0);
    }

    public DirectionalShapeBlock(VoxelShape shape, MapColor color, SoundType sound, boolean facingByLook,
                                 float strength, float resistance, int brightness) {
        this(shape, facingByLook, Block.Properties.of().lightLevel(state -> brightness)
                .mapColor(color).strength(strength, resistance).sound(sound).noOcclusion());
    }

    // Only models with a completely opaque cube inside them qualify. A full hitbox alone is insufficient.
    public static DirectionalShapeBlock solidCube(VoxelShape shape, MapColor color, SoundType sound) {
        return new DirectionalShapeBlock(shape, false, Block.Properties.of()
                .mapColor(color).strength(1.2F, 4.0F).sound(sound));
    }

    private DirectionalShapeBlock(VoxelShape shape, boolean facingByLook, Block.Properties properties) {
        super(properties);
        this.facingByLook = facingByLook;
        // 模型转到别的朝向后碰撞箱也要跟着转，
        // 否则看着是转了、能站的位置还是原来那一块。
        this.shapeNorth = shape;
        this.shapeEast = rotateShape(shape, 1);
        this.shapeSouth = rotateShape(shape, 2);
        this.shapeWest = rotateShape(shape, 3);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** 绕竖轴把每个碰撞盒顺时针转 quarter 个 90 度，和 blockstate 的 y 旋转一致。 */
    static VoxelShape rotateShape(VoxelShape base, int quarter) {
        int turns = ((quarter % 4) + 4) % 4;
        if (turns == 0) {
            return base;
        }
        VoxelShape result = Shapes.empty();
        for (AABB start : base.toAabbs()) {
            AABB box = start;
            for (int i = 0; i < turns; i++) {
                // 顺时针 90 度：(x, z) -> (1 - z, x)
                double x1 = 1.0D - box.maxZ;
                double x2 = 1.0D - box.minZ;
                double z1 = box.minX;
                double z2 = box.maxX;
                box = new AABB(x1, box.minY, z1, x2, box.maxY, z2);
            }
            result = Shapes.or(result, Shapes.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
        }
        return result;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction horizontal = context.getHorizontalDirection();
        return this.defaultBlockState().setValue(FACING, this.facingByLook ? horizontal : horizontal.getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /**
     * 潜行 + 空手右击 = 朝向顺时针转 90°。草屋顶顶段这种按格拼的方块，
     * 放反了一个方向以前只能拆了重放，现在点一下就转。
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        switch (state.getValue(FACING)) {
            case EAST:
                return this.shapeEast;
            case SOUTH:
                return this.shapeSouth;
            case WEST:
                return this.shapeWest;
            default:
                return this.shapeNorth;
        }
    }
}
