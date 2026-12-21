package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

final class CapitalFinishes {
    private static final String LAMP = XiaKeys.modProps("hanging_oil_lamp", "facing=north");
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String THATCH = XiaKeys.st("thatch_block");

    static void build(XiaBlueprint bp) {
        for (int x=-69;x<=-67;x++) for (int i=0;i<2;i++)
            bp.put(x,6+i,-116+i,XiaKeys.stair("rammed_earth_stairs",XiaDir.SOUTH,"bottom"));

        // Existing three-wide openings only. Keep the original paired lower and upper states.
        for (int x=-130;x<=68;x++) for (int z=-190;z<=52;z++) for (int y=1;y<=6;y++) {
            String key=bp.getKey(x,y,z);
            if (!key.contains(":wooden_double_door[") || !key.contains("half=lower")) continue;
            String top=bp.getKey(x,y+2,z);
            if (!(top.equals(XiaKeys.AIR) || top.contains(":hall_lintel") || top.contains(":hall_light")))
                throw new IllegalStateException("Occupied gate at "+x+","+z);
            bp.put(x,y+2,z,key.replace("wooden_double_door","palace_door_top").replace(",half=lower",""));
        }

        for (int z:new int[]{107,145,173}) for (int side:new int[]{-1,1}) {
            int edge=z+side;
            for (int x=99;x<=103;x++) {
                boolean end=x==99 || x==103;
                bp.put(x,0,edge,end ? XiaArchKit.DARK_Y : XiaKeys.WATER);
                bp.put(x,1,edge,end ? XiaKeys.log("stripped_spruce_log","y") : XiaKeys.log("stripped_oak_log","x"));
                bp.put(x,2,edge,XiaKeys.fence(false,x<103,false,x>99));
                if (end) bp.put(x,3,edge,XiaKeys.modProps("bridge_post_cap","facing=north"));
            }
        }
        for (int z:new int[]{107,145,173}) {
            bp.put(102,0,z,XiaKeys.WATER);
            bp.put(100,0,z,XiaKeys.WATER);
        }
        for (int x:new int[]{98,102}) for (int z=24;z<=48;z++) {
            if ((z-24)%4!=0) bp.put(x,1,z,XiaKeys.log("stripped_spruce_log","z"));
            else bp.put(x,3,z,XiaKeys.modProps("bridge_post_cap","facing=north"));
        }
        // Keep deliberate field-side trees. Fill exposed soybean planting holes with younger plants.
        for (int x=-52;x<=136;x++) for (int z=72;z<=183;z++) {
            if ((x>=66 && z<=172 || z>=165 && Math.abs(x)<=52)
                    && bp.getKey(x,0,z).startsWith("minecraft:farmland[") && bp.getId(x,1,z)==XiaBlueprint.AIR)
                bp.put(x,1,z,XiaKeys.modProps("soybean_crop","age="+(3+Math.floorMod(x+2*z,3))));
        }
        // The two northern halls have a raised wooden floor, including the end bays
        // outside the smaller registered roof interior.
        for (int cx:new int[]{-89,29}) for (int x=cx-16;x<=cx+16;x++)
            for (int z=-227;z<=-215;z++) openSoffit(bp,x,z,6);
        for (var r:XiaBlueprintQA.roofs()) {
            // Open the packed underside only. Keep a continuous thatch shell and solid gable ends.
            for (int x=r.x0()+3;x<=r.x1()-3;x++) for (int z=r.z0()+3;z<=r.z1()-3;z++) {
                for (int y=3;y<=9;y++) {
                    if (!THATCH.equals(bp.getKey(x,y,z)) || !THATCH.equals(bp.getKey(x,y+1,z))) continue;
                    if (bp.getId(x,y-1,z)!=XiaBlueprint.AIR || bp.getId(x,y-2,z)!=XiaBlueprint.AIR) continue;
                    boolean home=z>=70 && z<=134 && x<0;
                    if (!home && bp.getId(x,y-3,z)==XiaBlueprint.AIR && bp.getId(x,y-4,z)==XiaBlueprint.AIR) continue;
                    openSoffit(bp,x,z,y);
                    break;
                }
            }
        }
    }

    private static void openSoffit(XiaBlueprint bp,int x,int z,int y) {
        for (int h=y;h<y+2;h++) {
            if (!THATCH.equals(bp.getKey(x,h,z)) || !THATCH.equals(bp.getKey(x,h+1,z))) break;
            bp.air(x,h,z);
        }
    }

    private static boolean canHang(XiaBlueprint bp,int x,int y,int z) {
        String k=bp.getKey(x,y+1,z);
        return (k.equals(BEAM) || k.equals(THATCH) || k.endsWith("_planks") || k.contains("_log["))
                && bp.getId(x,y,z)==XiaBlueprint.AIR && bp.getId(x,y-1,z)==XiaBlueprint.AIR
                && bp.getId(x,y-2,z)==XiaBlueprint.AIR;
    }

    static void lighting(XiaBlueprint bp) {
        // Pair pendants about the short axis of each room. Small offsets move to the middle.
        for (var r:XiaBlueprintQA.roofs()) {
            int sum=r.x0()+r.x1();
            if (r.x1()-r.x0()>65) continue;
            for (int x=r.x0()+1;x<r.x1();x++) for (int z=r.z0()+1;z<r.z1();z++)
                for (int y=3;y<=13;y++) {
                    if (!LAMP.equals(bp.getKey(x,y,z))) continue;
                    int other=sum-x;
                    if (other==x || LAMP.equals(bp.getKey(other,y,z))) continue;
                    if (Math.abs(other-x)<=4 && sum%2==0 && canHang(bp,sum/2,y,z)) {
                        bp.air(x,y,z);
                        bp.put(sum/2,y,z,LAMP);
                    } else if (canHang(bp,other,y,z)) {
                        // Reuse the closest off-axis pendant on that side before adding one.
                        search: for (int radius=1;radius<=5;radius++) {
                            for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
                                int px=other+dx,pz=z+dz;
                                if (Math.abs(dx)+Math.abs(dz)!=radius || (2*px-sum)*(2*other-sum)<=0
                                        || px<=r.x0() || px>=r.x1() || pz<=r.z0() || pz>=r.z1()) continue;
                                if (LAMP.equals(bp.getKey(px,y,pz)) && !LAMP.equals(bp.getKey(sum-px,y,pz))) {
                                    bp.air(px,y,pz);
                                    break search;
                                }
                            }
                        }
                        bp.put(other,y,z,LAMP);
                    }
                }
        }
        // Low, paired brackets on the inner column grid, below the high clerestory.
        for (int s:new int[]{-1,1}) {
            for (int dx:new int[]{-10,-4,4,10}) bracket(bp,-68+dx,-95+11*s);
            for (int dz:new int[]{-6,0,6}) bracket(bp,-68+15*s,-95+dz);
        }
    }

    private static void bracket(XiaBlueprint bp,int x,int z) {
        for (int y=10;y<=13;y++) if (bp.getId(x,y,z)!=XiaBlueprint.AIR)
            throw new IllegalStateException("Blocked hall light "+x+","+z);
        bp.put(x,13,z,BEAM);
        bp.put(x,12,z,LAMP);
    }
}
