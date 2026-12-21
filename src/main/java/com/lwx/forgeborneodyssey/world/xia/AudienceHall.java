package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** 一号主殿。以正脊中心为原点，南为正，台面在 y=7。 */
final class AudienceHall {
    private static final int CX = -68, CZ = -95;
    private static final int[] BAYS = {-22,-16,-10,-4,4,10,16,22};
    private static final int[] FRAME = {-16,-10,-4,4,10,16};
    private static final int[] SIDES = {-1,1};
    private static final String EARTH = XiaArchKit.RAMMED, BEAM = part("beam");
    private final XiaBlueprint bp;

    private AudienceHall(XiaBlueprint bp) { this.bp = bp; }

    static void build(XiaBlueprint bp) {
        AudienceHall h = new AudienceHall(bp);
        h.terrace();
        h.enclosure();
        h.frame();
        h.roof(27,23,15,10);
        h.roof(20,16,25,16);
        h.court();
    }

    private static String part(String id) { return XiaKeys.st("hall_" + id); }

    private void at(int x, int y, int z, String key) {
        bp.put(CX+x, y, CZ+z, key);
    }

    private void box(int x, int y, int z, int x1, int y1, int z1, String key) {
        if (y <= y1) XiaBuildUtil.fill(bp,CX+x,y,CZ+z,CX+x1,y1,CZ+z1,key);
    }

    private void stairs(int half, int firstZ, int top, int count) {
        for (int i=0; i<count; i++) {
            int z=firstZ+i, y=top-i;
            box(-half,1,z,half,y-1,z,EARTH);
            box(-half,y,z,half,y,z,XiaArchKit.stairs("rammed_earth_stairs",XiaDir.NORTH,"bottom","straight"));
            box(-half,y+1,z,half,top,z,XiaKeys.AIR);
            for (int s:SIDES) {
                int x=s*(half+1);
                box(x,1,z,x,y,z,EARTH);
                at(x,y,z,part("coping"));
                at(x,y+1,z,XiaKeys.st("rammed_earth_slab[type=bottom,waterlogged=false]"));
            }
        }
    }

    private void edge(int w,int y,int back,int front,String key) {
        box(-w,y,front,w,y,front,key);
        box(-w,y,back,w,y,back,key);
        for (int side:SIDES) box(side*w,y,back+1,side*w,y,front-1,key);
    }

    private void terrace() {
        // Break the long risers into rammed-earth panels with sparse formwork joints.
        for (int i=0; i<3; i++) {
            int w=41-2*i, z=45-2*i, y=2*i+1;
            box(-w,y,-31+2*i,w,Math.min(y+1,5),z,EARTH);
            if (i==0) edge(w,y,-31,z,part("plinth"));
            edge(w,Math.min(y+1,5),-31+2*i,z,part("coping"));
            // Projecting returns at the corners and beside the stair, outside the walking line.
            for (int side:SIDES) {
                for (int x:new int[]{side*(w-1),side*11}) {
                    at(x,y,z+1,part(i==0?"plinth":"coping"));
                    if (i<2) at(x,y+1,z+1,EARTH);
                }
            }
        }
        stairs(8,42,5,5);
        box(-26,6,-20,26,7,23,EARTH);
        edge(26,6,-20,23,part("plinth"));
        edge(26,7,-20,23,part("coping"));
        stairs(6,24,7,2);
        box(-4,5,26,4,5,41,XiaArchKit.ROAD);
        box(-4,0,47,4,0,49,XiaArchKit.GRAVEL);
        box(-21,7,-15,21,7,15,"minecraft:spruce_planks");
        for (int s:SIDES) {
            box(5*s,5,26,5*s,5,41,XiaArchKit.RAMMED);
            box(4*s,7,-7,4*s,7,22,BEAM);
        }
    }

    private void column(int x,int z,int head) {
        if (Math.abs(z)==16 || (Math.abs(x)==22 && z!=20)) {
            box(x,8,z,x,head-1,z,BEAM);
            return;
        }
        at(x,8,z,part("foot"));
        box(x,9,z,x,head-2,z,part("post"));
        at(x,head-1,z,part("capital"));
    }

    private void enclosure() {
        for (int s:SIDES) {
            int z=s*16;
            for (int i=1; i<BAYS.length; i++) {
                int a=BAYS[i-1], b=BAYS[i];
                boolean gate=a==-4;
                for (int x=a+1; x<b; x++) {
                    boolean open=gate && Math.abs(x)<=(s>0?3:1);
                    if (!open) {
                        at(x,8,z,BEAM);
                        box(x,9,z,x,13,z,XiaArchKit.PALE);
                    }
                    if ((!gate && Math.abs(x-(a+b)/2)<=1) || open) {
                        int sill=open?12:10;
                        if (!open) at(x,9,z,BEAM);
                        box(x,sill,z,x,12,z,XiaKeys.lattice(s>0?XiaDir.SOUTH:XiaDir.NORTH));
                        at(x,13,z,BEAM);
                    }
                    if (gate && s>0) at(x,13,z,part("lintel")+"[facing=south]");
                }
            }
            for (int x:BAYS) {
                column(x,z,14);
                column(x,20,14);
                box(x,14,-18,x,14,-13,BEAM);
                box(x,14,13,x,14,22,BEAM);
            }
            for (int k=-16; k<16; k++) {
                int x=s*22;
                if (k%8==0) {
                    column(x,k,14);
                } else {
                    at(x,8,k,BEAM);
                    box(x,9,k,x,13,k,XiaArchKit.PALE);
                    if (Math.abs(k)%8>=2 && Math.abs(k)%8<=6)
                        box(x,10,k,x,12,k,XiaKeys.lattice(s>0?XiaDir.EAST:XiaDir.WEST));
                }
            }
            box(-24,14,z,24,14,z,BEAM);
            box(22*s,14,-18,22*s,14,21,BEAM);
        }
        box(-24,14,20,24,14,20,BEAM);
        for (int s:SIDES) {
            // Folded gate leaves flank the opening, leaving the centre clear.
            box(3*s,8,16,3*s,11,17,part("door_leaf")+"[facing="+(s>0?"west":"east")+"]");
        }
        // Short projecting ends beneath the lower apron.
        for (int z=-16; z<=16; z+=8) {
            box(-26,14,z,-17,14,z,BEAM);
            box(17,14,z,26,14,z,BEAM);
        }
    }

