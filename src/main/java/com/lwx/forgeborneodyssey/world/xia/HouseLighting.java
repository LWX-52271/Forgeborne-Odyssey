package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** Select unobstructed spans between finished floors and load-bearing rafters. */
final class HouseLighting {
    private static final String LAMP = XiaKeys.modProps("hanging_oil_lamp", "facing=north");

    private static boolean overhead(String k) {
        return k != null && (k.endsWith(":hall_beam") || k.contains(":hall_beam[") || k.endsWith("_planks")
                || k.endsWith(":thatch_block") || k.contains("_log[axis="));
    }

    private static boolean floor(String k) {
        return k != null && (k.endsWith("_planks") || k.endsWith(":rammed_earth") || k.endsWith(":hall_beam")
                || k.endsWith(":coarse_dirt") || k.endsWith(":gravel"));
    }

    private static boolean nearby(XiaBlueprint bp,int x,int y,int z) {
        for (int dx=-6;dx<=6;dx++) for (int dz=-6;dz<=6;dz++) {
            if (dx*dx+dz*dz>36) continue;
            for (int h=-2;h<=2;h++) {
                String k=bp.getKey(x+dx,y+h,z+dz);
                if (LAMP.equals(k) || k != null && k.contains(":grease_torch[lit=true")) return true;
            }
        }
        return false;
    }

    // Low roofs and outdoor mats can fall between the regular bays.
    private static void lightMat(XiaBlueprint bp,int x,int y,int z) {
        for (int dx=-8;dx<=8;dx++) for (int dz=-8;dz<=8;dz++) {
            int range=9-Math.abs(dx)-Math.abs(dz);
            for (int h=0;h<=Math.min(range,7);h++) {
                String k=bp.getKey(x+dx,y+h,z+dz);
                if (LAMP.equals(k) || (k!=null && k.contains(":grease_torch[lit=true"))) return;
            }
        }
        for (int r=0;r<=4;r++) for (int dx=-r;dx<=r;dx++) for (int dz=-r;dz<=r;dz++) {
            if (Math.abs(dx)+Math.abs(dz)!=r) continue;
            int X=x+dx,Z=z+dz;
            for (int h=1;h<=6;h++) {
                if (bp.getId(X,y+h,Z)!=XiaBlueprint.AIR) break;
                if (h>=3 && overhead(bp.getKey(X,y+h+1,Z))) {
                    bp.put(X,y+h,Z,LAMP);
                    return;
                }
            }
        }
        // Use an existing, full masonry or timber support. Never stand in the lane.
        for (int r=2;r<=6;r++) for (int dx=-r;dx<=r;dx++) for (int dz=-r;dz<=r;dz++) {
            if (Math.abs(dx)+Math.abs(dz)!=r) continue;
            int X=x+dx,Z=z+dz;
            for (int h=2;h<=4;h++) {
                String base=bp.getKey(X,y+h-1,Z);
                if (base==null || !(base.endsWith(":mud_wall") || base.endsWith(":rammed_earth")
                        || base.endsWith(":formwork_earth_wall") || base.endsWith("_planks"))) continue;
                if (bp.getId(X,y+h,Z)==XiaBlueprint.AIR && bp.getId(X,y+h+1,Z)==XiaBlueprint.AIR) {
                    bp.put(X,y+h,Z,XiaKeys.modProps("grease_torch","lit=true","facing=up"));
                    return;
                }
            }
        }
    }

    static void install(XiaBlueprint bp) {
        // Try the regular bay centres first, then short spans in smaller rooms.
        for (int pass=0;pass<2;pass++) {
            int step=pass==0 ? 7 : 2;
            for (int x=-233;x<=140;x+=step) for (int z=-232;z<=187;z+=step) {
                for (int y=2;y<=13;y++) {
                    if (bp.getId(x,y,z)!=XiaBlueprint.AIR || !overhead(bp.getKey(x,y+1,z))) continue;
                    int bottom=y-1;
                    while (bottom>=y-6 && bp.getId(x,bottom,z)==XiaBlueprint.AIR) bottom--;
                    if (bottom>y-3 || bottom<y-6 || !floor(bp.getKey(x,bottom,z))) continue;
                    // Keep the ceremonial centre aisle and the tower patrol paths clear.
                    if (x>=-70 && x<=-66 && z>=-135 && z<=58) continue;
                    if (x>=-92 && x<=-44 && z>=42 && z<=58 && y<=9) continue;
                    if (bp.getId(x-1,y,z)!=XiaBlueprint.AIR || bp.getId(x+1,y,z)!=XiaBlueprint.AIR
                            || bp.getId(x,y,z-1)!=XiaBlueprint.AIR || bp.getId(x,y,z+1)!=XiaBlueprint.AIR) continue;
                    if (!nearby(bp,x,y,z)) bp.put(x,y,z,LAMP);
                }
            }
        }
        // The pit-house eave and the northern chamber have no room for a pendant.
        bp.put(-217,3,77,XiaKeys.modProps("grease_torch","lit=true","facing=east"));
        bp.put(45,5,-223,XiaKeys.modProps("grease_torch","lit=true","facing=west"));
        boolean[] feet=new boolean[bp.palette().size()];
        for (int i=1;i<feet.length;i++) feet[i]=bp.palette().get(i).contains("part=foot");
        short[] cells=bp.raw();
        for (int i=0;i<cells.length;i++) {
            int id=cells[i]&65535;
            if (id>=feet.length || !feet[id]) continue;
            int column=i/bp.sizeY();
            lightMat(bp,bp.minX()+column/bp.sizeZ(),bp.minY()+i%bp.sizeY(),bp.minZ()+column%bp.sizeZ());
        }
    }
}
