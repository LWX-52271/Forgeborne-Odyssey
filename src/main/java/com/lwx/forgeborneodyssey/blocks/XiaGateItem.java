package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.world.xia.GateLayout;
import net.minecraft.core.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;

public final class XiaGateItem extends Item {
    private final int base;
    public XiaGateItem(int base) { super(new Properties().stacksTo(16)); this.base=base; }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        Level l=ctx.getLevel();
        Player player=ctx.getPlayer();
        if(player==null) return InteractionResult.PASS;
        BlockPos o=ctx.getClickedPos().relative(ctx.getClickedFace());
        Direction face=ctx.getHorizontalDirection().getOpposite(),along=face.getClockWise();
        int r=GateLayout.radius(base);
        if(!XiaGateBlock.loaded(l,o,r)) return InteractionResult.FAIL;
        for(int i=-r;i<=r;i++) for(int y=0;y<GateLayout.height(base);y++) {
            BlockPos p=o.relative(along,i).above(y);
            if(l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p)||!l.isEmptyBlock(p)
                    ||!l.mayInteract(player,p)||!player.mayUseItemAt(p,ctx.getClickedFace(),ctx.getItemInHand())
                    ||!l.isUnobstructed(null,net.minecraft.world.phys.shapes.Shapes.create(new AABB(p)))
                    ||y==0 && !XiaGateBlock.hasSupport(l,p)) return InteractionResult.FAIL;
            for(int d=1;d<=r;d++) if(!l.isEmptyBlock(p.relative(face,-d))) return InteractionResult.FAIL;
        }
        if(!l.isClientSide) {
            for(int i=-r;i<=r;i++) for(int y=0;y<GateLayout.height(base);y++)
                l.setBlock(o.relative(along,i).above(y),XiaGateBlock.cell(base,face,DoorHingeSide.LEFT,i,y,false),3);
            if(!player.isCreative())ctx.getItemInHand().shrink(1);
            l.playSound(null,o,net.minecraft.sounds.SoundEvents.WOOD_PLACE,net.minecraft.sounds.SoundSource.BLOCKS,1,.85F);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
