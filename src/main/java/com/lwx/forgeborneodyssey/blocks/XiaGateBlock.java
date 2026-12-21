package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.world.xia.GateLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.List;

/** Only the central sill has a renderer. All columns keep DoorBlock's wooden path type. */
public class XiaGateBlock extends DoorBlock {
    public static final IntegerProperty SLOT=IntegerProperty.create("slot",0,13);
    private static final VoxelShape X=box(6,0,0,10,16,16), Z=box(0,0,6,16,16,10);
    private static final ThreadLocal<Boolean> REMOVING=ThreadLocal.withInitial(()->false);

    public XiaGateBlock() {
        super(Properties.of().strength(3,5).sound(SoundType.WOOD).noOcclusion()
                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),BlockSetType.OAK);
        registerDefaultState(defaultBlockState().setValue(SLOT,1));
    }
    public static final class Controller extends XiaGateBlock implements EntityBlock {
        @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s) { return new XiaGateEntity(p,s); }
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SLOT);
    }
    @Override public RenderShape getRenderShape(BlockState s) {
        return this instanceof Controller?RenderShape.ENTITYBLOCK_ANIMATED:RenderShape.INVISIBLE;
    }
    static BlockPos root(BlockPos pos,BlockState s) {
        int slot=s.getValue(SLOT);
        return pos.below(slot>=11?2:s.getValue(HALF)==DoubleBlockHalf.UPPER?1:0)
                .relative(s.getValue(FACING).getClockWise(),-GateLayout.offset(slot));
    }
    public static Direction swing(BlockState s) {
        return s.getValue(HINGE)==DoorHingeSide.LEFT?s.getValue(FACING).getOpposite():s.getValue(FACING);
    }
    public static int base(BlockState s) { return GateLayout.first(s.getValue(SLOT)); }
    static Direction side(BlockState s) {
        return GateLayout.offset(s.getValue(SLOT))<0?s.getValue(FACING).getCounterClockWise():s.getValue(FACING).getClockWise();
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter world,BlockPos p,CollisionContext c) {
        if(!s.getValue(OPEN)) return s.getValue(FACING).getAxis()==Direction.Axis.X?X:Z;
        if(Math.abs(GateLayout.offset(s.getValue(SLOT)))!=GateLayout.radius(base(s))) return Shapes.empty();
        return XiaGateWing.edge(side(s),swing(s),true);
    }
    public static BlockState cell(int base,Direction face,DoorHingeSide hinge,int col,int row,boolean open) {
        Block block=col==0 && row==0?ModBlocks.XIA_GATE.get():ModBlocks.XIA_GATE_PART.get();
        return block.defaultBlockState().setValue(FACING,face).setValue(HINGE,hinge)
                .setValue(SLOT,GateLayout.slot(base,col,row)).setValue(OPEN,open)
                .setValue(HALF,row==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
    }
    static boolean same(BlockState a,BlockState b) {
        return a.is(b.getBlock()) && a.getValue(SLOT).equals(b.getValue(SLOT))
                && a.getValue(HALF)==b.getValue(HALF) && a.getValue(FACING)==b.getValue(FACING)
                && a.getValue(HINGE)==b.getValue(HINGE);
    }
    static ItemStack kit(int base) {
        return new ItemStack((base==0?ModItems.XIA_GATE:base==3?ModItems.XIA_HOUSE_GATE:ModItems.XIA_STORE_GATE).get());
    }
    @Override public ItemStack getCloneItemStack(BlockGetter l,BlockPos p,BlockState s) { return kit(base(s)); }
    @Override public List<ItemStack> getDrops(BlockState s,LootParams.Builder params) { return List.of(kit(base(s))); }
    @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player) {
        l.levelEvent(player,2001,p,Block.getId(s));
        l.gameEvent(GameEvent.BLOCK_DESTROY,p,GameEvent.Context.of(player,s));
    }
    @Override public boolean canSurvive(BlockState s,LevelReader l,BlockPos p) {
        return s.getValue(HALF)==DoubleBlockHalf.UPPER || hasSupport(l,p);
    }
    static boolean hasSupport(LevelReader l,BlockPos p) {
        BlockState base = l.getBlockState(p.below());
        // Legacy city thresholds were generated directly on 15/16 road soil.
        return base.getBlock() instanceof RoadSoilBlock || base.isFaceSturdy(l,p.below(),Direction.UP);
    }
    @Override public BlockState updateShape(BlockState s,Direction d,BlockState n,LevelAccessor l,BlockPos p,BlockPos np) {
        if(l instanceof ServerLevel && d==Direction.DOWN && !canSurvive(s,l,p)) l.scheduleTick(p,this,1);
        return s;
    }
    @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos from,boolean moving) {
        if(!l.isClientSide && !(b instanceof XiaGateBlock || b instanceof XiaGateWing) && !REMOVING.get()) l.scheduleTick(p,this,1);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit) {
        if(player.isShiftKeyDown()) return InteractionResult.PASS;
        if(!l.isClientSide && controller(l,p,s) instanceof XiaGateEntity e)
            setOpen(player,l,s,p,!e.target);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    private static BlockEntity controller(Level l,BlockPos p,BlockState s) {
        BlockPos o=root(p,s);
        return l.hasChunkAt(o)?l.getBlockEntity(o):null;
    }
    static boolean loaded(Level l,BlockPos o,int r) {
        return l.hasChunksAt(o.offset(-r,0,-r),o.offset(r,0,r));
    }
    @Override public void setOpen(@Nullable Entity actor,Level l,BlockState s,BlockPos p,boolean open) {
        if(l.isClientSide || !(controller(l,p,s) instanceof XiaGateEntity e)) return;
        BlockPos o=e.getBlockPos();
        BlockState main=e.getBlockState();
        if(!loaded(l,o,GateLayout.radius(base(main)))) return;
        boolean mob=actor!=null && !(actor instanceof Player);
        if(mob && open) {
            e.holdUntil=l.getGameTime()+40;
            e.setChanged();
            l.scheduleTick(o,main.getBlock(),1);
        }
        if(mob && !open && e.holdUntil>l.getGameTime()) return;
        if(e.target==open) return;
        if(!sweepClear(l,o,main,open)) {
            if(!open && actor==null && !main.getValue(POWERED)) {
                e.holdUntil=l.getGameTime()+12;
                e.setChanged();
                l.scheduleTick(o,main.getBlock(),12);
            }
            return;
        }
        if(!mob) e.holdUntil=0;
        e.move(open);
        l.playSound(null,o,open?SoundEvents.WOODEN_DOOR_OPEN:SoundEvents.WOODEN_DOOR_CLOSE,
                SoundSource.BLOCKS,1.05F,base(main)==3?.88F:.73F);
        l.gameEvent(actor,open?GameEvent.BLOCK_OPEN:GameEvent.BLOCK_CLOSE,o);
    }
    private static boolean sweepClear(Level l,BlockPos o,BlockState s,boolean opening) {
        int r=GateLayout.radius(base(s)),h=GateLayout.height(base(s));
        Direction along=s.getValue(FACING).getClockWise(), out=swing(s);
        for(int col=-r;col<=r;col++) for(int row=0;row<h;row++) {
            BlockPos p=o.relative(along,col).above(row);
            if(!same(l.getBlockState(p),cell(base(s),s.getValue(FACING),s.getValue(HINGE),col,row,false))) return false;
            if(opening) for(int d=1;d<=r;d++) {
                BlockState v=l.getBlockState(p.relative(out,d));
                if(!v.isAir() && !(Math.abs(col)==r && v==XiaGateWing.state(out,col<0?along.getOpposite():along,d))) return false;
            }
        }
        if(opening) {
            for(Direction side:new Direction[]{along,along.getOpposite()}) {
                AABB edge=new AABB(o.relative(side,r)).expandTowards(0,h-1,0)
                        .expandTowards(out.getStepX()*r,0,out.getStepZ()*r);
                if(!l.getEntitiesOfClass(LivingEntity.class,edge.move(.375*side.getStepX(),0,.375*side.getStepZ())
                        .deflate(.375*Math.abs(side.getStepX()),0,.375*Math.abs(side.getStepZ())),e->!e.isSpectator()).isEmpty())return false;
            }
            return true;
        }
        AABB path=new AABB(o.relative(along,-r)).minmax(new AABB(o.relative(along,r).above(h-1)));
        return l.getEntitiesOfClass(LivingEntity.class,path,e->!e.isSpectator()).isEmpty();
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource rng) {
        int r=GateLayout.radius(base(s)),h=GateLayout.height(base(s));
        BlockPos o=root(p,s);
        if(!loaded(l,o,r)) { l.scheduleTick(p,this,40); return; }
        if(!canSurvive(s,l,p)) { l.destroyBlock(p,true); return; }
        if(!(l.getBlockEntity(o) instanceof XiaGateEntity e)) { l.removeBlock(p,false); return; }
        BlockState main=e.getBlockState();
        Direction along=main.getValue(FACING).getClockWise();
        boolean powered=false;
        for(int i=-r;i<=r;i++) for(int j=0;j<h;j++) powered|=l.hasNeighborSignal(o.relative(along,i).above(j));
        if(powered!=main.getValue(POWERED)) {
            l.setBlock(o,main.setValue(POWERED,powered),2);
            main=e.getBlockState();
            setOpen(null,l,main,o,powered);
        }
        if(e.holdUntil>0 && l.getGameTime()>=e.holdUntil && !powered) {
            setOpen(null,l,main,o,false);
            if(!e.target) e.holdUntil=0;
        }
        float progress=e.progress(0);
        boolean pass=progress>=.75F;
        if(pass!=main.getValue(OPEN)) {
            if(!sweepClear(l,o,main,pass)) {
                e.move(!pass);
                if(!pass) e.holdUntil=l.getGameTime()+16;
                return;
            }
            updateGroup(l,o,main,pass,false);
        }
        if(progress!=(e.target?1:0) || e.holdUntil>0 && !powered)
            l.scheduleTick(o,main.getBlock(),progress==(e.target?1:0)?8:1);
    }
    static void updateGroup(Level l,BlockPos o,BlockState s,boolean open,boolean remove) {
        int b=base(s),r=GateLayout.radius(b);
        Direction face=s.getValue(FACING),along=face.getClockWise(),out=swing(s);
        for(int i=-r;i<=r;i++) for(int j=0;j<GateLayout.height(b);j++) {
            BlockPos p=o.relative(along,i).above(j);
            BlockState expected=cell(b,face,s.getValue(HINGE),i,j,open);
            if(l.hasChunkAt(p)) {
                BlockState old=l.getBlockState(p);
                if(same(old,expected)) {
                    if(remove) l.removeBlock(p,false);
                    else l.setBlock(p,old.setValue(OPEN,open),10);
                }
            }
            else if(remove && l instanceof ServerLevel server) GateRemovalQueue.defer(server,p,expected);
            if(Math.abs(i)!=r || remove && !s.getValue(OPEN))continue;
            for(int d=1;d<=r;d++) {
                BlockPos q=p.relative(out,d);
                BlockState wing=XiaGateWing.state(out,side(expected),d);
                if(!l.hasChunkAt(q)) {
                    if(remove && l instanceof ServerLevel server) GateRemovalQueue.defer(server,q,wing);
                    continue;
                }
                if(open && !remove && l.isEmptyBlock(q)) l.setBlock(q,wing,10);
                else if((remove||!open) && l.getBlockState(q)==wing) l.removeBlock(q,false);
            }
        }
    }
    static void removeRemainder(ServerLevel l,BlockPos p) {
        REMOVING.set(true);
        try { l.removeBlock(p,false); }
        finally { REMOVING.remove(); }
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving) {
        super.onRemove(s,l,p,next,moving);
        if(!l.isClientSide && !next.is(this) && !REMOVING.get()) {
            REMOVING.set(true);
            try { updateGroup(l,root(p,s),s,false,true); }
            finally { REMOVING.remove(); }
        }
    }
}
