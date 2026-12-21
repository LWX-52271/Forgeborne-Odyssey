package com.lwx.forgeborneodyssey.world.xia.blueprint;

/** Palette-key construction helpers. All keys are plain strings so the planner stays Minecraft-free. */
public final class XiaKeys {
    private XiaKeys() {}

    public static final String MOD = "forgeborneodyssey:";
    public static final String MC = "minecraft:";

    // Frequently used plain blocks.
    public static final String AIR = "minecraft:air";
    public static final String GRASS = "minecraft:grass_block";
    public static final String DIRT = "minecraft:dirt";
    public static final String COARSE_DIRT = "minecraft:coarse_dirt";
    public static final String PODZOL = "minecraft:podzol";
    public static final String STONE = "minecraft:stone";
    public static final String GRAVEL = "minecraft:gravel";
    public static final String SAND = "minecraft:sand";
    public static final String CLAY = "minecraft:clay";
    public static final String WATER = "minecraft:water[level=0]";
    public static final String SHORT_GRASS = "minecraft:grass";
    public static final String TALL_GRASS = "minecraft:tall_grass[half=lower]";
    public static final String TALL_GRASS_TOP = "minecraft:tall_grass[half=upper]";
    public static final String FERN = "minecraft:fern";
    public static final String DEAD_BUSH = "minecraft:dead_bush";
    public static final String DANDELION = "minecraft:dandelion";
    public static final String POPPY = "minecraft:poppy";
    public static final String CORNFLOWER = "minecraft:cornflower";

    public static String st(String id) { return MOD + id; }
    public static String mc(String id) { return MC + id; }

    public static String props(String base, String... kv) {
        if (kv.length == 0) return base;
        StringBuilder sb = new StringBuilder(base).append('[');
        for (int i = 0; i < kv.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(kv[i]);
        }
        return sb.append(']').toString();
    }

    public static String modProps(String id, String... kv) { return props(MOD + id, kv); }
    public static String mcProps(String id, String... kv) { return props(MC + id, kv); }

    public static String roof(boolean upper, XiaDir facing, String shape) {
        return modProps(upper ? "thatch_roof_upper" : "thatch_roof",
                "facing=" + facing.key(), "shape=" + shape);
    }

    public static String eave(XiaDir facing) {
        return modProps("thatch_eave", "facing=" + facing.key());
    }

    public static String ridgeCap(boolean alongX) {
        return modProps("thatch_ridge_cap", "facing=" + (alongX ? "east" : "north"));
    }

    public static String oldRidge(boolean alongX) {
        return modProps("thatch_roof_ridge", "facing=" + (alongX ? "east" : "north"));
    }

    /** corner: 0=NW, 1=NE, 2=SE, 3=SW (matches asset model facing mapping north/east/south/west). */
    public static String hipCap(int corner) {
        return hipCap(corner, false);
    }

    public static String hipCap(int corner, boolean upper) {
        String f = switch (corner & 3) { case 0 -> "north"; case 1 -> "east"; case 2 -> "south"; default -> "west"; };
        return modProps(upper ? "thatch_hip_cap_upper" : "thatch_hip_cap", "facing=" + f);
    }

    public static String darkBeam(String axis) {
        return modProps("dark_timber_beam", "axis=" + axis);
    }

    public static String darkBeamX() { return darkBeam("x"); }
    public static String darkBeamY() { return darkBeam("y"); }
    public static String darkBeamZ() { return darkBeam("z"); }

    public static String lattice(XiaDir facing) {
        return modProps("timber_lattice", "facing=" + facing.key());
    }

    public static String wattle(boolean n, boolean e, boolean s, boolean w) {
        return modProps("wattle_daub_wall", "north=" + n, "east=" + e, "south=" + s, "west=" + w);
    }

    public static String pillar(String axis, boolean n, boolean e, boolean s, boolean w) {
        return modProps("timber_pillar", "axis=" + axis, "north=" + n, "east=" + e, "south=" + s, "west=" + w);
    }

    public static String fence(boolean n, boolean e, boolean s, boolean w) {
        return modProps("wooden_fence", "north=" + n, "east=" + e, "south=" + s, "west=" + w);
    }

    public static String door(XiaDir facing, boolean lower, boolean open) {
        return modProps("wooden_double_door", "facing=" + facing.key(), "half=" + (lower ? "lower" : "upper"), "open=" + open);
    }

    public static String strawDoor(XiaDir facing, boolean lower, String hinge) {
        return modProps("straw_door", "facing=" + facing.key(), "half=" + (lower ? "lower" : "upper"),
                "hinge=" + hinge, "open=false");
    }

    public static String strawCurtain(XiaDir facing) {
        return modProps("straw_curtain", "facing=" + facing.key(), "open=false");
    }

    public static String stair(String blockId, XiaDir facing, String half) {
        return modProps(blockId, "facing=" + facing.key(), "half=" + half, "shape=straight", "waterlogged=false");
    }

    public static String slab(String blockId, String type) {
        return modProps(blockId, "type=" + type, "waterlogged=false");
    }

    public static String log(String id, String axis) {
        return mcProps(bare(id), "axis=" + axis);
    }

    public static String leaves(String id) {
        return mcProps(bare(id), "distance=7", "persistent=true", "waterlogged=false");
    }

    private static String bare(String id) {
        int i = id.indexOf(':');
        return i >= 0 ? id.substring(i + 1) : id;
    }
}
