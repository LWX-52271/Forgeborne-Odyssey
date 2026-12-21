package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class OuterRenewal {
    private OuterRenewal() {}

    private static final String OAK = XiaKeys.log("stripped_oak_log","y");
    private static final String PINE = XiaKeys.log("stripped_spruce_log","y");
    private static final String CLAY = XiaKeys.st("wattle_daub");
    private static final String SOLE = XiaKeys.st("formwork_earth_wall");

    static void build(XiaBlueprint bp) {
        // 以室内地面上方第一格为基准。原门扇、台阶、床脚和屋面登记均沿用。
        house(bp,-228,-218,70,79,0,4,2,MUD,PINE,0);
        house(bp,-207,-187,70,77,1,5,3,PALE,PINE,1);
        house(bp,-182,-168,70,77,1,5,2,CLAY,OAK,2);
        house(bp,-228,-208,89,99,1,5,3,CLAY,PINE,1);
        house(bp,-201,-185,89,98,1,5,3,MUD,OAK,0);
        house(bp,-90,-80,121,131,1,5,2,PALE,PINE,0);
        house(bp,-228,-202,120,130,1,6,3,MUD,PINE,2);
        house(bp,-187,-177,123,133,4,8,2,CLAY,PINE,1);
        house(bp,-129,-111,89,99,1,5,3,PALE,OAK,2);
        house(bp,-59,-45,89,98,2,6,2,PALE,PINE,2);
        house(bp,-39,-25,89,98,1,5,2,MUD,OAK,0);

        // 廊下工位、畜栏、双厢和看护棚改作低坡顶。两厢与正屋共用一排滴水。
        shed(bp,-165,-155,71,81,true);
        shed(bp,-231,-224,103,109,false);
        shed(bp,-212,-205,103,109,false);
        shed(bp,-179,-165,89,95,true);
        shed(bp,-196,-189,126,134,false);
        shed(bp,-108,-101,103,112,false);
        shed(bp,-152,-145,160,166,true);
        for (int x : new int[]{-231,-212}) {
            fill(bp,x,4,102,x+7,4,102,CraftFrame.WOOD);
        }
        // 两个旧披屋最外侧的高板在正屋宽度之外。
        for (int x : new int[]{-231,-205}) airBox(bp,x,5,102,x,8,102);
        rooms(bp);
        yards(bp);
    }

    private static void house(XiaBlueprint bp,int w,int e,int n,int s,int floor,int base,int apron,
                              String plaster,String timber,int style) {
        int mid=(w+e)/2, half=mid==-85 ? 0 : 1;
        int cap=base-1;
        for (int x=w;x<=e;x++) {
            int d=Math.abs(x-mid);
            for (int z : new int[]{n,s}) {
                boolean front=z==s;
                if (front && d<=half) {
                    if (floor>0) fill(bp,x,floor+2,z,x,cap-1,z,XiaKeys.log("spruce_log","x"));
                    continue;
                }
                boolean stud=x==w || x==e || d==half+1 || (d>half+4 && (d-half-1)%5==0);
                panel(bp,x,z,floor,cap,plaster,timber,stud,front ? "south" : "north",
                      d>half+1 && (d-half-2)%5<2);
            }
        }
        for (int z=n+1;z<s;z++) for (int x : new int[]{w,e}) {
            int d=Math.min(z-n,s-z);
            panel(bp,x,z,floor,cap,plaster,timber,z==(n+s)/2,x==w ? "west" : "east",
                  d==2 || (style==1 && d==3));
        }
        HomeRow.ring(bp,w,e,n,s,cap);
        if (apron==3) {
            for (int x=w;x<=e;x++) {
                int z=s+2;
                if (!bp.getKey(x,cap-1,z).contains("dark_timber_beam")) continue;
                fill(bp,x,floor+1,z,x,cap-1,z,XiaKeys.st("hall_post"));
                HomeRow.rail(bp,x,cap,n,z);
            }
            HomeRow.tie(bp,w,e,cap,s+2);
        }
        // 隔间梁、门头与实际外挑檐口相接。
        for (int x : new int[]{w,e,mid-half-1,mid+half+1})
            HomeRow.rail(bp,x,cap,n-1,s+apron-1);
        HomeRow.tie(bp,w-1,e+1,cap,n);
        HomeRow.tie(bp,w-1,e+1,cap,s);
        roof(bp,w-2,e+2,n-2,s+apron,base,style);
    }

    private static void panel(XiaBlueprint bp,int x,int z,int floor,int cap,String plaster,String timber,
                              boolean stud,String face,boolean window) {
        bp.put(x,floor,z,stud ? timber : (plaster.equals(CLAY) ? MUD : SOLE));
        for (int y=floor+1;y<cap;y++) {
            String k=stud ? timber : plaster;
            if (!stud && window && y==Math.max(2,floor+1)) k=XiaKeys.modProps("reed_shutter","facing="+face);
            bp.put(x,y,z,k);
        }
    }

    // 圆收四坡、短山墙、悬山。用两排半高茅面升一级，檐下保留椽架。
    private static void roof(XiaBlueprint bp,int a,int b,int n,int s,int y,int style) {
        airBox(bp,a,y,n,b,Math.max(y+8,15),s);
        int rise=(s-n)/2;
        for (int x=a;x<=b;x++) for (int z=n;z<=s;z++) {
            int side=Math.min(x-a,b-x), run=Math.min(z-n,s-z);
            int edge=style==0 ? side : style==1 ? Math.max(side,2*side-1) : side*3;
            int r=Math.min(run,edge), h=y+r/2;
            boolean along=run<=edge;
            String face=along ? (z-n<=s-z ? "south" : "north") : (x-a<=b-x ? "east" : "west");
            if (h>y) fill(bp,x,y,z,x,h-1,z,style==2 && side<=2 ? MUD : THATCH);
            if (r==rise) {
                bp.put(x,h,z,THATCH);
                if (style!=0 || n+s==2*z || 2*z<n+s)
                    bp.put(x,h+1,z,XiaKeys.modProps("thatch_roof_ridge","facing=east"));
            } else {
                bp.put(x,h,z,XiaKeys.modProps((r&1)==0 ? "thatch_roof" : "thatch_roof_upper",
                        "facing="+face,"shape=straight"));
            }
            if (side==0 || run==0) {
                String out=run==0 ? (z==n ? "north" : "south") : (x==a ? "west" : "east");
                bp.put(x,y-1,z,XiaKeys.modProps("hall_eave","facing="+out));
            }
        }
    }

    private static void shed(XiaBlueprint bp,int w,int e,int n,int s,boolean across) {
        // 农具棚东边之上是 H8 的高檐，只去掉旧棚板。
        for (int x=w;x<=e;x++) for (int z=n;z<=s;z++) for (int y=4;y<=10;y++) {
            String old=bp.getKey(x,y,z);
            if (old.endsWith("planks") || old.contains("_slab[")) bp.air(x,y,z);
        }
        HomeRow.ring(bp,w,e,n,s,3);
        for (int x=w;x<=e;x++) for (int z=n;z<=s;z++) {
            int d=across ? Math.min(z-n,s-z) : Math.min(x-w,e-x);
            int y=4+d/2;
            if (y>4) fill(bp,x,4,z,x,y-1,z,CraftFrame.WOOD);
            bp.put(x,y,z,(d&1)==0 ? PLANK_SLAB_BOTTOM : PLANK);
        }
    }

    private static void yards(XiaBlueprint bp) {
        // 穴口碎石挡土，两边矮木帮，踏步和穴口净空不动。
        for (int x : new int[]{-225,-221}) {
            bp.put(x,1,80,XiaKeys.log("oak_log","y"));
            bp.put(x,1,81,PLANK_SLAB_BOTTOM);
        }
        // 匠户的柴料与晾坯板，沿披屋背面留出走道。
        for (int x=-164;x<=-162;x++) {
            bp.put(x,1,71,XiaKeys.log("oak_log","x"));
            bp.put(x,2,71,XiaKeys.log("spruce_log","x"));
        }
        // 西户抬台，东户靠墙纺线。共井口到各户分别接一条引路。
        for (int x : new int[]{-52,-32}) {
            fill(bp,x-1,0,100,x+1,0,102,ROAD);
            for (int d : new int[]{-1,1}) {
                int post=x+d*5, y=x==-52 ? 2 : 1;
                bp.put(post,y,99,CraftFrame.BASE);
                fill(bp,post,y+1,99,post,y+2,99,XiaKeys.st("hall_post"));
            }
            HomeRow.tie(bp,x-6,x+6,x==-52 ? 5 : 4,99);
        }
        fill(bp,-30,1,101,-27,1,101,CraftFrame.WOOD);
        bp.put(-29,2,101,XiaKeys.modProps("ramie_reel","facing=south"));
        putPot(bp,-27,2,101,"grass_basket");
        // 干栏楼前沿栏杆用收口柱，避开楼梯平台。
        for (int from : new int[]{-187,-180}) {
            for (int x=from;x<from+4;x++) bp.put(x,4,134,XiaKeys.fence(false,x<from+3,false,x>from));
        }
        for (int x : new int[]{-188,-176}) for (int z : new int[]{123,133})
            bp.put(x,4,z,XiaKeys.log("oak_log","y"));
        // 双开间灶间和长屋的侧案。翻修不挪原有炉位。
        for (int x : new int[]{-218,-193,-120}) {
            for (int d : new int[]{-1,1}) {
                int end=x+3*d;
                if (XiaKeys.AIR.equals(bp.getKey(end,1,95)) && XiaKeys.AIR.equals(bp.getKey(end,2,95))) {
                    bp.put(end,1,95,CraftFrame.WOOD);
                    putPot(bp,end,2,95,d<0 ? "pottery_dou" : "grass_basket");
                }
            }
        }
    }

    private static void rooms(XiaBlueprint bp) {
        // 长屋中间留路，两端以木隔扇分出灶间和睡席。
        for (int x : new int[]{-203,-191}) {
            fill(bp,x,1,72,x,3,72,PINE);
            bp.put(x,2,72,XiaKeys.lattice(com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.SOUTH));
        }
        for (int x : new int[]{-224,-206}) {
            fill(bp,x,1,127,x,4,128,PINE);
            bp.put(x,2,127,XiaKeys.modProps("reed_shutter","facing=east"));
            HomeRow.rail(bp,x,5,121,129);
        }
        for (int x : new int[]{-188,-176}) {
            for (int z=125;z<=131;z++) bp.put(x,4,z,XiaKeys.fence(true,false,true,false));
        }
        for (int x : new int[]{-187,-182,-177}) for (int z : new int[]{123,128,133}) {
            bp.put(x,2,z,PINE);
            bp.put(x,3,z,XiaKeys.log("spruce_log","z"));
        }
    }
}
