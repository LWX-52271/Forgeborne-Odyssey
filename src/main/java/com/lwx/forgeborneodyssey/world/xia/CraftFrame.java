package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 百工坊共用的敞棚、院口与席位。檐下整梁跨过柱间，路面以下不改。 */
final class CraftFrame {
    static final String WOOD = XiaKeys.mc("spruce_planks");
    static final String BEAM = XiaKeys.st("hall_beam");
    static final String BASE = XiaKeys.st("hall_plinth");
    static final String CAP = XiaKeys.slab("rammed_earth_slab", "bottom");

    private CraftFrame() {}

    static void mat(XiaBlueprint bp, int x, int z) {
        putMat(bp,x,1,z);
        bp.put(x,1,z+1,XiaKeys.modProps("straw_mat","facing=south","part=head","occupied=false"));
    }

    static void frame(XiaBlueprint bp, int[] xs, int n, int s, int top) {
        for (int x : xs) {
            for (int z : new int[]{n,s}) hallColumn(bp,x,z,1,top);
            fill(bp,x,top,n,x,top,s,BEAM);
        }
        outline(bp,xs[0],xs[xs.length-1],n,s,top,top,BEAM);
    }

    static void entry(XiaBlueprint bp, int x, int center, int step) {
        for (int side : new int[]{-1,1}) {
            int z = center+side*5;
            hallColumn(bp,x,z,1,4);
            hallColumn(bp,x+2*step,z,1,4);
            fill(bp,x,4,z,x+2*step,4,z,BEAM);
            bp.put(x+step,1,z,BASE);
            bp.put(x+step,2,z,XiaKeys.modProps("grease_torch","lit=true","facing=up"));
        }
        for (int i=0;i<=2;i++) {
            int post=x+i*step;
            fill(bp,post,4,center-6,post,4,center+6,i==1 ? WOOD : BEAM);
        }
    }
}
