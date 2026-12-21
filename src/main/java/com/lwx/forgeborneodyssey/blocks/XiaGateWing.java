package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Temporary hit target for the portion past the doorway. No renderer or ticker. */
public final class XiaGateWing extends Block {
    private static final DirectionProperty OUT=BlockStateProperties.HORIZONTAL_FACING;
    private static final BooleanProperty RIGHT=BooleanProperty.create("right");
    private static final IntegerProperty DEPTH=IntegerProperty.create("depth",1,2);
    public XiaGateWing() {
        super(Properties.of().noOcclusion().noLootTable().strength(3,5).sound(SoundType.WOOD).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(OUT,RIGHT,DEPTH); }
    static BlockState state(Direction out,Direction side,int d) {
        return ModBlocks.XIA_GATE_WING.get().defaultBlockState().setValue(OUT,out)
                .setValue(RIGHT,side==out.getClockWise()).setValue(DEPTH,d);
    }
    static VoxelShape edge(Direction side,Direction out,boolean jamb) {
        int x=side==Direction.EAST?12:0,z=side==Direction.SOUTH?12:0;
        int x1=side==Direction.WEST?4:16,z1=side==Direction.NORTH?4:16;
        if(jamb) {
            if(out==Direction.EAST)x=6;
            if(out==Direction.WEST)x1=10;
            if(out==Direction.NORTH)z1=10;
            if(out==Direction.SOUTH)z=6;
        }
        return box(x,0,z,x1,16,z1);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c) {
        Direction d=s.getValue(OUT);
        return edge(s.getValue(RIGHT)?d.getClockWise():d.getCounterClockWise(),d,false);
    }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    private static BlockPos jamb(BlockState s,BlockPos p) { return p.relative(s.getValue(OUT),-s.getValue(DEPTH)); }
    private static boolean linked(BlockState s,BlockState other) {
        return other.getBlock() instanceof XiaGateBlock && other.getValue(XiaGateBlock.OPEN)
            && s==state(XiaGateBlock.swing(other),XiaGateBlock.side(other),s.getValue(DEPTH));
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit) {
        BlockPos q=jamb(s,p);
        if(!l.hasChunkAt(q)) return InteractionResult.PASS;
        BlockState other=l.getBlockState(q);
        return linked(s,other)?other.use(l,player,hand,hit.withPosition(q)):InteractionResult.PASS;
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving) {
        super.onRemove(s,l,p,next,moving);
        if(l.isClientSide || next.is(this)) return;
        BlockPos q=jamb(s,p);
        // During a normal close the jamb is already closed. External destruction
        // (e.g. an explosion) must not leave an invisible opening in the leaf.
        if(l.hasChunkAt(q) && linked(s,l.getBlockState(q))) l.destroyBlock(q,true);
    }
    @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player) {
        if(!l.isClientSide && l.hasChunkAt(jamb(s,p)) && linked(s,l.getBlockState(jamb(s,p))))
            l.destroyBlock(jamb(s,p),!player.isCreative(),player);
        super.playerWillDestroy(l,p,s,player);
    }
}
