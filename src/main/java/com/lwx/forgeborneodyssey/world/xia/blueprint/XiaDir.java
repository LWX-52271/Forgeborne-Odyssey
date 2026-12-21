package com.lwx.forgeborneodyssey.world.xia.blueprint;

/** Horizontal direction helper for palette keys (north = -z, east = +x). */
public enum XiaDir {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    public final int dx;
    public final int dz;

    XiaDir(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public String key() {
        return name().toLowerCase();
    }

    public XiaDir opposite() {
        return values()[(ordinal() + 2) & 3];
    }

    public XiaDir clockwise() {
        return values()[(ordinal() + 1) & 3];
    }

    public XiaDir counterClockwise() {
        return values()[(ordinal() + 3) & 3];
    }

    /** Axis letter "x" or "z" along which this direction points. */
    public String axis() {
        return (this == EAST || this == WEST) ? "x" : "z";
    }

    public static XiaDir of(String name) {
        return valueOf(name.toUpperCase());
    }
}
