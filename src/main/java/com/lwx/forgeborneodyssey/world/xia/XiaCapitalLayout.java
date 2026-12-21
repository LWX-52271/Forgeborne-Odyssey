package com.lwx.forgeborneodyssey.world.xia;

/** Master coordinates of the Xia capital (Erlitou-style capital city). All values are relative to G. */
public final class XiaCapitalLayout {
    private XiaCapitalLayout() {}

    public static final int SEED = 0x5E11A;

    // Natural terrain buffer written into the piece: full box radius.
    public static final int BOX_RADIUS = 285;
    public static final int MIN_Y = -8;
    public static final int MAX_Y = 48;
    public static final int SIZE_Y = MAX_Y - MIN_Y + 1;

    // City content bounds (inner capital).
    public static final int CAP_X0 = -235, CAP_X1 = 140;
    public static final int CAP_Z0 = -275, CAP_Z1 = 185;

    // ---------------- Palace city (宫城)
    public static final int PAL_X0 = -126, PAL_X1 = 66;
    public static final int PAL_Z0 = -190, PAL_Z1 = 50;
    public static final int PAL_IN_X0 = -122, PAL_IN_X1 = 62;
    public static final int PAL_IN_Z0 = -186, PAL_IN_Z1 = 45;
    public static final int AXIS_X = -68;          // main ceremonial axis (palace No.1 / gate)

    // ---------------- No.1 palace (1号宫殿: main hall + terrace + forecourt)
    public static final int N1_X0 = -112, N1_X1 = -24, N1_Z0 = -130, N1_Z1 = 45;
    public static final int T1_X0 = -106, T1_X1 = -30, T1_Z0 = -122, T1_Z1 = -58; // terrace top surface 5.0
    public static final int H1_X0 = -87, H1_X1 = -49, H1_Z0 = -106, H1_Z1 = -84;  // hall wall block bounds
    public static final int P1_X0 = -91, P1_X1 = -45, P1_Z0 = -110, P1_Z1 = -80;  // podium blocks y5..7
    public static final int R1_X0 = -95, R1_X1 = -41, R1_Z0 = -114, R1_Z1 = -76;  // hip roof footprint, yBase 10

    // ---------------- Rear palace (王寝, north of No.1)
    public static final int REAR_X0 = -112, REAR_X1 = -24, REAR_Z0 = -184, REAR_Z1 = -132;
    public static final int RH_X0 = -84, RH_X1 = -52, RH_Z0 = -178, RH_Z1 = -164; // rear hall walls
    public static final int RR_X0 = -90, RR_X1 = -46, RR_Z0 = -184, RR_Z1 = -158; // rear hip roof

    // ---------------- No.2 palace (宗庙, east-north)
    public static final int N2_X0 = -12, N2_X1 = 56, N2_Z0 = -182, N2_Z1 = -80;
    public static final int E2_AXIS = 22;
    public static final int H2_X0 = 5, H2_X1 = 39, H2_Z0 = -170, H2_Z1 = -150;
    public static final int R2_X0 = -1, R2_X1 = 45, R2_Z0 = -176, R2_Z1 = -144;

    // ---------------- No.4 palace (寝殿/朝堂, east-south)
    public static final int N4_X0 = -12, N4_X1 = 56, N4_Z0 = -68, N4_Z1 = 40;
    public static final int H4_X0 = 7, H4_X1 = 37, H4_Z0 = -60, H4_Z1 = -42;
    public static final int R4_X0 = 1, R4_X1 = 43, R4_Z0 = -66, R4_Z1 = -36;

    // ---------------- Central lane inside palace
    public static final int LANE_X0 = -23, LANE_X1 = -13;
    // ---------------- West service lane
    public static final int WLANE_X0 = -122, WLANE_X1 = -113;

    // ---------------- Outer quarters
    // Noble / elite residences (east of palace, and small official cluster west-north)
    public static final int NOBLE_X0 = 72, NOBLE_X1 = 136, NOBLE_Z0 = -178, NOBLE_Z1 = -8;
    // Craft workshops (south-east of palace)
    public static final int CRAFT_X0 = 4, CRAFT_X1 = 136, CRAFT_Z0 = 58, CRAFT_Z1 = 150;
    // Commoner residential quarters (south-west and south-centre)
    public static final int RES_X0 = -230, RES_X1 = -4, RES_Z0 = 56, RES_Z1 = 180;
    // Farmland (far south strip)
    public static final int FARM_Z0 = 148, FARM_Z1 = 186;
    // Ritual area (north of palace)
    public static final int RITUAL_X0 = -80, RITUAL_X1 = 66, RITUAL_Z0 = -258, RITUAL_Z1 = -200;
    // Noble cemetery / lineage graveyard (north-west)
    public static final int CEM_X0 = -228, CEM_X1 = -140, CEM_Z0 = -264, CEM_Z1 = -194;

    // ---------------- Outer avenues
    public static final int AVE_EW_Z = 30; // east-west avenue south of palace (band z 27..33)
    public static final int AVE_NS_X = -32; // outer north-south avenue (x -36..-28)

    public static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static long hash(int x, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L + SEED;
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        h ^= (h >>> 33);
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= (h >>> 33);
        return h;
    }

    /** Deterministic double in [0,1). */
    public static double rnd(int x, int z, int salt) {
        return (hash(x, z, salt) >>> 11) * 0x1.0p-53;
    }

    /** Deterministic int in [0,n). */
    public static int randInt(int x, int z, int salt, int n) {
        if (n <= 1) return 0;
        return (int) (hash(x, z, salt) >>> 1) % n;
    }
}
