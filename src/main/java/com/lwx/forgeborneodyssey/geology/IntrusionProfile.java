package com.lwx.forgeborneodyssey.geology;

/**
 * Phase 3：一条影响某个 (x,z) 列的侵入体。
 * <p>
 * 侵入体在世界生成之后叠加在地层之上，按“先褶皱/断层、后岩浆侵入”的地质顺序覆盖岩性：
 * <ul>
 *   <li>{@link Type#BATHOLITH} 花岗岩基：巨大椭圆柱体，顶部埋深 40–140 格；</li>
 *   <li>{@link Type#DIKE} 岩脉：近垂直板状体，随区域走向成组出现；</li>
 *   <li>{@link Type#SILL} 岩床：顺层近水平的板状体。</li>
 * </ul>
 * 侵入体周围一定距离内为接触变质晕：内侧角岩（HORNFELS），外侧斑点板岩（SPOTTED_SLATE）。
 */
public final class IntrusionProfile {

    public enum Type {
        BATHOLITH,
        DIKE,
        SILL
    }

    /** 接触变质晕内圈半径（格）：角岩 */
    public static final float HORNFELS_RADIUS = 3.5f;
    /** 接触变质晕外圈半径（格）：斑点板岩 */
    public static final float SPOTTED_RADIUS = 11f;

    public final Type type;
    /** 侵入体主体岩性 */
    public final RockClass bodyRock;
    /** 侵入体边缘岩性（仅岩基分带使用，可为 null） */
    public final RockClass rimRock;

    // ── 岩基 ──
    public final float centerX;
    public final float centerZ;
    public final float radiusX;
    public final float radiusZ;
    /** 顶部埋深（地表以下格数） */
    public final float roofDepth;

    // ── 岩脉 ──
    /** 列到岩脉中心面的有符号水平距离（格） */
    public final float dikeDistance;
    public final float dikeHalfWidth;

    // ── 岩床 ──
    public final float sillY;
    public final float sillHalfThickness;

    private IntrusionProfile(Type type, RockClass bodyRock, RockClass rimRock,
                             float centerX, float centerZ, float radiusX, float radiusZ,
                             float roofDepth, float dikeDistance, float dikeHalfWidth,
                             float sillY, float sillHalfThickness) {
        this.type = type;
        this.bodyRock = bodyRock;
        this.rimRock = rimRock;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.radiusX = radiusX;
        this.radiusZ = radiusZ;
        this.roofDepth = roofDepth;
        this.dikeDistance = dikeDistance;
        this.dikeHalfWidth = dikeHalfWidth;
        this.sillY = sillY;
        this.sillHalfThickness = sillHalfThickness;
    }

    public static IntrusionProfile batholith(RockClass coreRock, RockClass rimRock,
                                             float centerX, float centerZ,
                                             float radiusX, float radiusZ, float roofDepth) {
        return new IntrusionProfile(Type.BATHOLITH, coreRock, rimRock,
            centerX, centerZ, radiusX, radiusZ, roofDepth, 0, 0, 0, 0);
    }

    public static IntrusionProfile dike(RockClass rock, float distance, float halfWidth) {
        return new IntrusionProfile(Type.DIKE, rock, null,
            0, 0, 0, 0, 0, distance, halfWidth, 0, 0);
    }

    public static IntrusionProfile sill(RockClass rock, float y, float halfThickness) {
        return new IntrusionProfile(Type.SILL, rock, null,
            0, 0, 0, 0, 0, 0, 0, y, halfThickness);
    }

    /**
     * 判定该方块是否被侵入体覆盖。
     *
     * @return 侵入体岩性；不在侵入体内部或接触变质晕内时返回 null
     */
    public RockClass resolve(int x, int y, int z, int surfaceY) {
        return switch (type) {
            case BATHOLITH -> resolveBatholith(x, y, z, surfaceY);
            case DIKE -> resolveDike(y);
            case SILL -> resolveSill(y);
        };
    }

    private RockClass resolveBatholith(int x, int y, int z, int surfaceY) {
        float dx = (x - centerX) / radiusX;
        float dz = (z - centerZ) / radiusZ;
        float hd = (float)Math.sqrt(dx * dx + dz * dz);
        float roofY = surfaceY - roofDepth;

        if (hd < 1f) {
            if (y < roofY) {
                // 中心相 / 边缘相分带
                return hd < 0.6f ? bodyRock : rimRock;
            }
            return aureole(y - roofY);
        }

        // 侧向接触变质晕：超出的归一化距离换算成近似格数
        if (y < roofY) {
            float horizontalDistance = (hd - 1f) * Math.min(radiusX, radiusZ);
            return aureole(horizontalDistance);
        }
        return null;
    }

    private RockClass resolveDike(int y) {
        float distance = Math.abs(dikeDistance) - dikeHalfWidth;
        if (distance < 0f) {
            return bodyRock;
        }
        return aureole(distance);
    }

    private RockClass resolveSill(int y) {
        float distance = Math.abs(y - sillY) - sillHalfThickness;
        if (distance < 0f) {
            return bodyRock;
        }
        return aureole(distance);
    }

    private static RockClass aureole(float distance) {
        if (distance < HORNFELS_RADIUS) return RockClass.HORNFELS;
        if (distance < SPOTTED_RADIUS) return RockClass.SPOTTED_SLATE;
        return null;
    }
}