    private void frame() {
        for (int s:SIDES) {
            int z=s*12;
            for (int x:FRAME) column(x,z,19);
            for (int k=-6; k<=6; k+=6) column(16*s,k,19);
            // The clerestory sits directly on a continuous ring beam.
            for (int y:new int[]{19,24}) {
                box(-16,y,z,16,y,z,BEAM);
                box(16*s,y,-12,16*s,y,12,BEAM);
            }
            for (int x=-16; x<=16; x++) {
                int dx=Math.abs(x);
                boolean post=dx==4 || dx==10 || dx==16 || dx==0;
                at(x,20,z,post?BEAM:XiaArchKit.PALE);
                box(x,21,z,x,23,z,post?BEAM:part("light"));
            }
            for (int k=-11; k<=11; k++)
                box(16*s,20,k,16*s,23,k,k%6==0?BEAM:part("light")+"[facing=east]");
        }
        // Stepped transverse trusses follow the narrowing hip. Leave the central volume open.
        for (int x:FRAME) {
            box(x,24,-15,x,24,15,BEAM);
            int rise=Math.min(8,(20-Math.abs(x))/2);
            box(x,25,0,x,24+rise,0,BEAM);
            for (int i=1; i<=rise; i++) {
                int span=16-i*2;
                if (span>=2) for (int s:SIDES) box(x,24+i,Math.min(s*span,s*(span-2)),x,24+i,Math.max(s*span,s*(span-2)),BEAM);
            }
        }
        for (int i=1; i<=8; i++) {
            int w=20-2*i, d=16-2*i;
            for (int s:SIDES) {
                box(-w,24+i,s*d,w,24+i,s*d,BEAM);
                box(s*w,24+i,-d,s*w,24+i,d,BEAM);
            }
        }
        // Bearing blocks bridge the change of slope from porch beams to the ring.
        for (int i=1; i<=5; i++) {
            int w=27-2*i,d=23-2*i;
            for (int s:SIDES) {
                box(-w,14+i,s*d,w,14+i,s*d,BEAM);
                box(s*w,14+i,-d,s*w,14+i,d,BEAM);
                for (int x:FRAME)
                    box(x,14+i,Math.min(s*d,s*13),x,14+i,Math.max(s*d,s*13),BEAM);
            }
        }
    }

    private void roof(int w,int d,int base,int limit) {
        boolean upper=base==25;
        XiaBlueprintQA.registerRoof(upper?"Q_NO1_UPPER_ROOF":"Q_NO1_LOWER_EAVE",CX-w,CX+w,CZ-d,CZ+d,base);
        for (int x=-w;x<=w;x++) for (int z=-d;z<=d;z++) {
            int r=Math.min(w-Math.abs(x),d-Math.abs(z));
            if (r>limit) continue;
            int y=base+r/2;
            if (r==0) {
                String face=Math.abs(z)==d?(z>0?"south":"north"):(x>0?"east":"west");
                at(x,y,z,part("eave")+"[facing="+face+"]");
            } else at(x,y,z,XiaArchKit.THATCH);
            if (r%2==1) at(x,y+1,z,part("thatch"));
            if (upper && r==limit) at(x,y+1,z,XiaKeys.ridgeCap(true));
        }
    }

    private void court() {
        box(-9,8,-11,9,8,-5,EARTH);
        box(-3,8,-4,3,8,-4,XiaArchKit.stairs("rammed_earth_stairs",XiaDir.NORTH,"bottom","straight"));
        // A single jade lozenge anchors the dark field. Side panels frame it.
        for (int x=-7;x<=7;x++) {
            int d=Math.abs(x);
            if (d==7 || d==3) {
                box(x,9,-10,x,13,-10,BEAM);
                continue;
            }
            for (int y=9;y<=13;y++) {
                String face;
                if (y==9 || y==13) face="border";
                else if (x==0 && y==11) face="seal";
                else if (d==5 && y==11) face="wings";
                else face="panel";
                at(x,y,-10,part(face)+"[facing=south]");
            }
        }
        box(-1,9,-9,1,9,-8,part("royal_mat"));
        box(-1,9,-7,1,9,-7,part("table"));
        for (int s:SIDES) {
            at(5*s,9,-7,XiaKeys.st("bronze_ding"));
            at(3*s,9,-9,XiaKeys.st("jade_cong"));
            for (int z=-2;z<=10;z+=4) {
                box(9*s-1,8,z-1,9*s+1,8,z+1,part("seat"));
                at(7*s,8,z,part("table")+"[facing=east]");
            }
            for (int z:new int[]{-8,8}) {
                box(13*s-1,8,z,13*s+1,8,z,BEAM);
                at(13*s,9,z,XiaKeys.st("bronze_ding"));
                at(13*s-1,9,z,XiaKeys.st("bronze_jue"));
                at(13*s+1,9,z,XiaKeys.st("white_pottery_dou"));
            }
        }
    }
}

