package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** Slot increases clockwise relative to facing. 0..2 palace, 3..5 house,
 * 6..10 warehouse, 11..13 lintel-height parts of a palace gate. */
public final class GateLayout {
    private GateLayout() {}
    public static int first(int slot) { return slot >= 11 || slot < 3 ? 0 : slot < 6 ? 3 : 6; }
    public static int radius(int first) { return first == 6 ? 2 : 1; }
    public static int height(int first) { return first == 0 ? 3 : 2; }
    public static int offset(int slot) {
        int base = first(slot);
        return slot - (slot >= 11 ? 11 : base) - radius(base);
    }
    public static int slot(int base, int offset, int row) {
        return (row == 2 ? 11 : base) + radius(base) + offset;
    }

    public static float progress(float from, boolean opening, float elapsed) {
        return opening ? Math.min(1, from + Math.max(0,elapsed)/14) : Math.max(0, from - Math.max(0,elapsed)/16);
    }
    public static float angle(float t) { return t*t*(3-2*t)*(float)(Math.PI*.5); }

    static void install(XiaBlueprint bp) {
        for (int x=-235; x<=140; x++) for (int z=-275; z<=185; z++) for (int y=1; y<=6; y++) {
            String key = bp.getKey(x,y,z);
            if (key == null || !key.contains(":wooden_double_door[") || !key.contains("half=lower")) continue;
            String facing = key.substring(key.indexOf("facing=")+7, key.indexOf(','));
            int dx = facing.equals("north") ? 1 : facing.equals("south") ? -1 : 0;
            int dz = facing.equals("east") ? 1 : facing.equals("west") ? -1 : 0;
            int x0=x,z0=z;
            while (key.equals(bp.getKey(x0-dx,y,z0-dz))) { x0-=dx; z0-=dz; }
            int n=1;
            while (key.equals(bp.getKey(x0+dx*n,y,z0+dz*n))) n++;
            boolean tall = bp.getKey(x,y+2,z).contains(":palace_door_top");
            int base = tall ? 0 : n==5 ? 6 : 3;
            int r=radius(base), h=height(base);
            if (n != 2*r+1) throw new IllegalStateException("gate width at "+x+","+z);
            // Prefer inward swing, then reverse the entire pair if a lamp is in the way.
            int swing=-1;
            if (!clear(bp,x0,y,z0,dx,dz,n,h,swing)) swing=1;
            if (!clear(bp,x0,y,z0,dx,dz,n,h,swing)) throw new IllegalStateException("blocked gate "+x+","+z);
            for(int i=0;i<n;i++) for(int row=0;row<h;row++) {
                int xx=x0+dx*i, zz=z0+dz*i;
                String expected=row==0?key:row==1?key.replace("half=lower","half=upper"):
                        key.replace("wooden_double_door","palace_door_top").replace(",half=lower","");
                if (!expected.equals(bp.getKey(xx,y+row,zz))) throw new IllegalStateException("gate part "+expected);
                bp.put(xx,y+row,zz,XiaKeys.modProps(i==r && row==0?"xia_gate":"xia_gate_part",
                        "facing="+facing,"half="+(row==0?"lower":"upper"),"open=false",
                        "hinge="+(swing<0?"left":"right"),"slot="+slot(base,i-r,row)));
            }
        }
    }

    private static boolean clear(XiaBlueprint bp,int x,int y,int z,int dx,int dz,int n,int h,int sign) {
        for(int i=0;i<n;i++) for(int a=1;a<=n/2;a++) for(int b=0;b<h;b++)
            if(bp.getId(x+i*dx+a*sign*dz,y+b,z+i*dz-a*sign*dx)!=XiaBlueprint.AIR) return false;
        return true;
    }
}
