package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

final class CityDetails {
    private CityDetails() {}

    // Match WoodenFenceBlock.connectsTo after all plots have overwritten their borders.
    private static boolean rail(String key) {
        return key != null && (key.startsWith("forgeborneodyssey:wooden_fence[")
                || key.startsWith("forgeborneodyssey:pen_gate["));
    }

    private static boolean support(String key) {
        if (key == null) return false;
        return key.startsWith("forgeborneodyssey:dark_timber_beam[") || key.endsWith("_planks")
                || key.contains("_log[") || key.equals("forgeborneodyssey:mud_wall")
                || key.equals("forgeborneodyssey:pale_daub_wall") || key.equals("forgeborneodyssey:formwork_earth_wall")
                || key.startsWith("forgeborneodyssey:hall_coping") || key.equals("forgeborneodyssey:rammed_earth") || key.equals("forgeborneodyssey:thatch_block");
    }

    private static void beam(XiaBlueprint bp, int x, int y, int z) {
        String key = bp.getKey(x,y,z);
        String axis = key.substring(key.indexOf("axis=") + 5, key.indexOf("axis=") + 6);
        bp.put(x,y,z,XiaKeys.modProps("dark_timber_beam", "axis=" + axis,
                "north=" + (!axis.equals("z") && support(bp.getKey(x,y,z-1))),
                "south=" + (!axis.equals("z") && support(bp.getKey(x,y,z+1))),
                "west=" + (!axis.equals("x") && support(bp.getKey(x-1,y,z))),
                "east=" + (!axis.equals("x") && support(bp.getKey(x+1,y,z))),
                "up=" + (!axis.equals("y") && support(bp.getKey(x,y+1,z))),
                "down=" + (!axis.equals("y") && support(bp.getKey(x,y-1,z)))));
    }

    static void pairMats(XiaBlueprint bp) {
        for (int z : new int[]{47,53}) {
            turn(bp,-80,6,z,1);
            turn(bp,-58,6,z,-1);
        }
        turn(bp,-45,1,107,-1);
        turn(bp,-52,1,157,1);
        turn(bp,-40,1,157,1);
    }

    private static void turn(XiaBlueprint bp,int x,int y,int z,int dx) {
        String old = XiaKeys.modProps("straw_mat","facing=south","part=foot","occupied=false");
        if (!old.equals(bp.getKey(x,y,z)) || bp.getId(x+dx,y,z)!=XiaBlueprint.AIR
                || bp.getId(x+dx,y+1,z)!=XiaBlueprint.AIR || bp.getId(x+dx,y+2,z)!=XiaBlueprint.AIR
                || !XiaKeys.st("rammed_earth").equals(bp.getKey(x+dx,y-1,z)))
            throw new IllegalStateException("Changed mat clearance at "+x+","+y+","+z);
        String state = old.replace("south",dx>0 ? "east" : "west");
        bp.put(x,y,z,state);
        bp.put(x+dx,y,z,state.replace("part=foot","part=head"));
    }

    static void joints(XiaBlueprint bp) {
        boolean[] posts = new boolean[bp.palette().size()];
        boolean[] beams = new boolean[posts.length];
        for (int i = 1; i < posts.length; i++)
            beams[i] = bp.palette().get(i).startsWith("forgeborneodyssey:dark_timber_beam[");
        for (int i = 1; i < posts.length; i++)
            posts[i] = bp.palette().get(i).startsWith("forgeborneodyssey:wooden_fence[");
        short[] cells = bp.raw();
        for (int i = 0; i < cells.length; i++) {
            int id = cells[i] & 65535;
            if (!posts[id] && !beams[id]) continue;
            int column = i / bp.sizeY();
            int x = bp.minX() + column / bp.sizeZ();
            int z = bp.minZ() + column % bp.sizeZ();
            int y = bp.minY() + i % bp.sizeY();
            if (beams[id]) {
                beam(bp,x,y,z);
                continue;
            }
            bp.put(x,y,z,XiaKeys.fence(rail(bp.getKey(x,y,z-1)), rail(bp.getKey(x+1,y,z)),
                    rail(bp.getKey(x,y,z+1)), rail(bp.getKey(x-1,y,z))));
        }
    }
}
